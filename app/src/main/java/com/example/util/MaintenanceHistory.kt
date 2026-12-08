package com.example.util

import com.example.data.model.DetailedMaintenanceEntity

/**
 * Historial de mantenimientos ordenado como lo pide el dueño:
 * - del mes: agrupado POR MOTO ("Moto 1: se hizo esto y esto"), cada moto con sus trabajos por fecha;
 * - de una moto: agrupado POR MES (el más reciente primero), cada mes con sus trabajos por fecha.
 * Sin Android: se prueba en app/src/test.
 */
object MaintenanceHistory {

    data class MotoGroup(
        val placa: String,
        val nombreMoto: String,
        val records: List<DetailedMaintenanceEntity>,
        val total: Double
    )

    data class MonthGroup(
        val mesAno: String,
        val records: List<DetailedMaintenanceEntity>,
        val total: Double
    )

    private val MESES = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "set", "oct", "nov", "dic")

    /** Fecha del trabajo como yyyy-MM-dd (acepta "15 Ago 2026", "2026-08-15", "15/08/2026"). */
    fun dateKey(r: DetailedMaintenanceEntity): String {
        FleetDates.normalize(r.fecha)?.let { return it }
        parseSpanish(r.fecha)?.let { return it }
        val c = java.util.Calendar.getInstance().apply { timeInMillis = r.timestamp }
        return "%04d-%02d-%02d".format(
            java.util.Locale.US,
            c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH) + 1, c.get(java.util.Calendar.DAY_OF_MONTH)
        )
    }

    /** "15 Ago 2026" / "15 de agosto de 2026" → "2026-08-15". */
    fun parseSpanish(text: String): String? {
        val parts = text.lowercase().replace(" de ", " ").replace(".", "").trim().split(Regex("\\s+"))
        if (parts.size < 3) return null
        val dia = parts[0].toIntOrNull() ?: return null
        val mesTxt = parts[1].replace("sep", "set")
        val mes = MESES.indexOfFirst { mesTxt.startsWith(it) } + 1
        val anio = parts[2].toIntOrNull() ?: return null
        if (mes == 0 || dia !in 1..31) return null
        return FleetDates.normalize("%04d-%02d-%02d".format(java.util.Locale.US, anio, mes, dia))
    }

    /** Mes del trabajo ("2026-08"): el guardado, o el de su fecha. */
    fun monthKey(r: DetailedMaintenanceEntity): String =
        r.mesAno.takeIf { Regex("\\d{4}-\\d{2}").matches(it) } ?: dateKey(r).substring(0, 7)

    private fun chronological(list: List<DetailedMaintenanceEntity>) =
        list.sortedWith(compareBy<DetailedMaintenanceEntity>({ dateKey(it) }, { it.timestamp }, { it.id }))

    /**
     * Trabajos agrupados por moto. Las motos salen en el orden de la flota ([orderPlacas]);
     * las que ya no están en la flota van al final, por nombre.
     */
    fun byMoto(records: List<DetailedMaintenanceEntity>, orderPlacas: List<String> = emptyList()): List<MotoGroup> {
        val pos = orderPlacas.withIndex().associate { it.value to it.index }
        return records.groupBy { it.unitPlaca }
            .map { (placa, list) ->
                val ordenados = chronological(list)
                MotoGroup(placa, ordenados.last().nombreMoto, ordenados, ordenados.sumOf { it.costoTotal })
            }
            .sortedWith(compareBy<MotoGroup>({ pos[it.placa] ?: Int.MAX_VALUE }, { it.nombreMoto.lowercase() }, { it.placa }))
    }

    /** Trabajos agrupados por mes, el mes más reciente primero; dentro del mes, por fecha. */
    fun byMonth(records: List<DetailedMaintenanceEntity>): List<MonthGroup> =
        records.groupBy { monthKey(it) }
            .map { (mes, list) -> MonthGroup(mes, chronological(list), list.sumOf { it.costoTotal }) }
            .sortedByDescending { it.mesAno }
}
