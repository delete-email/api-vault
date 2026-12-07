package com.apikeyvault.app.data

import com.apikeyvault.app.crypto.PassphraseCrypto
import com.apikeyvault.app.crypto.PinHasher
import com.apikeyvault.app.crypto.VaultCipher
import com.apikeyvault.app.model.ApiKeyEntry
import com.apikeyvault.app.model.EncryptedExportEnvelope
import com.apikeyvault.app.model.VaultPayload
import com.apikeyvault.app.model.VaultSettings
import com.apikeyvault.app.network.KeyValidationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

data class VaultState(
  val isLoaded: Boolean = false,
  val entries: List<ApiKeyEntry> = emptyList(),
  val settings: VaultSettings = VaultSettings(),
  val loadError: String? = null,
)

interface VaultRepository {
  val state: StateFlow<VaultState>
  suspend fun load()
  suspend fun upsertEntry(entry: ApiKeyEntry)
  suspend fun deleteEntry(id: String)
  suspend fun togglePin(id: String)
  suspend fun recordCopy(id: String)
  suspend fun updateValidationResults(results: Map<String, KeyValidationResult>)
  suspend fun setMasterPin(pin: String)
  suspend fun clearMasterPin()
  fun verifyMasterPin(pin: String): Boolean
  suspend fun updateSettings(transform: (VaultSettings) -> VaultSettings)
  suspend fun exportEncryptedBackup(passphrase: CharArray): Result<String>
  suspend fun importEncryptedBackup(
    envelopeJson: String,
    passphrase: CharArray,
    mergeWithExisting: Boolean,
  ): Result<Int>
}

