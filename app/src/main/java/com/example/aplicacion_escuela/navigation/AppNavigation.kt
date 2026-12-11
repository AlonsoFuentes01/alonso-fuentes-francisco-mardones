package com.example.aplicacion_escuela.navigation

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.aplicacion_escuela.R
import com.example.aplicacion_escuela.data.*
import com.example.aplicacion_escuela.screens.*

@Composable
fun AppNavigation() {
    val contexto = LocalContext.current
    val api = remember {
        ReservasApiClient(contexto.getString(R.string.usuarios_url), contexto.getString(R.string.reservas_url))
    }
    var sesion by remember { mutableStateOf<AccesoReserva?>(null) }
    // Al perder la sesión en memoria también se descarta la pila de pantallas privadas.
    val activa = sesion
    key(activa?.token) {
        val nav = rememberNavController()
        NavHost(nav, startDestination = if (activa == null) "auth" else "welcome") {
            if (activa == null) {
                composable("auth") {
                    AuthScreen(api.sesiones) { sesion = it }
                }
            } else {
                val token = "Bearer " + activa.token
                val inspector = activa.rol == "INSPECTOR"
                val perfil = { nav.navigate("perfil") }
                val salir = { sesion = null }
                composable("welcome") {
                    HomeScreen(activa.usuario) {
                        nav.navigate("home") { popUpTo("welcome") { inclusive = true } }
                    }
                }
                composable("home") {
                    if (inspector) {
                        AdminHomeScreen(activa.usuario, salir, { nav.navigate(it.ruta) }, perfil)
                    } else {
                        DocenteHomeScreen(activa.usuario.substringBefore('@'), salir, perfil) { vista ->
                            nav.navigate(vista.ruta)
                        }
                    }
                }
                VistaReservas.entries.filter { it.inspector == inspector }.forEach { vista ->
                    composable(vista.ruta) {
                        ReservasScreen(
                            api.reservas, token, vista, activa.usuario,
                            onVolver = { nav.popBackStack() }
                        )
                    }
                }
                composable("perfil") {
                    GestionarPerfilScreen(
                        onChangePassword = { actual, nueva ->
                            api.sesiones.cambiarClave(token, CambioClaveReserva(actual, nueva))
                        },
                        onBack = { nav.popBackStack() }
                    )
                }
            }
        }
    }
}
