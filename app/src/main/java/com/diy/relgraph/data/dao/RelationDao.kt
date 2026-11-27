package com.diy.relgraph.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.diy.relgraph.data.entity.Relation
import kotlinx.coroutines.flow.Flow

@Dao
interface RelationDao {
    @Query("SELECT * FROM relation WHERE graphId = :graphId ORDER BY id ASC")
    fun observeRelations(graphId: String): Flow<List<Relation>>

    @Query("SELECT * FROM relation WHERE graphId = :graphId ORDER BY id ASC")
    suspend fun getRelations(graphId: String): List<Relation>

    @Query("SELECT * FROM relation WHERE id = :id")
    fun observeRelation(id: String): Flow<Relation?>

    @Query("SELECT * FROM relation WHERE id = :id")
    suspend fun getRelation(id: String): Relation?

    @Query("SELECT * FROM relation WHERE fromId = :personId OR toId = :personId ORDER BY id ASC")
    suspend fun getRelationsOfPerson(personId: String): List<Relation>

    @Query(
        "SELECT DISTINCT label FROM relation " +
            "WHERE graphId = :graphId AND label != '' ORDER BY label ASC",
    )
    suspend fun getUsedLabels(graphId: String): List<String>

    @Insert
    suspend fun insert(relation: Relation)

    @Insert
    suspend fun insertAll(relations: List<Relation>)

    @Update
    suspend fun update(relation: Relation)

    @Query("DELETE FROM relation WHERE id = :id")
    suspend fun delete(id: String)
}
