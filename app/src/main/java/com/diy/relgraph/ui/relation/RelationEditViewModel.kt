package com.diy.relgraph.ui.relation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.diy.relgraph.AppContainer
import com.diy.relgraph.data.entity.RelationDirection
import com.diy.relgraph.data.model.GraphData
import com.diy.relgraph.domain.ColorRules
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 界面上的四种箭头选项；A←B 会交换两端并存为 FORWARD。 */
enum class DirectionChoice {
    FORWARD,
    REVERSED,
    BOTH,
    NONE,
}

class RelationEditViewModel(
    private val container: AppContainer,
    private val graphId: String,
    private val relationId: String,
    initialFromId: String,
    initialToId: String,
) : ViewModel() {

    val isNew: Boolean = relationId == NEW_ID

    val data: StateFlow<GraphData> = container.graphDataLoader
        .observe(graphId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GraphData())

    var fromId by mutableStateOf(initialFromId)
        private set
    var toId by mutableStateOf(initialToId)
        private set

    var label by mutableStateOf("")
    var direction by mutableStateOf(DirectionChoice.FORWARD)
    var color by mutableStateOf<String?>(null)
    var dashed by mutableStateOf(false)
    var note by mutableStateOf("")
    var startIndex by mutableStateOf<Int?>(null)
    var endIndex by mutableStateOf<Int?>(null)
    var usedLabels by mutableStateOf<List<String>>(emptyList())
        private set
    var loaded by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    private var initialized = false

    init {
        viewModelScope.launch {
            data.collect { incoming ->
                if (!initialized && incoming.graph != null) {
                    initialized = true
                    initDraft(incoming)
                }
            }
        }
        viewModelScope.launch {
            usedLabels = runCatching { container.relationRepository.usedLabels(graphId) }
                .getOrDefault(emptyList())
        }
    }

    private fun initDraft(d: GraphData) {
        if (!isNew) {
            val relation = d.relation(relationId)
            if (relation != null) {
                fromId = relation.fromId
                toId = relation.toId
                label = relation.label
                direction = when (relation.direction) {
                    RelationDirection.FORWARD -> DirectionChoice.FORWARD
                    RelationDirection.BOTH -> DirectionChoice.BOTH
                    RelationDirection.NONE -> DirectionChoice.NONE
                }
                color = relation.color
                dashed = relation.dashed
                note = relation.note
                startIndex = relation.startIndex
                endIndex = relation.endIndex
            }
        }
        loaded = true
    }

    fun selectDirection(choice: DirectionChoice) {
        direction = choice
    }

    fun applyColor(hex: String?) {
        color = hex?.let { ColorRules.normalizeHex(it) }
    }

    fun setTimeRange(start: Int?, end: Int?) {
        startIndex = start
        endIndex = end
    }

    fun clearMessage() {
        message = null
    }

    fun save(onSaved: () -> Unit) {
        if (fromId == toId) {
            message = "不能和自己连线"
            return
        }
        val storedFrom = if (direction == DirectionChoice.REVERSED) toId else fromId
        val storedTo = if (direction == DirectionChoice.REVERSED) fromId else toId
        val storedDirection = when (direction) {
            DirectionChoice.BOTH -> RelationDirection.BOTH
            DirectionChoice.NONE -> RelationDirection.NONE
            else -> RelationDirection.FORWARD
        }
        viewModelScope.launch {
            runCatching {
                if (isNew) {
                    container.relationRepository.create(
                        graphId = graphId,
                        fromId = storedFrom,
                        toId = storedTo,
                        label = label,
                        direction = storedDirection,
                        color = color,
                        dashed = dashed,
                        note = note,
                        startIndex = startIndex,
                        endIndex = endIndex,
                    )
                } else {
                    val existing = container.relationRepository.relation(relationId)
                        ?: error("连线不存在")
                    container.relationRepository.update(
                        existing.copy(
                            fromId = storedFrom,
                            toId = storedTo,
                            label = label.trim(),
                            direction = storedDirection,
                            color = color,
                            dashed = dashed,
                            note = note,
                            startIndex = startIndex,
                            endIndex = endIndex,
                        ),
                    )
                }
            }.onSuccess { onSaved() }
                .onFailure { message = "保存失败：${it.message}" }
        }
    }

    fun delete(onDeleted: () -> Unit) {
        if (isNew) {
            onDeleted()
            return
        }
        viewModelScope.launch {
            runCatching { container.relationRepository.delete(relationId) }
                .onSuccess { onDeleted() }
                .onFailure { message = "删除失败：${it.message}" }
        }
    }

    companion object {
        const val NEW_ID = "new"

        fun factory(
            container: AppContainer,
            graphId: String,
            relationId: String,
            fromId: String,
            toId: String,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                RelationEditViewModel(
                    container = container,
                    graphId = graphId,
                    relationId = relationId,
                    initialFromId = fromId,
                    initialToId = toId,
                )
            }
        }
    }
}
