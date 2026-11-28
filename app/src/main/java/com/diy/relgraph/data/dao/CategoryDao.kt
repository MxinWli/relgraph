package com.diy.relgraph.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.diy.relgraph.data.entity.GraphCategory
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM graph_category ORDER BY sortOrder ASC")
    fun observeAll(): Flow<List<GraphCategory>>

    @Query("SELECT * FROM graph_category ORDER BY sortOrder ASC")
    suspend fun getAll(): List<GraphCategory>

    @Query("SELECT * FROM graph_category WHERE id = :id")
    suspend fun get(id: String): GraphCategory?

    @Insert
    suspend fun insert(category: GraphCategory)

    @Update
    suspend fun update(category: GraphCategory)

    @Query("UPDATE graph_category SET name = :name WHERE id = :id")
    suspend fun rename(id: String, name: String)

    @Query("UPDATE graph_category SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: String, sortOrder: Int)

    @Query("DELETE FROM graph_category WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT COUNT(*) FROM graph_category")
    suspend fun count(): Int
}
