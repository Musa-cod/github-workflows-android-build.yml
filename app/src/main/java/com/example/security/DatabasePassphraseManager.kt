package com.example.security

import android.content.Context
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Generates and manages the 256-bit SQLCipher database passphrase wrapped by Android Keystore.
 * Stored inside app-private SharedPreferences as AES-256-GCM ciphertext + IV so the raw
 * database key is never written to disk in plaintext.
 */
@Singleton
class DatabasePassphraseManager @Inject constructor(
  @param:ApplicationContext private val context: Context,
  private val cryptoManager: KeystoreCryptoManager,
) {
  private val prefs by lazy {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  }

  @Synchronized
  fun getOrCreateDatabasePassphrase(): ByteArray {
    val cipherB64 = prefs.getString(KEY_CIPHER, null)
    val ivB64 = prefs.getString(KEY_IV, null)
    if (!cipherB64.isNullOrBlank() && !ivB64.isNullOrBlank()) {
      return runCatching {
        cryptoManager.decryptWithKeystore(EncryptedPayload(cipherB64, ivB64))
      }.getOrElse {
        generateAndStoreNewPassphrase()
      }
    }
    return generateAndStoreNewPassphrase()
  }

  private fun generateAndStoreNewPassphrase(): ByteArray {
    val rawKey = cryptoManager.generateRandomBytes(32)
    val hexKeyBytes = rawKey.joinToString("") { "%02x".format(it) }.toByteArray(Charsets.UTF_8)
    val wrapped = cryptoManager.encryptWithKeystore(hexKeyBytes)
    prefs
      .edit()
      .putString(KEY_CIPHER, wrapped.ciphertextBase64)
      .putString(KEY_IV, wrapped.ivBase64)
      .apply()
    return hexKeyBytes
  }

  companion object {
    private const val PREFS_NAME = "inkvault_db_key_store"
    private const val KEY_CIPHER = "wrapped_db_key"
    private const val KEY_IV = "wrapped_db_iv"
  }
}
