package com.example.aplicacion_escuela.data

import java.time.LocalDate
import java.time.LocalTime

data class SeleccionCalendario(
    val espacioId: Long,
    val fecha: LocalDate,
    val inicio: LocalTime,
    val termino: LocalTime
)

internal data class BloqueCalendario(val inicio: LocalTime, val termino: LocalTime, val ocupado: Boolean)

internal fun bloquesCalendario(horarios: List<HorarioReserva>): List<BloqueCalendario> {
    val ocupados = horarios.map { horario ->
        val inicio = LocalTime.parse(horario.inicio)
        val termino = LocalTime.parse(horario.termino)
        require(inicio.isBefore(termino))
        inicio to termino
    }
    val cierre = LocalTime.of(18, 0)

    return generateSequence(LocalTime.of(8, 0)) { it.plusMinutes(90) }
        .takeWhile { it.isBefore(cierre) }
        .map { inicio ->
            val termino = minOf(inicio.plusMinutes(90), cierre)
            val ocupado = ocupados.any { (desde, hasta) -> inicio.isBefore(hasta) && termino.isAfter(desde) }
            BloqueCalendario(inicio, termino, ocupado)
        }.toList()
}

internal fun BorradorReserva.conSeleccionCalendario(seleccion: SeleccionCalendario?): BorradorReserva {
    if (seleccion == null || estadoLocal != "BORRADOR") return this
    return copy(
        espacioId = seleccion.espacioId,
        fecha = seleccion.fecha.toString(),
        inicio = seleccion.inicio.toString(),
        termino = seleccion.termino.toString()
    )
}
