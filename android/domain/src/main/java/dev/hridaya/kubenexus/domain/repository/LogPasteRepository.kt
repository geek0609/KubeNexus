package dev.hridaya.kubenexus.domain.repository

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.LogPasteProvider
import dev.hridaya.kubenexus.domain.model.LogPasteSettings
import kotlinx.coroutines.flow.Flow

/**
 * Third-party paste services. An upload names its provider, the one the user agreed to, and
 * never falls back to another.
 */
interface LogPasteRepository {

    val settings: Flow<LogPasteSettings>

    suspend fun save(settings: LogPasteSettings)

    /** Asks the server at [host] which protocol it speaks. Nothing but the request is sent. */
    suspend fun detect(host: String): Result<LogPasteProvider>

    /** Uploads [content] as given and returns the paste's public URL. */
    suspend fun upload(provider: LogPasteProvider, content: String): Result<String>
}
