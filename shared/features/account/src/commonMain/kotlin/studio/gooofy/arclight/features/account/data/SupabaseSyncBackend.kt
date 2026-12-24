package studio.gooofy.arclight.features.account.data

import io.ktor.client.statement.bodyAsText
import io.supabase.SupabaseClient
import io.supabase.auth.auth
import io.supabase.functions.functions
import io.supabase.postgrest.from
import io.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import studio.gooofy.arclight.features.account.domain.SyncBackend
import studio.gooofy.arclight.features.account.domain.SyncRow
import studio.gooofy.arclight.features.account.domain.SyncUpload

class SupabaseSyncBackend(private val client: SupabaseClient) : SyncBackend {
    override suspend fun renewAccess(): Long {
        client.auth.awaitInitialization()
        return Json.decodeFromString<AccessDto>(client.functions(RENEW_ACCESS).bodyAsText()).paidUntil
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
        const val TABLE = "sync_items"
        const val UPDATED_AT = "updated_at"
        const val CONFLICT_COLUMNS = "account_id,collection,item_key"
    }
}
