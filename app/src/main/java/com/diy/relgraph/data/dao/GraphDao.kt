package com.diy.relgraph.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.diy.relgraph.data.entity.Graph
import kotlinx.coroutines.flow.Flow

/** 图谱列表用的轻量投影，含人物数量。 */
data class GraphSummary(
    val id: String,
    val name: String,
    val createdAt: Long,
    val personCount: Int,
)

@Dao
interface GraphDao {
    @Query(
        """
        SELECT g.id AS id, g.name AS name, g.createdAt AS createdAt,
               (SELECT COUNT(*) FROM person p WHERE p.graphId = g.id) AS personCount
        FROM graph g
        ORDER BY g.createdAt ASC
        """,
    )
    fun observeSummaries(): Flow<List<GraphSummary>>

    @Query("SELECT * FROM graph WHERE id = :id")
    fun observe(id: String): Flow<Graph?>

    @Query("SELECT * FROM graph WHERE id = :id")
    suspend fun get(id: String): Graph?

    @Query("SELECT * FROM graph ORDER BY createdAt ASC")
    suspend fun getAll(): List<Graph>

    @Insert
    suspend fun insert(graph: Graph)

    @Update
    suspend fun update(graph: Graph)

    @Query("UPDATE graph SET name = :name WHERE id = :id")
    suspend fun rename(id: String, name: String)

    @Query("DELETE FROM graph WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT COUNT(*) FROM graph")
    suspend fun count(): Int
}
