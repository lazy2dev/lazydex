package app.lazydex.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.lazydex.domain.model.TypeConfig
import app.lazydex.domain.repository.MediaRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ManageTypesUiState(
    val types: List<TypeConfig> = emptyList(),
    val itemCounts: Map<String, Int> = emptyMap(),
    val message: String? = null,
    val errorMessage: String? = null,
    val isLoading: Boolean = true,
    val reorderRevision: Int = 0,
)

private data class ManageTypesDataState(
    val types: List<TypeConfig> = emptyList(),
    val itemCounts: Map<String, Int> = emptyMap(),
    val errorMessage: String? = null,
    val isLoading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ManageTypesViewModel(
    private val repository: MediaRepository,
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)
    private val _message = MutableStateFlow<String?>(null)
    private val _reorderRevision = MutableStateFlow(0)

    private val dataState: Flow<ManageTypesDataState> = retryTrigger
        .flatMapLatest {
            combine(
                repository.observeTopLevelTypes(),
                repository.observeRawTypeCounts(),
            ) { types, counts ->
                ManageTypesDataState(
                    types = types,
                    itemCounts = counts,
                    errorMessage = null,
                    isLoading = false,
                )
            }
                .onStart { emit(ManageTypesDataState(isLoading = true)) }
                .catch { e ->
                    emit(
                        ManageTypesDataState(
                            errorMessage = e.message ?: "Failed to load types",
                            isLoading = false,
                        ),
                    )
                }
        }

    val uiState: StateFlow<ManageTypesUiState> = combine(
        dataState,
        _message,
        _reorderRevision,
    ) { data, msg, reorderRev ->
        ManageTypesUiState(
            types = data.types,
            itemCounts = data.itemCounts,
            message = msg,
            errorMessage = data.errorMessage,
            isLoading = data.isLoading,
            reorderRevision = reorderRev,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ManageTypesUiState(),
    )

    fun retry() {
        retryTrigger.value += 1
    }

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
                _reorderRevision.value += 1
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
