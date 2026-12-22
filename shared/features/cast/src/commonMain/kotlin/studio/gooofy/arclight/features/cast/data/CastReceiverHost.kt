package studio.gooofy.arclight.features.cast.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.core.player.TrackSelection
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.features.cast.domain.AdvertisedDevice
import studio.gooofy.arclight.features.cast.domain.CastChannel
import studio.gooofy.arclight.features.cast.domain.CastInvitation
import studio.gooofy.arclight.features.cast.domain.CastMessage
import studio.gooofy.arclight.features.cast.domain.CastRemote
import studio.gooofy.arclight.features.cast.domain.CastServer
import studio.gooofy.arclight.features.cast.domain.CastTransport
import studio.gooofy.arclight.features.cast.domain.NearbyNetwork
import kotlin.coroutines.CoroutineContext

data class CastRequest(val sourceId: String, val itemId: String, val start: PlaybackStart)

data class CastSignIn(val id: Long, val senderName: String, val userName: String, val serverName: String, val needsPassword: Boolean, val usesPin: Boolean = false)

class CastReceiverHost internal constructor(
    private val transport: CastTransport,
    private val network: NearbyNetwork,
    private val sessions: SessionStore,
    private val client: ClientInfo,
    private val accounts: CastAccounts,
    context: CoroutineContext = Dispatchers.Main,
) : CastRemote {
    private val scope = CoroutineScope(SupervisorJob() + context)
    private val _requests = MutableSharedFlow<CastRequest>(extraBufferCapacity = BUFFER)
    private val _commands = MutableSharedFlow<CastMessage>(extraBufferCapacity = BUFFER)
    private val _invitation = MutableStateFlow<CastInvitation?>(null)
    private val _signIn = MutableStateFlow<CastSignIn?>(null)
    private var server: CastServer? = null
    private var advertisement: AutoCloseable? = null
    private var controller: CastChannel? = null
    private var invited: PendingCast? = null
    private var signingIn: PendingCast? = null
    private var asked = 0L

    val requests: SharedFlow<CastRequest> = _requests.asSharedFlow()

    val signIn: StateFlow<CastSignIn?> = _signIn.asStateFlow()

    override val commands: Flow<CastMessage> = _commands.asSharedFlow()

    override val invitation: StateFlow<CastInvitation?> = _invitation.asStateFlow()

    private val isPlayerOpen: Boolean get() = _invitation.subscriptionCount.value > 0

    fun start() {
        scope.launch {
            if (server != null) return@launch
            val started = transport.serve(scope, ::handle)
            server = started
            advertisement = network.advertise(AdvertisedDevice(sessions.deviceId, client.deviceName, started.port))
        }
    }

    fun stop() {
        scope.launch {
            advertisement?.close()
            advertisement = null
            server?.close()
            server = null
        }
    }

    override fun report(message: CastMessage) {
        val channel = controller ?: return
        scope.launch { channel.send(message) }
    }

    override fun accept(invitation: CastInvitation) {
        val accepted = invited?.takeIf { it.id == invitation.id } ?: return
        clearInvitation()
        scope.launch { proceed(accepted) }
    }

    override fun decline(invitation: CastInvitation) {
        val declined = invited?.takeIf { it.id == invitation.id } ?: return
        clearInvitation()
        scope.launch { turnDown(declined.channel, CastMessage.Declined) }
    }

    suspend fun signIn(request: CastSignIn, password: String): Boolean {
        val cast = signingIn?.takeIf { it.id == request.id } ?: return false
        val server = (cast.access as? CastAccess.NeedsSignIn)?.server ?: return false
        val sourceId = try {
            accounts.signIn(server, request.userName, password)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return false
        }
        clearSignIn()
        startCast(cast.channel, cast.request(sourceId, savesHistory = true))
        return true
    }

    fun cancelSignIn(request: CastSignIn) {
        val cancelled = signingIn?.takeIf { it.id == request.id } ?: return
        clearSignIn()
        scope.launch { turnDown(cancelled.channel, CastMessage.SignInCancelled) }
    }

    private suspend fun handle(channel: CastChannel) {
        channel.messages.collect { message ->
            when {
                message is CastMessage.Play -> received(channel, message)
                channel == controller -> _commands.emit(message)
            }
        }
        if (channel == controller) controller = null
        if (invited?.channel == channel) clearInvitation()
        if (signingIn?.channel == channel) clearSignIn()
    }

    private suspend fun received(channel: CastChannel, play: CastMessage.Play) {
        when (val access = accounts.access(play)) {
            CastAccess.UnknownServer -> channel.send(CastMessage.Unavailable)
            is CastAccess.Differs -> channel.send(CastMessage.AccountDiffers(access.userName))
            else -> {
                val cast = PendingCast(++asked, channel, play, access)
                if (channel == controller || !isPlayerOpen) proceed(cast) else invite(cast)
            }
        }
    }

    private suspend fun invite(cast: PendingCast) {
        invited?.let { replaced ->
            clearInvitation()
            turnDown(replaced.channel, CastMessage.Declined)
        }
        invited = cast
        _invitation.value = CastInvitation(cast.id, cast.play.senderName, cast.play.title)
    }

    private suspend fun proceed(cast: PendingCast) {
        when (val access = cast.access) {
            is CastAccess.Granted -> startCast(cast.channel, cast.request(access.sourceId, access.savesHistory))
            is CastAccess.NeedsSignIn -> askToSignIn(cast, access.server)
            else -> Unit
        }
    }

    private suspend fun askToSignIn(cast: PendingCast, server: SourceSession) {
        signingIn?.let { replaced ->
            clearSignIn()
            turnDown(replaced.channel, CastMessage.SignInCancelled)
        }
        signingIn = cast
        val user = accounts.user(server, cast.play.userId)
        _signIn.value = CastSignIn(cast.id, cast.play.senderName, user?.name ?: cast.play.userName, server.name, user?.hasPassword ?: true, user?.usesPin ?: false)
    }

    private fun clearInvitation() {
        invited = null
        _invitation.value = null
    }

    private fun clearSignIn() {
        signingIn = null
        _signIn.value = null
    }

    private suspend fun turnDown(channel: CastChannel, reply: CastMessage) {
        channel.send(reply)
        channel.close()
    }

    private suspend fun startCast(channel: CastChannel, request: CastRequest) {
        controller?.takeIf { it != channel }?.close()
        controller = channel
        _requests.emit(request)
    }
}

private class PendingCast(val id: Long, val channel: CastChannel, val play: CastMessage.Play, val access: CastAccess) {
    fun request(sourceId: SourceId, savesHistory: Boolean) = CastRequest(
        sourceId = sourceId.value,
        itemId = play.itemId,
        start = PlaybackStart(
            selection = play.versionId?.let { TrackSelection(VersionId(it), play.audioStreamIndex, play.subtitleStreamIndex) },
            playlistId = play.playlistId?.let(::ItemId),
            positionSeconds = play.positionSeconds,
            isCast = true,
            savesHistory = savesHistory,
        ),
    )
}

private const val BUFFER = 16
