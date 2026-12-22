package com.example.healtapp

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.healtapp.data.network.offline.OfflineScope
import com.example.healtapp.data.preferences.TokenStorage
import com.example.healtapp.data.preferences.WeightHistoryStore
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.math.roundToInt

@RunWith(AndroidJUnit4::class)
class QaWeightHistorySeedTest {
    @Test
    fun seedWeightHistory() = runBlocking {
        val registry = InstrumentationRegistry.getInstrumentation()
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("Explicit QA weight seeding was not requested", args.getString("qaSeed") == "weight")

        val target = registry.targetContext
        check(BuildConfig.UI_AUDIT && target.packageName == "com.healthapp.android.debug.qa") {
            "Not the isolated QA build"
        }
        check(BuildConfig.BASE_URL == QA_ORIGIN) { "Unexpected QA build origin" }
        val owner = requireNotNull(args.getString("qaUserId")?.toIntOrNull()?.takeIf { it > 0 }) {
            "An independently verified QA owner ID is required"
        }
        check(args.getString("qaEnd") == QA_END) { "Unexpected QA end date" }
        val end = LocalDate.parse(QA_END)
        check(end.isBefore(LocalDate.now())) { "QA window must exclude the current day" }
        val base = (args.getString("qaBaseWeight") ?: "72.0").toFloatOrNull()
        require(base != null && base.isFinite() && base in 22f..348f) { "Invalid synthetic baseline" }

        val tokens = TokenStorage(target)
        val store = WeightHistoryStore(target, tokens)
        suspend fun checkSession() {
            check(tokens.offlineScope() == OfflineScope(QA_ORIGIN, owner) && tokens.getUserId() == owner) {
                "QA account or origin did not match"
            }
        }

        checkSession()
        val existing = store.loadEntries()
        val occupied = existing.mapTo(mutableSetOf()) { it.date }
        val offsets = listOf(29L, 24L, 20L, 16L, 12L, 8L, 4L, 0L)
        val changes = listOf(0.7f, 0.4f, 0.6f, 0.2f, 0.35f, 0.1f, 0.2f, 0f)
        val plan = offsets.zip(changes).map { (offset, delta) ->
            end.minusDays(offset) to ((base + delta) * 10).roundToInt() / 10f
        }
        val plannedDates = plan.mapTo(mutableSetOf()) { it.first.toString() }
        val priorDemo = existing.count { it.source == QA_SOURCE && it.date in plannedDates }
        val additions = plan.filterNot { it.first.toString() in occupied }
        check(priorDemo + additions.size in 6..8) { "Too many occupied dates for the QA series" }
        check(existing.size + additions.size <= 56) { "Seeding would evict existing history" }

        for ((date, value) in additions) {
            checkSession()
            val current = store.loadEntries()
            check(current.size < 56 && current.none { it.date == date.toString() }) {
                "History changed during QA seeding"
            }
            checkSession()
            store.append(value, date, source = QA_SOURCE)
        }

        checkSession()
        val actual = store.loadEntries()
        check(actual.containsAll(existing) && actual.size == existing.size + additions.size) {
            "Unexpected change to existing history"
        }
        check(additions.all { (date, value) ->
            actual.any { it.date == date.toString() && it.weightKg == value && it.source == QA_SOURCE }
        }) { "Expected QA entries not found" }
        registry.sendStatus(0, android.os.Bundle().apply {
            putString("stream", "QA weight dates verified: ${priorDemo + additions.size}; added this run: ${additions.size}\n")
        })
    }

    private companion object {
        const val QA_ORIGIN = "http://192.168.31.198:18005/"
        const val QA_END = "2026-12-21"
        const val QA_SOURCE = "qa_demo"
    }
}
