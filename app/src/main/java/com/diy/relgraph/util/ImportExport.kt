package com.diy.relgraph.util

import com.diy.relgraph.data.database.AppDatabase
import com.diy.relgraph.data.entity.Field
import com.diy.relgraph.data.entity.FieldOption
import com.diy.relgraph.data.entity.FieldRole
import com.diy.relgraph.data.entity.Graph
import com.diy.relgraph.data.entity.Person
import com.diy.relgraph.data.entity.PersonCustomField
import com.diy.relgraph.data.entity.PersonFieldValue
import com.diy.relgraph.data.entity.Relation
import com.diy.relgraph.data.entity.RelationDirection
import com.diy.relgraph.data.entity.TimePoint
import com.diy.relgraph.data.repository.GraphDataLoader
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class GraphDto(val id: String, val name: String, val createdAt: Long)

@Serializable
data class TimePointDto(val id: String, val label: String, val index: Int)

@Serializable
data class FieldDto(
    val id: String,
    val name: String,
    val role: String,
    val sortOrder: Int,
    val multiSelect: Boolean = false,
)

@Serializable
data class OptionDto(
    val id: String,
    val fieldId: String,
    val parentId: String? = null,
    val name: String,
    val color: String? = null,
    val iconPath: String? = null,
    val sortOrder: Int,
    val isUnclassified: Boolean = false,
)

@Serializable
data class PersonDto(
    val id: String,
    val name: String,
    val avatarPath: String? = null,
    val fullImagePath: String? = null,
    val note: String = "",
    val colorOverride: String? = null,
    val x: Float = 0f,
    val y: Float = 0f,
    val startIndex: Int? = null,
    val endIndex: Int? = null,
)

@Serializable
data class ValueDto(val personId: String, val fieldId: String, val optionId: String)

@Serializable
data class CustomFieldDto(
    val id: String,
    val personId: String,
    val key: String,
    val value: String,
    val sortOrder: Int,
)

@Serializable
data class RelationDto(
    val id: String,
    val fromId: String,
    val toId: String,
    val label: String,
    val direction: String,
    val color: String? = null,
    val dashed: Boolean = false,
    val note: String = "",
    val startIndex: Int? = null,
    val endIndex: Int? = null,
)

@Serializable
data class GraphExportDto(
    val version: Int = 1,
    val graph: GraphDto,
    val timePoints: List<TimePointDto> = emptyList(),
    val fields: List<FieldDto> = emptyList(),
    val options: List<OptionDto> = emptyList(),
    val persons: List<PersonDto> = emptyList(),
    val values: List<ValueDto> = emptyList(),
    val customFields: List<CustomFieldDto> = emptyList(),
    val relations: List<RelationDto> = emptyList(),
)

/**
 * 导出为 zip（graph.json + images/），导入时重建全部实体并复制图片。
 * 导入会重新生成所有 id，避免与已有图谱冲突。
 */
