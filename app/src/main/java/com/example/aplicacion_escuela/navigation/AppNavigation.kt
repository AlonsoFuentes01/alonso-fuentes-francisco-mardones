package com.example.aplicacion_escuela.navigation

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.aplicacion_escuela.R
import com.example.aplicacion_escuela.data.*
import com.example.aplicacion_escuela.screens.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

@Composable
fun AppNavigation() {
    val contexto = LocalContext.current
    val api = remember {
        ReservasApiClient(
            contexto.getString(R.string.usuarios_url),
            contexto.getString(R.string.reservas_url)
        )
    }
    val acceso = remember(api) {
        AccesoLocal(api.sesiones, ReservasDatabase.obtener(contexto).cuentas())
    }
    var sesion by remember { mutableStateOf<SesionApp?>(null) }

    // Al perder la sesión en memoria también se descarta la pila de pantallas privadas.
    val activa = sesion
    key(activa?.identificador, activa?.token) {
        val nav = rememberNavController()
        var seleccionCalendario by remember { mutableStateOf<SeleccionCalendario?>(null) }
        NavHost(nav, startDestination = if (activa == null) "auth" else "welcome") {
            if (activa == null) {
                composable("auth") {
                    AuthScreen(acceso) { sesion = it }
                }
            } else {
                val token = activa.token?.let { "Bearer " + it }
                val inspector = activa.rol == "INSPECTOR"
                val perfil = { nav.navigate("perfil") }
                val salir = { sesion = null }

                composable("welcome") {
                    HomeScreen(activa, api.estado) {
                        nav.navigate("home") { popUpTo("welcome") { inclusive = true } }
                    }
                }

                composable("home") {
                    val novedades = recordarNovedades(activa.identificador, inspector)
                    val abrirVista: (VistaReservas) -> Unit = { vista ->
                        if (vista == VistaReservas.SOLICITAR) seleccionCalendario = null
                        novedades.marcarVista(vista)
                        nav.navigate(vista.ruta)
                    }
                    val ciclo = LocalLifecycleOwner.current.lifecycle
                    LaunchedEffect(ciclo, token, novedades) {
                        if (token != null) {
                            ciclo.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                                while (true) {
                                    try {
                                        novedades.actualizarQuejas(api.reservas.quejas(token))
                                    } catch (cancelacion: CancellationException) {
                                        throw cancelacion
                                    } catch (_: Exception) {
                                        // Conserva el último conteo si falla la actualización.
                                    }
                                    if (inspector) {
                                        try {
                                            novedades.actualizar(api.reservas.consultar(token))
                                        } catch (cancelacion: CancellationException) {
                                            throw cancelacion
                                        } catch (_: Exception) {
                                            // Conserva el último conteo.
                                        }
                                    }
                                    delay(60_000)
                                }
                            }
                        }
                    }
                    if (inspector) {
                        AdminHomeScreen(
                            activa.usuario, salir, abrirVista, perfil,
                            pendientesNuevas = novedades.cantidades[VistaReservas.PENDIENTES] ?: 0,
                            quejasNuevas = novedades.cantidades[VistaReservas.QUEJAS_INSPECTOR] ?: 0
                        )
                    } else {
                        DocenteHomeScreen(
                            activa.nombreVisible, api.reservas, token, salir, perfil,
                            novedades = novedades.cantidades,
                            onReservasActualizadas = novedades::actualizar,
                            onAbrirVista = abrirVista
                        )
                    }
                }

                VistaReservas.entries.filter { it.inspector == inspector }.forEach { vista ->
                    composable(vista.ruta) {
                        if (vista == VistaReservas.CALENDARIO) {
                            CalendarioScreen(
                                api.reservas, token,
                                onVolver = { nav.popBackStack() },
                                onSeleccion = { seleccion ->
                                    seleccionCalendario = seleccion
                                    nav.navigate(VistaReservas.SOLICITAR.ruta)
                                }
                            )
                        } else if (vista == VistaReservas.QUEJAS_DOCENTE || vista == VistaReservas.QUEJAS_INSPECTOR) {
                            QuejasScreen(api.reservas, token, inspector, onVolver = { nav.popBackStack() })
                        } else ReservasScreen(
                            api.reservas,
                            token,
                            vista,
                            if (activa.pendiente) "pendiente:" + activa.usuario else activa.usuario,
                            onVolver = { nav.popBackStack() },
                            seleccionCalendario = seleccionCalendario.takeIf { vista == VistaReservas.SOLICITAR }
                        )
                    }
                }

                composable("perfil") {
                    GestionarPerfilScreen(
                        onChangePassword = { actual, nueva ->
                            acceso.cambiarClave(activa, actual, nueva)
                        },
                        nombrePerfil = activa.nombreVisible,
                        fotoPerfil = activa.fotoBase64,
                        guardarPerfil = if (inspector || !activa.identificador.endsWith("@escuela.cl")) null else { nombre, foto ->
                            val actualizado = acceso.actualizarPerfil(activa, nombre, foto)
                            if (sesion?.token == activa.token && sesion?.identificador == activa.identificador) {
                                sesion = actualizado
                            }
                        },
                        onBack = { nav.popBackStack() }
                    )
                }
            }
        }
    }
}
