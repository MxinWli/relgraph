package com.diy.relgraph.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max

/** 图片存储：应用私有目录 files/images/，数据库只存相对路径（如 images/xxx.jpg）。 */
class ImageStore(private val context: Context) {

    enum class Kind(val maxEdge: Int, val square: Boolean) {
        AVATAR(256, true),
        FULL_IMAGE(1200, false),
        ICON(96, true),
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
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSize) {
                sample *= 2
            }
            options.inSampleSize = sample
        }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
        cache.put(key, bitmap)
        return bitmap
    }

    /** 从相册选择的图片导入：按 Kind 缩放并压缩为 JPEG 85。 */
    suspend fun importFromUri(uri: Uri, kind: Kind): String? = withContext(Dispatchers.IO) {
        val bitmap = decodeSampled(uri, kind.maxEdge) ?: return@withContext null
        val result = save(bitmap, kind)
        if (bitmap !== result.first) bitmap.recycle()
        result.second
    }

    /** 解码用于裁剪的源图（长边不超过 maxEdge）。 */
    suspend fun decodeUri(uri: Uri, maxEdge: Int = 1024): Bitmap? = withContext(Dispatchers.IO) {
        decodeSampled(uri, maxEdge)
    }

    /** 裁剪页产出的 Bitmap 直接保存为正方形头像。 */
    suspend fun saveAvatar(bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        save(bitmap, Kind.AVATAR).second
    }

    suspend fun saveIcon(bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        save(bitmap, Kind.ICON).second
    }

    fun saveBytes(bytes: ByteArray, extensionHint: String = "jpg"): String? {        return try {
            val name = "images/${UUID.randomUUID()}.$extensionHint"
            val file = absoluteFile(name)
            file.parentFile?.mkdirs()
            file.writeBytes(bytes)
            name
        } catch (_: Exception) {
            null
        }
    }

    fun read(relativePath: String?): ByteArray? {
        if (relativePath.isNullOrBlank()) return null
        val file = absoluteFile(relativePath)
        return try {
            if (file.isFile) file.readBytes() else null
        } catch (_: Exception) {
            null
        }
    }

    fun delete(relativePath: String?) {
        if (relativePath.isNullOrBlank()) return
        cache.remove(relativePath)
        try {
            absoluteFile(relativePath).delete()
        } catch (_: Exception) {
            // 清理失败不影响主流程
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
        } catch (_: Exception) {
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

    private fun decodeSampled(uri: Uri, maxSize: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSize) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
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
    } catch (_: Exception) {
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
        } catch (_: Exception) {
            bitmap
        }
    }
}
