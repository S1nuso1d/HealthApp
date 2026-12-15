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
 * Шифрование строк, которые приложение хранит на устройстве (токены входа, кэш профиля,
 * история ИИ-чата, очередь отправки, веса и т. д.).
 *
 * AES-256-GCM; ключ создаётся в Android Keystore и не покидает защищённое хранилище: даже
 * если скопировать файлы приложения (рут, резервная копия, потерянный телефон), без этого
 * ключа прочитать их нельзя.
 *
 * Формат: `enc1:` + Base64(IV(12 байт) + шифртекст). Строки без префикса считаются старыми
 * (до включения шифрования) и читаются как есть, а при следующей записи сохраняются уже
 * зашифрованными: данные при обновлении не теряются.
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

    fun encrypt(plain: String): String {
        if (plain.isEmpty()) return plain
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
            val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            PREFIX + Base64.encodeToString(cipher.iv + body, Base64.NO_WRAP)
        } catch (_: Exception) {
            // Keystore бывает недоступен на отдельных прошивках. Лучше сохранить данные как есть,
            // чем потерять токен входа или очередь записей: при следующей удачной записи они зашифруются.
            plain
        }
    }

    /**
     * Строгое шифрование для хранилищ, где запись в открытом виде недопустима.
     * В отличие от encrypt(), ошибка Keystore не приводит к сохранению plaintext.
     */
    fun encryptStrict(plain: String): String {
        if (plain.isEmpty()) return plain
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return PREFIX + Base64.encodeToString(cipher.iv + body, Base64.NO_WRAP)
    }

    /**
     * Строгое чтение: старые plaintext-значения поддерживаются для миграции,
     * но повреждённый ciphertext или недоступный ключ приводят к ошибке.
     */
    fun decryptStrict(stored: String): String {
        if (!stored.startsWith(PREFIX)) return stored
        try {
            val raw = Base64.decode(stored.removePrefix(PREFIX), Base64.NO_WRAP)
            require(raw.size > IV_BYTES) { "Зашифрованная запись повреждена" }
            val iv = raw.copyOfRange(0, IV_BYTES)
            val body = raw.copyOfRange(IV_BYTES, raw.size)
            val cipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
            }
            return String(cipher.doFinal(body), Charsets.UTF_8)
        } catch (error: Exception) {
            throw IllegalStateException("Не удалось безопасно расшифровать локальные данные", error)
        }
    }

    /** Расшифровывает строку. Старые (нешифрованные) значения возвращает без изменений. */
    fun decrypt(stored: String): String {
        if (!stored.startsWith(PREFIX)) return stored
        return try {
            val raw = Base64.decode(stored.removePrefix(PREFIX), Base64.NO_WRAP)
            val iv = raw.copyOfRange(0, IV_BYTES)
            val body = raw.copyOfRange(IV_BYTES, raw.size)
            val cipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
            }
            String(cipher.doFinal(body), Charsets.UTF_8)
        } catch (_: Exception) {
            // Ключ потерян (сброс телефона, переустановка) или данные повреждены: считаем, что данных нет.
            ""
        }
    }
}
