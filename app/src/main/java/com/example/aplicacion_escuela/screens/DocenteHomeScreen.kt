package com.example.aplicacion_escuela.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.aplicacion_escuela.R
import com.example.aplicacion_escuela.data.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal data class ResumenDocente(val titulo: String, val detalle: String? = null, val cargando: Boolean = false)

internal fun proximaSolicitud(reservas: List<DetalleReserva>, ahora: LocalDateTime): DetalleReserva? {
    val vigentes = reservas.filter {
        (it.estado == "ACEPTADA" || it.estado == "PENDIENTE") &&
            LocalDateTime.parse(it.fecha + "T" + it.termino).isAfter(ahora)
    }
    return vigentes.minWithOrNull(compareBy<DetalleReserva> { it.estado != "ACEPTADA" }
        .thenBy { LocalDateTime.parse(it.fecha + "T" + it.inicio) }.thenBy { it.id })
}

private val sinReservas = ResumenDocente("Aún no tienes espacios reservados")

@Composable
fun DocenteHomeScreen(
    name: String, api: ReservasApi, token: String?,
    onLogout: () -> Unit, onGestionarPerfil: () -> Unit, onAbrirVista: (VistaReservas) -> Unit
) {
    var resumen by remember(token) { mutableStateOf(ResumenDocente("Consultando reservas…", cargando = true)) }
    val ciclo = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(api, ciclo, token) {
        if (token == null) {
            resumen = ResumenDocente("Sesión local", "Inicia sesión con conexión para consultar tus reservas.")
            return@LaunchedEffect
        }
        ciclo.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                resumen = try {
                    val reservas = api.consultar(token)
                    val proxima = proximaSolicitud(reservas, LocalDateTime.now(ZoneId.of("America/Santiago")))
                    when {
                        proxima == null -> sinReservas
                        proxima.estado == "PENDIENTE" -> ResumenDocente("Solicitud pendiente de aprobación")
                        else -> {
                            val nombre = try {
                                api.espacios(token).find { it.id == proxima.espacioId }?.nombre
                            } catch (e: CancellationException) { throw e }
                            catch (_: Exception) { null }
                            val fecha = LocalDate.parse(proxima.fecha).format(
                                DateTimeFormatter.ofPattern("d 'de' MMMM", Locale.forLanguageTag("es-CL")))
                            ResumenDocente(nombre ?: "Espacio #${proxima.espacioId}",
                                "$fecha · ${proxima.inicio.take(5)} a ${proxima.termino.take(5)}")
                        }
                    }
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { ResumenDocente("No se pudieron consultar tus reservas", mensajeErrorReserva(e)) }
                delay(60_000)
            }
        }
    }
    InicioDocente(name, resumen, onLogout, onGestionarPerfil, onAbrirVista)
}

@Composable
private fun IconoDocente(recurso: Int, descripcion: String? = null, modifier: Modifier = Modifier) {
    Icon(painterResource(recurso), descripcion, modifier)
}

