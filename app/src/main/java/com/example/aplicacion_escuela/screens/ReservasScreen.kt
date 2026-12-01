package com.example.aplicacion_escuela.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.aplicacion_escuela.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

enum class VistaReservas(val ruta: String, val titulo: String, val inspector: Boolean, val estado: String? = null) {
    SOLICITAR("solicitar", "Solicitar reserva", false),
    MIS_SOLICITUDES("mis-solicitudes", "Mis solicitudes", false),
    RESERVADOS("mis-reservas", "Espacios reservados", false, "ACEPTADA"),
    PENDIENTES("pendientes", "Solicitudes pendientes", true, "PENDIENTE"),
    ACEPTADAS("aceptadas", "Reservas aceptadas", true, "ACEPTADA"),
    HISTORIAL("historial", "Historial de reservas", true)
}

@Composable
fun ReservasScreen(api: ReservasApi, token: String, vista: VistaReservas, onVolver: () -> Unit) {
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var ocupado by remember { mutableStateOf(false) }
    var espacios by remember { mutableStateOf(emptyList<EspacioReserva>()) }
    var reservas by remember { mutableStateOf(emptyList<DetalleReserva>()) }
    var clima by remember { mutableStateOf("Consultando condiciones actuales…") }
    var confirmacion by remember { mutableStateOf<Pair<String, suspend () -> Unit>?>(null) }

    suspend fun actualizar() {
        espacios = api.espacios(token)
        if (vista != VistaReservas.SOLICITAR) reservas = api.consultar(token)
    }

    fun operar(accion: suspend () -> Unit) {
        if (ocupado) return
        ocupado = true
        error = null
        scope.launch {
            try {
                accion()
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (fallo: Exception) {
                error = mensajeErrorReserva(fallo)
            } finally {
                ocupado = false
            }
        }
    }

    LaunchedEffect(vista, token) { operar { actualizar() } }
    LaunchedEffect(vista) {
        if (vista == VistaReservas.SOLICITAR) {
            clima = try {
                val actual = ClimaApiClient.api.consultarSantiago().actual
                if (actual?.temperatura != null && actual.velocidadViento != null) {
                    "Santiago: ${actual.temperatura} °C · viento ${actual.velocidadViento} km/h"
                } else "Open-Meteo no entregó condiciones actuales."
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (_: Exception) {
                "Clima no disponible."
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(vista.titulo, style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onVolver) { Text("Volver") }
            OutlinedButton(enabled = !ocupado, onClick = { operar { actualizar() } }) { Text("Actualizar") }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        aviso?.let { Text(it) }
        if (ocupado) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (vista == VistaReservas.SOLICITAR) {
            Text("Condiciones para el huerto · Open-Meteo")
            Text(clima)
            if (espacios.isNotEmpty() && aviso == null) {
                FormularioReserva(espacios, ocupado, consultarOcupados = { id, fecha ->
                    api.ocupados(token, id, fecha)
                }) { solicitud ->
                    confirmacion = "¿Enviar esta solicitud de reserva?" to {
                        val creada = api.solicitar(token, solicitud)
                        aviso = "Solicitud #${creada.id} enviada. Puedes seguirla en Mis solicitudes."
                    }
                }
            }
        } else {
            val visibles = reservas.filter { vista.estado == null || it.estado == vista.estado }
            if (visibles.isEmpty() && !ocupado && error == null) Text("No hay solicitudes en esta vista.")
            visibles.forEach { reserva ->
                key(reserva.id) {
                    val espacio = espacios.find { it.id == reserva.espacioId }?.nombre ?: "Espacio ${reserva.espacioId}"
                    TarjetaReserva(reserva, espacio, vista == VistaReservas.PENDIENTES && !ocupado) { decision ->
                        val pregunta = if (decision.aceptada) "¿Aceptar la solicitud?" else "¿Rechazar la solicitud?"
                        confirmacion = pregunta to {
                            val resuelta = api.resolver(token, reserva.id, decision)
                            reservas = reservas.map { if (it.id == resuelta.id) resuelta else it }
                        }
                    }
                }
            }
        }
    }

    confirmacion?.let { (pregunta, accion) ->
        AlertDialog(
            onDismissRequest = { confirmacion = null },
            title = { Text(pregunta) },
            confirmButton = {
                Button(onClick = {
                    confirmacion = null
                    operar(accion)
                }) { Text("Confirmar") }
            },
            dismissButton = { TextButton(onClick = { confirmacion = null }) { Text("Volver") } }
        )
    }
}

@Composable
private fun FormularioReserva(
    espacios: List<EspacioReserva>,
    ocupado: Boolean,
    consultarOcupados: suspend (Long, String) -> List<HorarioReserva>,
    enviar: (SolicitudReserva) -> Unit
) {
    var seleccionado by remember { mutableStateOf<EspacioReserva?>(null) }
    var fecha by remember { mutableStateOf("") }
    var inicio by remember { mutableStateOf("") }
    var termino by remember { mutableStateOf("") }
    var actividad by remember { mutableStateOf("") }
    var grupo by remember { mutableStateOf("") }
    var asistentes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Text("Espacios y capacidad", style = MaterialTheme.typography.titleLarge)
    espacios.forEach { espacio ->
        FilterChip(
            selected = seleccionado?.id == espacio.id,
            onClick = { seleccionado = espacio },
            label = { Text("${espacio.nombre} · hasta ${espacio.capacidad} personas") }
        )
    }
    CampoReserva("Fecha (AAAA-MM-DD)", fecha) { fecha = it }
    val scope = rememberCoroutineScope()
    var disponibilidad by remember(seleccionado?.id, fecha) { mutableStateOf<String?>(null) }
    val espacioId = seleccionado?.id
    val dia = runCatching { LocalDate.parse(fecha.trim()) }.getOrNull()
    val consultaActual = rememberUpdatedState(espacioId to dia)
    OutlinedButton(enabled = espacioId != null && dia != null && disponibilidad != "Consultando…", onClick = {
        if (espacioId != null && dia != null) {
            disponibilidad = "Consultando…"
            scope.launch {
                val mensaje = try {
                    val horarios = consultarOcupados(espacioId, dia.toString())
                    if (horarios.isEmpty()) "Sin solicitudes para esta fecha."
                    else "Horarios ocupados: " + horarios.joinToString { "${it.inicio.take(5)} a ${it.termino.take(5)}" }
                } catch (cancelacion: CancellationException) {
                    throw cancelacion
                } catch (fallo: Exception) {
                    mensajeErrorReserva(fallo)
                }
                if (consultaActual.value == (espacioId to dia)) disponibilidad = mensaje
            }
        }
    }) { Text("Consultar horarios ocupados") }
    disponibilidad?.let { Text(it) }
    CampoReserva("Hora de inicio (HH:MM)", inicio) { inicio = it }
    CampoReserva("Hora de término (HH:MM)", termino) { termino = it }
    CampoReserva("Actividad", actividad) { actividad = it }
    CampoReserva("Curso o grupo", grupo) { grupo = it }
    CampoReserva("Cantidad de participantes", asistentes) { asistentes = it }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Button(enabled = !ocupado, onClick = {
        val espacio = seleccionado
        val participantes = asistentes.toIntOrNull()
        val fechaValida = runCatching { LocalDate.parse(fecha.trim()) }.getOrNull()
        val inicioValido = runCatching { LocalTime.parse(inicio.trim()) }.getOrNull()
        val terminoValido = runCatching { LocalTime.parse(termino.trim()) }.getOrNull()
        if (espacio == null || participantes == null || participantes <= 0 ||
            fechaValida == null || inicioValido == null || terminoValido == null ||
            actividad.isBlank() || grupo.isBlank()
        ) {
            error = "Selecciona un espacio y completa los campos con el formato indicado."
        } else {
            error = null
            enviar(SolicitudReserva(espacio.id, fechaValida.toString(), inicioValido.toString(),
                terminoValido.toString(), actividad.trim(), grupo.trim(), participantes))
        }
    }) { Text("Enviar solicitud") }
}

@Composable
private fun TarjetaReserva(
    reserva: DetalleReserva,
    espacio: String,
    permiteDecision: Boolean,
    decidir: (DecisionReserva) -> Unit
) {
    var justificacion by remember { mutableStateOf("") }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("#${reserva.id} · $espacio", style = MaterialTheme.typography.titleMedium)
            Text("${reserva.fecha} · ${reserva.inicio.take(5)} a ${reserva.termino.take(5)}")
            Text("${reserva.actividad} · ${reserva.grupo} · ${reserva.participantes} participantes")
            Text("${reserva.estado} · ${reserva.solicitante}")
            reserva.justificacion?.let { Text("Justificación: $it") }
            if (permiteDecision) {
                CampoReserva("Justificación para rechazar", justificacion) { justificacion = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { decidir(DecisionReserva(true, null)) }) { Text("Aceptar") }
                    OutlinedButton(enabled = justificacion.isNotBlank(), onClick = {
                        decidir(DecisionReserva(false, justificacion.trim()))
                    }) { Text("Rechazar") }
                }
            }
        }
    }
}

@Composable
internal fun CampoReserva(etiqueta: String, valor: String, cambiar: (String) -> Unit) {
    OutlinedTextField(
        value = valor, onValueChange = cambiar, label = { Text(etiqueta) },
        singleLine = true, modifier = Modifier.fillMaxWidth()
    )
}
