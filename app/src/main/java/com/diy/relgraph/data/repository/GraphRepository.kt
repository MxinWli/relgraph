package com.diy.relgraph.data.repository

import androidx.room.withTransaction
import com.diy.relgraph.data.dao.GraphSummary
import com.diy.relgraph.data.database.AppDatabase
import com.diy.relgraph.data.entity.Graph
import com.diy.relgraph.util.ImageStore
import com.diy.relgraph.util.newId
import kotlinx.coroutines.flow.Flow

/** 图谱的增删改查与图片清理。 */
class GraphRepository(
    private val db: AppDatabase,
    private val imageStore: ImageStore,
) {
    private val graphDao = db.graphDao()
    private val personDao = db.personDao()
    private val fieldDao = db.fieldDao()

    fun observeSummaries(): Flow<List<GraphSummary>> = graphDao.observeSummaries()

    fun observeGraph(graphId: String): Flow<Graph?> = graphDao.observe(graphId)

    suspend fun graph(graphId: String): Graph? = graphDao.get(graphId)

    suspend fun create(name: String): String = db.withTransaction {
        val id = newId()
        graphDao.insert(
            Graph(
                id = id,
                name = name.trim().ifBlank { "未命名图谱" },
                createdAt = System.currentTimeMillis(),
            ),
        )
        id
    }

    suspend fun rename(graphId: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) graphDao.rename(graphId, trimmed)
    }

    suspend fun delete(graphId: String) {
        val images = mutableListOf<String>()
        db.withTransaction {
            personDao.getPersons(graphId).forEach { person ->
                person.avatarPath?.let { images += it }
                person.fullImagePath?.let { images += it }
            }
            fieldDao.getOptionsForGraph(graphId).forEach { option ->
                option.iconPath?.let { images += it }
            }
            graphDao.delete(graphId)
        }
        imageStore.deleteAll(images)
    }
}
