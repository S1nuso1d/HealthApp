package com.example.healtapp.features.mealplanning

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.common.JwtUserId
import com.example.healtapp.data.network.ApiServerConfig
import com.example.healtapp.data.preferences.TokenStorage
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path
import retrofit2.http.Streaming

private const val MAX_PHOTO_BYTES = 512L * 1024
private const val MAX_PHOTO_DIMENSION = 4096
private const val DISPLAY_PHOTO_DIMENSION = 640
private val personalPhotoId = Regex("^[A-Za-z0-9_-]{1,128}$")

internal data class PlanningPhotoScope(val origin: String, val owner: Int)

internal class PlanningPersonalPhotoLoader @Inject constructor(
    retrofit: Retrofit,
    private val tokens: TokenStorage,
    private val server: ApiServerConfig,
) {
    private val api = retrofit.create(PlanningPersonalPhotoApi::class.java)

    fun scopes() = tokens.tokenFlow().map { token ->
        if (token == null) null else currentScope()
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    private suspend fun currentScope(): PlanningPhotoScope? = try {
        val origin = server.networkBaseUrl()
        val access = tokens.readSessionTokens(origin).first
        JwtUserId.fromAccessToken(access)?.let { PlanningPhotoScope(origin, it) }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    suspend fun load(id: String, scope: PlanningPhotoScope): Bitmap? = withContext(Dispatchers.IO) {
        if (!personalPhotoId.matches(id) || currentScope() != scope) return@withContext null
        try {
            val response = api.photo(id)
            if (!response.isSuccessful) {
                response.errorBody()?.close()
                return@withContext null
            }
            val bitmap = response.body()?.use { body ->
                val type = body.contentType()
                if (type?.type != "image" || type.subtype != "jpeg" || body.contentLength() > MAX_PHOTO_BYTES) {
                    return@use null
                }
                val source = body.source()
                if (source.request(MAX_PHOTO_BYTES + 1)) return@use null
                val bytes = source.readByteArray()
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth !in 1..MAX_PHOTO_DIMENSION || bounds.outHeight !in 1..MAX_PHOTO_DIMENSION) {
                    return@use null
                }
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > DISPLAY_PHOTO_DIMENSION) sample *= 2
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            }
            if (currentScope() == scope) bitmap else null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }
}

internal interface PlanningPersonalPhotoApi {
    @Streaming
    @Headers("Cache-Control: no-store")
    @GET("meal-planning/recipes/{id}/photo")
    suspend fun photo(@Path("id") id: String): Response<ResponseBody>
}

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface PlanningPersonalPhotoEntryPoint {
    fun planningPersonalPhotoLoader(): PlanningPersonalPhotoLoader
}

@Composable
internal fun rememberPlanningPersonalPhoto(recipe: PlanningRecipe?): ImageBitmap? {
    val revision = recipe?.photoRevision?.takeIf(String::isNotBlank)
    if (recipe == null || recipe.source != "personal" || revision == null) return null
    val app = LocalContext.current.applicationContext
    val loader = remember(app) {
        EntryPointAccessors.fromApplication(app, PlanningPersonalPhotoEntryPoint::class.java)
            .planningPersonalPhotoLoader()
    }
    val observed = remember(loader) { loader.scopes() }
    val scope by observed.collectAsStateWithLifecycle(initialValue = null)
    // Keep only this composition's bitmap; never put owner media in Coil/disk/shared memory cache.
    var image by remember(scope, recipe.id, revision) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(loader, scope, recipe.id, revision) {
        scope?.let { image = loader.load(recipe.id, it)?.asImageBitmap() }
    }
    return image
}
