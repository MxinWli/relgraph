package com.diy.relgraph.data.repository

import com.diy.relgraph.data.dao.GraphTemplateDao
import com.diy.relgraph.data.dao.GraphTemplateInfo
import com.diy.relgraph.data.entity.GraphTemplate
import com.diy.relgraph.util.GraphExportDto
import com.diy.relgraph.util.ImportExport
import com.diy.relgraph.util.newId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.zip.ZipInputStream

private val previewJson = Json { ignoreUnknownKeys = true }

data class TemplatePreview(
    val personCount: Int,
    val fieldCount: Int,
    val relationCount: Int,
    val timePointCount: Int,
)

/** 自定义模板：把现有图谱导出成 zip 保存；创建图谱时导入这份 zip。 */
class TemplateRepository(
    private val dao: GraphTemplateDao,
    private val importExport: ImportExport,
    private val graphRepository: GraphRepository,
) {
    fun observeAll(): Flow<List<GraphTemplateInfo>> = dao.observeAll()

    /** 列表缩略图需要的轻量统计；只读 zip 里的 graph.json，不复制图片。 */
    suspend fun preview(templateId: String): TemplatePreview? = withContext(Dispatchers.IO) {
        val bytes = dao.get(templateId)?.zip ?: return@withContext null
        runCatching {
            var jsonBytes: ByteArray? = null
            ZipInputStream(bytes.inputStream()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == "graph.json") {
                        jsonBytes = zip.readBytes()
                        break
                    }
                    entry = zip.nextEntry
                }
            }
            val raw = jsonBytes ?: return@runCatching null
            val dto = previewJson.decodeFromString<GraphExportDto>(raw.toString(Charsets.UTF_8))
            TemplatePreview(
                personCount = dto.persons.size,
                fieldCount = dto.fields.size,
                relationCount = dto.relations.size,
                timePointCount = dto.timePoints.size,
            )
        }.getOrNull()
    }

    suspend fun createFromGraph(name: String, sourceGraphId: String): String {
        val zip = importExport.exportToBytes(sourceGraphId)
        val id = newId()
        dao.insert(
            GraphTemplate(
                id = id,
                name = name.trim().ifBlank { "未命名模板" },
                createdAt = System.currentTimeMillis(),
                zip = zip,
            ),
        )
        return id
    }

    /** 从模板导入一张新图谱，返回新图谱 id。 */
    suspend fun createGraph(templateId: String, name: String, categoryId: String?): String {
        val template = dao.get(templateId) ?: error("模板不存在")
        val graphId = importExport.importFromBytes(template.zip)
        graphRepository.rename(graphId, name.trim().ifBlank { template.name })
        if (categoryId != null) {
            graphRepository.moveToCategory(graphId, categoryId)
        }
        return graphId
    }

    suspend fun delete(templateId: String) {
        dao.delete(templateId)
    }
}
