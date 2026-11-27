package com.diy.relgraph.ui.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.diy.relgraph.AppContainer
import com.diy.relgraph.data.entity.TimePoint
import com.diy.relgraph.util.moveItem
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TimelineViewModel(
    private val container: AppContainer,
    private val graphId: String,
) : ViewModel() {

    val points: StateFlow<List<TimePoint>> = container.timelineRepository
        .observe(graphId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun add(label: String) {
        viewModelScope.launch { container.timelineRepository.add(graphId, label) }
    }

    fun rename(pointId: String, label: String) {
        viewModelScope.launch { container.timelineRepository.rename(pointId, label) }
    }

    fun delete(pointId: String) {
        viewModelScope.launch { container.timelineRepository.delete(pointId) }
    }

    fun move(from: Int, to: Int) {
        val current = points.value
        val moved = current.moveItem(from, to)
        if (moved == current) return
        viewModelScope.launch {
            container.timelineRepository.reorder(graphId, moved.map { it.id })
        }
    }

    companion object {
        fun factory(container: AppContainer, graphId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { TimelineViewModel(container, graphId) }
            }
    }
}
