package dev.hridaya.kubenexus.domain.testing

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.LogPasteProvider
import dev.hridaya.kubenexus.domain.model.LogPasteSettings
import dev.hridaya.kubenexus.domain.repository.LogPasteRepository
import kotlinx.coroutines.flow.MutableStateFlow

/** Accepts every upload and keeps the last one. */
class FakeLogPasteRepository : LogPasteRepository {
    override val settings = MutableStateFlow(LogPasteSettings.DEFAULT)

    /** The text the service was sent. */
    var uploaded: String? = null

    override suspend fun save(settings: LogPasteSettings) {
        this.settings.value = settings
    }

    override suspend fun detect(host: String): Result<LogPasteProvider> = error("Not used")

    override suspend fun upload(provider: LogPasteProvider, content: String): Result<String> {
        uploaded = content
        return Result.Success(LINK)
    }

    companion object {
        const val LINK = "https://paste.test/1"
    }
}
