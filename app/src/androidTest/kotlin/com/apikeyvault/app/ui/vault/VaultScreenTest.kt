package com.apikeyvault.app.ui.vault

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.apikeyvault.app.model.ApiKeyEntry
import com.apikeyvault.app.model.KeyEnvironment
import com.apikeyvault.app.model.VaultSettings
import org.junit.Rule
import org.junit.Test

class VaultScreenTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  @Test
  fun vaultHomeScreen_displaysMaskedKey() {
    val entry = ApiKeyEntry(
      id = "1",
      serviceName = "OpenAI",
      label = "Production",
      environment = KeyEnvironment.PRODUCTION,
      apiKey = "sk-proj-1234567890abcd",
    )
    composeTestRule.setContent {
      VaultHomeScreen(
        uiState = VaultUiState(
          isLoaded = true,
          entries = listOf(entry),
          filteredEntries = listOf(entry),
          settings = VaultSettings(pinSaltBase64 = "salt", pinHashBase64 = "hash"),
        ),
        snackbarHostState = SnackbarHostState(),
        onSearchQueryChange = {},
        onEnvironmentSelected = {},
        onToggleReveal = {},
        onCopyKey = {},
        onTogglePin = {},
        onEntryClick = {},
        onAddClick = {},
        onCycleTheme = { _ -> },
        onSettingsClick = {},
        onLockClick = {},
      )
    }

    composeTestRule.onNodeWithText("OpenAI").assertExists()
    composeTestRule.onNodeWithText("sk-p••••••••abcd").assertExists()
    composeTestRule.onNodeWithText("Check All").assertExists()
    composeTestRule.onNodeWithContentDescription("API Vault Logo").assertExists()
    composeTestRule.onNodeWithContentDescription("Switch to Dark Mode").assertExists()
    composeTestRule.onNodeWithContentDescription("Security & Backup").assertExists()
    composeTestRule.onNodeWithContentDescription("Lock Vault").assertDoesNotExist()
  }
}
