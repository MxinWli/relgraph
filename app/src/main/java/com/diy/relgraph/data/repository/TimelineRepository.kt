package com.diy.relgraph.data.repository

import androidx.room.withTransaction
import com.diy.relgraph.data.database.AppDatabase
import com.diy.relgraph.data.entity.TimePoint
import com.diy.relgraph.util.newId
import kotlinx.coroutines.flow.Flow
import kotlin.math.max
import kotlin.math.min

/**
 * 时间点管理。删除时间点时会平移人物与连线的起止序号，
 * 具体规则见 NOTES.md（文档未规定时的最小实现）。
 */
class TimelineRepository(private val db: AppDatabase) {
    private val timePointDao = db.timePointDao()
    private val personDao = db.personDao()
    private val relationDao = db.relationDao()

    fun observe(graphId: String): Flow<List<TimePoint>> = timePointDao.observe(graphId)

    suspend fun points(graphId: String): List<TimePoint> = timePointDao.get(graphId)

    suspend fun add(graphId: String, label: String): String = db.withTransaction {
        val existing = timePointDao.get(graphId)
        val id = newId()
        timePointDao.insert(
            TimePoint(
                id = id,
                graphId = graphId,
                label = label.trim().ifBlank { "时间点 ${existing.size + 1}" },
                index = existing.size,
            ),
        )
        id
    }

    suspend fun rename(pointId: String, label: String) {
        val trimmed = label.trim()
        if (trimmed.isNotEmpty()) timePointDao.updateLabel(pointId, trimmed)
    }

    suspend fun delete(pointId: String) = db.withTransaction {
        val point = timePointDao.getById(pointId) ?: return@withTransaction
        val remaining = timePointDao.get(point.graphId)
            .filter { it.id != pointId }
            .sortedBy { it.index }
        val removed = point.index
        val newCount = remaining.size

        fun shift(value: Int?): Int? {
            if (value == null) return null
            if (newCount <= 0) return null
            val shifted = if (value > removed) value - 1 else min(value, newCount - 1)
            return shifted.coerceIn(0, newCount - 1)
        }

        personDao.getPersons(point.graphId).forEach { person ->
            val newStart = shift(person.startIndex)
            val newEnd = shift(person.endIndex)
            val fixedEnd = if (newStart != null && newEnd != null) max(newStart, newEnd) else newEnd
            if (newStart != person.startIndex || fixedEnd != person.endIndex) {
                personDao.updatePerson(person.copy(startIndex = newStart, endIndex = fixedEnd))
            }
        }
        relationDao.getRelations(point.graphId).forEach { relation ->
            val newStart = shift(relation.startIndex)
            val newEnd = shift(relation.endIndex)
            val fixedEnd = if (newStart != null && newEnd != null) max(newStart, newEnd) else newEnd
            if (newStart != relation.startIndex || fixedEnd != relation.endIndex) {
                relationDao.update(relation.copy(startIndex = newStart, endIndex = fixedEnd))
            }
        }

        timePointDao.delete(pointId)
        remaining.forEachIndexed { index, item ->
            if (item.index != index) timePointDao.updateIndex(item.id, index)
        }
    }

    /** 调整顺序：不改变序号语义（序号始终 0..n-1），只是重排标签。 */
    suspend fun reorder(graphId: String, orderedIds: List<String>) = db.withTransaction {
        val byId = timePointDao.get(graphId).associateBy { it.id }
        orderedIds.forEachIndexed { index, id ->
            if (byId.containsKey(id)) timePointDao.updateIndex(id, index)
        }
    }
}
