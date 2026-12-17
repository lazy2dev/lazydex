package app.lazydex.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.lazydex.domain.model.TypeConfig
import app.lazydex.domain.repository.MediaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ManageTypesUiState(
    val types: List<TypeConfig> = emptyList(),
    val itemCounts: Map<String, Int> = emptyMap(),
    val message: String? = null,
    val isLoading: Boolean = true,
)

class ManageTypesViewModel(
    private val repository: MediaRepository,
) : ViewModel() {

    private val _message = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ManageTypesUiState> = combine(
        repository.observeTopLevelTypes(),
        repository.observeRawTypeCounts(),
        _message,
    ) { types, counts, msg ->
        ManageTypesUiState(
            types = types,
            itemCounts = counts,
            message = msg,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ManageTypesUiState(),
    )

    fun createType(name: String, unitName: String, actionVerb: String, icon: String) {
        viewModelScope.launch {
            runCatching {
                repository.createCustomType(name = name, unitName = unitName, actionVerb = actionVerb, icon = icon)
            }.onFailure { e ->
                _message.value = e.message ?: "Failed to create type"
            }
        }
    }

    fun updateType(id: String, name: String, unitName: String, actionVerb: String, icon: String) {
        viewModelScope.launch {
            runCatching {
                repository.updateType(id = id, name = name, unitName = unitName, actionVerb = actionVerb, icon = icon)
            }.onFailure { e ->
                _message.value = e.message ?: "Failed to update type"
            }
        }
    }

    fun toggleHidden(type: TypeConfig) {
        viewModelScope.launch {
            runCatching {
                repository.setTypeHidden(type.id, !type.isHidden)
            }.onFailure { e ->
                _message.value = e.message ?: "Cannot change visibility"
            }
        }
    }

    fun reorderTypes(orderedIds: List<String>) {
        viewModelScope.launch {
            runCatching {
                repository.reorderTypes(orderedIds)
            }.onFailure { e ->
                _message.value = e.message ?: "Failed to reorder types"
            }
        }
    }

    fun deleteCustomType(type: TypeConfig) {
        if (type.isBuiltIn) {
            _message.value = "Built-in types cannot be deleted"
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.deleteCustomType(type.id)
            }.onFailure { e ->
                _message.value = e.message ?: "Failed to delete type"
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
