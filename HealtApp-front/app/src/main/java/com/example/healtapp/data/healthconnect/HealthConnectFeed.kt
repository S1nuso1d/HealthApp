package com.example.healtapp.data.healthconnect

import com.example.healtapp.data.network.dto.dataimport.ImportBatchResponseDto
import com.example.healtapp.data.network.dto.dataimport.ImportChangeDto

internal data class FeedCursor(val token: String, val scanEnd: String? = null, val page: String? = null)
internal data class FeedPage(
    val next: FeedCursor,
    val more: Boolean,
    val changes: List<ImportChangeDto> = emptyList(),
)

internal fun ImportBatchResponseDto.acknowledges(count: Int) = applied == count && errors.isEmpty()

/** First take a changes token, then snapshot. The feed covers writes made during pagination. */
internal suspend fun drainFeed(
    saved: FeedCursor?,
    begin: suspend () -> FeedCursor,
    read: suspend (FeedCursor) -> FeedPage?,
    deliver: suspend (FeedPage) -> Unit,
    save: (FeedCursor) -> Unit,
) {
    var cursor = saved ?: begin().also(save)
    var recovered = false
    repeat(64) {
        val page = read(cursor)
        if (page == null) {
            check(!recovered)
            recovered = true
            cursor = begin().also(save)
        } else {
            check(!page.more || page.next != cursor)
            deliver(page)
            if (page.next != cursor) save(page.next)
            if (!page.more) return
            cursor = page.next
        }
    }
    throw java.io.IOException("Health Connect page limit")
}
