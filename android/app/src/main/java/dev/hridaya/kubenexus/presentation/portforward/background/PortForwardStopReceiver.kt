package dev.hridaya.kubenexus.presentation.portforward.background

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import dev.hridaya.kubenexus.domain.portforward.PortForwardSessionRepository
import javax.inject.Inject

/** Closes every port forward when "Stop" is tapped on the notification. */
@AndroidEntryPoint
class PortForwardStopReceiver : BroadcastReceiver() {

    @Inject
    lateinit var portForwards: PortForwardSessionRepository

    override fun onReceive(context: Context, intent: Intent) = portForwards.stopAll()
}
