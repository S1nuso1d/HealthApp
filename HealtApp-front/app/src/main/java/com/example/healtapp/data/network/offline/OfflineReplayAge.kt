package com.example.healtapp.data.network.offline

// Server receipts can be purged after 14 days. The two-day margin covers ordinary
// clock differences and the gap between the first online attempt and queuing.
private const val AUTOMATIC_REPLAY_WINDOW_MILLIS = 12L * 24L * 60L * 60L * 1_000L

internal fun requiresOfflineAgeReview(
    enqueuedAtMillis: Long?,
    alreadyHeld: Boolean,
    nowMillis: Long,
): Boolean = alreadyHeld || enqueuedAtMillis == null || enqueuedAtMillis <= 0 ||
    nowMillis < enqueuedAtMillis || nowMillis - enqueuedAtMillis >= AUTOMATIC_REPLAY_WINDOW_MILLIS
