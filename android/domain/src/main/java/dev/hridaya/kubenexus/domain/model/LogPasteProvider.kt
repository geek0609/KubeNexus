package dev.hridaya.kubenexus.domain.model

/** The upload protocol a paste server speaks. */
enum class PasteApi { DPASTE, PINNWAND, RUSTBIN, WASTEBIN }

/** A paste server logs can be uploaded to, without an account. Uploads ask for 7 days. */
data class LogPasteProvider(val host: String, val api: PasteApi) {

    companion object {
        val DEFAULT = LogPasteProvider("dpaste.org", PasteApi.DPASTE)

        private val HOST = Regex("""[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)+(:\d{1,5})?""")

        /** The server typed as [input], or null when it is not a host that can be used over HTTPS. */
        fun custom(input: String, api: PasteApi): LogPasteProvider? {
            val host = input.trim().removePrefix("https://").trimEnd('/').lowercase()
            return if (HOST.matches(host)) LogPasteProvider(host, api) else null
        }
    }
}

/**
 * The servers to choose from and the one in use. There is always at least one, and [selected]
 * is always one of them.
 */
data class LogPasteSettings(
    val providers: List<LogPasteProvider>,
    val selected: LogPasteProvider,
) {
    companion object {
        val DEFAULT = of(emptyList(), null)

        /** The settings for what was stored, whatever state it is in. */
        fun of(providers: List<LogPasteProvider>, selected: LogPasteProvider?): LogPasteSettings {
            val known = providers.distinct().ifEmpty { listOf(LogPasteProvider.DEFAULT) }
            return LogPasteSettings(known, selected?.takeIf { it in known } ?: known.first())
        }
    }
}
