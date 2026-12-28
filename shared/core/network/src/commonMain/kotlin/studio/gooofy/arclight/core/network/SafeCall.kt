package studio.gooofy.arclight.core.network

import io.ktor.client.plugins.ResponseException
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLParserException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException

suspend fun <T> safeCall(block: suspend () -> T): T = try {
    withContext(Dispatchers.Default) { block() }
} catch (e: CancellationException) {
    throw e
} catch (e: AppException) {
    throw e
} catch (e: URLParserException) {
    throw AppException(AppError.InvalidAddress, e)
} catch (e: ResponseException) {
    throw AppException(e.response.status.toAppError(), e)
} catch (e: Exception) {
    throw AppException(if (e is IOException) AppError.Unreachable else AppError.Unexpected(e.message), e)
}

private fun HttpStatusCode.toAppError(): AppError = when (this) {
    HttpStatusCode.Unauthorized, HttpStatusCode.Forbidden -> AppError.Unauthorized
    else -> AppError.Server(value)
}
