package com.diy.relgraph.ui.list

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.diy.relgraph.AppContainer
import com.diy.relgraph.data.dao.GraphSummary
import com.diy.relgraph.data.dao.GraphTemplateInfo
import com.diy.relgraph.data.entity.GraphCategory
import com.diy.relgraph.util.TemplateSeeder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GraphListViewModel(
    private val container: AppContainer,
    private val appContext: Context,
) : ViewModel() {

    val summaries: StateFlow<List<GraphSummary>> = container.graphRepository
        .observeSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val templates: StateFlow<List<GraphTemplateInfo>> = container.templateRepository
        .observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val hiddenBuiltInTemplates: StateFlow<Set<String>> = container.templateSettings.hidden

    val categories: StateFlow<List<GraphCategory>> = container.graphRepository
        .observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * 当前分类标签：null = 全部，"unclassified" = 未分类，其余为分类 id。
     */
    var selectedFilter by mutableStateOf<String?>(null)
        private set

    var busy by mutableStateOf(false)
        private set

    var message by mutableStateOf<String?>(null)
        private set

    fun clearMessage() {
        message = null
    }

    fun selectFilter(filter: String?) {
        selectedFilter = filter
    }

    fun create(name: String, template: TemplateSeeder.Template) {
        viewModelScope.launch {
            busy = true
            val categoryId = selectedFilter?.takeIf { it != UNCLASSIFIED }
            runCatching { container.templateSeeder.seed(template, name, categoryId) }
                .onSuccess { message = "已创建「${name.ifBlank { template.defaultName }}」" }
                .onFailure { message = "创建失败：${it.message}" }
            busy = false
        }
    }

    /** 从自定义模板创建图谱。 */
    fun createFromTemplate(name: String, templateId: String) {
        viewModelScope.launch {
            busy = true
            val categoryId = selectedFilter?.takeIf { it != UNCLASSIFIED }
            runCatching { container.templateRepository.createGraph(templateId, name, categoryId) }
                .onSuccess { message = "已从模板创建「${name.ifBlank { "未命名图谱" }}」" }
                .onFailure { message = "创建失败：${it.message}" }
            busy = false
        }
    }

    /** 把现有图谱存成自定义模板。 */
    fun createTemplate(name: String, sourceGraphId: String) {
        viewModelScope.launch {
            busy = true
            runCatching { container.templateRepository.createFromGraph(name, sourceGraphId) }
                .onSuccess { message = "已保存模板「${name.ifBlank { "未命名模板" }}」" }
                .onFailure { message = "保存模板失败：${it.message}" }
            busy = false
        }
    }

    fun deleteBuiltInTemplate(template: TemplateSeeder.Template) {
        container.templateSettings.hide(template.key)
        message = "已删除内置模板「${template.label}」，可在模板列表恢复"
    }

    fun restoreBuiltInTemplates() {
        container.templateSettings.restoreAll()
        message = "已恢复内置模板"
    }

    fun deleteTemplate(templateId: String) {
        viewModelScope.launch {
            runCatching { container.templateRepository.delete(templateId) }
                .onSuccess { message = "已删除模板" }
                .onFailure { message = "删除模板失败：${it.message}" }
        }
    }

    fun rename(graphId: String, name: String) {
        viewModelScope.launch {
            runCatching { container.graphRepository.rename(graphId, name) }
                .onFailure { message = "重命名失败" }
        }
    }

    fun moveToCategory(graphId: String, categoryId: String?) {
        viewModelScope.launch {
            runCatching { container.graphRepository.moveToCategory(graphId, categoryId) }
                .onSuccess { message = "已移动" }
                .onFailure { message = "移动失败：${it.message}" }
        }
    }

    fun delete(graphId: String) {
        viewModelScope.launch {
            runCatching { container.graphRepository.delete(graphId) }
                .onSuccess { message = "已删除图谱" }
                .onFailure { message = "删除失败：${it.message}" }
        }
    }

    fun createCategory(name: String) {
        viewModelScope.launch {
            runCatching { container.graphRepository.createCategory(name) }
                .onFailure { message = "新建分类失败：${it.message}" }
        }
    }

    fun renameCategory(categoryId: String, name: String) {
        viewModelScope.launch {
            runCatching { container.graphRepository.renameCategory(categoryId, name) }
                .onFailure { message = "重命名分类失败" }
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            runCatching { container.graphRepository.deleteCategory(categoryId) }
                .onSuccess {
                    if (selectedFilter == categoryId) selectedFilter = null
                    message = "分类已删除，其中的图谱回到未分类"
                }
                .onFailure { message = "删除分类失败：${it.message}" }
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
        const val UNCLASSIFIED = "unclassified"

        fun factory(container: AppContainer, context: Context): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { GraphListViewModel(container, context) }
            }
    }
}
