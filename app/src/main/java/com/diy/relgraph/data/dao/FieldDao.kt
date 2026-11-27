package com.diy.relgraph.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.diy.relgraph.data.entity.Field
import com.diy.relgraph.data.entity.FieldOption
import com.diy.relgraph.data.entity.FieldRole
import kotlinx.coroutines.flow.Flow

@Dao
interface FieldDao {
    @Query("SELECT * FROM field WHERE graphId = :graphId ORDER BY sortOrder ASC")
    fun observeFields(graphId: String): Flow<List<Field>>

    @Query("SELECT * FROM field WHERE graphId = :graphId ORDER BY sortOrder ASC")
    suspend fun getFields(graphId: String): List<Field>

    @Query("SELECT * FROM field WHERE id = :fieldId")
    suspend fun getField(fieldId: String): Field?

    @Insert
    suspend fun insertField(field: Field)

    @Insert
    suspend fun insertFields(fields: List<Field>)

    @Update
    suspend fun updateField(field: Field)

    @Query("UPDATE field SET role = :role WHERE id = :id")
    suspend fun updateRole(id: String, role: FieldRole)

    @Query("UPDATE field SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateFieldSortOrder(id: String, sortOrder: Int)

    @Query("DELETE FROM field WHERE id = :id")
    suspend fun deleteField(id: String)

    // ---- 选项 ----

    @Query(
        """
        SELECT o.* FROM field_option o
        INNER JOIN field f ON o.fieldId = f.id
        WHERE f.graphId = :graphId
        ORDER BY o.sortOrder ASC
        """,
    )
    fun observeOptions(graphId: String): Flow<List<FieldOption>>

    @Query(
        """
        SELECT o.* FROM field_option o
        INNER JOIN field f ON o.fieldId = f.id
        WHERE f.graphId = :graphId
        ORDER BY o.sortOrder ASC
        """,
    )
    suspend fun getOptionsForGraph(graphId: String): List<FieldOption>

    @Query("SELECT * FROM field_option WHERE fieldId = :fieldId ORDER BY sortOrder ASC")
    suspend fun getOptions(fieldId: String): List<FieldOption>

    @Query("SELECT * FROM field_option WHERE id = :optionId")
    suspend fun getOption(optionId: String): FieldOption?

    @Insert
    suspend fun insertOption(option: FieldOption)

    @Insert
    suspend fun insertOptions(options: List<FieldOption>)

    @Update
    suspend fun updateOption(option: FieldOption)

    @Query("UPDATE field_option SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateOptionSortOrder(id: String, sortOrder: Int)

    @Query("UPDATE field_option SET color = :color WHERE id = :id")
    suspend fun updateOptionColor(id: String, color: String?)

    @Query("UPDATE field_option SET iconPath = :iconPath WHERE id = :id")
    suspend fun updateOptionIcon(id: String, iconPath: String?)

    @Query("DELETE FROM field_option WHERE id = :id")
    suspend fun deleteOption(id: String)

    @Query("DELETE FROM field_option WHERE parentId = :parentId")
    suspend fun deleteChildrenOf(parentId: String)
}
