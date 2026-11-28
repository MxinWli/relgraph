package com.diy.relgraph.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.diy.relgraph.data.entity.GraphTemplate
import kotlinx.coroutines.flow.Flow

/** 列表用投影，避免把 zip 的 BLOB 读进内存。 */
data class GraphTemplateInfo(
    val id: String,
    val name: String,
    val createdAt: Long,
)

@Dao
interface GraphTemplateDao {
    @Query("SELECT id, name, createdAt FROM graph_template ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<GraphTemplateInfo>>

    @Query("SELECT * FROM graph_template WHERE id = :id")
    suspend fun get(id: String): GraphTemplate?

    @Insert
    suspend fun insert(template: GraphTemplate)

    @Query("DELETE FROM graph_template WHERE id = :id")
    suspend fun delete(id: String)
}