class ImportExport(
    private val db: AppDatabase,
    private val imageStore: ImageStore,
    private val loader: GraphDataLoader,
) {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    suspend fun exportToBytes(graphId: String): ByteArray = withContext(Dispatchers.IO) {
        val data = loader.snapshot(graphId)
        val graph = data.graph ?: error("图谱不存在")
        val dto = GraphExportDto(
            graph = GraphDto(graph.id, graph.name, graph.createdAt),
            timePoints = data.timePoints.map { TimePointDto(it.id, it.label, it.index) },
            fields = data.fields.map {
                FieldDto(it.id, it.name, it.role.name, it.sortOrder, it.multiSelect)
            },
            options = data.options.map { option ->
                OptionDto(
                    id = option.id,
                    fieldId = option.fieldId,
                    parentId = option.parentId,
                    name = option.name,
                    color = option.color,
                    iconPath = option.iconPath,
                    sortOrder = option.sortOrder,
                    isUnclassified = option.isUnclassified,
                )
            },
            persons = data.persons.map { person ->
                PersonDto(
                    id = person.id,
                    name = person.name,
                    avatarPath = person.avatarPath,
                    fullImagePath = person.fullImagePath,
                    note = person.note,
                    colorOverride = person.colorOverride,
                    x = person.x,
                    y = person.y,
                    startIndex = person.startIndex,
                    endIndex = person.endIndex,
                )
            },
            values = data.values.map { ValueDto(it.personId, it.fieldId, it.optionId) },
            customFields = data.customFields.map {
                CustomFieldDto(it.id, it.personId, it.key, it.value, it.sortOrder)
            },
            relations = data.relations.map { relation ->
                RelationDto(
                    id = relation.id,
                    fromId = relation.fromId,
                    toId = relation.toId,
                    label = relation.label,
                    direction = relation.direction.name,
                    color = relation.color,
                    dashed = relation.dashed,
                    note = relation.note,
                    startIndex = relation.startIndex,
                    endIndex = relation.endIndex,
                )
            },
        )

        val imagePaths = buildList {
            data.persons.forEach { person ->
                person.avatarPath?.let(::add)
                person.fullImagePath?.let(::add)
            }
            data.options.forEach { option -> option.iconPath?.let(::add) }
        }.distinct()

        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("graph.json"))
            zip.write(json.encodeToString(dto).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            imagePaths.forEach { path ->
                val bytes = imageStore.read(path) ?: return@forEach
                zip.putNextEntry(ZipEntry(path))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        out.toByteArray()
    }

    /** 返回新图谱的 id。 */
    suspend fun importFromBytes(bytes: ByteArray): String = withContext(Dispatchers.IO) {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(bytes.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zip.readBytes()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        val jsonBytes = entries["graph.json"] ?: error("压缩包缺少 graph.json")
        val dto = json.decodeFromString<GraphExportDto>(jsonBytes.toString(Charsets.UTF_8))

        // 复制图片并改名，避免与已有图谱共用文件（删除任一图谱不应影响另一个）
        val imageMap = mutableMapOf<String, String>()
        entries.keys.filter { it.startsWith("images/") }.forEach { name ->
            val extension = name.substringAfterLast('.', "jpg").lowercase()
            val safeExtension = if (extension in setOf("jpg", "jpeg", "png", "webp")) extension else "jpg"
            val newPath = imageStore.saveBytes(entries.getValue(name), safeExtension)
            if (newPath != null) imageMap[name] = newPath
        }

        val newGraphId = newId()
        val fieldIdMap = dto.fields.associate { it.id to newId() }
        val optionIdMap = dto.options.associate { it.id to newId() }
        val personIdMap = dto.persons.associate { it.id to newId() }
        val relationIdMap = dto.relations.associate { it.id to newId() }
        val customFieldIdMap = dto.customFields.associate { it.id to newId() }

        db.withTransaction {
            db.graphDao().insert(
                Graph(
                    id = newGraphId,
                    name = dto.graph.name.ifBlank { "导入的图谱" },
                    createdAt = System.currentTimeMillis(),
                ),
            )
            dto.timePoints.sortedBy { it.index }.forEachIndexed { index, point ->
                db.timePointDao().insert(
                    TimePoint(
                        id = newId(),
                        graphId = newGraphId,
                        label = point.label,
                        index = index,
                    ),
                )
            }
            dto.fields.forEach { field ->
                db.fieldDao().insertField(
                    Field(
                        id = fieldIdMap.getValue(field.id),
                        graphId = newGraphId,
                        name = field.name,
                        role = enumOrDefault(field.role, FieldRole.NONE),
                        sortOrder = field.sortOrder,
                        multiSelect = false,
                    ),
                )
            }
            dto.options.forEach { option ->
                db.fieldDao().insertOption(
                    FieldOption(
                        id = optionIdMap.getValue(option.id),
                        fieldId = fieldIdMap[option.fieldId] ?: return@forEach,
                        parentId = option.parentId?.let { optionIdMap[it] },
                        name = option.name,
                        color = option.color,
                        iconPath = option.iconPath?.let { imageMap[it] },
                        sortOrder = option.sortOrder,
                        isUnclassified = option.isUnclassified,
                    ),
                )
            }
            dto.persons.forEach { person ->
                db.personDao().insertPerson(
                    Person(
                        id = personIdMap.getValue(person.id),
                        graphId = newGraphId,
                        name = person.name,
                        avatarPath = person.avatarPath?.let { imageMap[it] },
                        fullImagePath = person.fullImagePath?.let { imageMap[it] },
                        note = person.note,
                        colorOverride = person.colorOverride,
                        x = person.x,
                        y = person.y,
                        startIndex = person.startIndex,
                        endIndex = person.endIndex,
                    ),
                )
            }
            val values = dto.values.mapNotNull { value ->
                val personId = personIdMap[value.personId] ?: return@mapNotNull null
                val fieldId = fieldIdMap[value.fieldId] ?: return@mapNotNull null
                val optionId = optionIdMap[value.optionId] ?: return@mapNotNull null
                PersonFieldValue(personId, fieldId, optionId)
            }
            if (values.isNotEmpty()) db.personDao().insertValues(values)
            val customFields = dto.customFields.mapNotNull { field ->
                val personId = personIdMap[field.personId] ?: return@mapNotNull null
                PersonCustomField(
                    id = customFieldIdMap.getValue(field.id),
                    personId = personId,
                    key = field.key,
                    value = field.value,
                    sortOrder = field.sortOrder,
                )
            }
            if (customFields.isNotEmpty()) db.personDao().insertCustomFields(customFields)
            dto.relations.forEach { relation ->
                val fromId = personIdMap[relation.fromId] ?: return@forEach
                val toId = personIdMap[relation.toId] ?: return@forEach
                db.relationDao().insert(
                    Relation(
                        id = relationIdMap.getValue(relation.id),
                        graphId = newGraphId,
                        fromId = fromId,
                        toId = toId,
                        label = relation.label,
                        direction = enumOrDefault(relation.direction, RelationDirection.FORWARD),
                        color = relation.color,
                        dashed = relation.dashed,
                        note = relation.note,
                        startIndex = relation.startIndex,
                        endIndex = relation.endIndex,
                    ),
                )
            }
        }
        newGraphId
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(value: String, fallback: T): T =
        runCatching { enumValueOf<T>(value) }.getOrDefault(fallback)
}
