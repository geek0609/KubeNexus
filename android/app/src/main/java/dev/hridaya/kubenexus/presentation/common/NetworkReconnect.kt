package dev.hridaya.kubenexus.presentation.common

import dev.hridaya.kubenexus.core.common.network.NetworkMonitor

/** Suspends forever, calling [action] each time connectivity returns after being lost. */
suspend fun NetworkMonitor.onReconnected(action: () -> Unit) {
    var wasOffline = false
    isOnline.collect { online ->
        if (online && wasOffline) action()
        wasOffline = !online
    }
}
