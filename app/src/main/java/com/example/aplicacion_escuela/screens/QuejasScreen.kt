package com.example.aplicacion_escuela.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.aplicacion_escuela.data.*
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException

internal fun reservaAdmiteQueja(reserva: DetalleReserva, ahora: LocalDateTime): Boolean =
    reserva.estado == "ACEPTADA" &&
        runCatching { !LocalDateTime.parse("${reserva.fecha}T${reserva.termino}").isAfter(ahora) }.getOrDefault(false)

@Composable
fun QuejasScreen(api: ReservasApi, token: String?, inspector: Boolean, onVolver: () -> Unit) {
    var quejas by remember(token) { mutableStateOf(emptyList<DetalleQueja>()) }
    var reservas by remember(token) { mutableStateOf(emptyList<DetalleReserva>()) }
    var espacios by remember(token) { mutableStateOf(emptyMap<Long, String>()) }
    var ocupado by remember { mutableStateOf(false) }
    var cargado by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var seleccionado by remember { mutableStateOf<Long?>(null) }
    var texto by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun operar(accion: suspend (String) -> Unit) {
        if (ocupado || token == null) return
        ocupado = true
        error = null
        scope.launch {
            try {
                accion(token)
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (fallo: Exception) {
                error = when ((fallo as? HttpException)?.code()) {
                    400 -> "El comentario debe tener entre 1 y 1000 caracteres."
                    404 -> "No encontramos la reserva o el servicio de quejas no está desplegado."
                    409 -> "La reserva todavía no admite esta acción o ya fue atendida. Actualiza la lista."
                    else -> mensajeErrorReserva(fallo)
                }
            } finally {
                ocupado = false
            }
        }
    }

    fun actualizar() = operar { sesion ->
        quejas = api.quejas(sesion)
        if (!inspector) reservas = api.consultar(sesion)
        try {
            espacios = api.espacios(sesion).associate { it.id to it.nombre }
        } catch (cancelacion: CancellationException) {
            throw cancelacion
        } catch (_: Exception) {
            // Los identificadores de espacio siguen disponibles si falla el catálogo.
        }
        cargado = true
    }

    LaunchedEffect(token) { actualizar() }
    val ahora = LocalDateTime.now(ZoneId.of("America/Santiago"))
    val registradas = quejas.mapTo(mutableSetOf()) { it.reservaId }
    val aceptadas = reservas.filter { it.id !in registradas && it.estado == "ACEPTADA" }
        .sortedByDescending { "${it.fecha}T${it.termino}" }

    MaterialTheme(colorScheme = coloresAcceso) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                TextButton(onClick = onVolver) { Text("Volver") }
                Text("Quejas", style = MaterialTheme.typography.headlineMedium)
                if (token == null) {
                    Text("Vuelve a iniciar sesión con conexión para consultar o enviar quejas.")
                } else {
                    OutlinedButton(enabled = !ocupado, onClick = ::actualizar) { Text("Actualizar") }
                }
                if (ocupado) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }

            if (!inspector && aceptadas.isNotEmpty()) {
                item { Text("Reservas aceptadas", style = MaterialTheme.typography.titleLarge) }
                items(aceptadas, key = { "reserva-${it.id}" }) { reserva ->
                    val permiteComentario = reservaAdmiteQueja(reserva, ahora)
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(espacios[reserva.espacioId] ?: "Espacio #${reserva.espacioId}")
                            Text("Reserva #${reserva.id} · ${reserva.fecha} · ${reserva.inicio.take(5)} a ${reserva.termino.take(5)}")
                            OutlinedButton(enabled = !ocupado && permiteComentario, onClick = {
                                seleccionado = reserva.id
                                texto = ""
                                error = null
                            }) { Text("Dejar comentario") }
                            if (!permiteComentario) {
                                Text(
                                    "Podrás comentar cuando termine el horario de la reserva.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            if (quejas.isNotEmpty()) {
                item {
                    Text(if (inspector) "Quejas recibidas" else "Mis quejas", style = MaterialTheme.typography.titleLarge)
                }
                items(quejas, key = { "queja-${it.reservaId}" }) { queja ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                espacios[queja.espacioId] ?: "Espacio #${queja.espacioId}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text("Reserva #${queja.reservaId} · ${queja.fecha}")
                            if (inspector) Text(queja.solicitante)
                            Text(
                                if (queja.respondida == null) "Pendiente de respuesta" else "Respondida",
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(queja.comentario)
                            queja.respuesta?.let {
                                Text("Respuesta de Inspectoría", style = MaterialTheme.typography.labelLarge)
                                Text(it)
                            }
                            if (inspector && queja.respondida == null) {
                                Button(enabled = !ocupado, onClick = {
                                    seleccionado = queja.reservaId
                                    texto = ""
                                    error = null
                                }) { Text("Responder") }
                            }
                        }
                    }
                }
            }

            if (cargado && !ocupado && quejas.isEmpty() && aceptadas.isEmpty()) {
                item {
                    Text(if (inspector) "No hay quejas recibidas." else "Todavía no tienes reservas aceptadas para comentar.")
                }
            }
        }

        seleccionado?.let { id ->
            AlertDialog(
                onDismissRequest = { if (!ocupado) seleccionado = null },
                title = { Text(if (inspector) "Responder queja" else "Comentar reserva #$id") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = texto,
                            onValueChange = { texto = it },
                            label = { Text(if (inspector) "Respuesta" else "Comentario") },
                            minLines = 3,
                            enabled = !ocupado,
                            supportingText = { Text("${texto.length}/1000") },
                            isError = texto.length > 1000,
                            modifier = Modifier.fillMaxWidth()
                        )
                        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !ocupado && texto.trim().length in 1..1000,
                        onClick = {
                            val datos = TextoQueja(texto.trim())
                            operar { sesion ->
                                val guardada = if (inspector) api.responderQueja(sesion, id, datos)
                                    else api.crearQueja(sesion, id, datos)
                                quejas = if (inspector) quejas.map { if (it.reservaId == id) guardada else it }
                                    else listOf(guardada) + quejas
                                seleccionado = null
                                texto = ""
                            }
                        }
                    ) { Text(if (ocupado) "Enviando…" else if (inspector) "Enviar respuesta" else "Enviar queja") }
                },
                dismissButton = {
                    TextButton(enabled = !ocupado, onClick = { seleccionado = null }) { Text("Cancelar") }
                }
            )
        }
    }
}
