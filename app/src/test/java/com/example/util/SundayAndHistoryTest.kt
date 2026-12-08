package com.example.util

import com.example.data.model.DetailedMaintenanceEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pedido del 29 nov: domingos sin cobro e historial de mantenimientos por moto y por mes. */
class SundayAndHistoryTest {

    @Test
    fun `domingo se reconoce`() {
        assertTrue(FleetDates.isSunday("2026-12-06"))
        assertTrue(FleetDates.isSunday("2026-11-29"))
        assertFalse(FleetDates.isSunday("2026-12-07")) // lunes
        assertFalse(FleetDates.isSunday("2026-12-05")) // sábado
        assertFalse(FleetDates.isSunday("no es fecha"))
    }

    @Test
    fun `los domingos nunca son dias sin pagar`() {
        // Del lunes 30 nov al lunes 7 dic (de noche), sin ningún pago: 7 días, sin el domingo 6
        val faltas = MissedPayments.missedDays(
            today = "2026-12-07", hourOfDay = 20, inicioContrato = "", desde = "2026-11-30",
            agregada = null, registradas = emptySet()
        )
        assertEquals(
            listOf("2026-11-30", "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04", "2026-12-05", "2026-12-07"),
            faltas
        )
    }

    @Test
    fun `hoy domingo de noche no avisa nada si pago toda la semana`() {
        val semana = setOf("2026-11-30", "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04", "2026-12-05")
        val faltas = MissedPayments.byPlaca(
            today = "2026-12-06", hourOfDay = 21, desde = "2026-11-30",
            agregadas = mapOf("ABC123" to "2026-11-30"),
            units = mapOf("ABC123" to "2026-11-30"),
            registros = semana.map { "ABC123" to it }
        )
        assertTrue(faltas.isEmpty())
    }

    @Test
    fun `al volver del taller no se marca el domingo como No trabajo`() {
        val dias = MissedPayments.daysToExcuse("2026-12-04", "2026-12-07", emptySet())
        assertEquals(listOf("2026-12-04", "2026-12-05", "2026-12-07"), dias)
    }

    private fun m(id: Long, placa: String, nombre: String, fecha: String, mes: String, costo: Double, ts: Long = id) =
        DetailedMaintenanceEntity(
            id = id, unitPlaca = placa, nombreMoto = nombre, fecha = fecha, mesAno = mes,
            costoTotal = costo, timestamp = ts
        )

    @Test
    fun `fechas viejas y nuevas se ordenan igual`() {
        assertEquals("2026-08-15", MaintenanceHistory.dateKey(m(1, "A", "M", "15 Ago 2026", "2026-08", 0.0)))
        assertEquals("2026-09-03", MaintenanceHistory.dateKey(m(2, "A", "M", "2026-09-03", "2026-09", 0.0)))
        assertEquals("2026-09-07", MaintenanceHistory.dateKey(m(3, "A", "M", "7 de septiembre de 2026", "2026-09", 0.0)))
        assertEquals("2026-10", MaintenanceHistory.monthKey(m(4, "A", "M", "2026-10-02", "", 0.0)))
    }

    @Test
    fun `historial del mes agrupado por moto en orden de la flota y por fecha`() {
        val registros = listOf(
            m(1, "XYZ789", "Moto 2", "2026-11-20", "2026-11", 60.0),
            m(2, "ABC123", "Moto 1", "2026-11-18", "2026-11", 50.0),
            m(3, "ABC123", "Moto 1", "05 Nov 2026", "2026-11", 120.0),
            m(4, "OLD000", "Moto vendida", "2026-11-01", "2026-11", 10.0)
        )
        val grupos = MaintenanceHistory.byMoto(registros, orderPlacas = listOf("ABC123", "XYZ789"))
        assertEquals(listOf("ABC123", "XYZ789", "OLD000"), grupos.map { it.placa })
        assertEquals(listOf(3L, 2L), grupos[0].records.map { it.id }) // 5 nov antes que 18 nov
        assertEquals(170.0, grupos[0].total, 0.001)
    }

    @Test
    fun `historial de una moto por mes, el mes mas reciente primero`() {
        val registros = listOf(
            m(1, "ABC123", "Moto 1", "2026-09-10", "2026-09", 40.0),
            m(2, "ABC123", "Moto 1", "2026-11-18", "2026-11", 50.0),
            m(3, "ABC123", "Moto 1", "2026-11-02", "2026-11", 30.0),
            m(4, "ABC123", "Moto 1", "2026-10-05", "2026-10", 20.0)
        )
        val meses = MaintenanceHistory.byMonth(registros)
        assertEquals(listOf("2026-11", "2026-10", "2026-09"), meses.map { it.mesAno })
        assertEquals(listOf(3L, 2L), meses[0].records.map { it.id })
        assertEquals(80.0, meses[0].total, 0.001)
    }
}
