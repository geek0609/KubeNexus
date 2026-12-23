package dev.hridaya.kubenexus.presentation.pods.detail

import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.pods.ContainerRef
import dev.hridaya.kubenexus.domain.pods.StartExecSessionUseCase
import dev.hridaya.kubenexus.domain.pods.TerminalListener
import dev.hridaya.kubenexus.domain.pods.TerminalSession
import dev.hridaya.kubenexus.presentation.pods.components.terminal.GhosttyTerminalEngine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Owns the interactive shell of a pod's detail screen: picks a shell the container can run,
 * wires the exec session to the terminal engine and reports progress through [state].
 */
internal class PodTerminalController(
    private val scope: CoroutineScope,
    private val dispatcherProvider: DispatcherProvider,
    private val engine: GhosttyTerminalEngine,
    private val startExecSession: StartExecSessionUseCase,
    private val state: MutableStateFlow<PodDetailUiState>,
    private val namespace: String,
    private val podName: String,
) {
    private var terminalJob: Job? = null

    /**
     * Incremented for every attach attempt and on stop. Session callbacks arrive on native
     * threads, possibly after a newer attempt began, and only act if their attempt is current.
     */
    @Volatile
    private var terminalAttempt = 0

    fun start(clusterId: String?, preferredShell: String? = null) {
        stop()
        val cid = clusterId ?: return
        val container =
            state.value.run { selectedContainer ?: podDetails?.containers?.firstOrNull()?.name }
        if (container == null) {
            showNotice("The pod's containers haven't loaded yet.")
            return
        }

        state.update {
            it.copy(
                isTerminalActive = true,
                activeShellCommand = preferredShell ?: "bash"
            )
        }
        showNotice("Attaching to container '$container'...")

        terminalJob = scope.launch(dispatcherProvider.main) {
            val shells = (listOfNotNull(preferredShell) + DEFAULT_SHELLS).distinct()
            for ((index, shell) in shells.withIndex()) {
                if (runShell(cid, container, shell)) return@launch
                shells.getOrNull(index + 1)?.let { next ->
                    showNotice("$shell is not available, trying $next...")
                }
            }
            state.update { it.copy(isTerminalActive = false) }
            showNotice("No shell found in container '$container' (tried ${shells.joinToString()}).")
        }
    }

    fun stop(notice: String? = "Terminal disconnected") {
        val wasActive = state.value.isTerminalActive
        terminalJob?.cancel()
        terminalJob = null
        terminalAttempt++
        engine.detachSession()
        state.update { it.copy(isTerminalActive = false) }
        if (wasActive && notice != null) showNotice(notice)
    }

    /**
     * Runs [command] as the terminal's shell until it ends. Returns false if the container has no
     * such shell, which a slow connection reports only after the terminal was opened.
     */
    private suspend fun runShell(
        clusterId: String,
        container: String,
        command: String,
    ): Boolean {
        val attempt = ++terminalAttempt
        // Why the shell ended, or null if it does not exist. Completed from native callback threads.
        val ended = CompletableDeferred<String?>()
        // Held until the probe passes, so a failed shell's error never reaches the grid.
        val probeOutput = StringBuilder()
        var live = false

        val sessionResult = startExecSession(
            clusterId = clusterId,
            container = ContainerRef(namespace, podName, container),
            command = command,
            listener = object : TerminalListener {
                override fun onOutput(text: String) {
                    if (attempt != terminalAttempt) return
                    synchronized(probeOutput) {
                        if (live) engine.feedRemoteOutput(text) else probeOutput.append(text)
                    }
                }

                override fun onCommandNotFound() {
                    ended.complete(null)
                }

                override fun onError(message: String) {
                    ended.complete("Shell error: $message")
                }

                override fun onDone() {
                    ended.complete("Session closed")
                }
            },
        )

        val session = when (sessionResult) {
            is Result.Success -> sessionResult.data
            is Result.Error -> {
                showNotice("Failed to start $command: ${sessionResult.error.message}")
                return false
            }
        }

        try {
            // A missing shell is mostly reported by the runtime just after the stream opens.
            val missing = withTimeoutOrNull(SHELL_PROBE_MS) { ended.await() == null } == true
            if (missing) return false

            engine.attachSession(session)
            synchronized(probeOutput) {
                live = true
                if (probeOutput.isNotEmpty()) engine.feedRemoteOutput(probeOutput.toString())
            }
            state.update {
                it.copy(isTerminalActive = true, activeShellCommand = command.substringAfterLast('/'))
            }

            val notice = ended.await()
            engine.detachSession()
            if (notice == null) return false
            state.update { it.copy(isTerminalActive = false) }
            showNotice(notice)
            return true
        } finally {
            closeQuietly(session)
        }
    }

    /**
     * Shows a status line in the terminal itself, dimmed like a shell's own notices, and
     * keeps it in the UI state for the header.
     */
    private fun showNotice(message: String) {
        engine.feedRemoteOutput("\r\n\u001B[2m[$message]\u001B[0m\r\n")
        state.update { it.copy(terminalNotice = message) }
    }

    private fun closeQuietly(session: TerminalSession) {
        try {
            session.close()
        } catch (_: Exception) {
            // Already closed on the remote side.
        }
    }

    private companion object {
        /** Shells tried in order when the user does not pick one. */
        val DEFAULT_SHELLS = listOf("/bin/bash", "/bin/sh", "/busybox/sh")

        /** How long to wait for the runtime to report that a shell does not exist. */
        const val SHELL_PROBE_MS = 500L
    }
}
