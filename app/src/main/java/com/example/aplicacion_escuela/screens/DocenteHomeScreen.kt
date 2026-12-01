package com.example.aplicacion_escuela.screens

import androidx.compose.runtime.Composable

@Composable
fun DocenteHomeScreen(
    name: String,
    onLogout: () -> Unit,
    onGestionarPerfil: () -> Unit,
    onAbrirVista: (VistaReservas) -> Unit
) {
    HomeShell(name, "Cuenta Docente", onGestionarPerfil, onGestionarPerfil, onLogout) {
        VistaReservas.entries.filterNot { it.inspector }.forEach { vista ->
            HomeButton(vista.titulo) { onAbrirVista(vista) }
        }
    }
}
