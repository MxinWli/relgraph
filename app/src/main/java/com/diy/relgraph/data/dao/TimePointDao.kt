package com.diy.relgraph.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.diy.relgraph.data.entity.TimePoint
import kotlinx.coroutines.flow.Flow

@Dao
interface TimePointDao {
    @Query("SELECT * FROM time_point WHERE graphId = :graphId ORDER BY time_index ASC")
    fun observe(graphId: String): Flow<List<TimePoint>>

    @Query("SELECT * FROM time_point WHERE graphId = :graphId ORDER BY time_index ASC")
    suspend fun get(graphId: String): List<TimePoint>

    @Query("SELECT * FROM time_point WHERE id = :id")
    suspend fun getById(id: String): TimePoint?

    @Insert
    suspend fun insert(point: TimePoint)

    @Insert
    suspend fun insertAll(points: List<TimePoint>)

    @Update
    suspend fun update(point: TimePoint)

    @Query("DELETE FROM time_point WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE time_point SET time_index = :index WHERE id = :id")
    suspend fun updateIndex(id: String, index: Int)

    @Query("UPDATE time_point SET label = :label WHERE id = :id")
    suspend fun updateLabel(id: String, label: String)
}
