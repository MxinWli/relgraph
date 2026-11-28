package com.diy.relgraph

import android.app.Application
import android.content.Context
import com.diy.relgraph.data.database.AppDatabase
import com.diy.relgraph.data.repository.FieldRepository
import com.diy.relgraph.data.repository.GraphDataLoader
import com.diy.relgraph.data.repository.GraphRepository
import com.diy.relgraph.data.repository.PersonRepository
import com.diy.relgraph.data.repository.RelationRepository
import com.diy.relgraph.data.repository.TemplateRepository
import com.diy.relgraph.data.repository.TimelineRepository
import com.diy.relgraph.util.ImageStore
import com.diy.relgraph.util.ImportExport
import com.diy.relgraph.util.RecentColorsStore
import com.diy.relgraph.util.TemplateSeeder
import com.diy.relgraph.util.TemplateSettingsStore

/**
 * 极简依赖容器：单 module、单机应用，不引入 DI 框架。
 * 所有仓库都是这里构造的单例，页面通过 Application 取用。
 */
class AppContainer(context: Context) {
    val database: AppDatabase = AppDatabase.build(context)
    val imageStore: ImageStore = ImageStore(context)
    val recentColors: RecentColorsStore = RecentColorsStore(context)
    val templateSettings: TemplateSettingsStore = TemplateSettingsStore(context)
    val graphDataLoader: GraphDataLoader = GraphDataLoader(database)
    val graphRepository: GraphRepository = GraphRepository(database, imageStore)
    val timelineRepository: TimelineRepository = TimelineRepository(database)
    val fieldRepository: FieldRepository = FieldRepository(database, imageStore)
    val personRepository: PersonRepository = PersonRepository(database, imageStore)
    val relationRepository: RelationRepository = RelationRepository(database)
    val importExport: ImportExport = ImportExport(database, imageStore, graphDataLoader)
    val templateRepository: TemplateRepository = TemplateRepository(
        dao = database.graphTemplateDao(),
        importExport = importExport,
        graphRepository = graphRepository,
    )
    val templateSeeder: TemplateSeeder = TemplateSeeder(
        graphRepository = graphRepository,
        fieldRepository = fieldRepository,
        personRepository = personRepository,
        relationRepository = relationRepository,
        timelineRepository = timelineRepository,
    )
}

class RelGraphApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