class EncryptedFileVaultRepository(
  private val vaultFile: File,
  private val cipher: VaultCipher,
) : VaultRepository {

  private val mutex = Mutex()
  private val json = Json {
    ignoreUnknownKeys = true
    prettyPrint = true
    encodeDefaults = true
  }

  private val _state = MutableStateFlow(VaultState())
  override val state: StateFlow<VaultState> = _state.asStateFlow()

  override suspend fun load() {
    mutex.withLock {
      if (_state.value.isLoaded) return
      val loaded = withContext(Dispatchers.IO) {
        if (!vaultFile.exists()) {
          VaultPayload()
        } else {
          val encrypted = vaultFile.readBytes()
          val plain = cipher.decrypt(encrypted)
          json.decodeFromString(VaultPayload.serializer(), plain.decodeToString())
        }
      }
      _state.value = VaultState(
        isLoaded = true,
        entries = sortEntries(loaded.entries),
        settings = loaded.settings,
      )
    }
  }

  override suspend fun upsertEntry(entry: ApiKeyEntry) {
    mutatePayload { payload ->
      val now = System.currentTimeMillis()
      val existingIndex = payload.entries.indexOfFirst { it.id == entry.id }
      val updatedList = if (existingIndex >= 0) {
        payload.entries.toMutableList().apply {
          this[existingIndex] = entry.copy(updatedAtMillis = now)
        }
      } else {
        payload.entries + entry.copy(createdAtMillis = now, updatedAtMillis = now)
      }
      payload.copy(entries = sortEntries(updatedList))
    }
  }

  override suspend fun deleteEntry(id: String) {
    mutatePayload { payload ->
      payload.copy(entries = payload.entries.filterNot { it.id == id })
    }
  }

  override suspend fun togglePin(id: String) {
    mutatePayload { payload ->
      val updated = payload.entries.map {
        if (it.id == id) it.copy(isPinned = !it.isPinned, updatedAtMillis = System.currentTimeMillis())
        else it
      }
      payload.copy(entries = sortEntries(updated))
    }
  }

  override suspend fun recordCopy(id: String) {
    mutatePayload { payload ->
      val now = System.currentTimeMillis()
      payload.copy(entries = payload.entries.map {
        if (it.id == id) it.copy(lastCopiedAtMillis = now) else it
      })
    }
  }

  override suspend fun updateValidationResults(results: Map<String, KeyValidationResult>) {
    if (results.isEmpty()) return
    mutatePayload { payload ->
      payload.copy(entries = payload.entries.map { entry ->
        val res = results[entry.id]
        if (res != null) {
          entry.copy(
            lastValidationStatus = res.status,
            lastValidationMessage = res.message,
            lastCheckedAtMillis = res.checkedAtMillis,
          )
        } else {
          entry
        }
      })
    }
  }

  override suspend fun setMasterPin(pin: String) {
    require(pin.length >= 4) { "PIN must be at least 4 characters" }
    val salt = PinHasher.generateSalt()
    val hash = PinHasher.hashPin(pin, salt)
    mutatePayload { payload ->
      payload.copy(
        settings = payload.settings.copy(
          pinSaltBase64 = salt,
          pinHashBase64 = hash,
        )
      )
    }
  }

  override suspend fun clearMasterPin() {
    mutatePayload { payload ->
      payload.copy(
        settings = payload.settings.copy(
          pinSaltBase64 = null,
          pinHashBase64 = null,
          biometricEnabled = false,
        )
      )
    }
  }

  override fun verifyMasterPin(pin: String): Boolean {
    val settings = _state.value.settings
    return PinHasher.verifyPin(pin, settings.pinSaltBase64, settings.pinHashBase64)
  }

  override suspend fun updateSettings(transform: (VaultSettings) -> VaultSettings) {
    mutatePayload { payload ->
      payload.copy(settings = transform(payload.settings))
    }
  }

  override suspend fun exportEncryptedBackup(passphrase: CharArray): Result<String> = runCatching {
    val entries = _state.value.entries
    val exportPayload = VaultPayload(version = 1, entries = entries, settings = VaultSettings())
    val bytes = json.encodeToString(VaultPayload.serializer(), exportPayload).encodeToByteArray()
    val envelope = withContext(Dispatchers.Default) {
      PassphraseCrypto.encryptBackup(bytes, passphrase)
    }
    mutatePayload { current ->
      current.copy(settings = current.settings.copy(lastBackupAtMillis = System.currentTimeMillis()))
    }
    json.encodeToString(EncryptedExportEnvelope.serializer(), envelope)
  }

  override suspend fun importEncryptedBackup(
    envelopeJson: String,
    passphrase: CharArray,
    mergeWithExisting: Boolean,
  ): Result<Int> = runCatching {
    val envelope = json.decodeFromString(EncryptedExportEnvelope.serializer(), envelopeJson)
    val plainBytes = withContext(Dispatchers.Default) {
      PassphraseCrypto.decryptBackup(envelope, passphrase)
    }
    val importedPayload = json.decodeFromString(VaultPayload.serializer(), plainBytes.decodeToString())
    val importedEntries = importedPayload.entries

    mutatePayload { current ->
      val merged = if (mergeWithExisting) {
        val byId = current.entries.associateBy { it.id }.toMutableMap()
        importedEntries.forEach { byId[it.id] = it }
        byId.values.toList()
      } else {
        importedEntries
      }
      current.copy(entries = sortEntries(merged))
    }
    importedEntries.size
  }

  private suspend fun mutatePayload(transform: (VaultPayload) -> VaultPayload) {
    mutex.withLock {
      val current = VaultPayload(
        version = 1,
        entries = _state.value.entries,
        settings = _state.value.settings,
      )
      val next = transform(current)
      persist(next)
      _state.value = VaultState(
        isLoaded = true,
        entries = sortEntries(next.entries),
        settings = next.settings,
      )
    }
  }

  private suspend fun persist(payload: VaultPayload) = withContext(Dispatchers.IO) {
    vaultFile.parentFile?.mkdirs()
    val plainBytes = json.encodeToString(VaultPayload.serializer(), payload).encodeToByteArray()
    val encrypted = cipher.encrypt(plainBytes)
    val tempFile = File(vaultFile.parentFile, "${vaultFile.name}.tmp")
    tempFile.writeBytes(encrypted)
    if (!tempFile.renameTo(vaultFile)) {
      vaultFile.writeBytes(encrypted)
      tempFile.delete()
    }
  }

  private fun sortEntries(entries: List<ApiKeyEntry>): List<ApiKeyEntry> =
    entries.sortedWith(
      compareByDescending<ApiKeyEntry> { it.isPinned }
        .thenByDescending { it.updatedAtMillis }
    )
}