@Composable
private fun InicioDocente(
    nombre: String, resumen: ResumenDocente, salir: () -> Unit,
    perfil: () -> Unit, abrir: (VistaReservas) -> Unit
) {
    val menu = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val cerrarMenu = { scope.launch { menu.close() }; Unit }
    val acciones = listOf(
        Triple("Inicio", R.drawable.doc_inicio, cerrarMenu),
        Triple("Solicitudes", R.drawable.doc_lista, { abrir(VistaReservas.MIS_SOLICITUDES) }),
        Triple("Reservados", R.drawable.doc_calendario, { abrir(VistaReservas.RESERVADOS) }),
        Triple("Perfil", R.drawable.doc_perfil, perfil)
    )
    MaterialTheme(colorScheme = coloresAcceso) {
        ModalNavigationDrawer(drawerState = menu, drawerContent = {
            ModalDrawerSheet(modifier = Modifier.widthIn(max = 320.dp), drawerContainerColor = Color.White,
                windowInsets = WindowInsets(0)) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    Row(Modifier.fillMaxWidth().background(coloresAcceso.primary).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Image(painterResource(R.drawable.logo_marcela_paz), "Escuela Escritora Marcela Paz",
                            Modifier.size(56.dp).background(Color.White, RoundedCornerShape(10.dp)).padding(4.dp))
                        Column(Modifier.weight(1f)) {
                            Text(nombre, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("Cuenta docente", color = Color.White)
                        }
                        IconButton(onClick = cerrarMenu) { Text("×", color = Color.White, style = MaterialTheme.typography.headlineMedium) }
                    }
                    Spacer(Modifier.height(16.dp))
                    acciones.forEachIndexed { i, (etiqueta, icono, accion) ->
                        val texto = when (i) { 1 -> "Mis solicitudes"; 2 -> "Espacios reservados"; 3 -> "Gestionar perfil"; else -> etiqueta }
                        NavigationDrawerItem(label = { Text(texto) }, icon = { IconoDocente(icono) },
                            selected = i == 0, onClick = { scope.launch { menu.close(); accion() } },
                            modifier = Modifier.padding(horizontal = 12.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = salir, modifier = Modifier.padding(16.dp)) {
                        Text("Cerrar sesión", color = coloresAcceso.error)
                    }
                }
            }
        }) {
            Scaffold(containerColor = Color.White, contentWindowInsets = WindowInsets(0),
                topBar = {
                    Row(Modifier.fillMaxWidth().background(coloresAcceso.primary,
                        RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)).padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { scope.launch { menu.open() } }) {
                            Icon(painterResource(R.drawable.doc_menu), "Abrir menú", tint = Color.White)
                        }
                        Text("¡Hola, $nombre!", Modifier.weight(1f).padding(end = 12.dp), textAlign = TextAlign.End,
                            color = Color.White, style = MaterialTheme.typography.titleLarge)
                    }
                }, bottomBar = {
                    NavigationBar(containerColor = Color.White, windowInsets = WindowInsets(0)) {
                        acciones.forEachIndexed { i, (texto, icono, accion) ->
                            NavigationBarItem(selected = i == 0, onClick = accion,
                                icon = { IconoDocente(icono) }, label = { Text(texto, maxLines = 1) })
                        }
                    }
                }) { padding ->
                Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Próxima reserva", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Column(Modifier.fillMaxWidth().background(coloresAcceso.secondaryContainer, RoundedCornerShape(18.dp))
                        .padding(horizontal = 18.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (resumen.cargando) CircularProgressIndicator(Modifier.size(32.dp))
                        else Icon(painterResource(R.drawable.doc_calendario), null, Modifier.size(46.dp), tint = coloresAcceso.primary)
                        Text(resumen.titulo, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                        resumen.detalle?.let { Text(it, textAlign = TextAlign.Center) }
                    }
                    Button(onClick = { abrir(VistaReservas.SOLICITAR) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp)) {
                        Text("+", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.width(10.dp))
                        Text("Solicitar reserva", style = MaterialTheme.typography.titleMedium)
                    }
                    listOf(VistaReservas.MIS_SOLICITUDES to R.drawable.doc_lista,
                        VistaReservas.RESERVADOS to R.drawable.doc_calendario).forEach { (vista, icono) ->
                        OutlinedCard(onClick = { abrir(vista) }, colors = CardDefaults.outlinedCardColors(containerColor = Color.White)) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.background(coloresAcceso.surfaceVariant, RoundedCornerShape(8.dp)).padding(8.dp)) {
                                    IconoDocente(icono)
                                }
                                Text(vista.titulo, Modifier.weight(1f).padding(horizontal = 12.dp),
                                    style = MaterialTheme.typography.titleMedium)
                                Text("›", style = MaterialTheme.typography.headlineSmall)
                            }
                        }
                    }
                }
            }
        }
        BackHandler(menu.isOpen) { cerrarMenu() }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 780)
@Composable
fun VistaPreviaInicioDocente() {
    InicioDocente("docente", sinReservas, {}, {}, {})
}
