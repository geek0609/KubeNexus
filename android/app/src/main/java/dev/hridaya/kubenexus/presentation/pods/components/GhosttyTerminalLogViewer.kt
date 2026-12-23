package dev.hridaya.kubenexus.presentation.pods.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.domain.model.LogPasteProvider
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.components.LogUploadConfirmDialog
import dev.hridaya.kubenexus.presentation.common.share.LogExportHelper
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun GhosttyTerminalLogViewer(
    logs: List<String>,
    isStreaming: Boolean,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    firstLineNumber: Int = 1,
    pasteProvider: LogPasteProvider? = null,
    onUploadLogs: (LogPasteProvider, String) -> Unit = { _, _ -> },
    isFetching: Boolean = false,
    isConnected: Boolean = true,
    onFetch: () -> Unit = {},
    onFetchAll: () -> Unit = {},
    onToggleStream: () -> Unit = {},
) {
    var searchQuery by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var wrapLines by remember { mutableStateOf(true) }
    var autoScrollEnabled by remember { mutableStateOf(true) }
    // What is being confirmed, frozen so that later lines are not sent unseen.
    var pendingUpload by remember { mutableStateOf<Pair<LogPasteProvider, String>?>(null) }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val messenger = LocalAppMessenger.current

    var appliedQuery by remember { mutableStateOf("") }
    LaunchedEffect(searchQuery) {
        if (searchQuery.isNotBlank()) delay(SEARCH_DEBOUNCE_MS)
        appliedQuery = searchQuery
    }
    val matchingIndices by produceState<List<Int>?>(null, logs, appliedQuery) {
        value = if (appliedQuery.isBlank()) {
            null
        } else {
            withContext(Dispatchers.Default) {
                logs.indices.filter { logs[it].contains(appliedQuery, ignoreCase = true) }
            }
        }
    }
    val filteredLogs = VisibleLogLines(logs, matchingIndices, firstLineNumber)

    // Content-aware bottom detection
    val isAtBottom by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visibleItems = layoutInfo.visibleItemsInfo
            if (visibleItems.isEmpty() || layoutInfo.totalItemsCount == 0) {
                true
            } else {
                val lastVisibleItem = visibleItems.last()
                lastVisibleItem.index >= layoutInfo.totalItemsCount - 1
            }
        }
    }

    // Decided when a scroll ends: scrolled away from the bottom pauses following, scrolled
    // back to it resumes. Checking when a scroll starts pulled the user back on the next line.
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .filter { inProgress -> !inProgress }
            .collect { autoScrollEnabled = isAtBottom }
    }

    // Re-enable auto-scroll and jump to latest when streaming starts or logs are freshly fetched
    var previousLogsRef by remember { mutableStateOf<List<String>?>(null) }
    var wasStreaming by remember { mutableStateOf(false) }
    LaunchedEffect(logs, isStreaming) {
        val resume = resumesFollowing(
            wasStreaming = wasStreaming,
            isStreaming = isStreaming,
            logsChanged = previousLogsRef !== logs,
        )
        previousLogsRef = logs
        wasStreaming = isStreaming
        if (resume) {
            autoScrollEnabled = true
            if (filteredLogs.isNotEmpty()) {
                listState.scrollToItem(filteredLogs.size - 1)
            }
        }
    }

    // Follow the tail when new logs arrive while auto-scroll is enabled. The last line is part
    // of the key because the count stops changing once the log view reaches its line cap.
    LaunchedEffect(filteredLogs.size, filteredLogs.lastOrNull(), autoScrollEnabled) {
        if (autoScrollEnabled && filteredLogs.isNotEmpty()) {
            listState.scrollToItem(filteredLogs.size - 1)
        }
    }

    pendingUpload?.let { (provider, text) ->
        LogUploadConfirmDialog(
            provider = provider,
            onDismiss = { pendingUpload = null },
            onConfirm = {
                pendingUpload = null
                onUploadLogs(provider, text)
            },
        )
    }

    Surface(
        color = TerminalBg,
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxSize()
            // Someone watching a live stream is not touching the screen.
            .then(if (isStreaming) Modifier.keepScreenOn() else Modifier)
            .border(1.dp, TerminalBorder, MaterialTheme.shapes.large)
            .clip(MaterialTheme.shapes.large),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LogViewerHeaderBar(
                isStreaming = isStreaming,
                visibleCount = filteredLogs.size,
                isConnected = isConnected,
            )

            if (showSearch) {
                LogSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                if (filteredLogs.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (isStreaming) "Waiting for container logs" else "No log output available",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                            color = TerminalGutter,
                        )
                    }
                } else {
                    LogLinesList(
                        lines = filteredLogs,
                        wrapLines = wrapLines,
                        highlightQuery = appliedQuery,
                        listState = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = TOOLBAR_CLEARANCE),
                    )
                }

                LogToolbar(
                    isStreaming = isStreaming,
                    isFetching = isFetching,
                    isConnected = isConnected,
                    showSearch = showSearch,
                    wrapLines = wrapLines,
                    onToggleStream = onToggleStream,
                    onFetch = onFetch,
                    onFetchAll = onFetchAll,
                    onToggleSearch = { showSearch = !showSearch },
                    onToggleWrap = { wrapLines = !wrapLines },
                    onCopyAll = {
                        val textToCopy = logs.joinToString("\n")
                        LogExportHelper.copyToClipboard(context, textToCopy, "Pod Logs")
                    },
                    onExportFile = {
                        val snapshot = logs
                        scope.launch {
                            val text =
                                withContext(Dispatchers.Default) { snapshot.joinToString("\n") }
                            LogExportHelper.shareAsFile(
                                context,
                                messenger,
                                text,
                                "${title ?: "pod"}.log"
                            )
                        }
                    },
                    onExportPastebin = {
                        if (logs.isEmpty()) {
                            messenger.show("No logs to export")
                        } else {
                            pendingUpload = pasteProvider?.let { it to logs.joinToString("\n") }
                        }
                    },
                    onClearLogs = onClearLogs,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp),
                )

                // Down arrow button to jump straight to latest log line
                ScrollToBottomFab(
                    visible = (!isAtBottom || !autoScrollEnabled) && filteredLogs.isNotEmpty(),
                    onClick = {
                        autoScrollEnabled = true
                        scope.launch {
                            listState.animateScrollToItem(filteredLogs.size - 1)
                        }
                    },
                )
            }
        }
    }
}

