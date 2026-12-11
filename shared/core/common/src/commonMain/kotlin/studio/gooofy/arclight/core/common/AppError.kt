package studio.gooofy.arclight.core.common

sealed interface AppError {
    data object Unreachable : AppError
    data object Unauthorized : AppError
    data class Server(val status: Int) : AppError
    data class Unexpected(val message: String?) : AppError
}

class AppException(val error: AppError, cause: Throwable? = null) : Exception(error.toString(), cause)
