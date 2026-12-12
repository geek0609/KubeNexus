package dev.hridaya.kubenexus.presentation.pods.components.terminal

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType

/**
 * Invisible field that holds the soft keyboard and sends each keystroke to the terminal as it is
 * typed, so the text appears at the terminal's own cursor. It always keeps [SENTINEL] in front,
 * so a backspace on an empty line still changes the field and reaches the terminal.
 */
@Composable
internal fun TerminalKeyboardInput(
    onInput: (String) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val state = rememberTextFieldState(SENTINEL)
    val currentOnInput by rememberUpdatedState(onInput)

    LaunchedEffect(state) {
        var sent = SENTINEL
        snapshotFlow { state.text.toString() }.collect { text ->
            val keystrokes = keystrokesFor(sent, text)
            sent = text
            if (keystrokes.isNotEmpty()) currentOnInput(keystrokes)
            if (!text.startsWith(SENTINEL)) {
                sent = SENTINEL
                state.setTextAndPlaceCursorAtEnd(SENTINEL)
            }
        }
    }

    BasicTextField(
        state = state,
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Send,
        ),
        onKeyboardAction = KeyboardActionHandler {
            // Enter is CR, as on a real terminal. The TTY turns it into a newline for line
            // input (ICRNL); raw-mode programs expect CR, and treat LF as Ctrl+J.
            currentOnInput("\r")
            state.setTextAndPlaceCursorAtEnd(SENTINEL)
        },
        modifier = modifier.focusRequester(focusRequester),
    )
}

private const val SENTINEL = " "
