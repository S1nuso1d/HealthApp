package com.example.healtapp.features.meal.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.healtapp.BuildConfig
import java.io.File
import kotlin.math.max

/** Адрес для снимка этикетки (используется общий каталог camera/ из file_paths.xml). */
fun createLabelCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File(dir, "label_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
}

/**
 * Готовит снимок к отправке: уменьшает до ~2000 px по длинной стороне и применяет поворот из EXIF
 * (после пережатия метаданных в файле нет, а серверу нужна уже «правильная» ориентация).
 * Фото с камеры весит 3–6 МБ, а сервер принимает до 6 МБ — после уменьшения выходит около 0,5 МБ.
 */
object LabelImagePreparer {
    fun prepare(context: Context, uri: Uri, maxSide: Int = 2000): File {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > maxSide * 2) sample *= 2

        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Не удалось прочитать фото")

        val orientation = runCatching {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        }
        val scale = (maxSide.toFloat() / max(decoded.width, decoded.height)).coerceAtMost(1f)
        matrix.postScale(scale, scale)

        val result = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        val out = File(context.cacheDir, "label_upload_${System.currentTimeMillis()}.jpg")
        out.outputStream().use { result.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        if (result !== decoded) decoded.recycle()
        return out
    }
}
