package com.example.healtapp

import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.healtapp.core.ui.theme.HealthAppTheme
import com.example.healtapp.features.profile.ui.components.ProfileAppearanceSheet
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfileAppearanceSheetTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun sectionsToggleExclusivelyAndResetOnReopen() {
        val visible = mutableStateOf(true)
        compose.setContent {
            HealthAppTheme {
                ProfileAppearanceSheet(
                    visible = visible.value,
                    onDismiss = { visible.value = false },
                    basic = { Text("BASIC_TEST") },
                    colors = { Text("COLOR_TEST") },
                    festive = { Text("FESTIVE_TEST") },
                )
            }
        }

        assertCollapsed()
        compose.onNodeWithText("Основное").performClick()
        compose.onNodeWithText("BASIC_TEST").assertIsDisplayed()

        compose.onNodeWithText("Основное").performClick()
        assertCollapsed()

        compose.onNodeWithText("Основное").performClick()
        compose.onNodeWithText("Цветовой режим").performClick()
        compose.onNodeWithText("COLOR_TEST").assertIsDisplayed()
        compose.onNodeWithText("BASIC_TEST").assertDoesNotExist()
        compose.onNodeWithText("FESTIVE_TEST").assertDoesNotExist()

        compose.onNodeWithText("Праздничное оформление").performClick()
        compose.onNodeWithText("FESTIVE_TEST").assertIsDisplayed()
        compose.onNodeWithText("BASIC_TEST").assertDoesNotExist()
        compose.onNodeWithText("COLOR_TEST").assertDoesNotExist()

        compose.onNodeWithContentDescription("Закрыть").performClick()
        compose.onNodeWithText("Праздничное оформление").assertDoesNotExist()
        compose.runOnIdle { visible.value = true }
        assertCollapsed()
    }

    private fun assertCollapsed() {
        listOf("Основное", "Цветовой режим", "Праздничное оформление").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
        listOf("BASIC_TEST", "COLOR_TEST", "FESTIVE_TEST").forEach {
            compose.onNodeWithText(it).assertDoesNotExist()
        }
    }
}
