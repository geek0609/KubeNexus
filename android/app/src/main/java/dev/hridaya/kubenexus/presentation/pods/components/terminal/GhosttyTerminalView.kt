package dev.hridaya.kubenexus.presentation.pods.components.terminal

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.presentation.common.HandleBack
import dev.hridaya.kubenexus.presentation.common.share.ClipboardHelper
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailUiAction
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailUiState

@Composable
fun GhosttyTerminalView(
    uiState: PodDetailUiState,
    engine: GhosttyTerminalEngine,
    onAction: (PodDetailUiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val snapshot by engine.snapshot.collectAsState()
    val isImeVisible = WindowInsets.isImeVisible

    var terminalSelection by remember { mutableStateOf<TerminalSelection?>(null) }
    var modifiers by remember { mutableStateOf(TerminalModifiers()) }

    // When soft keyboard is visible and user presses back, forcefully clear focus and hide keyboard so layout expands to full screen
    HandleBack(enabled = isImeVisible) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    // Force layout expansion when IME visibility changes to hidden (e.g. system back key / IME close)
    LaunchedEffect(isImeVisible) {
        if (!isImeVisible) {
            focusManager.clearFocus(force = true)
        }
    }

    LaunchedEffect(Unit) {
        if (!engine.isNativeLoaded) {
            engine.initialize(80, 24)
        }
    }

    LaunchedEffect(uiState.isTerminalActive) {
        if (!uiState.isTerminalActive) {
            terminalSelection = null
            focusManager.clearFocus(force = true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .imePadding(),
    ) {
        TerminalTargetBar(uiState = uiState, onAction = onAction)

        // Pure pitch black terminal box
        Surface(
            color = GhosttyBg,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .border(1.dp, GhosttyBorder, MaterialTheme.shapes.large)
                .clip(MaterialTheme.shapes.large),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                TerminalHeaderBar(
                    uiState = uiState,
                    snapshot = snapshot,
                    isImeVisible = isImeVisible,
                    onToggleKeyboard = {
                        if (isImeVisible) {
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                        } else {
                            focusRequester.requestFocus()
                            keyboardController?.show()
                        }
                    },
                    onSelectAll = {
                        val snap = snapshot
                        if (snap != null && snap.cols > 0 && snap.rows > 0) {
                            terminalSelection =
                                TerminalSelection(0, (snap.cols * snap.rows) - 1)
                        }
                    },
                    onCopy = {
                        val snap = snapshot
                        if (snap != null) {
                            val selectionRange =
                                terminalSelection?.normalized(snap.cols * snap.rows)
                            val copiedText = if (selectionRange != null) {
                                extractSelectionText(snap, selectionRange)
                            } else {
                                extractSelectionText(
                                    snap,
                                    0 until (snap.cols * snap.rows)
                                )
                            }
                            if (!copiedText.isNullOrBlank()) {
                                ClipboardHelper.copy(
                                    context,
                                    "Terminal Output",
                                    copiedText,
                                    sensitive = true
                                )
                            }
                        }
                    },
                    onPaste = {
                        val clipboard =
                            context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = clipboard.primaryClip
                        if (clip != null && clip.itemCount > 0) {
                            val pasteText = clip.getItemAt(0).text?.toString().orEmpty()
                            if (pasteText.isNotEmpty()) {
                                engine.sendPaste(pasteText)
                            }
                        }
                    },
                    onClear = {
                        onAction(PodDetailUiAction.ClearTerminal)
                        terminalSelection = null
                    },
                )

                // Render TerminalCanvas & selection controls
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(GhosttyBg),
                ) {
                    val showPlaceholder = if (uiState.isTerminalActive) {
                        false
                    } else {
                        remember(snapshot) {
                            snapshot?.codepoints?.none { it != 0 && it != 32 } ?: true
                        }
                    }

                    if (uiState.isTerminalActive) {
                        TerminalKeyboardInput(
                            onInput = { keystrokes ->
                                if (modifiers.any && keystrokes.length == 1 && keystrokes != "\u007F") {
                                    // A character typed with CTRL or ALT armed releases the modifiers.
                                    engine.sendText(modifiers.apply(keystrokes[0]))
                                    modifiers = TerminalModifiers()
                                } else {
                                    engine.sendText(keystrokes)
                                }
                            },
                            focusRequester = focusRequester,
                            modifier = Modifier
                                .size(1.dp)
                                .alpha(0f),
                        )
                    }

                    if (showPlaceholder) {
                        TerminalDetachedPlaceholder(
                            isOnline = uiState.isOnline,
                            selectedContainer = uiState.selectedContainer,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        TerminalCanvas(
                            snapshot = snapshot,
                            selection = terminalSelection,
                            onSelectionChange = { terminalSelection = it },
                            onResize = { cols, rows, cellW, cellH, _, _ ->
                                engine.resize(cols, rows, cellW, cellH)
                            },
                            onScroll = { delta, x, y ->
                                engine.scroll(delta, x, y)
                            },
                            onTap = {
                                if (terminalSelection != null) {
                                    terminalSelection = null
                                } else if (isImeVisible) {
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                } else if (uiState.isTerminalActive) {
                                    focusRequester.requestFocus()
                                    keyboardController?.show()
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        // Accessory keys bar (Virtual keys for ESC, TAB, CTRL, ALT, UP, DOWN, etc.)
        Spacer(modifier = Modifier.height(6.dp))
        TerminalKeysBar(
            engine = engine,
            focusRequester = focusRequester,
            modifiers = modifiers,
            onModifiersChange = { modifiers = it },
        )
    }
}
