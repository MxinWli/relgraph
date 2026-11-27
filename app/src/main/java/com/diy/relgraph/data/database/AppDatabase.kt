package com.diy.relgraph.data.database

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import android.content.Context
import com.diy.relgraph.data.dao.FieldDao
import com.diy.relgraph.data.dao.GraphDao
import com.diy.relgraph.data.dao.PersonDao
import com.diy.relgraph.data.dao.RelationDao
import com.diy.relgraph.data.dao.TimePointDao
import com.diy.relgraph.data.entity.Field
import com.diy.relgraph.data.entity.FieldOption
import com.diy.relgraph.data.entity.FieldRole
import com.diy.relgraph.data.entity.Graph
import com.diy.relgraph.data.entity.Person
import com.diy.relgraph.data.entity.PersonCustomField
import com.diy.relgraph.data.entity.PersonFieldValue
import com.diy.relgraph.data.entity.Relation
import com.diy.relgraph.data.entity.RelationDirection
import com.diy.relgraph.data.entity.TimePoint

class Converters {
    @TypeConverter
    fun fromFieldRole(value: FieldRole): String = value.name

    @TypeConverter
    fun toFieldRole(value: String): FieldRole = FieldRole.valueOf(value)

    @TypeConverter
    fun fromDirection(value: RelationDirection): String = value.name

    @TypeConverter
    fun toDirection(value: String): RelationDirection = RelationDirection.valueOf(value)
}

@Database(
    entities = [
        Graph::class,
        TimePoint::class,
        Field::class,
        FieldOption::class,
        Person::class,
        PersonFieldValue::class,
        PersonCustomField::class,
        Relation::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun graphDao(): GraphDao
    abstract fun timePointDao(): TimePointDao
    abstract fun fieldDao(): FieldDao
    abstract fun personDao(): PersonDao
    abstract fun relationDao(): RelationDao

    companion object {
        private const val NAME = "relation_graph.db"

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME)
                .build()
    }
}
