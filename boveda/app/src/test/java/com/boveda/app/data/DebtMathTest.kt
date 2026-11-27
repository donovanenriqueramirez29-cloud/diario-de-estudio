package com.boveda.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DebtMathTest {

    private fun debt(amount: Long, vararg payments: Long) = DebtWithPayments(
        Debt(id = 1, direction = DebtDirection.OWED_TO_ME, person = "Juan", concept = "Préstamo", amountCents = amount, currency = "C$"),
        payments.mapIndexed { i, p -> DebtPayment(id = i + 1L, debtId = 1, amountCents = p) },
    )

    @Test
    fun `sin abonos`() {
        val d = debt(100000)
        assertEquals(0L, d.paidCents)
        assertEquals(100000L, d.remainingCents)
        assertFalse(d.isSettled)
        assertEquals(0f, d.progress)
    }

    @Test
    fun `abonos parciales`() {
        val d = debt(100000, 25000, 25000)
        assertEquals(50000L, d.paidCents)
        assertEquals(50000L, d.remainingCents)
        assertEquals(0.5f, d.progress)
        assertFalse(d.isSettled)
    }

    @Test
    fun `saldada exacta`() {
        val d = debt(100000, 60000, 40000)
        assertEquals(0L, d.remainingCents)
        assertTrue(d.isSettled)
        assertEquals(1f, d.progress)
    }
}
