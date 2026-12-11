package studio.gooofy.arclight.core.network

import io.ktor.client.plugins.ResponseException
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException

suspend fun <T> safeCall(block: suspend () -> T): T = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: AppException) {
    throw e
} catch (e: ResponseException) {
    throw AppException(e.response.status.toAppError(), e)
} catch (e: Exception) {
    throw AppException(if (e.isNetworkFailure()) AppError.Unreachable else AppError.Unexpected(e.message), e)
}

private fun HttpStatusCode.toAppError(): AppError = when (this) {
    HttpStatusCode.Unauthorized, HttpStatusCode.Forbidden -> AppError.Unauthorized
    else -> AppError.Server(value)
}

private fun Exception.isNetworkFailure(): Boolean =
    this::class.simpleName.orEmpty().let { name -> listOf("IOException", "Timeout", "Darwin", "UnknownHost", "Connect").any(name::contains) }
