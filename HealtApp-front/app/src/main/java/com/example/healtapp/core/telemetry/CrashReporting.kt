package com.example.healtapp.core.telemetry

import android.content.Context
import com.example.healtapp.BuildConfig
import io.sentry.SentryEvent
import io.sentry.SentryLevel
import io.sentry.SentryOptions
import io.sentry.android.core.SentryAndroid

/** Инициализация Crash/Error reporting. Без DSN — no-op (локальная разработка). */
object CrashReporting {
    fun init(context: Context) {
        val dsn = BuildConfig.SENTRY_DSN.trim()
        if (dsn.isEmpty()) return
        SentryAndroid.init(context) { options ->
            options.dsn = dsn
            options.environment = if (BuildConfig.DEBUG) "debug" else "production"
            options.release = "com.healthapp.android@${BuildConfig.VERSION_NAME}+${BuildConfig.VERSION_CODE}"
            options.isEnableAutoSessionTracking = true
            options.setDiagnosticLevel(SentryLevel.ERROR)
            options.isSendDefaultPii = false
            options.beforeSend = SentryOptions.BeforeSendCallback { event, _ -> scrub(event) }
        }
    }

    private val EMAIL = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val BEARER = Regex("Bearer\\s+[A-Za-z0-9._~+/=-]+", RegexOption.IGNORE_CASE)
    private val SECRET_PAIR = Regex(
        "(password|passwd|token|secret|code|пароль|код)(\\s*[:=]\\s*)\\S+",
        RegexOption.IGNORE_CASE,
    )

    /** Маскирует email, токены и коды: в отчёты о сбоях не должны попадать данные пользователя. */
    internal fun redact(text: String?): String? = text
        ?.replace(BEARER, "Bearer [token]")
        ?.replace(SECRET_PAIR) { "${it.groupValues[1]}${it.groupValues[2]}[hidden]" }
        ?.replace(EMAIL, "[email]")

    private fun scrub(event: SentryEvent): SentryEvent {
        event.user = null
        event.request = null
        event.message?.let { m ->
            m.message = redact(m.message)
            m.formatted = redact(m.formatted)
        }
        event.exceptions?.forEach { ex -> ex.value = redact(ex.value) }
        event.breadcrumbs?.forEach { b -> b.message = redact(b.message) }
        return event
    }
}
