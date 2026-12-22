package dev.hridaya.kubenexus.presentation.pods.components.terminal

import android.view.KeyEvent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp

@Composable
internal fun TerminalKeysBar(
    engine: GhosttyTerminalEngine,
    focusRequester: FocusRequester,
    modifiers: TerminalModifiers,
    onModifiersChange: (TerminalModifiers) -> Unit,
    onCopy: (() -> Unit)?,
    onPaste: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    // Sends a key with the armed CTRL/ALT modifiers, then releases them.
    fun sendModifiedKey(keyCode: Int) {
        engine.sendKey(keyCode, metaState = modifiers.metaState)
        if (modifiers.any) onModifiersChange(TerminalModifiers())
    }

    // Accessory keys bar (Virtual keys for ESC, TAB, CTRL, ALT, UP, DOWN, etc.)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onCopy != null) {
            TerminalKeyButton(label = "COPY", onClick = onCopy)
        }
        if (onPaste != null) {
            TerminalKeyButton(label = "PASTE", onClick = onPaste)
        }
        TerminalKeyButton(
            label = "ESC",
            onClick = {
                sendModifiedKey(KeyEvent.KEYCODE_ESCAPE)
                focusRequester.requestFocus()
            },
        )
        TerminalKeyButton(
            label = "TAB",
            onClick = {
                sendModifiedKey(KeyEvent.KEYCODE_TAB)
                focusRequester.requestFocus()
            },
        )
        TerminalModifierKey(
            label = "CTRL",
            checked = modifiers.ctrl,
            onCheckedChange = {
                onModifiersChange(modifiers.copy(ctrl = it))
                focusRequester.requestFocus()
            },
        )
        TerminalModifierKey(
            label = "ALT",
            checked = modifiers.alt,
            onCheckedChange = {
                onModifiersChange(modifiers.copy(alt = it))
                focusRequester.requestFocus()
            },
        )
        TerminalKeyButton(
            label = "^C",
            onClick = {
                engine.sendText("\u0003")
                focusRequester.requestFocus()
            },
        )
        TerminalKeyButton(
            label = "^D",
            onClick = {
                engine.sendText("\u0004")
                focusRequester.requestFocus()
            },
        )
        TerminalKeyButton(
            label = "^Z",
            onClick = {
                engine.sendText("\u001A")
                focusRequester.requestFocus()
            },
        )
        TerminalKeyButton(
            label = "↑",
            onClick = {
                sendModifiedKey(KeyEvent.KEYCODE_DPAD_UP)
                focusRequester.requestFocus()
            },
        )
        TerminalKeyButton(
            label = "↓",
            onClick = {
                sendModifiedKey(KeyEvent.KEYCODE_DPAD_DOWN)
                focusRequester.requestFocus()
            },
        )
        TerminalKeyButton(
            label = "←",
            onClick = {
                sendModifiedKey(KeyEvent.KEYCODE_DPAD_LEFT)
                focusRequester.requestFocus()
            },
        )
        TerminalKeyButton(
            label = "→",
            onClick = {
                sendModifiedKey(KeyEvent.KEYCODE_DPAD_RIGHT)
                focusRequester.requestFocus()
            },
        )
    }
}
