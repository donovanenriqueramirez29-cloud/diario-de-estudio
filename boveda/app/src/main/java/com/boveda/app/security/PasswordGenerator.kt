package com.boveda.app.security

import java.security.SecureRandom

/**
 * Genera contraseñas aleatorias con SecureRandom (aleatoriedad criptográfica,
 * no java.util.Random, que es predecible).
 */
object PasswordGenerator {

    const val LOWER = "abcdefghijkmnopqrstuvwxyz"     // sin "l" para no confundir con "1"
    const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"      // sin "I" ni "O"
    const val DIGITS = "23456789"                     // sin "0" ni "1"
    const val SYMBOLS = "!@#$%&*-_=+?"

    private val random = SecureRandom()

    fun generate(
        length: Int = 20,
        lower: Boolean = true,
        upper: Boolean = true,
        digits: Boolean = true,
        symbols: Boolean = true,
    ): String {
        val sets = buildList {
            if (lower) add(LOWER)
            if (upper) add(UPPER)
            if (digits) add(DIGITS)
            if (symbols) add(SYMBOLS)
        }.ifEmpty { listOf(LOWER) }
        require(length >= sets.size) { "La longitud es menor que la cantidad de tipos de caracteres" }

        val all = sets.joinToString("")
        val chars = CharArray(length)
        // 1) Garantizamos al menos un carácter de cada tipo elegido.
        sets.forEachIndexed { i, set -> chars[i] = set[random.nextInt(set.length)] }
        // 2) El resto, de cualquier tipo.
        for (i in sets.size until length) chars[i] = all[random.nextInt(all.length)]
        // 3) Mezclamos (Fisher-Yates) para que los obligatorios no queden siempre al inicio.
        for (i in length - 1 downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = chars[i]; chars[i] = chars[j]; chars[j] = tmp
        }
        return String(chars)
    }

    /** Puntuación simple de 0 a 4 para mostrar una barra de fuerza. */
    fun strength(password: String): Int {
        if (password.isEmpty()) return 0
        var variety = 0
        if (password.any { it.isLowerCase() }) variety++
        if (password.any { it.isUpperCase() }) variety++
        if (password.any { it.isDigit() }) variety++
        if (password.any { !it.isLetterOrDigit() }) variety++
        return when {
            password.length < 8 -> 0
            password.length < 10 -> if (variety >= 3) 2 else 1
            password.length < 14 -> if (variety >= 3) 3 else 2
            else -> if (variety >= 2) 4 else 3
        }
    }
}
