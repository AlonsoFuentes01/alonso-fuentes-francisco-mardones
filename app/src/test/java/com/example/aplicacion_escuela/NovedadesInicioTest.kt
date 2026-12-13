package com.example.aplicacion_escuela

import com.example.aplicacion_escuela.data.DetalleReserva
import com.example.aplicacion_escuela.screens.VistaReservas
import com.example.aplicacion_escuela.screens.novedadesPorVista
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class NovedadesInicioTest {
    @Test
    fun novedadesPorVista_inspectoriaSoloRecibePendientes() {
        val novedades = novedadesPorVista(
            listOf(reserva(1, "PENDIENTE"), reserva(2, "ACEPTADA"), reserva(3, "RECHAZADA")),
            inspector = true
        )
        assertEquals(mapOf(VistaReservas.PENDIENTES to setOf(1L)), novedades)
    }

    @Test
    fun novedadesPorVista_docenteDistingueAceptadasYRechazadas() {
        val novedades = novedadesPorVista(
            listOf(reserva(1, "PENDIENTE"), reserva(2, "ACEPTADA"), reserva(3, "RECHAZADA")),
            inspector = false
        )
        assertEquals(setOf(2L), novedades[VistaReservas.RESERVADOS])
        assertEquals(setOf(3L), novedades[VistaReservas.MIS_SOLICITUDES])
        assertFalse(novedades.containsKey(VistaReservas.HISTORIAL))
    }

    private fun reserva(id: Long, estado: String) = DetalleReserva(
        id, 1, "2026-12-14", "09:00", "10:00", "Lectura", "2° B",
        "docente@escuela.cl", 12, estado, null
    )
}
