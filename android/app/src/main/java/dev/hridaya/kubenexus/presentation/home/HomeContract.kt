package dev.hridaya.kubenexus.presentation.home

data class HomeUiState(
    val isRefreshing: Boolean = false,
    val lastRefreshedAt: Long? = null,
    val showFabMenu: Boolean = false,
)

sealed interface HomeUiAction {
    data object RefreshWorkloads : HomeUiAction
    data object OpenFabMenu : HomeUiAction
    data object DismissFabMenu : HomeUiAction
}
