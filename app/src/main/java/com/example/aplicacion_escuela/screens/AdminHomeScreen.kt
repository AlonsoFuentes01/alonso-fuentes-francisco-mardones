package com.example.aplicacion_escuela.screens

import androidx.compose.runtime.Composable

@Composable
fun AdminHomeScreen(
    name: String,
    onLogout: () -> Unit,
    onAbrirVista: (VistaReservas) -> Unit,
    onGestionarPerfil: () -> Unit
) {
    HomeShell(name, "Cuenta Inspector", onGestionarPerfil, onGestionarPerfil, onLogout) {
        VistaReservas.entries.filter { it.inspector }.forEach { vista ->
            HomeButton(vista.titulo) { onAbrirVista(vista) }
        }
    }
}
