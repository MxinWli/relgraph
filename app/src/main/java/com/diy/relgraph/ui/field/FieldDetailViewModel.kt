package com.diy.relgraph.ui.field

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
import com.diy.relgraph.data.entity.Field
import com.diy.relgraph.data.entity.FieldOption
import com.diy.relgraph.data.entity.FieldRole
import com.diy.relgraph.data.model.GraphData
import com.diy.relgraph.domain.RoleConflict
import com.diy.relgraph.util.ImageStore
import com.diy.relgraph.util.moveItem
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FieldDetailViewModel(
    private val container: AppContainer,
    private val graphId: String,
    private val fieldId: String,
) : ViewModel() {

    val data: StateFlow<GraphData> = container.graphDataLoader
        .observe(graphId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GraphData())

    val field: Field? get() = data.value.field(fieldId)

    var pendingRoleConflict by mutableStateOf<Pair<FieldRole, RoleConflict>?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    fun parentOptions(): List<FieldOption> = data.value.parentOptions(fieldId)

    fun childrenOf(parentId: String): List<FieldOption> = data.value.childOptions(parentId)

    fun clearMessage() {
        message = null
    }

    fun addOption(name: String, parentId: String?) {
        viewModelScope.launch {
            val created = container.fieldRepository.addOption(fieldId, parentId, name)
            if (created == null) message = "添加失败：最多两层选项"
        }
    }

    fun renameOption(optionId: String, name: String) {
        viewModelScope.launch { container.fieldRepository.renameOption(optionId, name) }
    }

    fun renameField(name: String) {
        viewModelScope.launch { container.fieldRepository.renameField(fieldId, name) }
    }

    fun setColor(optionId: String, hex: String?) {
        viewModelScope.launch { container.fieldRepository.setOptionColor(optionId, hex) }
    }

    fun importIcon(optionId: String, uri: Uri) {
        viewModelScope.launch {
            when (val result = container.imageStore.importFromUri(uri, ImageStore.Kind.ICON)) {
                is ImageStore.PathOutcome.Success ->
                    container.fieldRepository.setOptionIcon(optionId, result.path)
                is ImageStore.PathOutcome.Failure ->
                    message = "角标图标读取失败：${result.reason}"
            }
        }
    }

    fun removeIcon(optionId: String) {
        viewModelScope.launch { container.fieldRepository.setOptionIcon(optionId, null) }
    }

    fun moveOption(parentId: String?, from: Int, to: Int) {
        val list = if (parentId == null) parentOptions() else childrenOf(parentId)
        val moved = list.moveItem(from, to)
        if (moved == list) return
        viewModelScope.launch {
            container.fieldRepository.reorderOptions(fieldId, parentId, moved.map { it.id })
        }
    }

    fun deleteOption(option: FieldOption) {
        viewModelScope.launch { container.fieldRepository.deleteOption(option.id) }
    }

    /** 删除该选项会影响多少人物，用于二次确认文案。 */
    fun affectedPeople(option: FieldOption): Int =
        data.value.values.count { it.fieldId == fieldId && it.optionId == option.id } +
            if (option.parentId == null) {
                val children = childrenOf(option.id).map { it.id }.toSet()
                data.value.values.count { it.fieldId == fieldId && it.optionId in children }
            } else {
                0
            }

    fun deletionMessage(option: FieldOption): String {
        val affected = affectedPeople(option)
        return if (option.parentId == null) {
            val childCount = childrenOf(option.id).size
            "「${option.name}」下的 $childCount 个子选项会一并删除，$affected 个人物在该字段上会变为「未分类」。"
        } else {
            "$affected 个人物会退回父选项「${data.value.option(option.parentId)?.name ?: ""}」。"
        }
    }

    fun setFieldRole(role: FieldRole) {
        viewModelScope.launch {
            val conflict = container.fieldRepository.setRole(fieldId, role)
            if (conflict != null) pendingRoleConflict = role to conflict
        }
    }

    fun confirmRoleConflict() {
        val request = pendingRoleConflict ?: return
        pendingRoleConflict = null
        viewModelScope.launch {
            container.fieldRepository.setRole(
                fieldId = fieldId,
                role = request.first,
                replaceConflict = true,
            )
        }
    }

    fun cancelRoleConflict() {
        pendingRoleConflict = null
    }

    fun deleteField(onDeleted: () -> Unit) {
        viewModelScope.launch {
            runCatching { container.fieldRepository.deleteField(fieldId) }
                .onSuccess { onDeleted() }
                .onFailure { message = "删除失败：${it.message}" }
        }
    }

    companion object {
        fun factory(container: AppContainer, graphId: String, fieldId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { FieldDetailViewModel(container, graphId, fieldId) }
            }
    }
}
