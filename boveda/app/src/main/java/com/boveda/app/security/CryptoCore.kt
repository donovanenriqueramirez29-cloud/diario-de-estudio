package com.boveda.app.security

import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Funciones criptográficas puras (sin nada de Android), por eso se pueden
 * probar con pruebas unitarias normales en la computadora.
 *
 * Idea general:
 *  - La contraseña maestra NO se guarda en ningún lado.
 *  - Con PBKDF2 convertimos "contraseña + sal" en una clave de 256 bits (KEK).
 *  - La KEK cifra ("envuelve") la clave de datos (DEK), que es la que cifra
 *    la base de datos. Si la contraseña es incorrecta, la KEK sale distinta y
 *    AES-GCM detecta que el resultado no es válido.
 */
object CryptoCore {

    const val KEY_BYTES = 32            // 256 bits
    const val SALT_BYTES = 16
    const val IV_BYTES = 12             // tamaño recomendado para AES-GCM
    const val GCM_TAG_BITS = 128
    const val DEFAULT_ITERATIONS = 600_000  // recomendación OWASP para PBKDF2-HMAC-SHA256

    private val random = SecureRandom()

    fun randomBytes(size: Int): ByteArray = ByteArray(size).also { random.nextBytes(it) }

    /** Contraseña + sal  ->  clave de 256 bits. Lento a propósito. */
    fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int = DEFAULT_ITERATIONS): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BYTES * 8)
        try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            return factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    /** Cifra con AES-256-GCM. Resultado: [IV (12 bytes)] + [texto cifrado + etiqueta]. */
    fun encrypt(key: ByteArray, plaintext: ByteArray): ByteArray {
        val iv = randomBytes(IV_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        return iv + cipher.doFinal(plaintext)
    }

    /**
     * Descifra lo que produjo [encrypt]. Devuelve null si la clave es incorrecta
     * o si los datos fueron modificados (GCM lo detecta con su etiqueta).
     */
    fun decrypt(key: ByteArray, data: ByteArray): ByteArray? {
        if (data.size < IV_BYTES + GCM_TAG_BITS / 8) return null
        val iv = data.copyOfRange(0, IV_BYTES)
        val body = data.copyOfRange(IV_BYTES, data.size)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(body)
        } catch (e: AEADBadTagException) {
            null
        }
    }
}
