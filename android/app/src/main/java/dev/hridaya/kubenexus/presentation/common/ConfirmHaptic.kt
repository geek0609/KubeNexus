package dev.hridaya.kubenexus.presentation.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/** [action] with the confirmation buzz, for buttons that destroy something. */
@Composable
fun withConfirmHaptic(action: () -> Unit): () -> Unit {
    val haptics = LocalHapticFeedback.current
    return {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        action()
    }
}
