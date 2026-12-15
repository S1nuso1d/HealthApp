package com.example.healtapp.core.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Шифрование строк, которые приложение хранит на устройстве.
 *
 * AES-256-GCM; ключ создаётся в Android Keystore и не покидает защищённое хранилище.
 * Формат: enc1: + Base64(IV(12 байт) + шифртекст).
 * Строки без префикса считаются legacy-значениями и читаются как есть.
 */
object SecureText {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "healthapp_local_data_v1"
    private const val PREFIX = "enc1:"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val TAG_BITS = 128
    private const val IV_BYTES = 12

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    /**
     * Строгое шифрование для хранилищ, потеря которых недопустима.
     * При недоступности Keystore выбрасывает исключение вместо записи открытого текста.
     */
    fun encryptStrict(plain: String): String {
        if (plain.isEmpty()) return plain
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return PREFIX + Base64.encodeToString(cipher.iv + body, Base64.NO_WRAP)
    }

    /**
     * Совместимость со старыми хранилищами: сохраняет прежнее поведение fallback.
     * Новые критичные хранилища должны использовать encryptStrict().
     */
    fun encrypt(plain: String): String {
        if (plain.isEmpty()) return plain
        return runCatching { encryptStrict(plain) }.getOrElse { plain }
    }

    /**
     * Строгое чтение: legacy plaintext возвращается без изменений,
     * но повреждённый ciphertext или недоступный ключ приводят к исключению.
     */
    fun decryptStrict(stored: String): String {
        if (!stored.startsWith(PREFIX)) return stored
        val raw = Base64.decode(stored.removePrefix(PREFIX), Base64.NO_WRAP)
        require(raw.size > IV_BYTES) { "Повреждённые зашифрованные данные" }
        val iv = raw.copyOfRange(0, IV_BYTES)
        val body = raw.copyOfRange(IV_BYTES, raw.size)
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
        }
        return String(cipher.doFinal(body), Charsets.UTF_8)
    }

    /** Совместимость со старыми потребителями, ожидающими пустую строку при ошибке. */
    fun decrypt(stored: String): String =
        runCatching { decryptStrict(stored) }.getOrDefault("")
}
