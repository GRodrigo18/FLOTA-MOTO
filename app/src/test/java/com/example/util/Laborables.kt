package com.example.util

/** Para las pruebas: los domingos no se cobra (no son días sin pagar). */
internal fun laborables(dias: List<String>): List<String> = dias.filterNot { FleetDates.isSunday(it) }

/** Cuántos días de lunes a sábado hay entre [desde] y [hasta] (ambos incluidos). */
internal fun laborablesEntre(desde: String, hasta: String): Int {
    var d = FleetDates.normalize(desde) ?: return 0
    val fin = FleetDates.normalize(hasta) ?: return 0
    var n = 0
    while (d <= fin) {
        if (!FleetDates.isSunday(d)) n++
        d = FleetDates.plus(d, days = 1) ?: break
    }
    return n
}
