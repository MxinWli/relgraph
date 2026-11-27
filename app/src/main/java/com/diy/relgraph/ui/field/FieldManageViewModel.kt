package com.diy.relgraph.ui.field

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
import com.diy.relgraph.data.entity.FieldRole
import com.diy.relgraph.domain.FieldRules
import com.diy.relgraph.util.moveItem
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 功能占用的中文名。 */
fun FieldRole.label(): String = when (this) {
    FieldRole.NONE -> "无"
    FieldRole.EDGE_COLOR -> "边缘底色"
    FieldRole.CLUSTER -> "聚拢"
    FieldRole.BADGE -> "角标"
}

/** 需要用户确认「是否替换」的功能占用冲突。 */
data class PendingRoleChange(
    val fieldId: String?,
    val name: String,
    val role: FieldRole,
    val conflictName: String,
)

class FieldManageViewModel(
    private val container: AppContainer,
    private val graphId: String,
) : ViewModel() {

    val fields: StateFlow<List<Field>> = container.fieldRepository
        .observeFields(graphId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    var pending by mutableStateOf<PendingRoleChange?>(null)
        private set

    var message by mutableStateOf<String?>(null)
        private set

    fun clearMessage() {
        message = null
    }

    fun create(name: String, role: FieldRole) {
        attempt(fieldId = null, name = name, role = role)
    }

    fun changeRole(fieldId: String, role: FieldRole) {
        val name = fields.value.firstOrNull { it.id == fieldId }?.name ?: "字段"
        if (fields.value.firstOrNull { it.id == fieldId }?.role == role) return
        attempt(fieldId = fieldId, name = name, role = role)
    }

    private fun attempt(fieldId: String?, name: String, role: FieldRole) {
        viewModelScope.launch {
            if (fieldId == null) {
                val result = container.fieldRepository.createField(graphId, name, role)
                result.conflict?.let {
                    pending = PendingRoleChange(null, name, role, it.name)
                }
            } else {
                val conflict = container.fieldRepository.setRole(fieldId, role)
                if (conflict != null) {
                    pending = PendingRoleChange(fieldId, name, role, conflict.fieldName)
                }
            }
        }
    }

    fun confirmReplace() {
        val request = pending ?: return
        pending = null
        viewModelScope.launch {
            if (request.fieldId == null) {
                container.fieldRepository.createField(
                    graphId = graphId,
                    name = request.name,
                    role = request.role,
                    replaceConflict = true,
                )
            } else {
                container.fieldRepository.setRole(
                    fieldId = request.fieldId,
                    role = request.role,
                    replaceConflict = true,
                )
            }
        }
    }

    fun cancelReplace() {
        pending = null
    }

    fun rename(fieldId: String, name: String) {
        viewModelScope.launch { container.fieldRepository.renameField(fieldId, name) }
    }

    fun delete(fieldId: String) {
        viewModelScope.launch { container.fieldRepository.deleteField(fieldId) }
    }

    fun move(from: Int, to: Int) {
        val current = fields.value
        val moved = current.moveItem(from, to)
        if (moved == current) return
        viewModelScope.launch {
            container.fieldRepository.reorderFields(graphId, moved.map { it.id })
        }
    }

    fun availableRoles(fieldId: String?): List<FieldRole> = FieldRole.entries.filter { role ->
        FieldRules.canAssign(fields.value, fieldId, role)
    }

    companion object {
        fun factory(container: AppContainer, graphId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { FieldManageViewModel(container, graphId) }
            }
    }
}
