package com.example.aplicacion_escuela

import com.example.aplicacion_escuela.data.BorradorReserva
import com.example.aplicacion_escuela.data.HorarioReserva
import com.example.aplicacion_escuela.data.SeleccionCalendario
import com.example.aplicacion_escuela.data.bloquesCalendario
import com.example.aplicacion_escuela.data.conSeleccionCalendario
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarioReservaTest {
    @Test
    fun bloquesCalendario_marcaCrucesYPermiteBloquesContiguos() {
        val bloques = bloquesCalendario(listOf(HorarioReserva("09:30", "11:00")))
        assertEquals(LocalTime.of(8, 0), bloques.first().inicio)
        assertFalse(bloques[0].ocupado)
        assertTrue(bloques[1].ocupado)
        assertFalse(bloques[2].ocupado)
        assertEquals(LocalTime.of(18, 0), bloques.last().termino)
    }

    @Test
    fun bloquesCalendario_unIntervaloParcialOcupaLosBloquesQueIntersecta() {
        val bloques = bloquesCalendario(listOf(HorarioReserva("09:00", "10:00")))
        assertTrue(bloques[0].ocupado)
        assertTrue(bloques[1].ocupado)
        assertFalse(bloques[2].ocupado)
    }

    @Test
    fun conSeleccionCalendario_ConservaDatosDelBorradorEIgnoraUnaSolicitudEnCola() {
        val datos = BorradorReserva("docente", actividad = "Lectura", grupo = "2B")
        val seleccion = SeleccionCalendario(
            3, LocalDate.of(2026, 12, 14), LocalTime.of(8, 0), LocalTime.of(9, 30)
        )
        val resultado = datos.conSeleccionCalendario(seleccion)
        assertEquals(datos.copy(espacioId = 3, fecha = "2026-12-14", inicio = "08:00", termino = "09:30"), resultado)
        val enCola = datos.copy(estadoLocal = "EN_COLA")
        assertEquals(enCola, enCola.conSeleccionCalendario(seleccion))
    }
}
