package com.boveda.app.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * El dinero se guarda en CENTAVOS como número entero (Long), nunca como Double.
 *
 * ¿Por qué? Los Double no pueden representar exactamente muchos decimales:
 * en Kotlin, 0.1 + 0.2 da 0.30000000000000004. Con deudas eso acumula errores.
 * En cambio, 10 + 20 centavos = 30 centavos, exacto siempre.
 */
object Money {

    /** Monedas que se pueden elegir. */
    val CURRENCIES = listOf("C$", "US$", "€", "MX$", "L", "Q", "₡")

    /**
     * Convierte lo que escribe el usuario a centavos.
     *   "1250"      -> 125000
     *   "1,250.50"  -> 125050
     *   "1250,5"    -> 125050   (coma como decimal)
     *   "abc", "0"  -> null
     */
    fun parseToCents(input: String): Long? {
        var s = input.trim().filter { it.isDigit() || it == '.' || it == ',' }
        if (s.isEmpty()) return null
        val lastDot = s.lastIndexOf('.')
        val lastComma = s.lastIndexOf(',')
        s = when {
            // Hay punto y coma: el que aparece AL FINAL es el decimal.
            lastDot >= 0 && lastComma >= 0 ->
                if (lastDot > lastComma) s.replace(",", "")
                else s.replace(".", "").replace(',', '.')
            // Solo comas: si después de la última hay 1 o 2 dígitos, es decimal ("12,5").
            // Si hay 3 ("1,250") es separador de miles.
            lastComma >= 0 ->
                if (s.length - lastComma - 1 in 1..2 && s.count { it == ',' } == 1) s.replace(',', '.')
                else s.replace(",", "")
            // Solo puntos: si hay más de uno ("1.250.000"), son miles.
            s.count { it == '.' } > 1 -> s.replace(".", "")
            else -> s
        }
        return try {
            val cents = BigDecimal(s).setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact()
            cents.takeIf { it > 0 }
        } catch (e: Exception) {
            null
        }
    }

    private val symbols = DecimalFormatSymbols(Locale.US)
    private val whole = DecimalFormat("#,##0", symbols)
    private val decimals = DecimalFormat("#,##0.00", symbols)

    /** 125050 -> "C$ 1,250.50"   |   125000 -> "C$ 1,250" */
    fun format(cents: Long, currency: String): String {
        val abs = BigDecimal.valueOf(kotlin.math.abs(cents)).movePointLeft(2)
        val number = if (cents % 100 == 0L) whole.format(abs) else decimals.format(abs)
        val sign = if (cents < 0) "-" else ""
        return "$sign$currency $number"
    }

    /** Para mostrar en un campo de texto al editar: 125050 -> "1250.50" */
    fun toInput(cents: Long): String =
        BigDecimal.valueOf(cents).movePointLeft(2).stripTrailingZeros().toPlainString()
}
