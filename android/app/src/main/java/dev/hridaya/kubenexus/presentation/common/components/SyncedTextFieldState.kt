package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.drop

/**
 * A [TextFieldState] that mirrors [value] and reports edits to [onValueChange]. The owner of
 * [value] stays in charge: an edit it does not accept is reverted in the field.
 */
@Composable
fun rememberSyncedTextFieldState(value: String, onValueChange: (String) -> Unit): TextFieldState {
    // Not saveable: the owner of value restores it, and it may be a secret or too big for a Bundle.
    val state = remember { TextFieldState(value) }
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    // The last text both sides had, so an owner echoing it late does not undo newer typing.
    var lastSeen by remember { mutableStateOf(value) }

    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.drop(1).collect { text ->
            lastSeen = text
            if (text != currentValue) {
                currentOnValueChange(text)
                withFrameNanos { }
                if (state.text.toString() == text && text != currentValue) state.setTextAndPlaceCursorAtEnd(
                    currentValue
                )
            }
        }
    }
    LaunchedEffect(value) {
        if (value != lastSeen && state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(
            value
        )
        lastSeen = value
    }
    return state
}
