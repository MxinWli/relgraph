package com.diy.relgraph.data.repository

import com.diy.relgraph.data.database.AppDatabase
import com.diy.relgraph.data.model.GraphData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** 把各表的 Flow 合成为一张图谱的完整快照。 */
class GraphDataLoader(private val db: AppDatabase) {
    private val graphDao = db.graphDao()
    private val fieldDao = db.fieldDao()
    private val personDao = db.personDao()
    private val relationDao = db.relationDao()
    private val timePointDao = db.timePointDao()

    private data class Header(
        val graph: com.diy.relgraph.data.entity.Graph?,
        val fields: List<com.diy.relgraph.data.entity.Field>,
        val options: List<com.diy.relgraph.data.entity.FieldOption>,
    )

    private data class People(
        val persons: List<com.diy.relgraph.data.entity.Person>,
        val values: List<com.diy.relgraph.data.entity.PersonFieldValue>,
        val customFields: List<com.diy.relgraph.data.entity.PersonCustomField>,
    )

    private data class Links(
        val relations: List<com.diy.relgraph.data.entity.Relation>,
        val timePoints: List<com.diy.relgraph.data.entity.TimePoint>,
    )

    fun observe(graphId: String): Flow<GraphData> {
        val header = combine(
            graphDao.observe(graphId),
            fieldDao.observeFields(graphId),
            fieldDao.observeOptions(graphId),
        ) { graph, fields, options -> Header(graph, fields, options) }

        val people = combine(
            personDao.observePersons(graphId),
            personDao.observeValues(graphId),
            personDao.observeCustomFields(graphId),
        ) { persons, values, customFields -> People(persons, values, customFields) }

        val links = combine(
            relationDao.observeRelations(graphId),
            timePointDao.observe(graphId),
        ) { relations, timePoints -> Links(relations, timePoints) }

        return combine(header, people, links) { h, p, l ->
            GraphData(
                graph = h.graph,
                fields = h.fields,
                options = h.options,
                persons = p.persons,
                values = p.values,
                customFields = p.customFields,
                relations = l.relations,
                timePoints = l.timePoints,
            )
        }
    }

    suspend fun snapshot(graphId: String): GraphData = GraphData(
        graph = graphDao.get(graphId),
        fields = fieldDao.getFields(graphId),
        options = fieldDao.getOptionsForGraph(graphId),
        persons = personDao.getPersons(graphId),
        values = personDao.getValues(graphId),
        customFields = personDao.getCustomFields(graphId),
        relations = relationDao.getRelations(graphId),
        timePoints = timePointDao.get(graphId),
    )
}
