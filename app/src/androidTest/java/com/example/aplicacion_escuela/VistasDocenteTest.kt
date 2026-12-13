package com.example.aplicacion_escuela

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.aplicacion_escuela.data.*
import com.example.aplicacion_escuela.screens.ReservasScreen
import com.example.aplicacion_escuela.screens.VistaReservas
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class VistasDocenteTest {
    @get:Rule val ui = createComposeRule()
    private val api = ServicioPrueba()

    @Test fun listasMuestranElEstadoYFiltranLasReservas() {
        val vista = mutableStateOf(VistaReservas.MIS_SOLICITUDES)
        var vueltas = 0
        ui.setContent { ReservasScreen(api, "prueba", vista.value, "docente") { vueltas++ } }
        ui.onNodeWithText("Pendiente").assertExists()
        ui.onNodeWithText("Aceptada").assertExists()
        ui.onNodeWithContentDescription("Actualizar").performClick()
        ui.runOnIdle { assertEquals(2, api.consultas); vista.value = VistaReservas.RESERVADOS }
        ui.onNodeWithText("Biblioteca").assertExists()
        ui.onNodeWithText("Pendiente").assertDoesNotExist()
        ui.onNodeWithText("25").assertExists()
        ui.onNodeWithContentDescription("Volver").performClick()
        ui.runOnIdle { assertEquals(1, vueltas) }
    }

    @Test fun formularioPermiteSeleccionarGuardarYConfirmar() {
        val dao = ReservasDatabase.obtener(InstrumentationRegistry.getInstrumentation().targetContext).borradores()
        val cuenta = UUID.randomUUID().toString()
        val fecha = primerDiaReservable(LocalDate.now(ZoneId.of("America/Santiago"))).toString()
        runBlocking { dao.guardar(BorradorReserva(cuenta, null, fecha, "09:00", "10:00", "Lectura", "4D", "15")) }
        ui.setContent { ReservasScreen(api, "prueba", VistaReservas.SOLICITAR, cuenta) {} }
        fun esperar(texto: String) {
            ui.waitUntil(10000) { ui.onAllNodesWithText(texto).fetchSemanticsNodes().isNotEmpty() }
        }
        fun pulsar(texto: String) = ui.onNodeWithText(texto).performScrollTo().performClick()
        esperar("Seleccionar")
        pulsar("Seleccionar")
        ui.onNodeWithText("Biblioteca · hasta 30 personas").performClick()
        pulsar("Consultar horarios ocupados")
        esperar("Sin solicitudes para esta fecha.")
        pulsar("Guardar borrador")
        esperar("Borrador guardado en este dispositivo.")
        assertEquals(1L, runBlocking { dao.buscar(cuenta) }?.espacioId)
        pulsar("Enviar solicitud")
        ui.onNodeWithText("Confirmar").performClick()
        esperar("Solicitud #6 enviada. Puedes seguirla en Mis solicitudes.")
        ui.runOnIdle { assertEquals(1, api.envios) }
    }

    private class ServicioPrueba : ReservasApi {
        override suspend fun quejas(token: String): List<com.example.aplicacion_escuela.data.DetalleQueja> = emptyList()
        override suspend fun crearQueja(
            token: String, id: Long, datos: com.example.aplicacion_escuela.data.TextoQueja
        ): com.example.aplicacion_escuela.data.DetalleQueja = error("Creación inesperada")
        override suspend fun responderQueja(
            token: String, id: Long, datos: com.example.aplicacion_escuela.data.TextoQueja
        ): com.example.aplicacion_escuela.data.DetalleQueja = error("Respuesta inesperada")
        var consultas = 0
        var envios = 0
        val aceptada = DetalleReserva(6, 1, "2026-12-25", "23:00", "23:55", "Lectura", "4D", "docente", 15, "ACEPTADA", null)
        override suspend fun espacios(token: String) = listOf(EspacioReserva(1, "Biblioteca", 30))
        override suspend fun consultar(token: String): List<DetalleReserva> {
            consultas++
            return listOf(aceptada, aceptada.copy(id = 7, estado = "PENDIENTE"))
        }
        override suspend fun ocupados(token: String, id: Long, fecha: String) = emptyList<HorarioReserva>()
        override suspend fun solicitar(token: String, datos: SolicitudReserva): DetalleReserva {
            envios++
            return aceptada.copy(estado = "PENDIENTE")
        }
        override suspend fun resolver(token: String, id: Long, datos: DecisionReserva): DetalleReserva = error("Solo inspectoría")
    }
}
