package com.example.aplicacion_escuela.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException

internal enum class CampoSolicitud { ESPACIO, FECHA, INICIO, TERMINO, ACTIVIDAD, GRUPO, ASISTENTES }

internal data class ValidacionSolicitud(
    val errores: Map<CampoSolicitud, String>,
    val solicitud: SolicitudReserva?
)

internal fun primerDiaReservable(hoy: LocalDate): LocalDate {
    var dia = hoy.plusDays(1)
    while (dia.dayOfWeek == DayOfWeek.SATURDAY || dia.dayOfWeek == DayOfWeek.SUNDAY) {
        dia = dia.plusDays(1)
    }
    return dia
}

internal fun validarSolicitud(
    campos: BorradorReserva,
    espacio: EspacioReserva?,
    hoy: LocalDate
): ValidacionSolicitud {
    val errores = mutableMapOf<CampoSolicitud, String>()
    val fecha = try { LocalDate.parse(campos.fecha.trim()) } catch (_: DateTimeParseException) { null }
    val inicio = try { LocalTime.parse(campos.inicio.trim()) } catch (_: DateTimeParseException) { null }
    val termino = try { LocalTime.parse(campos.termino.trim()) } catch (_: DateTimeParseException) { null }
    val asistentes = campos.asistentes.trim().toIntOrNull()
    val actividad = campos.actividad.trim()
    val grupo = campos.grupo.trim()

    if (espacio == null || espacio.id != campos.espacioId) {
        errores[CampoSolicitud.ESPACIO] = "Selecciona un espacio del catálogo."
    }
    when {
        fecha == null -> errores[CampoSolicitud.FECHA] = "Selecciona una fecha."
        fecha.isBefore(primerDiaReservable(hoy)) ||
            fecha.dayOfWeek == DayOfWeek.SATURDAY || fecha.dayOfWeek == DayOfWeek.SUNDAY ->
            errores[CampoSolicitud.FECHA] = "Elige un día hábil con al menos un día hábil de anticipación."
    }
    if (inicio == null) errores[CampoSolicitud.INICIO] = "Selecciona la hora de inicio."
    when {
        termino == null -> errores[CampoSolicitud.TERMINO] = "Selecciona la hora de término."
        inicio != null && !termino.isAfter(inicio) ->
            errores[CampoSolicitud.TERMINO] = "El término debe ser posterior al inicio."
    }
    when {
        actividad.isEmpty() -> errores[CampoSolicitud.ACTIVIDAD] = "Ingresa la actividad."
        actividad.length > 255 -> errores[CampoSolicitud.ACTIVIDAD] = "Máximo 255 caracteres."
    }
    when {
        grupo.isEmpty() -> errores[CampoSolicitud.GRUPO] = "Ingresa el curso o grupo."
        grupo.length > 255 -> errores[CampoSolicitud.GRUPO] = "Máximo 255 caracteres."
    }
    when {
        asistentes == null || asistentes <= 0 ->
            errores[CampoSolicitud.ASISTENTES] = "Ingresa un número entero mayor que cero."
        espacio != null && asistentes > espacio.capacidad ->
            errores[CampoSolicitud.ASISTENTES] = "Este espacio admite hasta ${espacio.capacidad} participantes."
    }

    if (errores.isNotEmpty()) return ValidacionSolicitud(errores, null)
    return ValidacionSolicitud(
        errores,
        SolicitudReserva(
            requireNotNull(espacio).id, requireNotNull(fecha).toString(),
            requireNotNull(inicio).toString(), requireNotNull(termino).toString(),
            actividad, grupo, requireNotNull(asistentes)
        )
    )
}
