package studio.gooofy.arclight.core.common

sealed interface AppError {
    data object InvalidAddress : AppError
    data object Unreachable : AppError
    data object Unauthorized : AppError
    data object UsernameRequired : AppError
    data object AlreadyAdded : AppError
    data object SignedOut : AppError
    data class Server(val status: Int) : AppError
    data class Unexpected(val message: String?) : AppError

    val userMessage: String
        get() = when (this) {
            InvalidAddress -> "That doesn't look like a server address. Try something like 192.168.1.10:8096."
            Unreachable -> "Can't reach the server. Check the address and that you're on the same network."
            Unauthorized -> "The server rejected the username or password."
            UsernameRequired -> "This server doesn't list its users. Enter your username."
            AlreadyAdded -> "This server is already added. To change its address or user, open it in Servers."
            SignedOut -> "You're no longer signed in to this server. Go back and open the title again."
            is Server -> "The server returned an error ($status)."
            is Unexpected -> message ?: "Something went wrong."
        }
}

class AppException(val error: AppError, cause: Throwable? = null) : Exception(error.toString(), cause)
