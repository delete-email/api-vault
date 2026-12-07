package com.apikeyvault.app.ui.vault

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.apikeyvault.app.crypto.AndroidKeystoreVaultCipher
import com.apikeyvault.app.data.EncryptedFileVaultRepository
import com.apikeyvault.app.data.VaultRepository
import com.apikeyvault.app.data.VaultState
import com.apikeyvault.app.model.ApiKeyEntry
import com.apikeyvault.app.model.KeyEnvironment
import com.apikeyvault.app.model.KeyValidationStatus
import com.apikeyvault.app.model.ThemeMode
import com.apikeyvault.app.model.VaultSettings
import com.apikeyvault.app.network.ApiKeyValidator
import com.apikeyvault.app.network.AppUpdateChecker
import com.apikeyvault.app.network.AppUpdateInfo
import com.apikeyvault.app.network.KeyValidationResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class VaultUiState(
  val isLoaded: Boolean = false,
  val isLocked: Boolean = false,
  val unlockError: String? = null,
  val entries: List<ApiKeyEntry> = emptyList(),
  val filteredEntries: List<ApiKeyEntry> = emptyList(),
  val searchQuery: String = "",
  val selectedEnvironment: KeyEnvironment? = null,
  val selectedCategory: String? = null,
  val revealedIds: Set<String> = emptySet(),
  val checkingIds: Set<String> = emptySet(),
  val isCheckingAll: Boolean = false,
  val lastCopiedId: String? = null,
  val availableUpdate: AppUpdateInfo? = null,
  val isUpdateDismissed: Boolean = false,
  val settings: VaultSettings = VaultSettings(),
  val clipboardClearSecondsRemaining: Int? = null,
)

sealed interface VaultEvent {
  data class CopyToClipboard(val label: String, val value: String, val autoClearSeconds: Int) : VaultEvent
  data object ClearClipboard : VaultEvent
  data class ShowMessage(val message: String) : VaultEvent
  data class UpdateAvailable(val update: AppUpdateInfo) : VaultEvent
}

private data class VaultFilterState(
  val isLocked: Boolean = false,
  val lockInitialized: Boolean = false,
  val unlockError: String? = null,
  val searchQuery: String = "",
  val selectedEnvironment: KeyEnvironment? = null,
  val selectedCategory: String? = null,
  val revealedIds: Set<String> = emptySet(),
  val checkingIds: Set<String> = emptySet(),
  val isCheckingAll: Boolean = false,
  val lastCopiedId: String? = null,
  val availableUpdate: AppUpdateInfo? = null,
  val isUpdateDismissed: Boolean = false,
  val clipboardClearSecondsRemaining: Int? = null,
)

