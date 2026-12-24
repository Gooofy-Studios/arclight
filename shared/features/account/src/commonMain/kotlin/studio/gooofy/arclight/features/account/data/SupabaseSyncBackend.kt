package studio.gooofy.arclight.features.account.data

import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.supabase.SupabaseClient
import io.supabase.auth.auth
import io.supabase.exceptions.RestException
import io.supabase.functions.functions
import io.supabase.postgrest.from
import io.supabase.postgrest.query.Order
import io.supabase.realtime.PostgresAction
import io.supabase.realtime.RealtimeChannel
import io.supabase.realtime.channel
import io.supabase.realtime.postgresChangeFlow
import io.supabase.realtime.realtime
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import studio.gooofy.arclight.features.account.domain.AccountError
import studio.gooofy.arclight.features.account.domain.AccountException
import studio.gooofy.arclight.features.account.domain.SyncBackend
import studio.gooofy.arclight.features.account.domain.SyncRow
import studio.gooofy.arclight.features.account.domain.SyncUpload

class SupabaseSyncBackend(private val client: SupabaseClient) : SyncBackend {
    override suspend fun renewAccess(): Long = mapErrors {
        client.auth.awaitInitialization()
        try {
            Json.decodeFromString<AccessDto>(client.functions(RENEW_ACCESS).bodyAsText()).paidUntil
        } catch (e: RestException) {
            throw if (e.statusCode == HttpStatusCode.PaymentRequired.value) AccountException(AccountError.NeedsPro, e) else e
        }
    }

    override suspend fun pull(since: String?): List<SyncRow> {
        client.auth.awaitInitialization()
        return client.from(TABLE).select {
            if (since != null) filter { gt(UPDATED_AT, since) }
            order(UPDATED_AT, Order.ASCENDING)
        }.decodeList<RowDto>().map { SyncRow(it.collection, it.itemKey, it.payload, it.deleted, it.updatedAt) }
    }

    override suspend fun push(accountId: String, uploads: List<SyncUpload>) {
        client.auth.awaitInitialization()
        val rows = uploads.map { UploadDto(accountId, it.collection, it.itemKey, it.payload, it.deleted) }
        client.from(TABLE).upsert(rows) { onConflict = CONFLICT_COLUMNS }
    }

    override fun changes(accountId: String): Flow<Unit> = channelFlow {
        client.auth.awaitInitialization()
        val channel = client.channel(TABLE)
        val rows = channel.postgresChangeFlow<PostgresAction>(SCHEMA) {
            table = TABLE
            filter = "$ACCOUNT_ID=eq.$accountId"
        }
        try {
            coroutineScope {
                launch { rows.collect { send(Unit) } }
                launch { channel.status.filter { it == RealtimeChannel.Status.SUBSCRIBED }.collect { send(Unit) } }
                channel.subscribe()
            }
        } finally {
            withContext(NonCancellable) { client.realtime.removeChannel(channel) }
        }
    }

    @Serializable
    private data class AccessDto(@SerialName("paid_until") val paidUntil: Long)

    @Serializable
    private data class RowDto(
        val collection: String,
        @SerialName("item_key") val itemKey: String,
        val payload: String,
        val deleted: Boolean,
        @SerialName("updated_at") val updatedAt: String,
    )

    @Serializable
    private data class UploadDto(
        @SerialName("account_id") val accountId: String,
        val collection: String,
        @SerialName("item_key") val itemKey: String,
        val payload: String,
        val deleted: Boolean,
    )

    private companion object {
        const val RENEW_ACCESS = "renew-access"
        const val SCHEMA = "public"
        const val ACCOUNT_ID = "account_id"
        const val TABLE = "sync_items"
        const val UPDATED_AT = "updated_at"
        const val CONFLICT_COLUMNS = "account_id,collection,item_key"
    }
}
