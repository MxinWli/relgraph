package com.diy.relgraph.util

import com.diy.relgraph.data.entity.FieldRole
import com.diy.relgraph.data.entity.RelationDirection
import com.diy.relgraph.data.repository.FieldRepository
import com.diy.relgraph.data.repository.GraphRepository
import com.diy.relgraph.data.repository.PersonRepository
import com.diy.relgraph.data.repository.RelationRepository
import com.diy.relgraph.data.repository.TimelineRepository
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 内置模板（阶段 6）：空白、原神示例（11 人物）、九子夺嫡示例。
 * 数据与关系来自开发说明第 8 节；九子夺嫡为等价规模的最小示例（见 NOTES.md）。
 */
class TemplateSeeder(
    private val graphRepository: GraphRepository,
    private val fieldRepository: FieldRepository,
    private val personRepository: PersonRepository,
    private val relationRepository: RelationRepository,
    private val timelineRepository: TimelineRepository,
) {

    enum class Template(val key: String, val label: String, val defaultName: String) {
        BLANK("blank", "空白", "未命名图谱"),
        GENSHIN("genshin", "原神示例", "原神角色关系"),
        NINE_SONS("nine_sons", "九子夺嫡示例", "九子夺嫡"),
    }

    private data class OptionSpec(
        val name: String,
        val color: String? = null,
        val parent: String? = null,
    )

    private data class FieldSpec(
        val name: String,
        val role: FieldRole,
        val options: List<OptionSpec>,
    )

    private data class PersonSpec(
        val name: String,
        /** 字段名 → 选项名（父或子）。 */
        val values: Map<String, String>,
    )

    private data class RelationSpec(
        val from: String,
        val to: String,
        val label: String,
        val direction: RelationDirection = RelationDirection.FORWARD,
        val startIndex: Int? = null,
        val endIndex: Int? = null,
    )

    suspend fun seed(template: Template, name: String, categoryId: String? = null): String {
        val graphId = graphRepository.create(name.ifBlank { template.defaultName }, categoryId)
        return when (template) {
            Template.BLANK -> graphId
            Template.GENSHIN -> {
                seedGenshin(graphId)
                graphId
            }
            Template.NINE_SONS -> {
                seedNineSons(graphId)
                graphId
            }
        }
    }

    private suspend fun seedGenshin(graphId: String) {
        listOf("蒙德篇", "璃月篇", "稻妻篇", "须弥篇").forEach {
            timelineRepository.add(graphId, it)
        }
        val fields = listOf(
            FieldSpec(
                name = "国家",
                role = FieldRole.CLUSTER,
                options = listOf(
                    OptionSpec("蒙德"),
                    OptionSpec("璃月"),
                    OptionSpec("稻妻"),
                    OptionSpec("须弥"),
                ),
            ),
            FieldSpec(
                name = "元素",
                role = FieldRole.EDGE_COLOR,
                options = listOf(
                    OptionSpec("岩", "#C9A04A"),
                    OptionSpec("火", "#D9694F"),
                    OptionSpec("冰", "#7DB9D3"),
                    OptionSpec("风", "#5DB89C"),
                    OptionSpec("雷", "#9B7FD1"),
                    OptionSpec("草", "#8DB360"),
                    OptionSpec("水", "#5A8FD6"),
                ),
            ),
        )
        val persons = listOf(
            PersonSpec("钟离", mapOf("国家" to "璃月", "元素" to "岩")),
            PersonSpec("胡桃", mapOf("国家" to "璃月", "元素" to "火")),
            PersonSpec("甘雨", mapOf("国家" to "璃月", "元素" to "冰")),
            PersonSpec("魈", mapOf("国家" to "璃月", "元素" to "风")),
            PersonSpec("温迪", mapOf("国家" to "蒙德", "元素" to "风")),
            PersonSpec("迪卢克", mapOf("国家" to "蒙德", "元素" to "火")),
            PersonSpec("琴", mapOf("国家" to "蒙德", "元素" to "风")),
            PersonSpec("雷电将军", mapOf("国家" to "稻妻", "元素" to "雷")),
            PersonSpec("神里绫华", mapOf("国家" to "稻妻", "元素" to "冰")),
            PersonSpec("枫原万叶", mapOf("国家" to "稻妻", "元素" to "风")),
            PersonSpec("纳西妲", mapOf("国家" to "须弥", "元素" to "草")),
        )
        val relations = listOf(
            RelationSpec("钟离", "胡桃", "客卿", startIndex = 1),
            RelationSpec("钟离", "甘雨", "雇主", startIndex = 1),
            RelationSpec("钟离", "魈", "契约", RelationDirection.BOTH, startIndex = 1),
            RelationSpec("钟离", "温迪", "老友", RelationDirection.BOTH, startIndex = 1),
            RelationSpec("迪卢克", "温迪", "宿敌", startIndex = 0, endIndex = 0),
            RelationSpec("迪卢克", "温迪", "互相嫌弃", RelationDirection.BOTH, startIndex = 1),
            RelationSpec("迪卢克", "琴", "旧友", RelationDirection.BOTH, startIndex = 0),
            RelationSpec("琴", "温迪", "尊敬", startIndex = 0),
            RelationSpec("枫原万叶", "温迪", "友人", RelationDirection.BOTH, startIndex = 2),
            RelationSpec("枫原万叶", "雷电将军", "故主", startIndex = 2),
            RelationSpec("神里绫华", "枫原万叶", "同僚", RelationDirection.BOTH, startIndex = 2),
            RelationSpec("雷电将军", "纳西妲", "往来", RelationDirection.BOTH, startIndex = 3),
        )
        seedContent(graphId, fields, persons, relations)
    }

    private suspend fun seedNineSons(graphId: String) {
        listOf("康熙四十七年", "康熙五十一年", "雍正元年", "雍正四年").forEach {
            timelineRepository.add(graphId, it)
        }
        val fields = listOf(
            FieldSpec(
                name = "阵营",
                role = FieldRole.CLUSTER,
                options = listOf(
                    OptionSpec("太子党"),
                    OptionSpec("四爷党"),
                    OptionSpec("八爷党"),
                    OptionSpec("中立"),
                ),
            ),
            FieldSpec(
                name = "结局",
                role = FieldRole.EDGE_COLOR,
                options = listOf(
                    OptionSpec("即位", "#C9A04A"),
                    OptionSpec("圈禁", "#8C9AAE"),
                    OptionSpec("赐死", "#D9694F"),
                    OptionSpec("善终", "#5DB89C"),
                ),
            ),
        )
        val persons = listOf(
            PersonSpec("胤礽", mapOf("阵营" to "太子党", "结局" to "圈禁")),
            PersonSpec("胤禔", mapOf("阵营" to "太子党", "结局" to "圈禁")),
            PersonSpec("胤祉", mapOf("阵营" to "中立", "结局" to "善终")),
            PersonSpec("胤禛", mapOf("阵营" to "四爷党", "结局" to "即位")),
            PersonSpec("胤禩", mapOf("阵营" to "八爷党", "结局" to "圈禁")),
            PersonSpec("胤禟", mapOf("阵营" to "八爷党", "结局" to "圈禁")),
            PersonSpec("胤䄉", mapOf("阵营" to "八爷党", "结局" to "圈禁")),
            PersonSpec("胤祥", mapOf("阵营" to "四爷党", "结局" to "善终")),
            PersonSpec("胤禵", mapOf("阵营" to "八爷党", "结局" to "圈禁")),
        )
        val relations = listOf(
            RelationSpec("胤禛", "胤祥", "兄弟同心", RelationDirection.BOTH, startIndex = 0),
            RelationSpec("胤禛", "胤禩", "政敌"),
            RelationSpec("胤禩", "胤禟", "同盟", RelationDirection.BOTH),
            RelationSpec("胤禩", "胤䄉", "同盟", RelationDirection.BOTH),
            RelationSpec("胤禩", "胤禵", "同党", RelationDirection.BOTH),
            RelationSpec("胤礽", "胤禛", "废太子", startIndex = 0, endIndex = 1),
            RelationSpec("胤禛", "胤禵", "同胞兄弟", RelationDirection.BOTH, startIndex = 0),
            RelationSpec("胤禟", "胤禵", "同党", RelationDirection.BOTH),
        )
        seedContent(graphId, fields, persons, relations)
    }

    private suspend fun seedContent(
        graphId: String,
        fields: List<FieldSpec>,
        persons: List<PersonSpec>,
        relations: List<RelationSpec>,
    ) {
        val optionIds = mutableMapOf<Pair<String, String>, String>()
        fields.forEach { spec ->
            val created = fieldRepository.createField(graphId, spec.name, spec.role)
            val fieldId = created.fieldId ?: return@forEach
            spec.options.forEach { optionSpec ->
                val parentId = optionSpec.parent?.let { optionIds[spec.name to it] }
                val optionId = fieldRepository.addOption(fieldId, parentId, optionSpec.name)
                if (optionId != null) {
                    optionIds[spec.name to optionSpec.name] = optionId
                    if (optionSpec.color != null) {
                        fieldRepository.setOptionColor(optionId, optionSpec.color)
                    }
                }
            }
        }

        val personIds = mutableMapOf<String, String>()
        persons.forEachIndexed { index, spec ->
            val personId = personRepository.create(graphId, spec.name)
            personIds[spec.name] = personId
            val angle = -PI / 2 + 2 * PI * index / persons.size
            personRepository.person(personId)?.let { person ->
                personRepository.update(
                    person.copy(
                        x = (cos(angle) * 230f).toFloat(),
                        y = (sin(angle) * 230f).toFloat(),
                    ),
                )
            }
            spec.values.forEach { (fieldName, optionName) ->
                val field = fieldRepository.fields(graphId).firstOrNull { it.name == fieldName }
                    ?: return@forEach
                val optionId = optionIds[fieldName to optionName] ?: return@forEach
                personRepository.setFieldValue(personId, field.id, optionId)
            }
        }

        relations.forEach { spec ->
            val fromId = personIds[spec.from] ?: return@forEach
            val toId = personIds[spec.to] ?: return@forEach
            relationRepository.create(
                graphId = graphId,
                fromId = fromId,
                toId = toId,
                label = spec.label,
                direction = spec.direction,
                color = null,
                dashed = false,
                note = "",
                startIndex = spec.startIndex,
                endIndex = spec.endIndex,
            )
        }
    }
}
