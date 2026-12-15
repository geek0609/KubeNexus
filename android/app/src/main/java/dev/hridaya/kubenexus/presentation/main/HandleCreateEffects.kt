package dev.hridaya.kubenexus.presentation.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.home.HomeUiAction
import dev.hridaya.kubenexus.presentation.home.HomeViewModel
import kotlinx.coroutines.flow.Flow

/**
 * Closes the create overlay and refreshes Home when a resource was created, and confirms a new
 * namespace. [createdMessage] returns the confirmation for the "created" effect and null for any
 * other effect.
 */
@Composable
internal fun <E> HandleCreateEffects(
    effects: Flow<E>,
    homeViewModel: HomeViewModel,
    onDismiss: () -> Unit,
    createdMessage: (E) -> String?,
) {
    val messenger = LocalAppMessenger.current
    LaunchedEffect(effects) {
        effects.collect { effect ->
            val created = createdMessage(effect)
            if (created == null) {
                messenger.show("Namespace created")
            } else {
                onDismiss()
                messenger.show(created)
                homeViewModel.onAction(HomeUiAction.RefreshWorkloads)
            }
        }
    }
}
