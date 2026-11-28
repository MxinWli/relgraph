package com.diy.relgraph.data.repository

import androidx.room.withTransaction
import com.diy.relgraph.data.database.AppDatabase
import com.diy.relgraph.data.entity.Person
import com.diy.relgraph.data.entity.PersonCustomField
import com.diy.relgraph.data.entity.PersonFieldValue
import com.diy.relgraph.domain.CascadeRules
import com.diy.relgraph.domain.UnclassifiedRules
import com.diy.relgraph.util.ImageStore
import com.diy.relgraph.util.newId
import kotlinx.coroutines.flow.Flow
import kotlin.random.Random

/** 人物的增删改与字段取值（R2、R10）。 */
class PersonRepository(
    private val db: AppDatabase,
    private val imageStore: ImageStore,
) {
    private val personDao = db.personDao()
    private val fieldDao = db.fieldDao()
    private val relationDao = db.relationDao()

    fun observePerson(personId: String): Flow<Person?> = personDao.observePerson(personId)

    fun observeValuesOfPerson(personId: String): Flow<List<PersonFieldValue>> =
        personDao.observeValuesOfPerson(personId)

    fun observeCustomFieldsOfPerson(personId: String): Flow<List<PersonCustomField>> =
        personDao.observeCustomFieldsOfPerson(personId)

    suspend fun person(personId: String): Person? = personDao.getPerson(personId)

    /** R2：新建人物时为每个字段写入「未分类」值，并给一个初始画布位置。 */
    suspend fun create(graphId: String, name: String): String = db.withTransaction {
        val fields = fieldDao.getFields(graphId)
        val options = fieldDao.getOptionsForGraph(graphId)
        val angle = Random.nextFloat() * Math.PI.toFloat() * 2f
        val radius = 90f + Random.nextFloat() * 140f
        val person = Person(
            id = newId(),
            graphId = graphId,
            name = name.trim().ifBlank { "新人物" },
            x = kotlin.math.cos(angle) * radius,
            y = kotlin.math.sin(angle) * radius,
        )
        personDao.insertPerson(person)
        val defaults = UnclassifiedRules.defaultValues(person.id, fields, options)
        if (defaults.isNotEmpty()) personDao.insertValues(defaults)
        person.id
    }

    /** 保存人物资料；头像或完整图被替换时删除旧文件。 */
    suspend fun update(person: Person) = db.withTransaction {
        val old = personDao.getPerson(person.id) ?: return@withTransaction
        personDao.updatePerson(person)
        if (old.avatarPath != null && old.avatarPath != person.avatarPath) {
            imageStore.delete(old.avatarPath)
        }
        if (old.fullImagePath != null && old.fullImagePath != person.fullImagePath) {
            imageStore.delete(old.fullImagePath)
        }
    }

    suspend fun updatePosition(personId: String, x: Float, y: Float) {
        personDao.updatePosition(personId, x, y)
    }

    /** 批量保存画布位置（拖动结束时调用一次）。 */
    suspend fun updatePositions(positions: Map<String, Pair<Float, Float>>) = db.withTransaction {
        positions.forEach { (personId, position) ->
            personDao.updatePosition(personId, position.first, position.second)
        }
    }

    suspend fun setFieldValue(personId: String, fieldId: String, optionId: String) =
        db.withTransaction {
            val options = fieldDao.getOptions(fieldId)
            if (!UnclassifiedRules.isValidValue(fieldId, optionId, options)) {
                return@withTransaction
            }
            personDao.deleteValue(personId, fieldId)
            personDao.insertValue(
                PersonFieldValue(personId = personId, fieldId = fieldId, optionId = optionId),
            )
        }

    suspend fun replaceCustomFields(personId: String, fields: List<PersonCustomField>) =
        db.withTransaction {
            personDao.deleteCustomFieldsOfPerson(personId)
            if (fields.isNotEmpty()) {
                personDao.insertCustomFields(
                    fields.mapIndexed { index, field ->
                        field.copy(personId = personId, sortOrder = index)
                    },
                )
            }
        }

    /** R10：删除人物，级联删除连线、字段值、个人字段和图片文件。 */
    suspend fun delete(personId: String) = db.withTransaction {
        val person = personDao.getPerson(personId) ?: return@withTransaction
        val relations = relationDao.getRelationsOfPerson(personId)
        val values = personDao.getValuesOfPerson(personId)
        val customFields = personDao.getCustomFieldsOfPerson(personId)
        val plan = CascadeRules.planPersonDeletion(person, relations, values, customFields)

        plan.relationIds.forEach { relationDao.delete(it) }
        personDao.deleteCustomFieldsOfPerson(personId)
        values.forEach { personDao.deleteValue(it.personId, it.fieldId) }
        personDao.deletePerson(personId)
        imageStore.deleteAll(plan.imagePaths)
    }
}
