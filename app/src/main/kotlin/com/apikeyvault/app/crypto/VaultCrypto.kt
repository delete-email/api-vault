package com.apikeyvault.app.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.apikeyvault.app.model.EncryptedExportEnvelope
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

interface VaultCipher {
  fun encrypt(plaintext: ByteArray): ByteArray
  fun decrypt(blob: ByteArray): ByteArray
}

class AndroidKeystoreVaultCipher(
  private val keyAlias: String = "api_key_vault_master_key",
) : VaultCipher {

  private fun getOrCreateKey(): SecretKey {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = keyStore.getKey(keyAlias, null) as? SecretKey
    if (existing != null) return existing

    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec = KeyGenParameterSpec.Builder(
      keyAlias,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .setRandomizedEncryptionRequired(true)
      .build()
    generator.init(spec)
    return generator.generateKey()
  }

  override fun encrypt(plaintext: ByteArray): ByteArray {
    val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
    val iv = cipher.iv
    val ciphertext = cipher.doFinal(plaintext)
    return ByteArray(1 + iv.size + ciphertext.size).apply {
      this[0] = iv.size.toByte()
      System.arraycopy(iv, 0, this, 1, iv.size)
      System.arraycopy(ciphertext, 0, this, 1 + iv.size, ciphertext.size)
    }
  }

  override fun decrypt(blob: ByteArray): ByteArray {
    require(blob.size > 1 + GCM_IV_LENGTH) { "Corrupted encrypted vault blob" }
    val ivLength = blob[0].toInt() and 0xFF
    require(ivLength in 12..16 && blob.size > 1 + ivLength) { "Invalid GCM IV length" }
    val iv = blob.copyOfRange(1, 1 + ivLength)
    val ciphertext = blob.copyOfRange(1 + ivLength, blob.size)
    val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
    cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
    return cipher.doFinal(ciphertext)
  }

  companion object {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_BITS = 128
  }
}

object PassphraseCrypto {
  private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
  private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
  private const val DEFAULT_ITERATIONS = 120_000
  private const val KEY_LENGTH_BITS = 256
  private const val SALT_BYTES = 16
  private const val IV_BYTES = 12
  private const val GCM_TAG_BITS = 128

  private val secureRandom = SecureRandom()

  fun encryptBackup(plaintext: ByteArray, passphrase: CharArray): EncryptedExportEnvelope {
    require(passphrase.isNotEmpty()) { "Passphrase cannot be empty" }
    val salt = ByteArray(SALT_BYTES).also(secureRandom::nextBytes)
    val iv = ByteArray(IV_BYTES).also(secureRandom::nextBytes)
    val key = deriveKey(passphrase, salt, DEFAULT_ITERATIONS)
    val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
    val ciphertext = cipher.doFinal(plaintext)

    val encoder = Base64.getEncoder()
    return EncryptedExportEnvelope(
      iterations = DEFAULT_ITERATIONS,
      saltBase64 = encoder.encodeToString(salt),
      ivBase64 = encoder.encodeToString(iv),
      ciphertextBase64 = encoder.encodeToString(ciphertext),
    )
  }

  fun decryptBackup(envelope: EncryptedExportEnvelope, passphrase: CharArray): ByteArray {
    require(passphrase.isNotEmpty()) { "Passphrase cannot be empty" }
    require(envelope.format == "apikeyvault-v1") { "Unsupported backup format: ${envelope.format}" }
    require(envelope.iterations in 10_000..1_000_000) { "Invalid KDF iteration count" }

    val decoder = Base64.getDecoder()
    val salt = decoder.decode(envelope.saltBase64)
    val iv = decoder.decode(envelope.ivBase64)
    val ciphertext = decoder.decode(envelope.ciphertextBase64)
    val key = deriveKey(passphrase, salt, envelope.iterations)

    val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
    return cipher.doFinal(ciphertext)
  }

  private fun deriveKey(passphrase: CharArray, salt: ByteArray, iterations: Int): SecretKey {
    val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
    val spec = PBEKeySpec(passphrase, salt, iterations, KEY_LENGTH_BITS)
    return try {
      SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    } finally {
      spec.clearPassword()
    }
  }
}

object PinHasher {
  private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
  private const val ITERATIONS = 60_000
  private const val KEY_LENGTH_BITS = 256
  private val secureRandom = SecureRandom()

  fun generateSalt(): String {
    val salt = ByteArray(16).also(secureRandom::nextBytes)
    return Base64.getEncoder().encodeToString(salt)
  }

  fun hashPin(pin: String, saltBase64: String): String {
    val salt = Base64.getDecoder().decode(saltBase64)
    val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
    val chars = pin.toCharArray()
    val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
    return try {
      val hash = factory.generateSecret(spec).encoded
      Base64.getEncoder().encodeToString(hash)
    } finally {
      spec.clearPassword()
      chars.fill('\u0000')
    }
  }

  fun verifyPin(pin: String, saltBase64: String?, expectedHashBase64: String?): Boolean {
    if (saltBase64.isNullOrBlank() || expectedHashBase64.isNullOrBlank()) return false
    val candidate = Base64.getDecoder().decode(hashPin(pin, saltBase64))
    val expected = Base64.getDecoder().decode(expectedHashBase64)
    return MessageDigest.isEqual(candidate, expected)
  }
}

fun maskApiKey(rawKey: String): String {
  val trimmed = rawKey.trim()
  if (trimmed.length < 12) return "••••••••"
  val prefix = trimmed.take(4)
  val suffix = trimmed.takeLast(4)
  return "$prefix••••••••$suffix"
}

fun generateSecureApiToken(prefix: String = "akv_"): String {
  val alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
  val random = SecureRandom()
  val body = buildString(32) {
    repeat(32) { append(alphabet[random.nextInt(alphabet.length)]) }
  }
  return "$prefix$body"
}
