package dev.hridaya.kubenexus.presentation.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.usecase.CreateNamespaceUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What every create form shares: namespace choice, the review step and the submit state. */
interface CreateFlowFields {
    val namespace: String
    val availableNamespaces: List<String>
    val showCreateNamespaceDialog: Boolean
    val newNamespaceName: String
    val newNamespaceError: String?
    val isCreatingNamespace: Boolean
    val step: CreateStep
    val generatedYaml: String?

    /** Exactly what the editor shows; Apply sends this text verbatim. */
    val reviewedYaml: String
    val isSubmitting: Boolean
    val hasSubmitted: Boolean
    val fieldErrors: Map<String, String>
    val errorMessage: String?
}

data class CreateFlowData(
    override val namespace: String = "",
    override val availableNamespaces: List<String> = emptyList(),
    override val showCreateNamespaceDialog: Boolean = false,
    override val newNamespaceName: String = "",
    override val newNamespaceError: String? = null,
    override val isCreatingNamespace: Boolean = false,
    override val step: CreateStep = CreateStep.FORM,
    override val generatedYaml: String? = null,
    override val reviewedYaml: String = "",
    override val isSubmitting: Boolean = false,
    override val hasSubmitted: Boolean = false,
    override val fieldErrors: Map<String, String> = emptyMap(),
    override val errorMessage: String? = null,
) : CreateFlowFields

/** A form's state: its own fields plus the shared [flow], read through delegation. */
interface CreateFlowState<S : CreateFlowState<S>> {
    val flow: CreateFlowData
    fun withFlow(flow: CreateFlowData): S
}

/**
 * The create flow every resource shares: edit the form, review the generated manifest, apply
 * exactly that text. Subclasses supply the form fields, the draft and the use cases.
 *
 * The cluster id, starting namespace and known namespaces come from the host at creation time.
 */
