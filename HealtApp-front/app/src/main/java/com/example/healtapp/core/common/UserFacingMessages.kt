package com.example.healtapp.core.common

import com.google.gson.JsonParser
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Понятные формулировки для пользователя (сеть, HTTP, типовые сценарии).
 */
object UserFacingMessages {

    const val IRREVERSIBLE_ACCOUNT_DELETE =
        "Удаление необратимо: профиль, дневник и интеграции будут стёрты с сервера."
    const val PASSWORD_REQUIRED_TO_DELETE =
        "Для подтверждения введите текущий пароль от аккаунта."
    const val PASSWORD_REQUIRED_GENERIC =
        "Понадобится текущий пароль для подтверждения."
    const val DELETE_RECORD_WARNING =
        "Запись нельзя будет восстановить после удаления."
    const val FUTURE_DATE_NOT_ALLOWED =
        "Нельзя добавлять данные за будущие дни"

    fun fromThrowable(throwable: Throwable, fallback: String): String {
        return when (throwable) {
            is HttpException -> fromHttpCode(throwable.code(), extractHttpDetail(throwable))
            is UnknownHostException, is SocketTimeoutException ->
                "Нет связи с сервером. Проверьте интернет и адрес API в настройках."
            is IOException ->
                "Сетевая ошибка. Проверьте подключение и повторите попытку."
            else -> normalize(throwable.message?.trim().orEmpty().ifBlank { fallback })
        }
    }

    fun fromHttpCode(code: Int, raw: String? = null): String {
        val detail = raw?.trim()?.takeIf { it.isNotBlank() && !isGenericHttpStatusText(it) }
        return when (code) {
            400 -> detail?.let(::normalize)
                ?: "Не удалось выполнить запрос. Проверьте введённые данные."
            401 -> "Сессия истекла или недействительна. Выйдите и войдите снова."
            403 -> "Недостаточно прав для этого действия."
            404 -> "Не найдено на сервере. Обновите данные или войдите заново."
            408, 504 -> "Сервер не ответил вовремя. Попробуйте ещё раз."
            409 -> detail?.let(::normalize)
                ?: "Конфликт данных. Обновите экран и повторите."
            422 -> detail?.let(::normalize)
                ?: "Проверьте правильность заполнения полей."
            429 -> "Слишком много запросов. Подождите немного и повторите."
            in 500..599 -> "Сервер временно недоступен. Повторите позже."
            else -> detail?.let(::normalize) ?: "Ошибка запроса (код $code)."
        }
    }

    fun normalize(raw: String): String {
        val lower = raw.lowercase()
        return when {
            isGenericHttpStatusText(raw) ->
                "Не удалось выполнить запрос. Проверьте введённые данные."
            lower.contains("401") || lower.contains("unauthorized") ||
                lower.contains("недействительный") && lower.contains("токен") ->
                fromHttpCode(401)
            lower.contains("403") || lower.contains("forbidden") -> fromHttpCode(403)
            lower.contains("timeout") || lower.contains("timed out") ->
                "Превышено время ожидания. Проверьте сеть и повторите."
            lower.contains("unable to resolve host") || lower.contains("failed to connect") ->
                "Не удалось подключиться к серверу. Проверьте адрес API и Wi‑Fi."
            lower.contains("llm") && lower.contains("недоступ") ->
                "ИИ-сервис недоступен. Ответ будет по сохранённой аналитике."
            else -> raw
        }
    }

    /** Текст из тела ответа FastAPI (`detail`) или null. */
    fun extractHttpDetail(exception: HttpException): String? {
        val body = runCatching { exception.response()?.errorBody()?.string() }
            .getOrNull()
            .orEmpty()
            .trim()
        if (body.isNotEmpty()) {
            parseFastApiDetail(body)?.let { return it }
        }
        return exception.message()?.trim()?.takeIf { it.isNotBlank() }
    }

    fun parseFastApiDetail(body: String): String? {
        return runCatching {
            val root = JsonParser.parseString(body).asJsonObject
            val detail = root.get("detail") ?: return@runCatching null
            when {
                detail.isJsonPrimitive && detail.asJsonPrimitive.isString ->
                    detail.asString.trim().takeIf { it.isNotEmpty() }
                detail.isJsonArray -> {
                    detail.asJsonArray.mapNotNull { element ->
                        if (!element.isJsonObject) return@mapNotNull null
                        val obj = element.asJsonObject
                        obj.get("msg")?.takeIf { it.isJsonPrimitive }?.asString?.trim()
                            ?.takeIf { it.isNotEmpty() }
                            ?: obj.get("message")?.takeIf { it.isJsonPrimitive }?.asString?.trim()
                                ?.takeIf { it.isNotEmpty() }
                    }.joinToString("\n").takeIf { it.isNotBlank() }
                }
                else -> null
            }
        }.getOrNull()
    }

    private fun isGenericHttpStatusText(raw: String): Boolean {
        val lower = raw.lowercase().trim()
        return lower == "bad request" ||
            lower == "http 400 bad request" ||
            lower.matches(Regex("""http\s+\d{3}\s+.*""")) ||
            lower.matches(Regex("""\d{3}\s+bad request"""))
    }
}
