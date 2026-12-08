package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MissedPaymentsTest {

    private val hoy = "2026-11-14"

    @Test
    fun `cuenta los dias sin pago desde que se lleva el control`() {
        // Control desde el 10; pagó el 10 y el 12 → faltan 11 y 13 (hoy aún no, son las 10:00)
        val faltas = MissedPayments.missedDays(hoy, 10, "2026-09-01", "2026-11-10", null, setOf("2026-11-10", "2026-11-12"))
        assertEquals(listOf("2026-11-11", "2026-11-13"), faltas)
    }

    @Test
    fun `hoy cuenta solo desde las 17`() {
        val temprano = MissedPayments.missedDays(hoy, 16, "2026-11-14", "2026-11-01", null, emptySet())
        val tarde = MissedPayments.missedDays(hoy, 17, "2026-11-14", "2026-11-01", null, emptySet())
        assertTrue(temprano.isEmpty())
        assertEquals(listOf("2026-11-14"), tarde)
    }

    @Test
    fun `no se cuentan dias antes del contrato ni antes de registrar la moto`() {
        assertEquals(listOf("2026-11-13"), MissedPayments.missedDays(hoy, 10, "2026-11-13", "2026-11-01", null, emptySet()))
        assertEquals(listOf("2026-11-13"), MissedPayments.missedDays(hoy, 10, "2026-01-01", "2026-11-01", "2026-11-13", emptySet()))
    }

    @Test
    fun `un dia marcado No trabajo ya no es falta`() {
        // Los días "No trabajó" llegan en los registros igual que los pagos
        val faltas = MissedPayments.missedDays(hoy, 10, "2026-11-01", "2026-11-12", null, setOf("2026-11-12"))
        assertEquals(listOf("2026-11-13"), faltas)
    }

    @Test
    fun `como maximo 60 dias hacia atras`() {
        val faltas = MissedPayments.missedDays(hoy, 18, "2025-01-01", "2025-01-01", null, emptySet())
        // 60 días hacia atrás, sin contar domingos
        assertEquals(laborablesEntre(FleetDates.plus(hoy, days = -(MissedPayments.MAX_DIAS - 1))!!, hoy), faltas.size)
        assertEquals(hoy, faltas.last())
    }

    @Test
    fun `dias para marcar al volver del taller`() {
        val dias = MissedPayments.daysToExcuse("2026-11-10", "2026-11-13", setOf("2026-11-11"))
        assertEquals(listOf("2026-11-10", "2026-11-12", "2026-11-13"), dias)
        assertTrue(MissedPayments.daysToExcuse("2026-11-14", "2026-11-13", emptySet()).isEmpty())
    }

    @Test
    fun `etiquetas de dia y resumen corto`() {
        assertEquals("sáb 14 nov", MissedPayments.label("2026-11-14"))
        val dias = listOf("2026-11-08", "2026-11-09", "2026-11-10", "2026-11-11", "2026-11-12", "2026-11-13")
        assertEquals("mar 10 nov, mié 11 nov, jue 12 nov, vie 13 nov (y 2 días antes)", MissedPayments.summary(dias))
    }

    @Test
    fun `cada moto se revisa desde su primer cobro registrado`() {
        // A: cobros el 10 y el 13 → no pagó el 11 ni el 12. B: primer cobro el 13 → al día.
        val m = MissedPayments.byPlaca(
            today = hoy, hourOfDay = 10, desde = "", agregadas = emptyMap(),
            units = mapOf("A" to "2026-01-01", "B" to "2026-01-01"),
            registros = listOf("A" to "2026-11-10", "A" to "2026-11-13", "B" to "2026-11-13")
        )
        assertEquals(mapOf("A" to listOf("2026-11-11", "2026-11-12")), m)
    }

    @Test
    fun `pagos registrados avanzando dias dejan ver los dias atrasados`() {
        // Caso del cliente: registra pagos del 1, 2, 5 y 6; el 3 y el 4 no pagó → el aviso los nombra
        val m = MissedPayments.byPlaca(
            today = "2026-11-07", hourOfDay = 10, desde = "", agregadas = emptyMap(),
            units = mapOf("A" to "2026-11-01"),
            registros = listOf("2026-11-01", "2026-11-02", "2026-11-05", "2026-11-06").map { "A" to it }
        )
        assertEquals(listOf("2026-11-03", "2026-11-04"), m["A"])
    }

    @Test
    fun `contrato que aun no empieza no tiene dias sin pagar`() {
        val m = MissedPayments.byPlaca(hoy, 18, "", emptyMap(), mapOf("A" to "2026-12-01"), emptyList())
        assertTrue(m.isEmpty())
    }

    @Test
    fun `fecha elegida por el dueno manda sobre la automatica`() {
        // Control automático desde el 12, pero el dueño eligió avisar desde el 1
        val f = MissedPayments.missedDays(hoy, 10, "2026-01-01", "2026-11-12", "2026-11-12", setOf("2026-11-05"), avisarDesde = "2026-11-01")
        assertEquals(10, f.size) // del 1 al 13 menos el 5 y los domingos 1 y 8
        assertEquals("2026-11-02", f.first())
    }

    @Test
    fun `fecha elegida como maximo 6 meses atras`() {
        val f = MissedPayments.missedDays(hoy, 10, "", "", null, emptySet(), avisarDesde = "2025-01-01")
        // hasta ayer, sin domingos
        assertEquals(laborablesEntre(FleetDates.plus(hoy, days = -(MissedPayments.MAX_DIAS_ELEGIDO - 1))!!, FleetDates.plus(hoy, days = -1)!!), f.size)
    }

    @Test
    fun `por moto respeta la fecha elegida de cada una`() {
        val m = MissedPayments.byPlaca(
            today = hoy, hourOfDay = 10, desde = "2026-11-13", agregadas = emptyMap(),
            units = mapOf("A" to "", "B" to "2026-11-13"), registros = emptyList(),
            avisarDesde = mapOf("A" to "2026-11-10")
        )
        assertEquals(listOf("2026-11-10", "2026-11-11", "2026-11-12", "2026-11-13"), m["A"])
        assertEquals(listOf("2026-11-13"), m["B"])
    }
}
