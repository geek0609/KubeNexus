package dev.hridaya.kubenexus.domain.logcat

enum class LogLevel(val code: String, val priority: Int) {
    VERBOSE("V", 2),
    DEBUG("D", 3),
    INFO("I", 4),
    WARN("W", 5),
    ERROR("E", 6),
    FATAL("F", 7),
    UNKNOWN("?", 0),
    ;

    companion object {
        fun fromCode(code: String): LogLevel = when (code.trim().uppercase()) {
            "V" -> VERBOSE
            "D" -> DEBUG
            "I" -> INFO
            "W" -> WARN
            "E" -> ERROR
            "F", "A" -> FATAL
            else -> UNKNOWN
        }
    }
}

data class LogcatEntry(
    val id: Long,
    val timestamp: String,
    val pid: String,
    val tid: String,
    val level: LogLevel,
    val tag: String,
    val message: String,
    val raw: String,
)
