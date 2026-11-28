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
import com.diy.relgraph.util.ImageStore
import com.diy.relgraph.util.newId
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CustomFieldDraft(val id: String, val key: String, val value: String)

/** 人物编辑 / 新建。新建时先在内存里编辑草稿，保存时才写库。 */
class PersonEditViewModel(
    private val container: AppContainer,
    private val graphId: String,
    private val personId: String,
    private val appContext: Context,
) : ViewModel() {

    val isNew: Boolean = personId == NEW_ID

    val data: StateFlow<GraphData> = container.graphDataLoader
        .observe(graphId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GraphData())

    var name by mutableStateOf("")
    var note by mutableStateOf("")
    var avatarPath by mutableStateOf<String?>(null)
    var fullImagePath by mutableStateOf<String?>(null)
    var colorOverride by mutableStateOf<String?>(null)
    var startIndex by mutableStateOf<Int?>(null)
    var endIndex by mutableStateOf<Int?>(null)
    var values by mutableStateOf<Map<String, String?>>(emptyMap())
    var customFields by mutableStateOf<List<CustomFieldDraft>>(emptyList())

    /** 裁剪后的头像，尚未落盘。 */
    var avatarPreview by mutableStateOf<Bitmap?>(null)
        private set

    /** 待裁剪的源图。 */
    var cropSource by mutableStateOf<Bitmap?>(null)
        private set

    var nameError by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var loaded by mutableStateOf(false)
        private set

    private var original: Person? = null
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
        val person = if (isNew) null else d.person(personId)
        original = person
        name = person?.name.orEmpty()
        note = person?.note.orEmpty()
        avatarPath = person?.avatarPath
        fullImagePath = person?.fullImagePath
        colorOverride = person?.colorOverride
        startIndex = person?.startIndex
        endIndex = person?.endIndex
        values = d.fields.associate { field ->
            val selected = person?.let { p -> d.selectedOption(p.id, field.id)?.id }
            field.id to (selected ?: d.unclassifiedOf(field.id)?.id)
        }
        customFields = if (person == null) {
            emptyList()
        } else {
            d.customFieldsOf(person.id).map { CustomFieldDraft(it.id, it.key, it.value) }
        }
        loaded = true
    }

    fun onNameChange(value: String) {
        name = value
        nameError = false
    }

    fun setFieldValue(fieldId: String, optionId: String) {
        values = values + (fieldId to optionId)
    }

    fun addCustomField() {
        customFields = customFields + CustomFieldDraft(newId(), "", "")
    }

    fun updateCustomField(id: String, key: String? = null, value: String? = null) {
        customFields = customFields.map { field ->
            when {
                field.id != id -> field
                key != null -> field.copy(key = key)
                else -> field.copy(value = value ?: field.value)
            }
        }
    }

    fun removeCustomField(id: String) {
        customFields = customFields.filterNot { it.id == id }
    }

    fun pickAvatar(uri: Uri) {
        viewModelScope.launch {
            when (val result = container.imageStore.decodeUri(uri)) {
                is ImageStore.BitmapOutcome.Success -> cropSource = result.bitmap
                is ImageStore.BitmapOutcome.Failure ->
                    message = "头像读取失败：${result.reason}"
            }
        }
    }

    fun confirmCrop(bitmap: Bitmap) {
        avatarPreview = bitmap
        avatarPath = null
        cropSource = null
    }

    fun cancelCrop() {
        cropSource = null
    }

    fun removeAvatar() {
        avatarPreview = null
        avatarPath = null
    }

    fun pickFullImage(uri: Uri) {
        viewModelScope.launch {
            when (val result = container.imageStore.importFromUri(uri, ImageStore.Kind.FULL_IMAGE)) {
                is ImageStore.PathOutcome.Success -> fullImagePath = result.path
                is ImageStore.PathOutcome.Failure ->
                    message = "完整图读取失败：${result.reason}"
            }
        }
    }

    fun removeFullImage() {
        fullImagePath = null
    }

    fun applyColorOverride(hex: String) {
        colorOverride = ColorRules.normalizeHex(hex)
    }

    fun resetColorOverride() {
        colorOverride = null
    }

    fun setTimeRange(start: Int?, end: Int?) {
        startIndex = start
        endIndex = end
    }

    fun clearMessage() {
        message = null
    }

    fun draftPerson(): Person = (original ?: Person(
        id = if (isNew) "draft" else personId,
        graphId = graphId,
        name = name,
    )).copy(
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
        optionId?.let { PersonFieldValue(personId = if (isNew) "draft" else personId, fieldId = fieldId, optionId = it) }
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

    fun colorSource(): com.diy.relgraph.domain.ColorSource {
        val current = data.value
        return ColorRules.colorSource(
            person = draftPerson(),
            edgeColorFieldId = current.edgeColorField?.id,
            options = current.options,
            values = draftValues(),
        )
    }

    fun save(onSaved: () -> Unit) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            nameError = true
            return
        }
        viewModelScope.launch {
            busy = true
            runCatching {
                val savedAvatar = avatarPreview?.let { container.imageStore.saveAvatar(it) } ?: avatarPath
                val id = if (isNew) {
                    container.personRepository.create(graphId, trimmed)
                } else {
                    personId
                }
                val existing = container.personRepository.person(id) ?: error("人物不存在")
                container.personRepository.update(
                    existing.copy(
                        name = trimmed,
                        note = note,
                        avatarPath = savedAvatar,
                        fullImagePath = fullImagePath,
                        colorOverride = colorOverride,
                        startIndex = startIndex,
                        endIndex = endIndex,
                    ),
                )
                values.forEach { (fieldId, optionId) ->
                    if (optionId != null) {
                        container.personRepository.setFieldValue(id, fieldId, optionId)
                    }
                }
                container.personRepository.replaceCustomFields(
                    personId = id,
                    fields = customFields
                        .filter { it.key.isNotBlank() }
                        .mapIndexed { index, field ->
                            PersonCustomField(
                                id = field.id,
                                personId = id,
                                key = field.key.trim(),
                                value = field.value,
                                sortOrder = index,
                            )
                        },
                )
            }.onSuccess {
                onSaved()
            }.onFailure {
                message = "保存失败：${it.message}"
            }
            busy = false
        }
    }

    fun delete(onDeleted: () -> Unit) {
        if (isNew) {
            onDeleted()
            return
        }
        viewModelScope.launch {
            runCatching { container.personRepository.delete(personId) }
                .onSuccess { onDeleted() }
                .onFailure { message = "删除失败：${it.message}" }
        }
    }

    companion object {
        const val NEW_ID = "new"

        fun factory(container: AppContainer, graphId: String, personId: String, context: Context): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { PersonEditViewModel(container, graphId, personId, context) }
            }
    }
}
