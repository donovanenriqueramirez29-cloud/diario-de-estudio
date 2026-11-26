package com.boveda.app.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CryptoTest {

    // En las pruebas usamos menos iteraciones para que corran rápido.
    private val fastIterations = 20_000

    @Test
    fun `misma contraseña y sal producen la misma clave`() {
        val salt = CryptoCore.randomBytes(16)
        val a = CryptoCore.deriveKey("hola123".toCharArray(), salt, fastIterations)
        val b = CryptoCore.deriveKey("hola123".toCharArray(), salt, fastIterations)
        assertArrayEquals(a, b)
        assertEquals(32, a.size)
    }

    @Test
    fun `sal distinta produce clave distinta`() {
        val a = CryptoCore.deriveKey("hola123".toCharArray(), CryptoCore.randomBytes(16), fastIterations)
        val b = CryptoCore.deriveKey("hola123".toCharArray(), CryptoCore.randomBytes(16), fastIterations)
        assertNotEquals(a.toList(), b.toList())
    }

    @Test
    fun `cifrar y descifrar devuelve el original`() {
        val key = CryptoCore.randomBytes(32)
        val msg = "mi secreto 🔑".toByteArray()
        assertArrayEquals(msg, CryptoCore.decrypt(key, CryptoCore.encrypt(key, msg)))
    }

    @Test
    fun `clave incorrecta no descifra`() {
        val data = CryptoCore.encrypt(CryptoCore.randomBytes(32), "secreto".toByteArray())
        assertNull(CryptoCore.decrypt(CryptoCore.randomBytes(32), data))
    }

    @Test
    fun `datos modificados se detectan`() {
        val key = CryptoCore.randomBytes(32)
        val data = CryptoCore.encrypt(key, "secreto".toByteArray())
        data[data.size - 1] = (data[data.size - 1] + 1).toByte()
        assertNull(CryptoCore.decrypt(key, data))
    }

    @Test
    fun `envolver la clave de datos con la contraseña maestra`() {
        val dek = CryptoCore.randomBytes(32)
        val salt = CryptoCore.randomBytes(16)
        val wrapped = CryptoCore.encrypt(CryptoCore.deriveKey("Maestra!2026".toCharArray(), salt, fastIterations), dek)

        val good = CryptoCore.deriveKey("Maestra!2026".toCharArray(), salt, fastIterations)
        val bad = CryptoCore.deriveKey("maestra!2026".toCharArray(), salt, fastIterations)
        assertArrayEquals(dek, CryptoCore.decrypt(good, wrapped))
        assertNull(CryptoCore.decrypt(bad, wrapped))
    }

    @Test
    fun `respaldo ida y vuelta`() {
        val json = """{"items":[{"title":"GitHub","password":"x#9"}]}""".toByteArray()
        val file = BackupCrypto.encrypt("clave".toCharArray(), json, fastIterations)
        val result = BackupCrypto.decrypt("clave".toCharArray(), file)
        assertTrue(result is BackupCrypto.Result.Ok)
        assertArrayEquals(json, (result as BackupCrypto.Result.Ok).plaintext)
    }

    @Test
    fun `respaldo con contraseña incorrecta`() {
        val file = BackupCrypto.encrypt("clave".toCharArray(), "x".toByteArray(), fastIterations)
        assertEquals(BackupCrypto.Result.WrongPassword, BackupCrypto.decrypt("otra".toCharArray(), file))
    }

    @Test
    fun `archivo que no es respaldo`() {
        assertEquals(BackupCrypto.Result.NotABackup, BackupCrypto.decrypt("x".toCharArray(), "hola".toByteArray()))
    }

    @Test
    fun `generador respeta longitud y tipos`() {
        repeat(50) {
            val p = PasswordGenerator.generate(length = 16)
            assertEquals(16, p.length)
            assertTrue(p.any { it in PasswordGenerator.LOWER })
            assertTrue(p.any { it in PasswordGenerator.UPPER })
            assertTrue(p.any { it in PasswordGenerator.DIGITS })
            assertTrue(p.any { it in PasswordGenerator.SYMBOLS })
        }
        val onlyDigits = PasswordGenerator.generate(length = 10, lower = false, upper = false, symbols = false)
        assertTrue(onlyDigits.all { it in PasswordGenerator.DIGITS })
    }

    @Test
    fun `fuerza de contraseña`() {
        assertEquals(0, PasswordGenerator.strength("abc"))
        assertEquals(4, PasswordGenerator.strength("Unacontraseña-Larga2026"))
    }
}
