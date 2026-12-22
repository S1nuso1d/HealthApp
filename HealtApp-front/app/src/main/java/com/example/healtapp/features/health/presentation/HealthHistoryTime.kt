package com.example.healtapp.features.health.presentation

import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Imported HC timestamps are stored as UTC, including SQLite's offset-less response. */
internal fun healthHistoryInstant(raw: String, source: String, localZone: ZoneId = ZoneId.systemDefault()): Instant? =
    runCatching { OffsetDateTime.parse(raw).toInstant() }
        .recoverCatching {
            LocalDateTime.parse(raw).atZone(if (source == "health_connect") ZoneOffset.UTC else localZone).toInstant()
        }.getOrNull()
