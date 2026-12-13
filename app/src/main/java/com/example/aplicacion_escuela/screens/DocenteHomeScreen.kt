package com.example.aplicacion_escuela.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
    onLogout: () -> Unit,
    onGestionarPerfil: () -> Unit,
    novedades: Map<VistaReservas, Int> = emptyMap(),
    onReservasActualizadas: (List<DetalleReserva>) -> Unit = {},
    onAbrirVista: (VistaReservas) -> Unit
) {
    var resumen by remember(token) { mutableStateOf(ResumenDocente("Consultando reservas…", cargando = true)) }
    val ciclo = LocalLifecycleOwner.current.lifecycle
    val publicarReservas by rememberUpdatedState(onReservasActualizadas)
    LaunchedEffect(api, ciclo, token) {
        if (token == null) {
            resumen = ResumenDocente("Sesión local", "Inicia sesión con conexión para consultar tus reservas.")
            return@LaunchedEffect
        }
        ciclo.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                resumen = try {
                    val reservas = api.consultar(token)
                    publicarReservas(reservas)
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
    InicioDocente(name, resumen, onLogout, onGestionarPerfil, onAbrirVista, novedades)
}

@Composable
private fun IconoDocente(recurso: Int, descripcion: String? = null, modifier: Modifier = Modifier) {
    Icon(painterResource(recurso), descripcion, modifier)
}

@Composable
private fun InicioDocente(
    nombre: String, resumen: ResumenDocente, salir: () -> Unit,
    perfil: () -> Unit, abrir: (VistaReservas) -> Unit,
    novedades: Map<VistaReservas, Int> = emptyMap()
) {
    val destinos = listOf(
        DestinoInicio("Quejas", "Quejas", R.drawable.doc_lista, { abrir(VistaReservas.QUEJAS_DOCENTE) }),
        DestinoInicio("Reservados", "Espacios reservados", R.drawable.doc_calendario, { abrir(VistaReservas.RESERVADOS) })
    )
    MarcoInicio(
        nombre, "Cuenta docente", destinos, salir, perfil,
        margenContenido = PaddingValues(bottom = 20.dp)
    ) {
        FachadaInicio {
            Text(
                "Próxima reserva",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = coloresAcceso.onSurface
            )
            Column(
                modifier = Modifier.fillMaxWidth()
                    .background(coloresAcceso.secondaryContainer.copy(alpha = 0.90f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 18.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (resumen.cargando) {
                    CircularProgressIndicator(Modifier.size(32.dp))
                } else {
                    Icon(
                        painterResource(R.drawable.doc_calendario), null,
                        Modifier.size(46.dp), tint = coloresAcceso.primary
                    )
                }
                Text(resumen.titulo, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                resumen.detalle?.let { Text(it, textAlign = TextAlign.Center) }
            }
            Button(
                onClick = { abrir(VistaReservas.SOLICITAR) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("+", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.width(10.dp))
                Text("Solicitar reserva", style = MaterialTheme.typography.titleMedium)
            }
        }
        OutlinedCard(
            onClick = { abrir(VistaReservas.CALENDARIO) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            colors = CardDefaults.outlinedCardColors(containerColor = coloresAcceso.secondaryContainer.copy(alpha = 0.35f))
        ) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.background(coloresAcceso.surfaceVariant, RoundedCornerShape(8.dp)).padding(8.dp)) {
                    IconoDocente(R.drawable.doc_calendario)
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("Calendario", style = MaterialTheme.typography.titleMedium)
                    Text("Ver horarios disponibles", style = MaterialTheme.typography.bodySmall)
                }
                Text("›", style = MaterialTheme.typography.headlineSmall)
            }
        }
        listOf(VistaReservas.MIS_SOLICITUDES to R.drawable.doc_lista,
            VistaReservas.RESERVADOS to R.drawable.doc_calendario,
            VistaReservas.QUEJAS_DOCENTE to R.drawable.doc_lista).forEach { (vista, icono) ->
            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                OutlinedCard(
                    onClick = { abrir(vista) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.outlinedCardColors(containerColor = Color.White)
                ) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.background(coloresAcceso.surfaceVariant, RoundedCornerShape(8.dp)).padding(8.dp)) {
                            IconoDocente(icono)
                        }
                        Text(vista.titulo, Modifier.weight(1f).padding(horizontal = 12.dp),
                            style = MaterialTheme.typography.titleMedium)
                        Text("›", style = MaterialTheme.typography.headlineSmall)
                    }
                }
                InsigniaNovedades(novedades[vista] ?: 0)
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 780)
@Composable
fun VistaPreviaInicioDocente() {
    InicioDocente("docente", sinReservas, {}, {}, {})
}