abstract class CreateFlowViewModel<S : CreateFlowState<S>, E>(
    private val clusterId: String?,
    private val initialNamespace: String,
    private val initialAvailableNamespaces: List<String>,
    private val createNamespaceUseCase: CreateNamespaceUseCase,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    protected abstract fun blank(flow: CreateFlowData): S

    /** With [includeRequired] false, a field is only reported once it has something in it. */
    protected abstract fun fieldErrors(state: S, includeRequired: Boolean): Map<String, String>

    protected abstract fun previewYaml(state: S): Result<String>

    protected abstract suspend fun create(clusterId: String?, manifestYaml: String): Result<Unit>

    protected abstract fun created(state: S): E

    protected abstract val namespaceCreated: E
    protected abstract val applyErrorMessage: String

    // Lazy because the first state calls subclass methods, which must not run mid-construction.
    private val _uiState by lazy {
        MutableStateFlow(
            validated(
                blank(
                    CreateFlowData(
                        namespace = initialNamespace.ifBlank { "default" },
                        availableNamespaces = initialAvailableNamespaces
                            .filter { it.isNotBlank() && it != ALL_NAMESPACES_FILTER }
                            .distinct(),
                    ),
                ),
            ),
        )
    }
    val uiState: StateFlow<S> by lazy { _uiState.asStateFlow() }

    private val _effects = Channel<E>(Channel.BUFFERED)
    val effects: Flow<E> = _effects.receiveAsFlow()

    /** Every edit revalidates the whole draft so errors clear as the user types. */
    protected fun reduceField(transform: (S) -> S) {
        _uiState.update { validated(transform(it)) }
    }

    protected fun updateFlow(transform: (CreateFlowData) -> CreateFlowData) {
        _uiState.update { it.withFlow(transform(it.flow)) }
    }

    protected fun selectNamespace(namespace: String) =
        reduceField { it.withFlow(it.flow.copy(namespace = namespace)) }

    protected fun backToForm() =
        updateFlow { it.copy(step = CreateStep.FORM, errorMessage = null) }

    protected fun changeReviewedYaml(value: String) = updateFlow { it.copy(reviewedYaml = value) }

    protected fun dismissError() = updateFlow { it.copy(errorMessage = null) }

    protected fun openCreateNamespace() = updateFlow {
        it.copy(showCreateNamespaceDialog = true, newNamespaceName = "", newNamespaceError = null)
    }

    protected fun dismissCreateNamespace() = updateFlow {
        if (it.isCreatingNamespace) it else it.copy(
            showCreateNamespaceDialog = false,
            newNamespaceError = null
        )
    }

    protected fun changeNewNamespaceName(value: String) = updateFlow {
        it.copy(
            newNamespaceName = value,
            newNamespaceError = NamespaceNameValidator.errorFor(value)
        )
    }

    protected fun preview() {
        val state = _uiState.value
        val errors = fieldErrors(state, includeRequired = true)
        if (errors.isNotEmpty()) {
            updateFlow {
                it.copy(
                    hasSubmitted = true,
                    fieldErrors = errors,
                    errorMessage = "Fix the highlighted fields to continue",
                )
            }
            return
        }
        when (val result = previewYaml(state)) {
            is Result.Success -> updateFlow {
                it.copy(
                    step = CreateStep.REVIEW,
                    generatedYaml = result.data,
                    reviewedYaml = result.data,
                    errorMessage = null,
                )
            }

            is Result.Error -> updateFlow {
                it.copy(errorMessage = result.error.message.ifBlank { PREVIEW_ERROR_MESSAGE })
            }
        }
    }

    /**
     * Applies exactly what the editor shows, never regenerating from the form, so the cluster
     * only receives what the user confirmed. On failure the review step, the edited YAML and all
     * form input are kept.
     */
    protected fun applyReviewedYaml() {
        val state = _uiState.value
        if (state.flow.isSubmitting || state.flow.reviewedYaml.isBlank()) return

        updateFlow { it.copy(isSubmitting = true, errorMessage = null) }
        viewModelScope.launch(dispatcherProvider.io) {
            when (val result = create(clusterId, state.flow.reviewedYaml)) {
                is Result.Success -> {
                    resetForm()
                    _effects.send(created(state))
                }

                is Result.Error -> updateFlow {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = result.error.message.ifBlank { applyErrorMessage },
                    )
                }
            }
        }
    }

    protected fun createNamespace() {
        val flow = _uiState.value.flow
        if (flow.isCreatingNamespace) return
        val name = flow.newNamespaceName.trim()
        NamespaceNameValidator.errorFor(name)?.let { error ->
            updateFlow { it.copy(newNamespaceError = error) }
            return
        }

        updateFlow { it.copy(isCreatingNamespace = true, newNamespaceError = null) }
        viewModelScope.launch(dispatcherProvider.io) {
            when (val result = createNamespaceUseCase(clusterId, name)) {
                is Result.Success -> {
                    // Append without refetching and land the draft in the new namespace.
                    reduceField { current ->
                        current.withFlow(
                            current.flow.copy(
                                showCreateNamespaceDialog = false,
                                newNamespaceName = "",
                                newNamespaceError = null,
                                isCreatingNamespace = false,
                                availableNamespaces =
                                    (current.flow.availableNamespaces + name).distinct(),
                                namespace = name,
                            ),
                        )
                    }
                    _effects.send(namespaceCreated)
                }

                is Result.Error -> updateFlow {
                    it.copy(
                        isCreatingNamespace = false,
                        newNamespaceError = result.error.message.ifBlank { NAMESPACE_ERROR_MESSAGE },
                    )
                }
            }
        }
    }

    /** Clears the form, keeping the namespace and the namespaces on offer. */
    protected fun resetForm() {
        _uiState.update { current ->
            validated(
                blank(
                    CreateFlowData(
                        namespace = current.flow.namespace,
                        availableNamespaces = current.flow.availableNamespaces,
                    ),
                ),
            )
        }
    }

    private fun validated(state: S): S =
        state.withFlow(
            state.flow.copy(
                fieldErrors = fieldErrors(
                    state,
                    includeRequired = state.flow.hasSubmitted
                )
            ),
        )

    private companion object {
        const val PREVIEW_ERROR_MESSAGE =
            "Couldn't prepare the manifest preview. Check your inputs."
        const val NAMESPACE_ERROR_MESSAGE = "Couldn't create that namespace."
    }
}
