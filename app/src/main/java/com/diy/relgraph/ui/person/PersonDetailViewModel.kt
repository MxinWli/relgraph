package com.diy.relgraph.ui.person

import android.content.Context
import android.graphics.Bitmap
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
import com.diy.relgraph.data.entity.Person
import com.diy.relgraph.data.entity.PersonCustomField
import com.diy.relgraph.data.entity.PersonFieldValue
import com.diy.relgraph.data.model.GraphData
import com.diy.relgraph.domain.ColorRules
import com.diy.relgraph.domain.ColorSource
import com.diy.relgraph.util.ImageStore
import com.diy.relgraph.util.newId
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CustomFieldDraft(val id: String, val key: String, val value: String)

/**
 * 详情页（原说明页 + 编辑页合并）：所有修改即时写库，没有保存按钮。
 */
class PersonDetailViewModel(
    private val container: AppContainer,
    private val graphId: String,
    private val personId: String,
    private val appContext: Context,
) : ViewModel() {

    val data: StateFlow<GraphData> = container.graphDataLoader
        .observe(graphId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GraphData())

    var name by mutableStateOf("")
        private set
    var note by mutableStateOf("")
        private set
    var avatarPath by mutableStateOf<String?>(null)
        private set
    var fullImagePath by mutableStateOf<String?>(null)
        private set
    var colorOverride by mutableStateOf<String?>(null)
        private set
    var startIndex by mutableStateOf<Int?>(null)
        private set
    var endIndex by mutableStateOf<Int?>(null)
        private set
    var values by mutableStateOf<Map<String, String?>>(emptyMap())
        private set
    var customFields by mutableStateOf<List<CustomFieldDraft>>(emptyList())
        private set

    var avatarPreview by mutableStateOf<Bitmap?>(null)
        private set
    var cropSource by mutableStateOf<Bitmap?>(null)
        private set
    var loaded by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var deleted by mutableStateOf(false)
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
    }

    private fun initDraft(d: GraphData) {
        val person = d.person(personId)
        if (person == null) {
            deleted = true
            loaded = true
            return
        }
        name = person.name
        note = person.note
        avatarPath = person.avatarPath
        fullImagePath = person.fullImagePath
        colorOverride = person.colorOverride
        startIndex = person.startIndex
        endIndex = person.endIndex
        values = d.fields.associate { field ->
            field.id to (d.selectedOption(person.id, field.id)?.id ?: d.unclassifiedOf(field.id)?.id)
        }
        customFields = d.customFieldsOf(person.id).map {
            CustomFieldDraft(it.id, it.key, it.value)
        }
        loaded = true
    }

    fun clearMessage() {
        message = null
    }

    // ---- 文本：输入即保存 ----

    fun onNameChange(value: String) {
        name = value
        val trimmed = value.trim()
        if (trimmed.isNotEmpty()) {
            updatePerson { it.copy(name = trimmed) }
        }
    }

    fun onNoteChange(value: String) {
        note = value
        updatePerson { it.copy(note = value) }
    }

    // ---- 字段 ----

    fun setFieldValue(fieldId: String, optionId: String) {
        values = values + (fieldId to optionId)
        viewModelScope.launch {
            runCatching {
                container.personRepository.setFieldValue(personId, fieldId, optionId)
            }.onFailure { message = "字段保存失败：${it.message}" }
        }
    }

    // ---- 个人字段 ----

    fun addCustomField() {
        customFields = customFields + CustomFieldDraft(newId(), "", "")
        saveCustomFields()
    }

    fun updateCustomField(id: String, key: String? = null, value: String? = null) {
        customFields = customFields.map { field ->
            when {
                field.id != id -> field
                key != null -> field.copy(key = key)
                else -> field.copy(value = value ?: field.value)
            }
        }
        saveCustomFields()
    }

    fun removeCustomField(id: String) {
        customFields = customFields.filterNot { it.id == id }
        saveCustomFields()
    }

    private fun saveCustomFields() {
        val snapshot = customFields
        viewModelScope.launch {
            runCatching {
                container.personRepository.replaceCustomFields(
                    personId = personId,
                    fields = snapshot.mapIndexed { index, field ->
                        PersonCustomField(
                            id = field.id,
                            personId = personId,
                            key = field.key,
                            value = field.value,
                            sortOrder = index,
                        )
                    },
                )
            }.onFailure { message = "个人字段保存失败：${it.message}" }
        }
    }

    // ---- 图片 ----

    fun pickAvatar(uri: Uri) {
        viewModelScope.launch {
            when (val result = container.imageStore.decodeUri(uri)) {
                is ImageStore.BitmapOutcome.Success -> cropSource = result.bitmap
                is ImageStore.BitmapOutcome.Failure ->
                    message = "头像读取失败：${result.reason}"
            }
        }
    }

    fun cancelCrop() {
        cropSource = null
    }

    fun confirmCrop(bitmap: Bitmap) {
        viewModelScope.launch {
            val path = container.imageStore.saveAvatar(bitmap)
            if (path == null) {
                message = "头像保存失败：无法写入应用私有目录"
                cropSource = null
                return@launch
            }
            avatarPreview = null
            avatarPath = path
            updatePerson { it.copy(avatarPath = path) }
            cropSource = null
        }
    }

    fun removeAvatar() {
        avatarPath = null
        avatarPreview = null
        updatePerson { it.copy(avatarPath = null) }
    }

    fun pickFullImage(uri: Uri) {
        viewModelScope.launch {
            when (val result = container.imageStore.importFromUri(uri, ImageStore.Kind.FULL_IMAGE)) {
                is ImageStore.PathOutcome.Success -> {
                    fullImagePath = result.path
                    updatePerson { it.copy(fullImagePath = result.path) }
                }
                is ImageStore.PathOutcome.Failure ->
                    message = "完整图读取失败：${result.reason}"
            }
        }
    }

    fun removeFullImage() {
        fullImagePath = null
        updatePerson { it.copy(fullImagePath = null) }
    }

    // ---- 颜色 / 时间 ----

    fun applyColorOverride(hex: String) {
        val normalized = ColorRules.normalizeHex(hex) ?: return
        colorOverride = normalized
        updatePerson { it.copy(colorOverride = normalized) }
    }

    fun resetColorOverride() {
        colorOverride = null
        updatePerson { it.copy(colorOverride = null) }
    }

    fun setTimeRange(start: Int?, end: Int?) {
        startIndex = start
        endIndex = end
        updatePerson { it.copy(startIndex = start, endIndex = end) }
    }

    // ---- 关系 ----

    fun deleteRelation(relationId: String) {
        viewModelScope.launch {
            runCatching { container.relationRepository.delete(relationId) }
                .onFailure { message = "删除连线失败：${it.message}" }
        }
    }

    // ---- 删除人物 ----

    fun deletePerson(onDeleted: () -> Unit) {
        viewModelScope.launch {
            runCatching { container.personRepository.delete(personId) }
                .onSuccess { onDeleted() }
                .onFailure { message = "删除失败：${it.message}" }
        }
    }

    // ---- 颜色展示 ----

    fun draftPerson(): Person = Person(
        id = personId,
        graphId = graphId,
        name = name,
        avatarPath = avatarPath,
        fullImagePath = fullImagePath,
        note = note,
        colorOverride = colorOverride,
        startIndex = startIndex,
        endIndex = endIndex,
    )

    fun draftValues(): List<PersonFieldValue> = values.mapNotNull { (fieldId, optionId) ->
        optionId?.let { PersonFieldValue(personId = personId, fieldId = fieldId, optionId = it) }
    }

    fun effectiveRingColor(): String {
        val current = data.value
        return ColorRules.ringColor(
            person = draftPerson(),
            edgeColorFieldId = current.edgeColorField?.id,
            options = current.options,
            values = draftValues(),
        )
    }

    fun colorSource(): ColorSource {
        val current = data.value
        return ColorRules.colorSource(
            person = draftPerson(),
            edgeColorFieldId = current.edgeColorField?.id,
            options = current.options,
            values = draftValues(),
        )
    }

    private fun updatePerson(transform: (Person) -> Person) {
        viewModelScope.launch {
            runCatching {
                val current = container.personRepository.person(personId) ?: return@runCatching
                container.personRepository.update(transform(current))
            }.onFailure { message = "保存失败：${it.message}" }
        }
    }

    companion object {
        fun factory(
            container: AppContainer,
            graphId: String,
            personId: String,
            context: Context,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { PersonDetailViewModel(container, graphId, personId, context) }
        }
    }
}
