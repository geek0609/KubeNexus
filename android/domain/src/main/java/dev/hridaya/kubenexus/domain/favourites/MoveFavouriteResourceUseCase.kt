package dev.hridaya.kubenexus.domain.favourites

import javax.inject.Inject

class MoveFavouriteResourceUseCase @Inject constructor(
    private val repository: FavouriteResourcesRepository,
) {
    suspend operator fun invoke(typeKey: String, toIndex: Int) =
        repository.moveFavourite(typeKey, toIndex)
}
