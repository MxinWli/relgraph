package com.diy.relgraph.data.repository

import androidx.room.withTransaction
import com.diy.relgraph.data.database.AppDatabase
import com.diy.relgraph.data.entity.Relation
import com.diy.relgraph.data.entity.RelationDirection
import com.diy.relgraph.util.newId
import kotlinx.coroutines.flow.Flow

/** 连线增删改（R11：同一对人物允许多条）。 */
class RelationRepository(private val db: AppDatabase) {
    private val relationDao = db.relationDao()

    fun observeRelations(graphId: String): Flow<List<Relation>> = relationDao.observeRelations(graphId)

    fun observeRelation(relationId: String): Flow<Relation?> = relationDao.observeRelation(relationId)

    suspend fun relation(relationId: String): Relation? = relationDao.getRelation(relationId)

    suspend fun relationsOfPerson(personId: String): List<Relation> =
        relationDao.getRelationsOfPerson(personId)

    suspend fun usedLabels(graphId: String): List<String> = relationDao.getUsedLabels(graphId)

    suspend fun create(
        graphId: String,
        fromId: String,
        toId: String,
        label: String,
        direction: RelationDirection,
        color: String?,
        dashed: Boolean,
        note: String,
        startIndex: Int?,
        endIndex: Int?,
    ): String = db.withTransaction {
        val id = newId()
        relationDao.insert(
            Relation(
                id = id,
                graphId = graphId,
                fromId = fromId,
                toId = toId,
                label = label.trim(),
                direction = direction,
                color = color,
                dashed = dashed,
                note = note,
                startIndex = startIndex,
                endIndex = endIndex,
            ),
        )
        id
    }

    suspend fun update(relation: Relation) = db.withTransaction {
        relationDao.update(relation)
    }

    suspend fun delete(relationId: String) = db.withTransaction {
        relationDao.delete(relationId)
    }
}
