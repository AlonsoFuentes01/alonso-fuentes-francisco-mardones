package com.example.aplicacion_escuela

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.aplicacion_escuela.data.*
import com.example.aplicacion_escuela.screens.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class InspectorReservasTest {
    @get:Rule val ui = createComposeRule()

    @Test fun abrePendientesHistorialPerfilYAceptadasDesdeElMenu() {
        val rutas = mutableListOf<String>()
        ui.setContent {
            AdminHomeScreen("inspector", { rutas.add("salir") }, { rutas.add(it.ruta) }, { rutas.add("perfil") })
        }
        ui.onNodeWithText("Pendientes").performClick()
        ui.onNodeWithText("Historial").performClick()
        ui.onNodeWithText("Perfil").performClick()
        ui.onNodeWithContentDescription("Abrir menú").performClick()
        ui.onAllNodesWithText("Reservas aceptadas").onFirst().performClick()
        ui.runOnIdle { assertEquals(listOf("pendientes", "historial", "perfil", "aceptadas"), rutas) }
    }

    @Test fun confirmaDecisionesYConservaElMotivoEnElHistorial() {
        val api = Servicio()
        val vista = mutableStateOf(VistaReservas.PENDIENTES)
        ui.setContent { ReservasScreen(api, "prueba", vista.value, "inspector") {} }
        ui.onNodeWithText("Rechazar").assertIsNotEnabled()
        ui.onNodeWithText("Aceptar").performClick()
        ui.onNodeWithText("¿Aceptar la solicitud?").assertExists()
        ui.onNodeWithText("Volver").performClick()
        assertEquals(0, api.decisiones.size)
        ui.onNodeWithText("Aceptar").performClick()
        ui.onNodeWithText("Confirmar").performClick()
        ui.onNodeWithText("No hay solicitudes pendientes").assertExists()
        ui.runOnIdle { vista.value = VistaReservas.ACEPTADAS }
        ui.onNodeWithText("Biblioteca").assertExists()
        ui.runOnIdle { api.filas += api.base.copy(id = 8); vista.value = VistaReservas.PENDIENTES }
        ui.onNode(hasSetTextAction()).performTextInput("   ")
        ui.onNodeWithText("Rechazar").assertIsNotEnabled()
        ui.onNode(hasSetTextAction()).performTextReplacement("  Sala en mantención  ")
        ui.onNodeWithText("Rechazar").performClick()
        ui.onNodeWithText("¿Rechazar la solicitud?").assertExists()
        ui.onNodeWithText("Confirmar").performClick()
        ui.onNodeWithText("No hay solicitudes pendientes").assertExists()
        ui.runOnIdle {
            assertEquals(listOf(7L to DecisionReserva(true, null), 8L to DecisionReserva(false, "Sala en mantención")), api.decisiones)
            vista.value = VistaReservas.HISTORIAL
        }
        ui.onNodeWithText("Justificación: Sala en mantención").assertExists()
        ui.onNodeWithText("Aceptar").assertDoesNotExist()
    }

    private class Servicio : ReservasApi {
        override suspend fun quejas(token: String): List<com.example.aplicacion_escuela.data.DetalleQueja> = emptyList()
        override suspend fun crearQueja(
            token: String, id: Long, datos: com.example.aplicacion_escuela.data.TextoQueja
        ): com.example.aplicacion_escuela.data.DetalleQueja = error("Creación inesperada")
        override suspend fun responderQueja(
            token: String, id: Long, datos: com.example.aplicacion_escuela.data.TextoQueja
        ): com.example.aplicacion_escuela.data.DetalleQueja = error("Respuesta inesperada")
        val base = DetalleReserva(7, 1, "2026-12-28", "10:00", "11:00", "Lectura", "4D", "docente", 15, "PENDIENTE", null)
        var filas = listOf(base)
        val decisiones = mutableListOf<Pair<Long, DecisionReserva>>()
        override suspend fun espacios(token: String) = listOf(EspacioReserva(1, "Biblioteca", 30))
        override suspend fun consultar(token: String) = filas
        override suspend fun resolver(token: String, id: Long, datos: DecisionReserva): DetalleReserva {
            decisiones.add(id to datos)
            val resuelta = filas.single { it.id == id }.copy(estado = if (datos.aceptada) "ACEPTADA" else "RECHAZADA",
                justificacion = datos.justificacion)
            filas = filas.map { if (it.id == id) resuelta else it }
            return resuelta
        }
        override suspend fun solicitar(token: String, datos: SolicitudReserva): DetalleReserva = error("Solo docente")
        override suspend fun ocupados(token: String, id: Long, fecha: String) = emptyList<HorarioReserva>()
    }
}
