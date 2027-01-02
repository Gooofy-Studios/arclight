package studio.gooofy.arclight.features.sources.domain

import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.model.SourceSession

sealed interface ServerSignIn {
    data class PickUser(val users: List<ServerUser>) : ServerSignIn
    data class Added(val server: SourceSession) : ServerSignIn
}

suspend fun ServerRepository.signIn(candidates: List<String>, kind: SourceKind, username: String, password: String): ServerSignIn {
    val server = locate(candidates, kind)
    checkNotAdded(server)
    if (username.isNotBlank()) return ServerSignIn.Added(addServer(server, username, password))
    return ServerSignIn.PickUser(publicUsers(server).ifEmpty { throw AppException(AppError.UsernameRequired) })
}
