package com.boveda.app.security

import java.nio.ByteBuffer

/**
 * Formato del archivo de respaldo (.boveda):
 *
 *   "BOVEDA1" (7 bytes) | sal (16) | iteraciones (4) | IV + datos cifrados (AES-GCM)
 *
 * La sal y las iteraciones van al inicio, sin cifrar: no son secretas, y se
 * necesitan para volver a derivar la clave a partir de la contraseña.
 */
object BackupCrypto {

    private val MAGIC = "BOVEDA1".toByteArray(Charsets.US_ASCII)

    fun encrypt(password: CharArray, plaintext: ByteArray, iterations: Int = CryptoCore.DEFAULT_ITERATIONS): ByteArray {
        val salt = CryptoCore.randomBytes(CryptoCore.SALT_BYTES)
        val key = CryptoCore.deriveKey(password, salt, iterations)
        try {
            val body = CryptoCore.encrypt(key, plaintext)
            return ByteBuffer.allocate(MAGIC.size + salt.size + 4 + body.size)
                .put(MAGIC).put(salt).putInt(iterations).put(body)
                .array()
        } finally {
            key.fill(0)
        }
    }

    sealed interface Result {
        data class Ok(val plaintext: ByteArray) : Result
        data object WrongPassword : Result
        data object NotABackup : Result
    }

    fun decrypt(password: CharArray, file: ByteArray): Result {
        val headerSize = MAGIC.size + CryptoCore.SALT_BYTES + 4
        if (file.size <= headerSize || !file.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
            return Result.NotABackup
        }
        val buffer = ByteBuffer.wrap(file)
        buffer.position(MAGIC.size)
        val salt = ByteArray(CryptoCore.SALT_BYTES).also { buffer.get(it) }
        val iterations = buffer.int
        if (iterations !in 10_000..10_000_000) return Result.NotABackup
        val body = file.copyOfRange(headerSize, file.size)

        val key = CryptoCore.deriveKey(password, salt, iterations)
        try {
            val plain = CryptoCore.decrypt(key, body) ?: return Result.WrongPassword
            return Result.Ok(plain)
        } finally {
            key.fill(0)
        }
    }
}
