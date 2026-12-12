package com.example.aplicacion_escuela

import com.example.aplicacion_escuela.data.DetalleReserva
import com.example.aplicacion_escuela.screens.proximaSolicitud
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProximaSolicitudTest {
    private val ahora = LocalDateTime.parse("2026-12-11T10:00")
    private fun reserva(id: Long, estado: String, inicio: String, termino: String) =
        DetalleReserva(id, 1, "2026-12-11", inicio, termino, "", "", "", 1, estado, null)

    @Test fun priorizaLaConfirmadaMasProxima() {
        val pendiente = reserva(1, "PENDIENTE", "11:00", "12:00")
        val confirmada = reserva(2, "ACEPTADA", "12:00", "13:00")
        val posterior = reserva(3, "ACEPTADA", "14:00", "15:00")
        assertEquals(confirmada, proximaSolicitud(listOf(posterior, pendiente, confirmada), ahora))
        assertEquals(pendiente, proximaSolicitud(listOf(pendiente), ahora))
    }

    @Test fun excluyeTerminadasYRechazadas() {
        assertNull(proximaSolicitud(listOf(reserva(1, "ACEPTADA", "09:00", "10:00"),
            reserva(2, "RECHAZADA", "11:00", "12:00")), ahora))
    }
}
