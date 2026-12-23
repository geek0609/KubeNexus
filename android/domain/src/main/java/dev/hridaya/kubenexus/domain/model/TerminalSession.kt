package dev.hridaya.kubenexus.domain.model

interface TerminalSession {
    fun write(input: String)
    fun writeBytes(bytes: ByteArray)

    /**
     * Tells the remote TTY its window size in character cells. Sessions without a TTY
     * ignore it.
     */
    fun resize(columns: Int, rows: Int) = Unit

    fun close()
}

/** Receives the events of a [TerminalSession], from a native thread. [onDone] is always last. */
interface TerminalListener {
    fun onOutput(text: String)

    /** The container cannot run the command, for example because its image has no such shell. */
    fun onCommandNotFound()

    fun onError(message: String)

    fun onDone()
}
