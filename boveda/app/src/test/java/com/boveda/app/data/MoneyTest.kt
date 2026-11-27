package com.boveda.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {

    @Test
    fun `parsear montos en distintos formatos`() {
        assertEquals(125000L, Money.parseToCents("1250"))
        assertEquals(125050L, Money.parseToCents("1,250.50"))
        assertEquals(125050L, Money.parseToCents("1.250,50"))
        assertEquals(125050L, Money.parseToCents("1250,5"))
        assertEquals(125000L, Money.parseToCents("1,250"))
        assertEquals(100000000L, Money.parseToCents("1.000.000"))
        assertEquals(1L, Money.parseToCents("0.01"))
        assertEquals(50000L, Money.parseToCents("C$ 500"))
        assertEquals(1000L, Money.parseToCents("9.999"))   // un punto y 3 decimales -> se redondea a 10.00
    }

    @Test
    fun `montos invalidos`() {
        assertNull(Money.parseToCents(""))
        assertNull(Money.parseToCents("abc"))
        assertNull(Money.parseToCents("0"))
        assertNull(Money.parseToCents("."))
    }

    @Test
    fun `formatear`() {
        assertEquals("C$ 1,250.50", Money.format(125050, "C$"))
        assertEquals("US$ 20", Money.format(2000, "US$"))
        assertEquals("C$ 0.05", Money.format(5, "C$"))
        assertEquals("-C$ 300", Money.format(-30000, "C$"))
    }

    @Test
    fun `centavos evitan el error de los double`() {
        // Con Double: 0.1 + 0.2 != 0.3
        assertEquals(false, 0.1 + 0.2 == 0.3)
        // Con centavos: exacto
        assertEquals(Money.parseToCents("0.3"), Money.parseToCents("0.1")!! + Money.parseToCents("0.2")!!)
    }

    @Test
    fun `ida y vuelta para editar`() {
        assertEquals("1250.5", Money.toInput(125050))
        assertEquals(125050L, Money.parseToCents(Money.toInput(125050)))
    }
}
