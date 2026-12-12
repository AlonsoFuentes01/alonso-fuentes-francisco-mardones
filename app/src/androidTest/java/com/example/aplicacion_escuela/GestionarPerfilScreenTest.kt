package com.example.aplicacion_escuela

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.aplicacion_escuela.screens.GestionarPerfilScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class GestionarPerfilScreenTest {
    @get:Rule val pantalla = createComposeRule()

    @Test fun validaGuardaYPermiteVolver() {
        val envios = mutableListOf<Pair<String, String>>()
        var vueltas = 0
        pantalla.setContent {
            GestionarPerfilScreen({ actual, nueva -> envios.add(actual to nueva) }, { vueltas++ })
        }
        fun guardar() = pantalla.onNodeWithText("Guardar contraseña").performScrollTo().performClick()
        guardar()
        pantalla.onNodeWithText("Ingresa tu contraseña actual").assertExists()
        pantalla.onNodeWithText("Mínimo 6 caracteres").assertExists()
        val campos = pantalla.onAllNodes(hasSetTextAction())
        campos[0].performTextInput("actual123")
        campos[1].performTextInput("nueva456")
        campos[2].performTextInput("otra789")
        guardar()
        pantalla.onNodeWithText("Las contraseñas no coinciden").assertExists()
        pantalla.runOnIdle { assertEquals(0, envios.size) }
        campos[2].performTextReplacement("nueva456")
        guardar()
        pantalla.onNodeWithText("Contraseña actualizada correctamente").assertExists()
        pantalla.runOnIdle { assertEquals(listOf("actual123" to "nueva456"), envios) }
        pantalla.onNodeWithText("Volver").performScrollTo().performClick()
        pantalla.onNodeWithContentDescription("Volver").performClick()
        pantalla.runOnIdle { assertEquals(2, vueltas) }
    }
}
