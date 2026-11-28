package com.diy.relgraph.data.database

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import android.content.Context
import com.diy.relgraph.data.dao.CategoryDao
import com.diy.relgraph.data.dao.FieldDao
import com.diy.relgraph.data.dao.GraphDao
import com.diy.relgraph.data.dao.GraphTemplateDao
import com.diy.relgraph.data.dao.PersonDao
import com.diy.relgraph.data.dao.RelationDao
import com.diy.relgraph.data.dao.TimePointDao
import com.diy.relgraph.data.entity.Field
import com.diy.relgraph.data.entity.FieldOption
import com.diy.relgraph.data.entity.FieldRole
import com.diy.relgraph.data.entity.Graph
import com.diy.relgraph.data.entity.GraphCategory
import com.diy.relgraph.data.entity.GraphTemplate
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
        GraphCategory::class,
        GraphTemplate::class,
        TimePoint::class,
        Field::class,
        FieldOption::class,
        Person::class,
        PersonFieldValue::class,
        PersonCustomField::class,
        Relation::class,
    ],
    version = 3,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun graphDao(): GraphDao
    abstract fun categoryDao(): CategoryDao
    abstract fun graphTemplateDao(): GraphTemplateDao
    abstract fun timePointDao(): TimePointDao
    abstract fun fieldDao(): FieldDao
    abstract fun personDao(): PersonDao
    abstract fun relationDao(): RelationDao

    companion object {
        private const val NAME = "relation_graph.db"

        /** v1.1：新增图谱分类，并把 categoryId 加到 graph 表。 */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `graph_category` (" +
                        "`id` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                )
                db.execSQL("ALTER TABLE `graph` ADD COLUMN `categoryId` TEXT")
            }
        }

        /** v1.3：自定义模板（整张图谱 zip 快照）。 */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `graph_template` (" +
                        "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                        "`zip` BLOB NOT NULL, PRIMARY KEY(`id`))",
                )
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
