package dev.hridaya.kubenexus.presentation.common

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest

/** Long enough to ride out a configuration change without dropping what [whileSubscribed] holds open. */
private const val STOP_TIMEOUT_MILLIS = 5_000L

/**
 * Runs [block] only while this state has a collector, and for a short grace period after the last one
 * leaves. A screen collecting with `collectAsStateWithLifecycle` stops collecting when it is no longer
 * shown, so [block] can hold a live watch open without leaving it running for screens in the back stack
 * or while the app is in the background. [block] starts afresh on each return.
 */
@OptIn(ExperimentalCoroutinesApi::class)
suspend fun MutableStateFlow<*>.whileSubscribed(block: suspend () -> Unit) {
    subscriptionCount
        .mapLatest { count ->
            (count > 0).also { subscribed -> if (!subscribed) delay(STOP_TIMEOUT_MILLIS) }
        }
        .distinctUntilChanged()
        .collectLatest { subscribed -> if (subscribed) block() }
}