class VaultViewModel(
  private val repository: VaultRepository,
  private val validator: ApiKeyValidator = ApiKeyValidator(),
  private val updateChecker: AppUpdateChecker = AppUpdateChecker(),
  private val currentAppVersion: String = "1.0.0",
) : ViewModel() {

  private val filterState = MutableStateFlow(VaultFilterState())
  private val _events = MutableSharedFlow<VaultEvent>(extraBufferCapacity = 32)
  val events: SharedFlow<VaultEvent> = _events.asSharedFlow()

  private var clipboardTimerJob: Job? = null
  private var copiedBadgeJob: Job? = null

  val uiState: StateFlow<VaultUiState> =
    combine(repository.state, filterState) { repoState: VaultState, filters: VaultFilterState ->
      val shouldLockInitial =
        repoState.isLoaded && !filters.lockInitialized && repoState.settings.isLockConfigured
      val effectiveLocked = if (shouldLockInitial) true else filters.isLocked

      val filtered = repoState.entries.filter { entry ->
        val matchesEnv = filters.selectedEnvironment == null || entry.environment == filters.selectedEnvironment
        val matchesCat = filters.selectedCategory == null || entry.category == filters.selectedCategory
        val q = filters.searchQuery.trim()
        val matchesQuery = q.isEmpty() ||
          entry.serviceName.contains(q, ignoreCase = true) ||
          entry.label.contains(q, ignoreCase = true) ||
          entry.category.contains(q, ignoreCase = true) ||
          entry.notes.contains(q, ignoreCase = true)
        matchesEnv && matchesCat && matchesQuery
      }

      VaultUiState(
        isLoaded = repoState.isLoaded,
        isLocked = effectiveLocked,
        unlockError = filters.unlockError,
        entries = repoState.entries,
        filteredEntries = filtered,
        searchQuery = filters.searchQuery,
        selectedEnvironment = filters.selectedEnvironment,
        selectedCategory = filters.selectedCategory,
        revealedIds = if (effectiveLocked) emptySet() else filters.revealedIds,
        checkingIds = filters.checkingIds,
        isCheckingAll = filters.isCheckingAll,
        lastCopiedId = filters.lastCopiedId,
        availableUpdate = if (filters.isUpdateDismissed) null else filters.availableUpdate,
        settings = repoState.settings,
        clipboardClearSecondsRemaining = filters.clipboardClearSecondsRemaining,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = VaultUiState(),
    )

  init {
    viewModelScope.launch {
      repository.load()
      val configured = repository.state.value.settings.isLockConfigured
      filterState.update {
        it.copy(
          lockInitialized = true,
          isLocked = configured,
        )
      }
      checkForAppUpdates(silent = true)
    }
  }

  fun checkForAppUpdates(silent: Boolean = false) {
    viewModelScope.launch {
      updateChecker.checkForUpdate(currentAppVersion)
        .onSuccess { update ->
          if (update != null) {
            filterState.update { it.copy(availableUpdate = update, isUpdateDismissed = false) }
            _events.tryEmit(VaultEvent.UpdateAvailable(update))
          } else if (!silent) {
            _events.emit(VaultEvent.ShowMessage("You're on the latest version ($currentAppVersion)"))
          }
        }
        .onFailure {
          if (!silent) {
            _events.emit(VaultEvent.ShowMessage("Could not check GitHub updates"))
          }
        }
    }
  }

  fun dismissUpdateBanner() {
    filterState.update { it.copy(isUpdateDismissed = true) }
  }

  fun onSearchQueryChange(query: String) {
    filterState.update { it.copy(searchQuery = query) }
  }

  fun onEnvironmentSelected(env: KeyEnvironment?) {
    filterState.update { it.copy(selectedEnvironment = if (it.selectedEnvironment == env) null else env) }
  }

  fun onCategorySelected(category: String?) {
    filterState.update { it.copy(selectedCategory = if (it.selectedCategory == category) null else category) }
  }

  fun toggleReveal(entryId: String) {
    filterState.update { state ->
      val next = if (entryId in state.revealedIds) state.revealedIds - entryId else state.revealedIds + entryId
      state.copy(revealedIds = next)
    }
  }

  fun copyApiKey(entry: ApiKeyEntry) {
    val clearSeconds = repository.state.value.settings.autoClearClipboardSeconds
    _events.tryEmit(VaultEvent.CopyToClipboard(entry.serviceName, entry.apiKey, clearSeconds))
    filterState.update { it.copy(lastCopiedId = entry.id) }
    copiedBadgeJob?.cancel()
    copiedBadgeJob = viewModelScope.launch {
      delay(2_000)
      filterState.update { state ->
        if (state.lastCopiedId == entry.id) state.copy(lastCopiedId = null) else state
      }
    }
    startClipboardAutoClear(clearSeconds)
    viewModelScope.launch {
      repository.recordCopy(entry.id)
    }
  }

  fun copyPlainValue(label: String, value: String) {
    _events.tryEmit(VaultEvent.CopyToClipboard(label, value, 0))
  }

  suspend fun validateDraftKey(
    serviceName: String,
    apiKey: String,
    endpointOrBaseUrl: String = "",
  ): KeyValidationResult = validator.validate(serviceName, apiKey, endpointOrBaseUrl)

  fun checkEntry(entry: ApiKeyEntry) {
    if (entry.id in filterState.value.checkingIds) return
    viewModelScope.launch {
      filterState.update { it.copy(checkingIds = it.checkingIds + entry.id) }
      try {
        val result = validator.validate(entry)
        repository.updateValidationResults(mapOf(entry.id to result))
        _events.emit(VaultEvent.ShowMessage("${entry.serviceName}: ${result.status.label}"))
      } finally {
        filterState.update { it.copy(checkingIds = it.checkingIds - entry.id) }
      }
    }
  }

  fun checkAllEntries() {
    val targets = repository.state.value.entries
    if (targets.isEmpty() || filterState.value.isCheckingAll) return
    viewModelScope.launch {
      val ids = targets.map { it.id }.toSet()
      filterState.update { it.copy(isCheckingAll = true, checkingIds = it.checkingIds + ids) }
      try {
        val pairs = coroutineScope {
          targets.map { entry ->
            async {
              val res = validator.validate(entry)
              filterState.update { it.copy(checkingIds = it.checkingIds - entry.id) }
              entry.id to res
            }
          }.awaitAll()
        }
        val resultMap = pairs.toMap()
        repository.updateValidationResults(resultMap)
        val workingCount = pairs.count { it.second.status == KeyValidationStatus.WORKING }
        val invalidCount = pairs.count { it.second.status == KeyValidationStatus.INVALID }
        val summary = "Checked ${pairs.size}: $workingCount working, $invalidCount invalid"
        _events.emit(VaultEvent.ShowMessage(summary))
      } finally {
        filterState.update { it.copy(isCheckingAll = false, checkingIds = it.checkingIds - ids) }
      }
    }
  }

  private fun startClipboardAutoClear(seconds: Int) {
    clipboardTimerJob?.cancel()
    if (seconds <= 0) {
      filterState.update { it.copy(clipboardClearSecondsRemaining = null) }
      return
    }
    clipboardTimerJob = viewModelScope.launch {
      for (remaining in seconds downTo 1) {
        filterState.update { it.copy(clipboardClearSecondsRemaining = remaining) }
        delay(1_000)
      }
      filterState.update { it.copy(clipboardClearSecondsRemaining = null) }
      _events.emit(VaultEvent.ClearClipboard)
    }
  }

  fun saveEntry(entry: ApiKeyEntry) {
    viewModelScope.launch {
      repository.upsertEntry(entry)
      _events.emit(VaultEvent.ShowMessage("Saved ${entry.serviceName}"))
    }
  }

  fun deleteEntry(id: String, serviceName: String) {
    viewModelScope.launch {
      repository.deleteEntry(id)
      filterState.update { it.copy(revealedIds = it.revealedIds - id) }
      _events.emit(VaultEvent.ShowMessage("Deleted $serviceName"))
    }
  }

  fun togglePin(id: String) {
    viewModelScope.launch {
      repository.togglePin(id)
    }
  }

  fun unlockWithPin(pin: String) {
    if (repository.verifyMasterPin(pin)) {
      filterState.update { it.copy(isLocked = false, unlockError = null) }
    } else {
      filterState.update { it.copy(unlockError = "Incorrect PIN. Try again.") }
    }
  }

  fun unlockWithBiometricSuccess() {
    filterState.update { it.copy(isLocked = false, unlockError = null) }
  }

  fun clearUnlockError() {
    filterState.update { it.copy(unlockError = null) }
  }

  fun lockVault() {
    if (repository.state.value.settings.isLockConfigured) {
      filterState.update { it.copy(isLocked = true, revealedIds = emptySet(), unlockError = null) }
    }
  }

  fun onAppBackgrounded() {
    val settings = repository.state.value.settings
    if (settings.isLockConfigured && settings.lockOnBackground) {
      lockVault()
    }
  }

  fun setMasterPin(pin: String) {
    viewModelScope.launch {
      repository.setMasterPin(pin)
      filterState.update { it.copy(lockInitialized = true, isLocked = false) }
      _events.emit(VaultEvent.ShowMessage("Master PIN enabled"))
    }
  }

  fun removeMasterPin() {
    viewModelScope.launch {
      repository.clearMasterPin()
      filterState.update { it.copy(isLocked = false, unlockError = null) }
      _events.emit(VaultEvent.ShowMessage("Master lock disabled"))
    }
  }

  fun updateSettings(transform: (VaultSettings) -> VaultSettings) {
    viewModelScope.launch {
      repository.updateSettings(transform)
    }
  }

  fun setThemeMode(mode: ThemeMode) {
    updateSettings { it.copy(themeMode = mode) }
  }

  fun toggleDarkLightTheme(currentlyDark: Boolean) {
    setThemeMode(if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK)
  }

  suspend fun exportEncryptedBackup(passphrase: String): Result<String> {
    val chars = passphrase.toCharArray()
    return try {
      repository.exportEncryptedBackup(chars)
    } finally {
      chars.fill('\u0000')
    }
  }

  suspend fun importEncryptedBackup(
    envelopeJson: String,
    passphrase: String,
    mergeWithExisting: Boolean,
  ): Result<Int> {
    val chars = passphrase.toCharArray()
    return try {
      repository.importEncryptedBackup(envelopeJson, chars, mergeWithExisting)
    } finally {
      chars.fill('\u0000')
    }
  }

  fun notifyMessage(message: String) {
    viewModelScope.launch {
      _events.emit(VaultEvent.ShowMessage(message))
    }
  }

  class Factory(private val context: Context) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      val appContext = context.applicationContext
      val repository = EncryptedFileVaultRepository(
        vaultFile = File(appContext.filesDir, "vault.enc"),
        cipher = AndroidKeystoreVaultCipher(),
      )
      val versionName = runCatching {
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          appContext.packageManager.getPackageInfo(
            appContext.packageName,
            android.content.pm.PackageManager.PackageInfoFlags.of(0),
          )
        } else {
          @Suppress("DEPRECATION")
          appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        }
        pkgInfo.versionName ?: "1.0.0"
      }.getOrDefault("1.0.0")
      return VaultViewModel(
        repository = repository,
        currentAppVersion = versionName,
      ) as T
    }
  }
}
