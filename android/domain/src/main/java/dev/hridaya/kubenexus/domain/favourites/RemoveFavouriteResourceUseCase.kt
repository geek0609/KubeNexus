package dev.hridaya.kubenexus.domain.favourites

import javax.inject.Inject

class RemoveFavouriteResourceUseCase @Inject constructor(
    private val repository: FavouriteResourcesRepository,
) {
    suspend operator fun invoke(typeKey: String) = repository.removeFavourite(typeKey)
}
