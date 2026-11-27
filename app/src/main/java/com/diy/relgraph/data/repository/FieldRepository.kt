package com.diy.relgraph.data.repository

import androidx.room.withTransaction
import com.diy.relgraph.data.database.AppDatabase
import com.diy.relgraph.data.entity.Field
import com.diy.relgraph.data.entity.FieldOption
import com.diy.relgraph.data.entity.FieldRole
import com.diy.relgraph.domain.ColorPalette
import com.diy.relgraph.domain.ColorRules
import com.diy.relgraph.domain.FieldRules
import com.diy.relgraph.domain.RoleConflict
import com.diy.relgraph.domain.UnclassifiedRules
import com.diy.relgraph.util.ImageStore
import com.diy.relgraph.util.newId
import kotlinx.coroutines.flow.Flow

/** 新建字段的结果：成功时 fieldId 非空；功能冲突且未确认时 conflict 非空。 */
data class FieldCreationResult(
    val fieldId: String? = null,
    val conflict: Field? = null,
)

/** 字段与选项（R1–R5、R9、R14）。所有写操作都在事务里完成。 */
class FieldRepository(
    private val db: AppDatabase,
    private val imageStore: ImageStore,
) {
    private val fieldDao = db.fieldDao()
    private val personDao = db.personDao()

    fun observeFields(graphId: String): Flow<List<Field>> = fieldDao.observeFields(graphId)

    fun observeOptions(graphId: String): Flow<List<FieldOption>> = fieldDao.observeOptions(graphId)

    suspend fun fields(graphId: String): List<Field> = fieldDao.getFields(graphId)

    suspend fun options(graphId: String): List<FieldOption> = fieldDao.getOptionsForGraph(graphId)

    suspend fun field(fieldId: String): Field? = fieldDao.getField(fieldId)

    /**
     * 新建字段：自动创建「未分类」选项（R2），并为已有人物补上未分类值（R3）。
     * 若请求的功能已被占用且 replaceConflict = false，则不写入，返回冲突字段供 UI 弹窗确认。
     */
    suspend fun createField(
        graphId: String,
        name: String,
        role: FieldRole,
        replaceConflict: Boolean = false,
    ): FieldCreationResult = db.withTransaction {
        val fields = fieldDao.getFields(graphId)
        val conflict = FieldRules.conflictingField(fields, role, exceptFieldId = null)
        if (conflict != null && !replaceConflict) {
            return@withTransaction FieldCreationResult(null, conflict)
        }
        if (conflict != null) {
            fieldDao.updateRole(conflict.id, FieldRole.NONE)
        }
        val field = Field(
            id = newId(),
            graphId = graphId,
            name = name.trim().ifBlank { "新字段" },
            role = role,
            sortOrder = FieldRules.nextSortOrder(fields),
        )
        fieldDao.insertField(field)

        val unclassified = FieldOption(
            id = newId(),
            fieldId = field.id,
            name = UNCLASSIFIED_NAME,
            color = ColorPalette.DEFAULT_GRAY,
            sortOrder = 0,
            isUnclassified = true,
        )
        fieldDao.insertOption(unclassified)

        val personIds = personDao.getPersons(graphId).map { it.id }
        if (personIds.isNotEmpty()) {
            personDao.insertValues(
                UnclassifiedRules.valuesForNewField(field, unclassified, personIds),
            )
        }
        FieldCreationResult(fieldId = field.id)
    }

    /** R9：修改字段功能。冲突且未确认时返回冲突信息，不做任何修改。 */
    suspend fun setRole(
        fieldId: String,
        role: FieldRole,
        replaceConflict: Boolean = false,
    ): RoleConflict? = db.withTransaction {
        val field = fieldDao.getField(fieldId) ?: return@withTransaction null
        val fields = fieldDao.getFields(field.graphId)
        val conflict = FieldRules.conflictingField(fields, role, exceptFieldId = fieldId)
        if (conflict != null && !replaceConflict) {
            return@withTransaction RoleConflict(conflict.id, conflict.name)
        }
        FieldRules.withRole(fields, fieldId, role).forEach { updated ->
            val original = fields.first { it.id == updated.id }
            if (original.role != updated.role) {
                fieldDao.updateRole(updated.id, updated.role)
            }
        }
        null
    }

    suspend fun renameField(fieldId: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val field = fieldDao.getField(fieldId) ?: return
        fieldDao.updateField(field.copy(name = trimmed))
    }

    /** R14：删除字段，级联删除选项与人物取值，并清理角标图标文件。 */
    suspend fun deleteField(fieldId: String) = db.withTransaction {
        val field = fieldDao.getField(fieldId) ?: return@withTransaction
        val options = fieldDao.getOptions(fieldId)
        val values = personDao.getValuesOfField(fieldId)
        val plan = com.diy.relgraph.domain.CascadeRules.planFieldDeletion(field, options, values)
        fieldDao.deleteField(fieldId)
        imageStore.deleteAll(plan.iconPaths)
    }

    suspend fun reorderFields(graphId: String, orderedIds: List<String>) = db.withTransaction {
        val fields = fieldDao.getFields(graphId)
        FieldRules.reordered(fields, orderedIds).forEach { field ->
            fieldDao.updateFieldSortOrder(field.id, field.sortOrder)
        }
    }

    /**
     * 新增选项。parentId 为空时是父选项；否则必须是一级父选项且不是未分类（最多两层）。
     * 颜色自动取同字段下一个未使用的预设色。
     */
    suspend fun addOption(fieldId: String, parentId: String?, name: String): String? =
        db.withTransaction {
            val siblings = fieldDao.getOptions(fieldId).filter { it.parentId == parentId }
            if (parentId != null) {
                val parent = fieldDao.getOption(parentId) ?: return@withTransaction null
                if (!UnclassifiedRules.canAddChild(parent)) return@withTransaction null
            }
            val usedColors = fieldDao.getOptions(fieldId).map { it.color }
            val option = FieldOption(
                id = newId(),
                fieldId = fieldId,
                parentId = parentId,
                name = name.trim().ifBlank { "新选项" },
                color = ColorRules.nextOptionColor(usedColors),
                sortOrder = (siblings.maxOfOrNull { it.sortOrder } ?: -1) + 1,
            )
            fieldDao.insertOption(option)
            option.id
        }

    suspend fun renameOption(optionId: String, name: String) {
        val option = fieldDao.getOption(optionId) ?: return
        if (option.isUnclassified) return
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        fieldDao.updateOption(option.copy(name = trimmed))
    }

    suspend fun setOptionColor(optionId: String, color: String?) {
        val option = fieldDao.getOption(optionId) ?: return
        if (option.isUnclassified) return
        fieldDao.updateOptionColor(optionId, color?.let { ColorRules.normalizeHex(it) })
    }

    suspend fun setOptionIcon(optionId: String, iconPath: String?) {
        val option = fieldDao.getOption(optionId) ?: return
        if (option.isUnclassified) return
        val previous = option.iconPath
        fieldDao.updateOptionIcon(optionId, iconPath)
        if (previous != null && previous != iconPath) imageStore.delete(previous)
    }

    /**
     * R4：删除选项。
     * - 子选项：受影响人物退回父选项；
     * - 父选项：子选项一并删除，受影响人物变为未分类；
     * - 「未分类」不可删除。
     */
    suspend fun deleteOption(optionId: String) = db.withTransaction {
        val option = fieldDao.getOption(optionId) ?: return@withTransaction
        if (option.isUnclassified) return@withTransaction
        val options = fieldDao.getOptions(option.fieldId)
        val values = personDao.getValuesOfField(option.fieldId)
        val plan = UnclassifiedRules.deletionPlan(option, options, values)

        plan.reassignments.forEach { value ->
            personDao.deleteValue(value.personId, value.fieldId)
            personDao.insertValue(value)
        }
        plan.droppedValues.forEach { value ->
            personDao.deleteValue(value.personId, value.fieldId)
        }
        plan.removedOptionIds.forEach { removedId ->
            fieldDao.deleteOption(removedId)
        }
        val removedIcons = options
            .filter { it.id in plan.removedOptionIds }
            .mapNotNull { it.iconPath }
        imageStore.deleteAll(removedIcons)
    }

    suspend fun reorderOptions(fieldId: String, parentId: String?, orderedIds: List<String>) =
        db.withTransaction {
            orderedIds.forEachIndexed { index, id ->
                val option = fieldDao.getOption(id) ?: return@forEachIndexed
                if (option.fieldId == fieldId && option.parentId == parentId) {
                    fieldDao.updateOptionSortOrder(id, index)
                }
            }
        }

    companion object {
        const val UNCLASSIFIED_NAME = "未分类"
    }
}