/** Following resumes when a stream starts or the logs are replaced, never on a streamed line. */
internal fun resumesFollowing(
    wasStreaming: Boolean,
    isStreaming: Boolean,
    logsChanged: Boolean
): Boolean =
    if (isStreaming) !wasStreaming else logsChanged && !wasStreaming

@Composable
private fun BoxScope.ScrollToBottomFab(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
                scaleIn(MaterialTheme.motionScheme.fastSpatialSpec()),
        exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                scaleOut(MaterialTheme.motionScheme.fastSpatialSpec()),
        modifier = modifier
            .align(Alignment.BottomEnd)
            .padding(end = 12.dp, bottom = TOOLBAR_CLEARANCE),
    ) {
        SmallFloatingActionButton(
            onClick = onClick,
            containerColor = TerminalFabBg,
            contentColor = TerminalText,
            shape = MaterialTheme.shapes.full,
        ) {
            Icon(
                imageVector = AppIcons.Outlined.ArrowDownward,
                contentDescription = "Go to latest log",
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun GhosttyTerminalLogViewerPreview() {
    KubeNexusTheme {
        GhosttyTerminalLogViewer(
            logs = listOf(
                "2026-08-19T10:00:00.123456Z [info] Starting server on port 8080",
                "2026-08-19T10:00:01.234567Z [debug] Loaded configuration module",
                "2026-08-19T10:00:02.345678Z [info] Ready to accept incoming connections",
            ),
            isStreaming = true,
            onClearLogs = {},
            title = "nginx-app",
        )
    }
}

private const val SEARCH_DEBOUNCE_MS = 150L
private val TOOLBAR_CLEARANCE = 80.dp
