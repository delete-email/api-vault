package com.apikeyvault.app.ui.vault

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.apikeyvault.app.model.ApiKeyEntry
import com.apikeyvault.app.model.KeyEnvironment
import com.apikeyvault.app.model.VaultSettings
import com.apikeyvault.app.network.AppUpdateInfo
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
    composeTestRule.onNodeWithContentDescription("Reveal key").assertExists()
    composeTestRule.onNodeWithContentDescription("Copy key").assertExists()
    composeTestRule.onNodeWithText("Check All").assertDoesNotExist()
    composeTestRule.onNodeWithText("Check").assertDoesNotExist()
    composeTestRule.onNodeWithText("Edit").assertDoesNotExist()
    composeTestRule.onNodeWithText("Delete").assertDoesNotExist()
    composeTestRule.onNodeWithContentDescription("API Vault Logo").assertExists()
    composeTestRule.onNodeWithContentDescription("Switch to Dark Mode").assertExists()
    composeTestRule.onNodeWithContentDescription("Security & Backup").assertExists()
    composeTestRule.onNodeWithContentDescription("Lock Vault").assertDoesNotExist()
  }

  @Test
  fun vaultHomeScreen_showsUpdateBannerWhenAvailable() {
    composeTestRule.setContent {
      VaultHomeScreen(
        uiState = VaultUiState(
          isLoaded = true,
          availableUpdate = AppUpdateInfo(
            versionName = "1.0.2",
            tagName = "v1.0.2",
            releaseTitle = "API Vault 1.0.2",
            releaseNotes = "",
            releaseUrl = "https://github.com/vjxkulhari/api-vault/releases/tag/v1.0.2",
            apkDownloadUrl = null,
          ),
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

    composeTestRule.onNodeWithText("Update 1.0.2 available").assertExists()
    composeTestRule.onNodeWithText("Update").assertExists()
  }

  @Test
  fun settingsDrawer_omitsAutoFollowSubtitleText() {
    composeTestRule.setContent {
      SettingsAndBackupSheet(
        settings = VaultSettings(),
        biometricAvailable = false,
        googleDriveInstalled = false,
        entryCount = 0,
        onDismiss = {},
        onSetPin = {},
        onRemovePin = {},
        onSelectThemeMode = {},
        onToggleBiometric = {},
        onToggleLockOnBackground = {},
        onToggleBlockScreenshots = {},
        onSelectClipboardTimeout = {},
        onRequestGoogleDriveBackup = {},
        onRequestExport = {},
        onRequestImport = { _, _ -> },
      )
    }

    composeTestRule.onNodeWithText("Appearance").assertExists()
    composeTestRule.onNodeWithText("Auto follows your phone's Dark / Light mode").assertDoesNotExist()
    composeTestRule.onNodeWithText("Check for App Updates").assertExists()
  }
}
