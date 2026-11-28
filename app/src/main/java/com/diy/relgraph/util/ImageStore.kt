package com.diy.relgraph.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Log
import android.util.LruCache
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.util.UUID
import kotlin.math.max

/** 图片存储：应用私有目录 files/images/，数据库只存相对路径（如 images/xxx.jpg）。 */
class ImageStore(private val context: Context) {

    enum class Kind(val maxEdge: Int, val square: Boolean) {
        AVATAR(256, true),
        FULL_IMAGE(1200, false),
        ICON(96, true),
    }

    sealed interface BitmapOutcome {
        data class Success(val bitmap: Bitmap) : BitmapOutcome
        data class Failure(val reason: String) : BitmapOutcome
    }

    sealed interface PathOutcome {
        data class Success(val path: String) : PathOutcome
        data class Failure(val reason: String) : PathOutcome
    }

    private val cache = LruCache<String, Bitmap>(32)

    private val imageDir: File
        get() = File(context.filesDir, "images").apply { mkdirs() }

    fun absoluteFile(relativePath: String): File = File(context.filesDir, relativePath)

    fun exists(relativePath: String?): Boolean =
        !relativePath.isNullOrBlank() && absoluteFile(relativePath).isFile

    fun loadBitmap(relativePath: String?, maxSize: Int = 0): Bitmap? {
        if (relativePath.isNullOrBlank()) return null
        val key = if (maxSize > 0) "$relativePath@$maxSize" else relativePath
        cache.get(key)?.let { return it }
        val file = absoluteFile(relativePath)
        if (!file.isFile) return null
        val options = BitmapFactory.Options()
        if (maxSize > 0) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            options.inSampleSize = ImageSampling.sampleSize(
                width = bounds.outWidth,
                height = bounds.outHeight,
                maxEdge = maxSize,
            )
        }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
        cache.put(key, bitmap)
        return bitmap
    }

    /**
     * 从相册选择的图片导入：按 Kind 缩放并压缩为 JPEG 85。
     * 失败时返回具体原因，界面必须展示出来（不能只说“图片读取失败”）。
     */
    suspend fun importFromUri(uri: Uri, kind: Kind): PathOutcome = withContext(Dispatchers.IO) {
        when (val decoded = decode(uri, kind.maxEdge)) {
            is BitmapOutcome.Failure -> PathOutcome.Failure(decoded.reason)
            is BitmapOutcome.Success -> {
                val bitmap = decoded.bitmap
                val result = save(bitmap, kind)
                if (bitmap !== result.first) bitmap.recycle()
                val path = result.second
                if (path == null) {
                    PathOutcome.Failure("图片解码成功，但写入应用私有目录失败")
                } else {
                    PathOutcome.Success(path)
                }
            }
        }
    }

    /** 解码用于裁剪的源图（长边不超过 maxEdge）。 */
    suspend fun decodeUri(uri: Uri, maxEdge: Int = 1024): BitmapOutcome =
        withContext(Dispatchers.IO) { decode(uri, maxEdge) }

    /** 裁剪页产出的 Bitmap 直接保存为正方形头像。 */
    suspend fun saveAvatar(bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        save(bitmap, Kind.AVATAR).second
    }

    suspend fun saveIcon(bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        save(bitmap, Kind.ICON).second
    }

    fun saveBytes(bytes: ByteArray, extensionHint: String = "jpg"): String? {
        return try {
            val name = "images/${UUID.randomUUID()}.$extensionHint"
            val file = absoluteFile(name)
            file.parentFile?.mkdirs()
            file.writeBytes(bytes)
            name
        } catch (error: Exception) {
            Log.w(TAG, "saveBytes failed", error)
            null
        }
    }

    fun read(relativePath: String?): ByteArray? {
        if (relativePath.isNullOrBlank()) return null
        val file = absoluteFile(relativePath)
        return try {
            if (file.isFile) file.readBytes() else null
        } catch (error: Exception) {
            Log.w(TAG, "read failed: $relativePath", error)
            null
        }
    }

    fun delete(relativePath: String?) {
        if (relativePath.isNullOrBlank()) return
        cache.remove(relativePath)
        try {
            absoluteFile(relativePath).delete()
        } catch (error: Exception) {
            Log.w(TAG, "delete failed: $relativePath", error)
        }
    }

    fun deleteAll(paths: Iterable<String>) {
        paths.forEach { delete(it) }
    }

    private fun save(bitmap: Bitmap, kind: Kind): Pair<Bitmap, String?> {
        val scaled = scaleFor(bitmap, kind)
        val bytes = ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
            out.toByteArray()
        }
        val name = "images/${UUID.randomUUID()}.jpg"
        val file = absoluteFile(name)
        return try {
            file.parentFile?.mkdirs()
            file.writeBytes(bytes)
            cache.put(name, scaled)
            scaled to name
        } catch (error: Exception) {
            Log.w(TAG, "save failed", error)
            scaled to null
        }
    }

    private fun scaleFor(bitmap: Bitmap, kind: Kind): Bitmap {
        if (kind.square) {
            val side = minOf(bitmap.width, bitmap.height)
            val left = (bitmap.width - side) / 2
            val top = (bitmap.height - side) / 2
            val square = if (left == 0 && top == 0 && side == bitmap.width) {
                bitmap
            } else {
                Bitmap.createBitmap(bitmap, left, top, side, side)
            }
            return if (side > kind.maxEdge) {
                Bitmap.createScaledBitmap(square, kind.maxEdge, kind.maxEdge, true)
            } else {
                square
            }
        }
        val longEdge = max(bitmap.width, bitmap.height)
        if (longEdge <= kind.maxEdge) return bitmap
        val ratio = kind.maxEdge.toFloat() / longEdge
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }

    private fun decode(uri: Uri, maxEdge: Int): BitmapOutcome {
        return try {
            val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                decodeWithImageDecoder(uri, maxEdge)
            } else {
                decodeWithBitmapFactory(uri, maxEdge)
            }
            if (bitmap == null) {
                BitmapOutcome.Failure("图片内容为空或格式不受支持")
            } else {
                BitmapOutcome.Success(bitmap)
            }
        } catch (error: OutOfMemoryError) {
            Log.e(TAG, "decode OOM uri=$uri", error)
            BitmapOutcome.Failure("图片过大，内存不足（可先裁剪或换一张更小的图片）")
        } catch (error: SecurityException) {
            Log.e(TAG, "decode permission denied uri=$uri", error)
            BitmapOutcome.Failure("没有读取该图片的权限，请重新选择")
        } catch (error: FileNotFoundException) {
            Log.e(TAG, "decode file not found uri=$uri", error)
            BitmapOutcome.Failure("图片不存在或已被移动")
        } catch (error: ImageDecoder.DecodeException) {
            Log.e(TAG, "decode failed uri=$uri", error)
            BitmapOutcome.Failure(
                "无法解码图片（可能是不支持的格式或文件损坏；HEIC/HEIF 需要 Android 9 及以上）",
            )
        } catch (error: Exception) {
            Log.e(TAG, "decode failed uri=$uri", error)
            BitmapOutcome.Failure(
                "无法解码图片（${error.javaClass.simpleName}${error.message?.let { "：$it" } ?: ""}）",
            )
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decodeWithImageDecoder(uri: Uri, maxEdge: Int): Bitmap? {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            val sample = ImageSampling.sampleSize(
                width = info.size.width,
                height = info.size.height,
                maxEdge = maxEdge,
            )
            decoder.setTargetSampleSize(sample)
        }
    }

    /** Android 8.x 没有 ImageDecoder，回退到 BitmapFactory；EXIF 需要自己处理。 */
    private fun decodeWithBitmapFactory(uri: Uri, maxEdge: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: throw FileNotFoundException("openInputStream returned null")
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val options = BitmapFactory.Options().apply {
            inSampleSize = ImageSampling.sampleSize(bounds.outWidth, bounds.outHeight, maxEdge)
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        } ?: return null
        return applyExifOrientation(decoded, readExifOrientation(uri))
    }

    /** 相机照片常带 EXIF 方向；不处理的话头像和完整图会侧躺。 */
    private fun readExifOrientation(uri: Uri): Int = try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    } catch (error: Exception) {
        Log.w(TAG, "read exif failed uri=$uri", error)
        ExifInterface.ORIENTATION_NORMAL
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        if (orientation == ExifInterface.ORIENTATION_NORMAL ||
            orientation == ExifInterface.ORIENTATION_UNDEFINED
        ) {
            return bitmap
        }
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return try {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) bitmap.recycle()
            rotated
        } catch (error: Exception) {
            Log.w(TAG, "apply exif failed", error)
            bitmap
        }
    }

    private companion object {
        private const val TAG = "ImageStore"
    }
}
