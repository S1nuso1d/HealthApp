package com.example.healtapp.features.profile.presentation

import com.example.healtapp.data.network.isOfflineLike
import java.io.IOException
import retrofit2.HttpException

internal data class ProfileSaveRecovery(val message: String, val canRetry: Boolean)

internal fun profileSaveRecovery(error: Throwable): ProfileSaveRecovery = when {
    error is HttpException -> profileSaveRecoveryForStatus(error.code())
    error.isOfflineLike() || error is IOException -> ProfileSaveRecovery(
        "Нет связи с сервером. Проверьте подключение и повторите. Введённые данные остались в форме.",
        canRetry = true,
    )
    else -> ProfileSaveRecovery(
        "Не удалось подтвердить сохранение. Введённые данные остались в форме; попробуйте ещё раз.",
        canRetry = true,
    )
}

internal fun profileSaveRecoveryForStatus(code: Int): ProfileSaveRecovery = when (code) {
    400, 409, 422 -> ProfileSaveRecovery("Проверьте введённые данные и сохраните снова.", false)
    401 -> ProfileSaveRecovery("Сессия истекла. Для сохранения нужно снова войти в аккаунт.", false)
    403 -> ProfileSaveRecovery("У этой сессии нет доступа к сохранению. Проверьте аккаунт и повторите вход.", false)
    408, 429, in 500..599 -> ProfileSaveRecovery(
        "Сервер не подтвердил сохранение. Введённые данные остались в форме; повторите чуть позже.",
        true,
    )
    else -> ProfileSaveRecovery("Сохранение не подтверждено. Введённые данные остались в форме.", true)
}
