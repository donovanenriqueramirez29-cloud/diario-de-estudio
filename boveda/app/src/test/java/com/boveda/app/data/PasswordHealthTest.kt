package com.boveda.app.data

import com.boveda.app.security.PasswordGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PasswordHealthTest {

    private val day = 86_400_000L
    private val now = 1_800_000_000_000L

    private fun pw(id: Long, password: String, changedDaysAgo: Long = 10) = Item(
        id = id, type = ItemType.PASSWORD, title = "Cuenta $id", password = password,
        createdAt = now - changedDaysAgo * day, passwordChangedAt = now - changedDaysAgo * day,
    )

    @Test
    fun `detecta debiles repetidas y antiguas`() {
        val items = listOf(
            pw(1, "123"),                                  // débil
            pw(2, "Una-Clave-Muy-Larga-2026!"),            // repetida con la 3
            pw(3, "Una-Clave-Muy-Larga-2026!"),
            pw(4, "Otra-Clave-Distinta#99x", changedDaysAgo = 400), // antigua
            Item(id = 5, type = ItemType.LINK, title = "link"),     // no es contraseña: se ignora
        )
        val r = PasswordHealth.analyze(items, now, PasswordGenerator::strength)
        assertEquals(setOf(1L), r.weak)
        assertEquals(setOf(2L, 3L), r.reused)
        assertEquals(setOf(4L), r.old)
        assertEquals(4, r.total)
        assertEquals(listOf(3L), PasswordHealth.sharedWith(items[1], items).map { it.id })
    }

    @Test
    fun `sin fecha de cambio usa la de creacion`() {
        val i = Item(id = 1, type = ItemType.PASSWORD, title = "x", password = "a", createdAt = now - 30 * day)
        assertEquals(30L, PasswordHealth.ageDays(i, now))
    }

    @Test
    fun `detecta servicio por url o nombre`() {
        assertEquals("github", ServiceCatalog.detect("https://github.com/donovan", "")?.id)
        assertEquals("platzi", ServiceCatalog.detect("", "Platzi")?.id)
        assertEquals("youtube", ServiceCatalog.detect("studio.youtube.com", "")?.id)
        assertNull(ServiceCatalog.detect("", "zz"))
        assertEquals("platzi.com", ServiceCatalog.domainOf("https://www.platzi.com/clases/123?x=1"))
    }
}
