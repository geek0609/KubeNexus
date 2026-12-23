package dev.hridaya.kubenexus.data.nativebridge

import dev.hridaya.kubenexus.core.common.result.AppError

/**
 * The [AppError] for a failed native call. [reason] is the one the API server gave, or blank
 * when it gave none, as when the cluster was never reached.
 */
internal fun nativeError(reason: String, message: String, cause: Throwable): AppError =
    when (reason) {
        "NotFound" -> AppError.NotFound(message)
        "Conflict" -> AppError.Conflict(message)
        "Forbidden" -> AppError.Forbidden(message)
        else -> AppError.Unknown(message, cause)
    }
