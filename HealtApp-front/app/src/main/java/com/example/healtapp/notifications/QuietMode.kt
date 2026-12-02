package com.example.healtapp.notifications

import android.content.Context
import java.time.LocalDate

/**
 * «Тихий день»: когда пользователь отметил, что болеет, обычные напоминания (вода, еда, сон, цели)
 * на этот день не показываются. Напоминания о лекарствах и социальные уведомления не затрагиваются:
 * пропуск таблетки из-за «тихого режима» был бы опасен.
 */
object QuietMode {
    private const val PREFS = "quiet_mode"
    private const val KEY_DAY = "quiet_day"

    fun setForToday(context: Context, quiet: Boolean) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (quiet) {
            prefs.edit().putString(KEY_DAY, LocalDate.now().toString()).apply()
        } else {
            prefs.edit().remove(KEY_DAY).apply()
        }
    }

    fun isQuietToday(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_DAY, null) == LocalDate.now().toString()

    /** Каналы, которые «тихий день» никогда не заглушает. */
    fun isExempt(channelId: String): Boolean =
        channelId == HealthNotificationChannels.PILLS || channelId == HealthNotificationChannels.SOCIAL
}
