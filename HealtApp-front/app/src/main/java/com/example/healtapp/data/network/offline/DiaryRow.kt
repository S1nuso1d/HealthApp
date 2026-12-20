package com.example.healtapp.data.network.offline

import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName
import java.util.UUID

data class DiarySyncStatus(val pending: Int, val conflicts: Int)
data class DiaryConflict(val key: String, val diary: String, val id: Int, val code: Int)

internal fun retryDiary(code: Int) = code in setOf(401, 408, 425, 429) || code >= 500

internal data class DiaryChange(
    @SerializedName("body") val body: JsonObject?,
    @SerializedName("key") val key: String = UUID.randomUUID().toString(),
    @SerializedName("attempted") val attempted: Boolean = false,
)

/** One encrypted row contains the projection and its outbox. Null body means DELETE. */
internal data class DiaryRow(
    @SerializedName("serverId") val serverId: Int? = null,
    @SerializedName("revision") val revision: Int? = null,
    @SerializedName("value") val value: JsonObject? = null,
    @SerializedName("pending") val pending: List<DiaryChange> = emptyList(),
    @SerializedName("conflict") val conflict: Int? = null,
) {
    val ready get() = pending.isNotEmpty() && conflict == null

    fun stage(body: JsonObject?): DiaryRow? {
        check(conflict == null)
        // Never change a request that may have reached the server. Coalesce only its unsent tail.
        val frozen = pending.takeWhile { it.attempted }
        if (body == null && serverId == null && frozen.isEmpty()) return null
        return copy(value = body, pending = frozen + DiaryChange(body))
    }

    fun attempt(): DiaryRow {
        check(ready)
        return copy(pending = listOf(pending.first().copy(attempted = true)) + pending.drop(1))
    }

    fun acknowledge(key: String, response: JsonObject?): DiaryRow? {
        if (pending.firstOrNull()?.key != key) return this
        if (pending.first().body == null) return null
        val id = requireNotNull(response).get("id").asInt
        check(id > 0 && (serverId == null || id == serverId))
        val tail = pending.drop(1)
        return DiaryRow(
            id, response.get("revision")?.asInt,
            if (tail.isEmpty()) response else value, tail,
        )
    }

    fun reject(key: String, code: Int): DiaryRow =
        if (pending.firstOrNull()?.key == key) copy(conflict = code) else this
}
