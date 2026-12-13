package com.example.aplicacion_escuela

import com.example.aplicacion_escuela.data.DetalleReserva
import com.example.aplicacion_escuela.screens.reservaAdmiteQueja
import java.time.LocalDateTime
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuejasTest {
    @Test
    fun reservaAdmiteQuejaSoloSiEstaAceptadaYTerminada() {
        val reserva = DetalleReserva(
            1, 2, "2026-12-14", "09:00", "10:00", "Lectura",
            "2° B", "docente@escuela.cl", 15, "ACEPTADA", null
        )
        val termino = LocalDateTime.parse("2026-12-14T10:00")
        assertTrue(reservaAdmiteQueja(reserva, termino))
        assertFalse(reservaAdmiteQueja(reserva, termino.minusMinutes(1)))
        assertFalse(reservaAdmiteQueja(reserva.copy(estado = "PENDIENTE"), termino))
        assertFalse(reservaAdmiteQueja(reserva.copy(fecha = ""), termino))
    }
}
