package dev.hridaya.kubenexus.presentation.resources.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.resource.EditableManifest
import dev.hridaya.kubenexus.domain.model.resource.GenericKind
import dev.hridaya.kubenexus.domain.usecase.GetEditableManifestUseCase
import dev.hridaya.kubenexus.domain.usecase.UpdateManifestUseCase
import dev.hridaya.kubenexus.presentation.common.diffJson
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Edits any kind as a tree of its JSON. Saving sends only what changed, and the API server decides what is
 * allowed, so a field the kind cannot change comes back as an error, not a silent no-op.
 *
 * Like [DataObjectEditorViewModel], the text lives only here and never in saved state.
 */
@HiltViewModel(assistedFactory = ManifestEditorViewModel.Factory::class)
class ManifestEditorViewModel @AssistedInject constructor(
    @Assisted private val kind: GenericKind,
    @Assisted("clusterId") private val clusterId: String?,
    @Assisted("namespace") private val namespace: String,
    @Assisted("name") private val name: String,
    private val getEditableManifest: GetEditableManifestUseCase,
    private val updateManifest: UpdateManifestUseCase,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            kind: GenericKind,
            @Assisted("clusterId") clusterId: String?,
            @Assisted("namespace") namespace: String,
            @Assisted("name") name: String,
        ): ManifestEditorViewModel
    }

    private var original: EditableManifest? = null
    private var originalRoot: JsonObject = JsonObject(emptyMap())

    private val _uiState = MutableStateFlow(ManifestEditorUiState(kindName = kind.type.kind))
    val uiState: StateFlow<ManifestEditorUiState> = _uiState.asStateFlow()

    private val _effects = Channel<ManifestEditorUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    init {
        load()
    }

    fun onAction(action: ManifestEditorUiAction) {
        when (action) {
            is ManifestEditorUiAction.Changed -> _uiState.update {
                it.copy(root = action.root, hasChanges = action.root != originalRoot)
            }
            ManifestEditorUiAction.Save -> review()
            ManifestEditorUiAction.ConfirmReview -> {
                _uiState.update { it.copy(review = null) }
                save()
            }

            ManifestEditorUiAction.DismissReview -> _uiState.update { it.copy(review = null) }
            ManifestEditorUiAction.DismissError -> _uiState.update { it.copy(errorMessage = null) }
            ManifestEditorUiAction.Retry -> load()
        }
    }

    private fun load() {
        _uiState.update { it.copy(isLoading = true, loadFailed = false, errorMessage = null) }
        viewModelScope.launch(dispatcherProvider.main) {
            when (val result = getEditableManifest(clusterId, kind, namespace, name)) {
                is Result.Success -> {
                    val root = try {
                        Json.parseToJsonElement(result.data.text) as? JsonObject
                    } catch (_: SerializationException) {
                        null
                    }
                    if (root == null) {
                        _uiState.update {
                            it.copy(isLoading = false, loadFailed = true, errorMessage = "Could not read the ${kind.type.kind}")
                        }
                    } else {
                        original = result.data
                        originalRoot = root
                        _uiState.update { it.copy(isLoading = false, root = root) }
                    }
                }

                is Result.Error -> _uiState.update {
                    it.copy(isLoading = false, loadFailed = true, errorMessage = result.error.message)
                }
            }
        }
    }

    /** Asks the user to confirm the changes, or saves at once when there are none to show. */
    private fun review() {
        val state = _uiState.value
        if (state.isSaving || state.isLoading || state.loadFailed) return
        val changes = diffJson(originalRoot, state.root)
        if (changes.isEmpty()) save() else _uiState.update { it.copy(review = changes) }
    }

    private fun save() {
        val before = original ?: return
        val state = _uiState.value
        if (state.isSaving || state.isLoading || state.loadFailed) return
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch(dispatcherProvider.main) {
            when (val result = updateManifest(clusterId, kind, namespace, name, before, state.root.toString())) {
                is Result.Success -> {
                    _effects.send(ManifestEditorUiEffect.Saved)
                    _uiState.update { it.copy(isSaving = false) }
                }

                is Result.Error -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.error.message)
                }
            }
        }
    }
}
