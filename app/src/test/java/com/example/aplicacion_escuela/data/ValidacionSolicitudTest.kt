package com.example.aplicacion_escuela.data

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ValidacionSolicitudTest {
    private val viernes = LocalDate.of(2026, 12, 11)
    private val espacio = EspacioReserva(1, "Biblioteca", 20)
    private val borrador = BorradorReserva(
        "docente", 1, "2026-12-14", "09:00", "10:00", "Lectura", "2° B", "20"
    )

    @Test
    fun primerDiaReservable_saltaElFinDeSemana() {
        assertEquals(LocalDate.of(2026, 12, 14), primerDiaReservable(viernes))
    }

    @Test
    fun validarSolicitud_aceptaFechaHabilYCapacidadExacta() {
        val resultado = validarSolicitud(borrador, espacio, viernes)
        assertEquals(emptyMap<CampoSolicitud, String>(), resultado.errores)
        assertNotNull(resultado.solicitud)
        assertEquals(20, resultado.solicitud?.participantes)
    }

    @Test
    fun validarSolicitud_marcaCadaCampoInvalido() {
        val resultado = validarSolicitud(
            borrador.copy(
                fecha = "2026-12-12", termino = "08:00",
                actividad = "", grupo = "x".repeat(256), asistentes = "21"
            ),
            espacio,
            viernes
        )
        assertNull(resultado.solicitud)
        assertEquals(
            setOf(CampoSolicitud.FECHA, CampoSolicitud.TERMINO, CampoSolicitud.ACTIVIDAD,
                CampoSolicitud.GRUPO, CampoSolicitud.ASISTENTES),
            resultado.errores.keys
        )
    }

    @Test
    fun validarSolicitud_exigeEspacioHorasYCantidadPositiva() {
        val resultado = validarSolicitud(
            borrador.copy(inicio = "", termino = "", asistentes = "0"),
            null,
            viernes
        )
        assertEquals(
            setOf(CampoSolicitud.ESPACIO, CampoSolicitud.INICIO, CampoSolicitud.TERMINO, CampoSolicitud.ASISTENTES),
            resultado.errores.keys
        )
    }
}
