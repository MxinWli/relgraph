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
import com.diy.relgraph.graph.BubbleLayout
import com.diy.relgraph.graph.BubbleStructure
import com.diy.relgraph.graph.CameraState
import com.diy.relgraph.graph.ForceLayout
import com.diy.relgraph.graph.SpringEdge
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

    /** 人物展示页：只在已选中的人物被再次点击时打开。 */
    var showPersonWindow by mutableStateOf(false)
        private set

    var connectFromId by mutableStateOf<String?>(null)
        private set

    var showFilter by mutableStateOf(false)
        private set

    var showRelationFilter by mutableStateOf(false)
        private set

    var relationFilter by mutableStateOf<Set<String>>(emptySet())
        private set

    /** 同一对人物、同一方向的多条关系是否合并为一条。 */
    var mergeParallelEdges by mutableStateOf(true)
        private set

    /** 100+ 人物时先显示分组总览，再下钻。 */
    var overviewMode by mutableStateOf(false)
        private set

    /** 当前下钻到的父选项组；null 表示总览。 */
    var focusGroupId by mutableStateOf<String?>(null)
        private set

    /** 单人 Ego 图中心人物；null 表示普通图谱。 */
    var egoPersonId by mutableStateOf<String?>(null)
        private set

    private var overviewInitialized = false

    /** 只看选中人物的一跳邻居。 */
    var focusOnly by mutableStateOf(false)
        private set

    private var currentData: GraphData = GraphData()
    private var structure: BubbleStructure = BubbleStructure.EMPTY

    /** 供画布绘制泡泡；数据变化时重建。 */
    val bubbleStructure: BubbleStructure get() = structure
    private var springs: List<SpringEdge> = emptyList()
    private var dragging = false

    init {
        viewModelScope.launch {
            data.collect { incoming ->
                currentData = incoming
                maybeEnableOverview(incoming)
                applyData(incoming)
            }
        }
    }

    private fun maybeEnableOverview(d: GraphData) {
        if (overviewInitialized || d.graph == null) return
        overviewInitialized = true
        overviewMode = d.clusterField != null && d.persons.size >= 24
    }

    fun enterOverview() {
        overviewMode = true
        focusGroupId = null
        clearSelection()
    }

    fun exitOverview() {
        overviewMode = false
        focusGroupId = null
        clearSelection()
    }

    fun enterGroup(groupId: String) {
        overviewMode = true
        focusGroupId = groupId
        clearSelection()
    }

    fun closeGroup() {
        focusGroupId = null
        clearSelection()
    }

    fun openEgo(personId: String) {
        showPersonWindow = false
        selectedPersonId = null
        focusOnly = false
        egoPersonId = personId
    }

    fun switchEgo(personId: String) {
        selectedPersonId = null
        egoPersonId = personId
    }

    fun closeEgo() {
        egoPersonId = null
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
        structure = BubbleLayout.structure(
            field = d.clusterField,
            options = d.options,
            persons = visiblePersons,
            values = d.values,
        )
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
            // 用「子组优先」的组 id：父子之间、兄弟子组之间都算跨组
            val fromGroup = structure.memberChild[relation.fromId]
                ?: structure.memberParent[relation.fromId]
            val toGroup = structure.memberChild[relation.toId]
                ?: structure.memberParent[relation.toId]
            SpringEdge(
                fromId = relation.fromId,
                toId = relation.toId,
                selected = selectedId != null &&
                    (relation.fromId == selectedId || relation.toId == selectedId),
                crossGroup = fromGroup != null && toGroup != null && fromGroup != toGroup,
            )
        }
    }

    /** 每一帧推进一次力导向模拟；静止后不再刷新。 */
    fun onFrame(dtSeconds: Float) {
        if (layout.size() == 0) return
        if (!dragging && layout.isSettled()) return
        layout.step(springs, structure, dtSeconds * 60f)
    }

    /** 页面用它决定是否继续请求帧；静止时可等待温度重置信号。 */
    fun isSettled(): Boolean = !dragging && layout.isSettled()

    /**
     * 点击画布上的节点：
     * - 连线模式：返回 ConnectRequest；
     * - 已选中同一个人：打开人物展示页；
     * - 其他人：切换选中并居中；
     * - 空白：由页面调用 clearSelection。
     */
    fun onNodeTap(personId: String): ConnectRequest? {
        val from = connectFromId
        if (from != null) {
            if (from == personId) return null
            connectFromId = null
            return ConnectRequest(from, personId)
        }
        if (personId == selectedPersonId) {
            showPersonWindow = true
        } else {
            select(personId)
        }
        return null
    }

    fun select(personId: String) {
        selectedPersonId = personId
        showPersonWindow = false
        layout.resetAlpha()
        springs = buildSprings(currentData, personId)
    }

    fun toggleFocusOnly() {
        focusOnly = !focusOnly
    }

    fun clearSelection() {
        selectedPersonId = null
        focusOnly = false
        showPersonWindow = false
        layout.resetAlpha()
        springs = buildSprings(currentData, null)
    }

    fun closePersonWindow() {
        showPersonWindow = false
    }

    fun startConnect(fromId: String) {
        // 先清除选中的淡化状态，再进入连线模式
        clearSelection()
        connectFromId = fromId
    }

    fun cancelConnect() {
        connectFromId = null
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

    fun openRelationFilter() {
        showRelationFilter = true
    }

    fun closeRelationFilter() {
        showRelationFilter = false
    }

    fun toggleRelationLabel(label: String) {
        relationFilter = if (label in relationFilter) relationFilter - label else relationFilter + label
    }

    fun clearRelationFilter() {
        relationFilter = emptySet()
    }

    fun toggleMergeParallelEdges() {
        mergeParallelEdges = !mergeParallelEdges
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
