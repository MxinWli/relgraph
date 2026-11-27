package com.diy.relgraph.ui.graph

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.diy.relgraph.AppContainer
import com.diy.relgraph.data.model.GraphData
import com.diy.relgraph.domain.GraphFilter
import com.diy.relgraph.domain.VisibilityRules
import com.diy.relgraph.graph.ClusterLayout
import com.diy.relgraph.graph.ForceLayout
import com.diy.relgraph.graph.SpringEdge
import com.diy.relgraph.graph.CameraState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 连线模式下点了另一个人物，需要打开连线编辑页。 */
data class ConnectRequest(val fromId: String, val toId: String)

class GraphViewModel(
    private val container: AppContainer,
    val graphId: String,
) : ViewModel() {

    val data: StateFlow<GraphData> = container.graphDataLoader
        .observe(graphId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GraphData())

    val layout = ForceLayout()
    val camera = CameraState()

    var filter by mutableStateOf(GraphFilter.EMPTY)
        private set

    var timeIndex by mutableIntStateOf(0)
        private set

    var selectedPersonId by mutableStateOf<String?>(null)
        private set

    var connectFromId by mutableStateOf<String?>(null)
        private set

    var showPersonCard by mutableStateOf(false)
        private set

    var showDetail by mutableStateOf(false)
        private set

    var showFilter by mutableStateOf(false)
        private set

    private var currentData: GraphData = GraphData()
    private var anchors: Map<String, Offset> = emptyMap()
    private var springs: List<SpringEdge> = emptyList()
    private var dragging = false

    init {
        viewModelScope.launch {
            data.collect { incoming ->
                currentData = incoming
                applyData(incoming)
            }
        }
    }

    private fun applyData(d: GraphData) {
        val hasTime = d.timePoints.isNotEmpty()
        val t = VisibilityRules.clampIndex(timeIndex, d.timePoints.size)
        if (t != timeIndex) timeIndex = t
        sanitizeFilter(d)
        if (dragging) return

        val visiblePersons = d.persons.filter { VisibilityRules.isPersonVisible(it, t, hasTime) }
        layout.sync(visiblePersons.map { it.id to Offset(it.x, it.y) })
        layout.resetAlpha()
        anchors = ClusterLayout
            .anchors(d.clusterField, d.options, visiblePersons, d.values)
            .personAnchors
        springs = buildSprings(d, selectedPersonId)
    }

    /** 字段/选项被删除后，清掉筛选里已经不存在的内容，避免全图被淡化。 */
    private fun sanitizeFilter(d: GraphData) {
        if (filter.isEmpty()) return
        val fieldIds = d.fields.map { it.id }.toSet()
        val optionIds = d.options.map { it.id }.toSet()
        val cleaned = filter.selected
            .filterKeys { it in fieldIds }
            .mapValues { (_, ids) -> ids.filter { it in optionIds }.toSet() }
            .filterValues { it.isNotEmpty() }
        if (cleaned != filter.selected) filter = GraphFilter(cleaned)
    }

    private fun buildSprings(d: GraphData, selectedId: String?): List<SpringEdge> {
        val hasTime = d.timePoints.isNotEmpty()
        val t = VisibilityRules.clampIndex(timeIndex, d.timePoints.size)
        return VisibilityRules.visibleRelations(d.relations, t, hasTime, d.persons).map { relation ->
            SpringEdge(
                fromId = relation.fromId,
                toId = relation.toId,
                selected = selectedId != null &&
                    (relation.fromId == selectedId || relation.toId == selectedId),
            )
        }
    }

    /** 每一帧推进一次力导向模拟；静止后不再刷新。 */
    fun onFrame(dtSeconds: Float) {
        if (layout.size() == 0) return
        if (!dragging && layout.isSettled()) return
        layout.step(springs, anchors, dtSeconds * 60f)
    }

    /** 页面用它决定是否继续请求帧；静止时可等待温度重置信号。 */
    fun isSettled(): Boolean = !dragging && layout.isSettled()

    fun onNodeTap(personId: String): ConnectRequest? {
        val from = connectFromId
        if (from != null) {
            if (from == personId) return null
            connectFromId = null
            return ConnectRequest(from, personId)
        }
        select(personId)
        return null
    }

    fun select(personId: String) {
        selectedPersonId = personId
        showPersonCard = true
        showDetail = false
        layout.resetAlpha()
        springs = buildSprings(currentData, personId)
    }

    fun clearSelection() {
        selectedPersonId = null
        showPersonCard = false
        showDetail = false
        layout.resetAlpha()
        springs = buildSprings(currentData, null)
    }

    fun startConnect(fromId: String) {
        // 先清除选中，避免整张图还为上一个选中人物保持淡化
        clearSelection()
        connectFromId = fromId
    }

    fun cancelConnect() {
        connectFromId = null
    }

    fun openDetail() {
        showDetail = true
        showPersonCard = false
    }

    fun closeDetail() {
        showDetail = false
        if (selectedPersonId != null) showPersonCard = true
    }

    fun closeCard() {
        clearSelection()
    }

    fun openFilter() {
        showFilter = true
    }

    fun closeFilter() {
        showFilter = false
    }

    fun toggleFilterOption(fieldId: String, optionId: String) {
        filter = filter.toggle(fieldId, optionId)
    }

    fun clearFilter() {
        filter = GraphFilter.EMPTY
    }

    fun setTime(index: Int) {
        val target = VisibilityRules.clampIndex(index, currentData.timePoints.size)
        if (target == timeIndex) return
        timeIndex = target
        applyData(currentData)
    }

    fun onNodeDragStart(personId: String) {
        dragging = true
        layout.beginDrag(personId)
    }

    fun onNodeDragEnd(personId: String) {
        dragging = false
        layout.endDrag(personId)
        savePositions()
    }

    fun savePositions() {
        if (layout.size() == 0) return
        val snapshot = layout.nodes().associate { node -> node.id to (node.x to node.y) }
        viewModelScope.launch {
            container.personRepository.updatePositions(snapshot)
        }
    }

    companion object {
        fun factory(container: AppContainer, graphId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { GraphViewModel(container, graphId) }
            }
    }
}
