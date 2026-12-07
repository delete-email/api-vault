package com.apikeyvault.app

import com.apikeyvault.app.crypto.PassphraseCrypto
import com.apikeyvault.app.crypto.PinHasher
import com.apikeyvault.app.crypto.VaultCipher
import com.apikeyvault.app.crypto.generateSecureApiToken
import com.apikeyvault.app.crypto.maskApiKey
import com.apikeyvault.app.data.EncryptedFileVaultRepository
import com.apikeyvault.app.model.ApiKeyEntry
import com.apikeyvault.app.model.KeyEnvironment
import com.apikeyvault.app.model.ThemeMode
import com.apikeyvault.app.ui.vault.PlatformIconResolver
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class VaultCryptoAndRepositoryTest {

  @get:Rule val tempFolder = TemporaryFolder()

  private class XorTestCipher : VaultCipher {
    override fun encrypt(plaintext: ByteArray): ByteArray =
      plaintext.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()

    override fun decrypt(blob: ByteArray): ByteArray =
      blob.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
  }

  @Test
  fun maskApiKey_masksMiddleForLongKeys_andFullyMasksShortKeys() {
    assertEquals("sk-p••••••••4f9a", maskApiKey("sk-proj-12345678904f9a"))
    assertEquals("••••••••", maskApiKey("short-key"))
  }

  @Test
  fun generateSecureApiToken_producesUniquePrefixedTokens() {
    val a = generateSecureApiToken("akv_")
    val b = generateSecureApiToken("akv_")
    assertTrue(a.startsWith("akv_"))
    assertEquals(36, a.length)
    assertNotEquals(a, b)
  }

  @Test
  fun pinHasher_verifiesCorrectPin_andRejectsWrongPin() {
    val salt = PinHasher.generateSalt()
    val hash = PinHasher.hashPin("4829", salt)
    assertTrue(PinHasher.verifyPin("4829", salt, hash))
    assertFalse(PinHasher.verifyPin("0000", salt, hash))
  }

  @Test
  fun passphraseCrypto_roundTripsEncryptedBackup_andFailsOnWrongPassphrase() {
    val payload = """{"keys":["secret"]}""".toByteArray()
    val envelope = PassphraseCrypto.encryptBackup(payload, "correct-horse-battery".toCharArray())
    val decrypted = PassphraseCrypto.decryptBackup(envelope, "correct-horse-battery".toCharArray())
    assertEquals("""{"keys":["secret"]}""", decrypted.decodeToString())

    val wrongResult = runCatching {
      PassphraseCrypto.decryptBackup(envelope, "wrong-pass".toCharArray())
    }
    assertTrue(wrongResult.isFailure)
  }

  @Test
  fun repository_persistsEntries_pinLock_andEncryptedExportImport() = runTest {
    val vaultFile = File(tempFolder.root, "vault.enc")
    val repo = EncryptedFileVaultRepository(vaultFile, XorTestCipher())
    repo.load()

    val openAi = ApiKeyEntry(
      id = "id-1",
      serviceName = "OpenAI",
      label = "Prod",
      environment = KeyEnvironment.PRODUCTION,
      apiKey = "sk-proj-test-key-12345678",
      isPinned = true,
    )
    repo.upsertEntry(openAi)
    repo.setMasterPin("1234")

    assertTrue(repo.verifyMasterPin("1234"))
    assertFalse(repo.verifyMasterPin("9999"))
    assertEquals(1, repo.state.value.entries.size)

    val backupJson = repo.exportEncryptedBackup("vault-pass-99".toCharArray()).getOrThrow()
    assertTrue(repo.state.value.settings.lastBackupAtMillis != null)

    val secondRepo = EncryptedFileVaultRepository(File(tempFolder.root, "vault2.enc"), XorTestCipher())
    secondRepo.load()
    val importedCount = secondRepo.importEncryptedBackup(
      envelopeJson = backupJson,
      passphrase = "vault-pass-99".toCharArray(),
      mergeWithExisting = false,
    ).getOrThrow()

    assertEquals(1, importedCount)
    assertEquals("OpenAI", secondRepo.state.value.entries.first().serviceName)
    assertEquals("sk-proj-test-key-12345678", secondRepo.state.value.entries.first().apiKey)
  }

  @Test
  fun platformIconResolver_detectsDomainFromNameKeyAndEndpoint() {
    assertEquals("openai.com", PlatformIconResolver.resolveDomain("OpenAI", ""))
    assertEquals("anthropic.com", PlatformIconResolver.resolveDomain("My Key", "sk-ant-api03-123456"))
    assertEquals("github.com", PlatformIconResolver.resolveDomain("", "ghp_abcdef123456"))
    assertEquals("stripe.com", PlatformIconResolver.resolveDomain("Billing", "sk_live_abc123"))
    assertEquals("mistral.ai", PlatformIconResolver.resolveDomain("Custom", "", "https://api.mistral.ai/v1"))
    assertEquals("acmecloud.com", PlatformIconResolver.resolveDomain("Acme Cloud", ""))
  }

  @Test
  fun repository_persistsThemeModeSelection() = runTest {
    val vaultFile = File(tempFolder.root, "vault_theme.enc")
    val repo = EncryptedFileVaultRepository(vaultFile, XorTestCipher())
    repo.load()
    assertEquals(ThemeMode.SYSTEM, repo.state.value.settings.themeMode)

    repo.updateSettings { it.copy(themeMode = ThemeMode.DARK) }
    val reloaded = EncryptedFileVaultRepository(vaultFile, XorTestCipher())
    reloaded.load()
    assertEquals(ThemeMode.DARK, reloaded.state.value.settings.themeMode)
  }
}
