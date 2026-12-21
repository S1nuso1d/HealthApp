package com.example.healtapp.data.repository

import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import retrofit2.Response

internal suspend fun <T> historyPages(
    id: (T) -> Int,
    owner: (T) -> Int,
    fetch: suspend (Int, Int) -> Response<List<T>>,
): Result<List<T>> = try {
    val rows = linkedMapOf<Int, T>()
    var offset = 0
    var user: Int? = null
    while (true) {
        val response = fetch(1000, offset)
        if (!response.isSuccessful) throw HttpException(response)
        val page = checkNotNull(response.body()) { "Нет ответа при загрузке истории" }
        val before = rows.size
        for (item in page) {
            if (user == null) user = owner(item)
            check(owner(item) == user) { "Аккаунт изменился. Обновите историю." }
            rows.putIfAbsent(id(item), item)
        }
        if (!response.headers()["X-Has-More"].equals("true", ignoreCase = true)) break
        check(rows.size > before) { "История изменилась. Повторите загрузку." }
        offset += page.size
    }
    Result.success(rows.values.toList())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Exception) {
    Result.failure(error)
}
