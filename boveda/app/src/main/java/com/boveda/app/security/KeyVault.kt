package com.boveda.app.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Guarda y protege la clave de datos (DEK) que cifra la base de datos.
 *
 * Lo que se guarda en el teléfono (archivo de preferencias "vault_meta"):
 *  - salt + iterations: para derivar la KEK desde la contraseña maestra.
 *  - wrapped_dek: la DEK cifrada con la KEK.
 *  - bio_dek + bio_iv: la DEK cifrada con una clave del Android Keystore
 *    que solo se puede usar después de poner la huella (opcional).
 *
 * Nada de esto sirve sin la contraseña maestra o sin tu huella.
 */
class KeyVault(context: Context) {

    private val prefs = context.getSharedPreferences("vault_meta", Context.MODE_PRIVATE)

    val isSetUp: Boolean get() = prefs.contains(KEY_WRAPPED_DEK)
    val isBiometricEnabled: Boolean get() = prefs.contains(KEY_BIO_DEK)

    /** Primera vez: crea una DEK aleatoria y la protege con la contraseña maestra. */
    fun setUp(password: CharArray): ByteArray {
        val dek = CryptoCore.randomBytes(CryptoCore.KEY_BYTES)
        storeWrapped(password, dek)
        return dek
    }

    /** Devuelve la DEK si la contraseña es correcta; null si no. */
    fun unlock(password: CharArray): ByteArray? {
        val salt = prefs.getString(KEY_SALT, null)?.b64() ?: return null
        val iterations = prefs.getInt(KEY_ITERATIONS, CryptoCore.DEFAULT_ITERATIONS)
        val wrapped = prefs.getString(KEY_WRAPPED_DEK, null)?.b64() ?: return null
        val kek = CryptoCore.deriveKey(password, salt, iterations)
        try {
            return CryptoCore.decrypt(kek, wrapped)
        } finally {
            kek.fill(0)
        }
    }

    /** Cambiar la contraseña maestra: la DEK es la misma, solo cambia su "envoltura". */
    fun changePassword(oldPassword: CharArray, newPassword: CharArray): Boolean {
        val dek = unlock(oldPassword) ?: return false
        try {
            storeWrapped(newPassword, dek)
        } finally {
            dek.fill(0)
        }
        return true
    }

    private fun storeWrapped(password: CharArray, dek: ByteArray) {
        val salt = CryptoCore.randomBytes(CryptoCore.SALT_BYTES)
        val kek = CryptoCore.deriveKey(password, salt)
        try {
            val wrapped = CryptoCore.encrypt(kek, dek)
            prefs.edit()
                .putString(KEY_SALT, salt.b64())
                .putInt(KEY_ITERATIONS, CryptoCore.DEFAULT_ITERATIONS)
                .putString(KEY_WRAPPED_DEK, wrapped.b64())
                .commit()
        } finally {
            kek.fill(0)
        }
    }

    // ---------------------------------------------------------------- Huella

    /**
     * Prepara un Cipher para ACTIVAR la huella. Se le pasa a BiometricPrompt;
     * el Keystore solo deja usarlo después de que la huella es válida.
     */
    fun biometricEncryptCipher(): Cipher {
        deleteBiometricKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, createBiometricKey())
        return cipher
    }

    /** Después de la huella: guarda la DEK cifrada con la clave del Keystore. */
    fun enableBiometric(authenticatedCipher: Cipher, dek: ByteArray) {
        val encrypted = authenticatedCipher.doFinal(dek)
        prefs.edit()
            .putString(KEY_BIO_DEK, encrypted.b64())
            .putString(KEY_BIO_IV, authenticatedCipher.iv.b64())
            .commit()
    }

    /**
     * Prepara un Cipher para DESBLOQUEAR con huella. Devuelve null si la huella
     * no está activada o si la clave quedó invalidada (por ejemplo, porque
     * registraste una huella nueva en el teléfono: Android la invalida por seguridad).
     */
    fun biometricDecryptCipher(): Cipher? {
        val iv = prefs.getString(KEY_BIO_IV, null)?.b64() ?: return null
        val key = loadBiometricKey() ?: run { disableBiometric(); return null }
        return try {
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(CryptoCore.GCM_TAG_BITS, iv))
            }
        } catch (e: KeyPermanentlyInvalidatedException) {
            disableBiometric()
            null
        } catch (e: Exception) {
            // Cualquier otro problema con el Keystore: desactivamos la huella y
            // queda disponible la contraseña maestra.
            disableBiometric()
            null
        }
    }

    fun unlockWithBiometric(authenticatedCipher: Cipher): ByteArray? {
        val encrypted = prefs.getString(KEY_BIO_DEK, null)?.b64() ?: return null
        return try {
            authenticatedCipher.doFinal(encrypted)
        } catch (e: Exception) {
            null
        }
    }

    fun disableBiometric() {
        prefs.edit().remove(KEY_BIO_DEK).remove(KEY_BIO_IV).commit()
        deleteBiometricKey()
    }

    private fun createBiometricKey(): SecretKey {
        val builder = KeyGenParameterSpec.Builder(
            BIO_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(builder.build())
        return generator.generateKey()
    }

    private fun loadBiometricKey(): SecretKey? {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return ks.getKey(BIO_KEY_ALIAS, null) as? SecretKey
    }

    private fun deleteBiometricKey() {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (ks.containsAlias(BIO_KEY_ALIAS)) ks.deleteEntry(BIO_KEY_ALIAS)
    }

    private fun ByteArray.b64(): String = Base64.encodeToString(this, Base64.NO_WRAP)
    private fun String.b64(): ByteArray = Base64.decode(this, Base64.NO_WRAP)

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val BIO_KEY_ALIAS = "boveda_biometric_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_SALT = "salt"
        const val KEY_ITERATIONS = "iterations"
        const val KEY_WRAPPED_DEK = "wrapped_dek"
        const val KEY_BIO_DEK = "bio_dek"
        const val KEY_BIO_IV = "bio_iv"
    }
}
