package dev.hridaya.kubenexus.presentation.portforward



/** Lowest port Android apps may usefully bind without root privileges. */
private const val MIN_LOCAL_PORT = 1024

private const val MAX_PORT = 65535

private const val LOCAL_PORT_OFFSET = 2000

/**
 * Suggested local port: remote plus [LOCAL_PORT_OFFSET], skipping any already taken local
 * ports. Null when no free port remains from there up to the maximum.
 */
fun defaultLocalPort(remotePort: Int, takenPorts: Set<Int> = emptySet()): Int? =
    (remotePort + LOCAL_PORT_OFFSET).coerceIn(MIN_LOCAL_PORT, MAX_PORT)
        .let { start -> (start..MAX_PORT).firstOrNull { it !in takenPorts } }

/**
 * Validates a local port text field. Returns null when acceptable, otherwise a
 * user-facing message. [takenLocalPorts] holds ports already forwarded anywhere on
 * this device; binding the same local port twice can never succeed.
 */
fun validateLocalPort(rawInput: String, takenLocalPorts: Set<Int>): String? {
    val text = rawInput.trim()
    if (text.isEmpty()) return "Enter a local port"
    val port = text.toIntOrNull() ?: return "Port must be a whole number"
    return when {
        port < MIN_LOCAL_PORT || port > MAX_PORT ->
            "Port must be between $MIN_LOCAL_PORT and $MAX_PORT"

        port in takenLocalPorts -> "Port $port is already forwarded"

        else -> null
    }
}
