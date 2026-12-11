package studio.gooofy.arclight.ui

import studio.gooofy.arclight.core.common.AppError

fun AppError.message(): String = when (this) {
    AppError.Unreachable -> "Can't reach the server. Check the address and that you're on the same network."
    AppError.Unauthorized -> "The server rejected the username or password."
    is AppError.Server -> "The server returned an error ($status)."
    is AppError.Unexpected -> message ?: "Something went wrong."
}
