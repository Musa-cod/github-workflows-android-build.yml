package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

data class EncryptedPayload(
  val ciphertextBase64: String,
  val ivBase64: String,
)

data class PasswordHash(
  val hashBase64: String,
  val saltBase64: String,
)

interface CryptoService {
  fun encryptWithKeystore(plainBytes: ByteArray): EncryptedPayload
  fun decryptWithKeystore(payload: EncryptedPayload): ByteArray
  fun encryptStringWithKeystore(plaintext: String): EncryptedPayload
  fun decryptStringWithKeystore(payload: EncryptedPayload): String
  fun encryptWithPassword(plainBytes: ByteArray, password: CharArray, salt: ByteArray): EncryptedPayload
  fun decryptWithPassword(payload: EncryptedPayload, password: CharArray, salt: ByteArray): ByteArray
  fun hashPassword(password: CharArray, existingSalt: ByteArray? = null): PasswordHash
  fun verifyPassword(password: CharArray, expectedHashBase64: String, saltBase64: String): Boolean
  fun generateRandomBytes(length: Int): ByteArray
}

/**
 * Hardware-backed Android Keystore AES-256-GCM cryptography plus PBKDF2-HMAC-SHA256
 * password hashing and password-derived encryption for locked notes and .zip backups.
 */
@Singleton
class KeystoreCryptoManager @Inject constructor() : CryptoService {

  private val secureRandom = SecureRandom()

  private fun getOrCreateMasterKey(): SecretKey {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = keyStore.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
    if (existing != null) return existing

    val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec =
      KeyGenParameterSpec.Builder(
          MASTER_KEY_ALIAS,
          KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .setRandomizedEncryptionRequired(true)
        .build()
    keyGenerator.init(spec)
    return keyGenerator.generateKey()
  }

  override fun encryptWithKeystore(plainBytes: ByteArray): EncryptedPayload {
    val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
    val encrypted = cipher.doFinal(plainBytes)
    return EncryptedPayload(
      ciphertextBase64 = Base64.encodeToString(encrypted, Base64.NO_WRAP),
      ivBase64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP),
    )
  }

  override fun decryptWithKeystore(payload: EncryptedPayload): ByteArray {
    val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
    val iv = Base64.decode(payload.ivBase64, Base64.NO_WRAP)
    val ciphertext = Base64.decode(payload.ciphertextBase64, Base64.NO_WRAP)
    val spec = GCMParameterSpec(GCM_TAG_BITS, iv)
    cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), spec)
    return cipher.doFinal(ciphertext)
  }

  override fun encryptStringWithKeystore(plaintext: String): EncryptedPayload {
    return encryptWithKeystore(plaintext.toByteArray(Charsets.UTF_8))
  }

  override fun decryptStringWithKeystore(payload: EncryptedPayload): String {
    return String(decryptWithKeystore(payload), Charsets.UTF_8)
  }

  override fun encryptWithPassword(
    plainBytes: ByteArray,
    password: CharArray,
    salt: ByteArray,
  ): EncryptedPayload {
    val key = deriveAesKey(password, salt)
    val iv = generateRandomBytes(GCM_IV_BYTES)
    val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
    val ciphertext = cipher.doFinal(plainBytes)
    return EncryptedPayload(
      ciphertextBase64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP),
      ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
    )
  }

  override fun decryptWithPassword(
    payload: EncryptedPayload,
    password: CharArray,
    salt: ByteArray,
  ): ByteArray {
    val key = deriveAesKey(password, salt)
    val iv = Base64.decode(payload.ivBase64, Base64.NO_WRAP)
    val ciphertext = Base64.decode(payload.ciphertextBase64, Base64.NO_WRAP)
    val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
    return cipher.doFinal(ciphertext)
  }

  override fun hashPassword(password: CharArray, existingSalt: ByteArray?): PasswordHash {
    val salt = existingSalt ?: generateRandomBytes(SALT_BYTES)
    val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
    val spec = PBEKeySpec(password, salt, PBKDF2_ITERATIONS, KEY_BITS)
    val derived = factory.generateSecret(spec).encoded
    spec.clearPassword()
    return PasswordHash(
      hashBase64 = Base64.encodeToString(derived, Base64.NO_WRAP),
      saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
    )
  }

  override fun verifyPassword(
    password: CharArray,
    expectedHashBase64: String,
    saltBase64: String,
  ): Boolean {
    if (expectedHashBase64.isBlank() || saltBase64.isBlank()) return false
    val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
    val actual = hashPassword(password, salt)
    val actualBytes = Base64.decode(actual.hashBase64, Base64.NO_WRAP)
    val expectedBytes = Base64.decode(expectedHashBase64, Base64.NO_WRAP)
    return MessageDigest.isEqual(actualBytes, expectedBytes)
  }

  override fun generateRandomBytes(length: Int): ByteArray {
    return ByteArray(length).also { secureRandom.nextBytes(it) }
  }

  private fun deriveAesKey(password: CharArray, salt: ByteArray): SecretKey {
    val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
    val spec = PBEKeySpec(password, salt, PBKDF2_ITERATIONS, KEY_BITS)
    val keyBytes = factory.generateSecret(spec).encoded
    spec.clearPassword()
    return SecretKeySpec(keyBytes, "AES")
  }

  companion object {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val MASTER_KEY_ALIAS = "inkvault_master_aes256_key"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12
    const val SALT_BYTES = 16
  }
}
