package com.example.healtapp

import android.Manifest
import android.content.Intent
import com.example.healtapp.features.receptoria.receptoriaRecipeFromUrl
import com.example.healtapp.features.receptoria.validRecipeId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import com.example.healtapp.core.navigation.allowedExternalRoute
import com.example.healtapp.data.preferences.TokenStorage
import com.example.healtapp.notifications.HealthNotificationHelper
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.example.healtapp.core.ui.theme.HealthAppRoot
import com.example.healtapp.data.network.realtime.RealtimeUpdatesClient
import com.example.healtapp.data.preferences.ThemePreferences
import com.example.healtapp.data.preferences.GentleMode
import com.example.healtapp.quicklog.QuickLogShortcuts
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val pendingRecipe = MutableStateFlow<String?>(null)
    val pendingReceptoriaRecipe = pendingRecipe.asStateFlow()
    private val pendingRoute = MutableStateFlow<String?>(null)
    val pendingExternalRoute = pendingRoute.asStateFlow()

    @Inject lateinit var externalTokenStorage: TokenStorage
    fun externalNavigationSession() = externalTokenStorage.tokenFlow().map { !it.isNullOrBlank() }

    private fun acceptExternalRoute(intent: Intent?) {
        val route = allowedExternalRoute(intent?.getStringExtra(HealthNotificationHelper.EXTRA_NAV_ROUTE))
        intent?.removeExtra(HealthNotificationHelper.EXTRA_NAV_ROUTE)
        if (route != null) pendingRoute.value = route
    }

    fun consumeExternalRoute(route: String) {
        if (pendingRoute.value == route) pendingRoute.value = null
    }

    fun retainRecipeAfterLogin(recipeId: String?) {
        if (recipeId != null && validRecipeId(recipeId)) pendingRecipe.value = recipeId
    }

    fun consumeRecipe(recipeId: String) {
        if (pendingRecipe.value == recipeId) pendingRecipe.value = null
    }

    private fun acceptRecipeIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            retainRecipeAfterLogin(receptoriaRecipeFromUrl(intent.dataString))
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        acceptRecipeIntent(intent)
        acceptExternalRoute(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("m04_pending_recipe", pendingRecipe.value)
        outState.putString("pending_external_route", pendingRoute.value)
        super.onSaveInstanceState(outState)
    }
    @Inject
    lateinit var realtimeUpdatesClient: RealtimeUpdatesClient

    @Inject
    lateinit var themePreferences: ThemePreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        // Градиентные хедеры должны уходить под системные панели. На Android 15+ это
        // и так обязательно при targetSdk 35, здесь выравниваем поведение и для старых версий.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            acceptRecipeIntent(intent)
            acceptExternalRoute(intent)
        } else {
            retainRecipeAfterLogin(savedInstanceState.getString("m04_pending_recipe"))
            pendingRoute.value = allowedExternalRoute(savedInstanceState.getString("pending_external_route"))
            acceptExternalRoute(intent)
        }

        QuickLogShortcuts.register(this)
        GentleMode.init(this)

        // DataStore performs disk I/O off the main thread. The window stays on its launch
        // background until Compose can draw the actual saved appearance, not guessed defaults.
        lifecycleScope.launch {
            val initialAppearance = themePreferences.rootAppearance.first()
            setContent {
                HealthAppRoot(themePreferences = themePreferences, initialAppearance = initialAppearance)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        realtimeUpdatesClient.start()
    }

    override fun onStop() {
        realtimeUpdatesClient.stop()
        super.onStop()
    }
}
