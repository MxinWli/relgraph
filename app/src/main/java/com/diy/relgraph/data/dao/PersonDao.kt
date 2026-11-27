package com.diy.relgraph.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.diy.relgraph.data.entity.Person
import com.diy.relgraph.data.entity.PersonCustomField
import com.diy.relgraph.data.entity.PersonFieldValue
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonDao {
    @Query("SELECT * FROM person WHERE graphId = :graphId ORDER BY id ASC")
    fun observePersons(graphId: String): Flow<List<Person>>

    @Query("SELECT * FROM person WHERE graphId = :graphId ORDER BY id ASC")
    suspend fun getPersons(graphId: String): List<Person>

    @Query("SELECT * FROM person WHERE id = :id")
    fun observePerson(id: String): Flow<Person?>

    @Query("SELECT * FROM person WHERE id = :id")
    suspend fun getPerson(id: String): Person?

    @Query("SELECT COUNT(*) FROM person WHERE graphId = :graphId")
    suspend fun countPersons(graphId: String): Int

    @Insert
    suspend fun insertPerson(person: Person)

    @Insert
    suspend fun insertPersons(persons: List<Person>)

    @Update
    suspend fun updatePerson(person: Person)

    @Query("UPDATE person SET x = :x, y = :y WHERE id = :id")
    suspend fun updatePosition(id: String, x: Float, y: Float)

    @Query("DELETE FROM person WHERE id = :id")
    suspend fun deletePerson(id: String)

    // ---- 字段取值 ----

    @Query(
        """
        SELECT v.* FROM person_field_value v
        INNER JOIN person p ON v.personId = p.id
        WHERE p.graphId = :graphId
        """,
    )
    fun observeValues(graphId: String): Flow<List<PersonFieldValue>>

    @Query(
        """
        SELECT v.* FROM person_field_value v
        INNER JOIN person p ON v.personId = p.id
        WHERE p.graphId = :graphId
        """,
    )
    suspend fun getValues(graphId: String): List<PersonFieldValue>

    @Query("SELECT * FROM person_field_value WHERE personId = :personId")
    suspend fun getValuesOfPerson(personId: String): List<PersonFieldValue>

    @Query("SELECT * FROM person_field_value WHERE personId = :personId")
    fun observeValuesOfPerson(personId: String): Flow<List<PersonFieldValue>>

    @Query("SELECT * FROM person_field_value WHERE fieldId = :fieldId")
    suspend fun getValuesOfField(fieldId: String): List<PersonFieldValue>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertValue(value: PersonFieldValue)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertValues(values: List<PersonFieldValue>)

    @Query("DELETE FROM person_field_value WHERE personId = :personId AND fieldId = :fieldId")
    suspend fun deleteValue(personId: String, fieldId: String)

    @Query(
        "UPDATE person_field_value SET optionId = :optionId " +
            "WHERE personId = :personId AND fieldId = :fieldId",
    )
    suspend fun updateValueOption(personId: String, fieldId: String, optionId: String)

    // ---- 个人字段 ----

    @Query(
        """
        SELECT c.* FROM person_custom_field c
        INNER JOIN person p ON c.personId = p.id
        WHERE p.graphId = :graphId
        ORDER BY c.sortOrder ASC
        """,
    )
    fun observeCustomFields(graphId: String): Flow<List<PersonCustomField>>

    @Query(
        """
        SELECT c.* FROM person_custom_field c
        INNER JOIN person p ON c.personId = p.id
        WHERE p.graphId = :graphId
        ORDER BY c.sortOrder ASC
        """,
    )
    suspend fun getCustomFields(graphId: String): List<PersonCustomField>

    @Query("SELECT * FROM person_custom_field WHERE personId = :personId ORDER BY sortOrder ASC")
    suspend fun getCustomFieldsOfPerson(personId: String): List<PersonCustomField>

    @Query("SELECT * FROM person_custom_field WHERE personId = :personId ORDER BY sortOrder ASC")
    fun observeCustomFieldsOfPerson(personId: String): Flow<List<PersonCustomField>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomField(field: PersonCustomField)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomFields(fields: List<PersonCustomField>)

    @Query("DELETE FROM person_custom_field WHERE id = :id")
    suspend fun deleteCustomField(id: String)

    @Query("DELETE FROM person_custom_field WHERE personId = :personId")
    suspend fun deleteCustomFieldsOfPerson(personId: String)
}
