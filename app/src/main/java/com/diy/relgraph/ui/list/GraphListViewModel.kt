package com.diy.relgraph.ui.list

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.diy.relgraph.AppContainer
import com.diy.relgraph.data.dao.GraphSummary
import com.diy.relgraph.util.TemplateSeeder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class GraphListViewModel(
    private val container: AppContainer,
    private val appContext: Context,
) : ViewModel() {

    val summaries: StateFlow<List<GraphSummary>> = container.graphRepository
        .observeSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    var busy by mutableStateOf(false)
        private set

    var message by mutableStateOf<String?>(null)
        private set

    fun clearMessage() {
        message = null
    }

    fun create(name: String, template: TemplateSeeder.Template) {
        viewModelScope.launch {
            busy = true
            runCatching { container.templateSeeder.seed(template, name) }
                .onSuccess { message = "已创建「${name.ifBlank { template.defaultName }}」" }
                .onFailure { message = "创建失败：${it.message}" }
            busy = false
        }
    }

    fun rename(graphId: String, name: String) {
        viewModelScope.launch {
            runCatching { container.graphRepository.rename(graphId, name) }
                .onFailure { message = "重命名失败" }
        }
    }

    fun delete(graphId: String) {
        viewModelScope.launch {
            runCatching { container.graphRepository.delete(graphId) }
                .onSuccess { message = "已删除图谱" }
                .onFailure { message = "删除失败：${it.message}" }
        }
    }

    fun export(graphId: String, target: Uri) {
        viewModelScope.launch {
            runCatching {
                val bytes = container.importExport.exportToBytes(graphId)
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(target)?.use { it.write(bytes) }
                        ?: error("无法写入文件")
                }
            }.onSuccess { message = "已导出" }
                .onFailure { message = "导出失败：${it.message}" }
        }
    }

    fun import(source: Uri) {
        viewModelScope.launch {
            busy = true
            runCatching {
                val bytes = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(source)?.use { it.readBytes() }
                        ?: error("无法读取文件")
                }
                container.importExport.importFromBytes(bytes)
            }.onSuccess { message = "已导入" }
                .onFailure { message = "导入失败：${it.message}" }
            busy = false
        }
    }

    companion object {
        fun factory(container: AppContainer, context: Context): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { GraphListViewModel(container, context) }
            }
    }
}
