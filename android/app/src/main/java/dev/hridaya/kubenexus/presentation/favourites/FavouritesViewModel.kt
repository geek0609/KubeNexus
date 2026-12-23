package dev.hridaya.kubenexus.presentation.favourites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.domain.favourites.AddFavouriteResourceUseCase
import dev.hridaya.kubenexus.domain.favourites.MoveFavouriteResourceUseCase
import dev.hridaya.kubenexus.domain.favourites.ObserveFavouriteResourcesUseCase
import dev.hridaya.kubenexus.domain.favourites.RemoveFavouriteResourceUseCase
import dev.hridaya.kubenexus.presentation.resources.CustomResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.ResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.allWith
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FavouritesViewModel @Inject constructor(
    private val observeFavouriteResources: ObserveFavouriteResourcesUseCase,
    private val addFavouriteResource: AddFavouriteResourceUseCase,
    private val removeFavouriteResource: RemoveFavouriteResourceUseCase,
    private val moveFavouriteResource: MoveFavouriteResourceUseCase,
    customResourceCatalog: CustomResourceCatalog,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    /** Null until loaded, so the screen does not flash its empty state. */
    val favourites: StateFlow<List<ResourcePresentation<*>>?> = observeFavouriteResources()
        .combine(customResourceCatalog.presentations) { keys, discovered ->
            val known = ResourceCatalog.allWith(discovered)
            keys.mapNotNull { key -> known.find { it.key == key } }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun onAction(action: FavouritesUiAction) {
        when (action) {
            is FavouritesUiAction.AddFavourite -> addFavourite(action.presentation)
            is FavouritesUiAction.RemoveFavourite -> removeFavourite(action.presentation)
            is FavouritesUiAction.MoveFavourite -> moveFavourite(
                action.presentation,
                action.toIndex
            )
        }
    }

    private fun addFavourite(presentation: ResourcePresentation<*>) {
        viewModelScope.launch(dispatcherProvider.main) {
            addFavouriteResource(presentation.key)
        }
    }

    private fun removeFavourite(presentation: ResourcePresentation<*>) {
        viewModelScope.launch(dispatcherProvider.main) {
            removeFavouriteResource(presentation.key)
        }
    }

    private fun moveFavourite(presentation: ResourcePresentation<*>, toIndex: Int) {
        viewModelScope.launch(dispatcherProvider.main) {
            // A favourite the cluster does not serve is hidden but still stored, so the
            // position on screen is translated to the stored one.
            val target = favourites.value?.getOrNull(toIndex) ?: return@launch
            val storedIndex = observeFavouriteResources().first().indexOf(target.key)
            moveFavouriteResource(presentation.key, storedIndex)
        }
    }
}
