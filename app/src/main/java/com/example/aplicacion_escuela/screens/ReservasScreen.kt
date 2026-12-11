package com.example.aplicacion_escuela.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.aplicacion_escuela.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import retrofit2.HttpException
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
fun ReservasScreen(
    api: ReservasApi,
    token: String,
    vista: VistaReservas,
    cuenta: String,
    onVolver: () -> Unit
) {
    val contexto = LocalContext.current
    val dao = remember(contexto.applicationContext, vista) {
        if (vista == VistaReservas.SOLICITAR) ReservasDatabase.obtener(contexto).borradores() else null
    }
    var borrador by remember(cuenta) { mutableStateOf<BorradorReserva?>(null) }
    var estadoLocal by remember(cuenta) { mutableStateOf("BORRADOR") }
    var avisoBorrador by remember(cuenta) { mutableStateOf<String?>(null) }
    var guardandoBorrador by remember(cuenta) { mutableStateOf(false) }
    LaunchedEffect(dao, cuenta) {
        if (dao != null) {
            borrador = try {
                val local = dao.buscar(cuenta) ?: BorradorReserva(cuenta)
                estadoLocal = local.estadoLocal
                local
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (_: Exception) {
                avisoBorrador = "No se pudo recuperar el borrador local."
                BorradorReserva(cuenta)
            }
        }
    }
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var ocupado by remember { mutableStateOf(false) }
    var espacios by remember { mutableStateOf(emptyList<EspacioReserva>()) }
    var reservas by remember { mutableStateOf(emptyList<DetalleReserva>()) }
    var clima by remember { mutableStateOf("Consultando condiciones actuales…") }
    var confirmacion by remember { mutableStateOf<Pair<String, suspend () -> Unit>?>(null) }

    suspend fun actualizar() {
        espacios = try {
            api.espacios(token)
        } catch (fallo: Exception) {
            if (permiteModoLocal(fallo) && dao != null) {
                espacios = dao.buscarEspacios(cuenta).map { EspacioReserva(it.id, it.nombre, it.capacidad) }
            }
            throw fallo
        }
        dao?.guardarEspacios(cuenta, espacios)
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

    suspend fun enviarPendiente(local: BorradorReserva) {
        val almacenamiento = requireNotNull(dao)
        val solicitud = SolicitudReserva(
            requireNotNull(local.espacioId), local.fecha, local.inicio, local.termino,
            local.actividad, local.grupo, local.asistentes.toInt()
        )

        // Si falla esta consulta, todavía no se ha intentado crear la reserva.
        espacios = try {
            api.espacios(token)
        } catch (fallo: Exception) {
            if (permiteModoLocal(fallo) && dao != null) {
                espacios = dao.buscarEspacios(cuenta).map { EspacioReserva(it.id, it.nombre, it.capacidad) }
            }
            throw fallo
        }
        dao?.guardarEspacios(cuenta, espacios)
        almacenamiento.guardar(local.copy(estadoLocal = "SIN_CONFIRMAR"))
        estadoLocal = "SIN_CONFIRMAR"
        val creada = try {
            api.solicitar(token, solicitud)
        } catch (fallo: HttpException) {
            if (fallo.code() in listOf(400, 401, 403, 404, 409)) {
                val editable = local.copy(estadoLocal = "BORRADOR")
                almacenamiento.guardar(editable)
                borrador = editable
                estadoLocal = "BORRADOR"
            }
            throw fallo
        }
        aviso = "Solicitud #${creada.id} enviada. Puedes seguirla en Mis solicitudes."
        almacenamiento.eliminar(cuenta)
        estadoLocal = "BORRADOR"
    }

    suspend fun sincronizarPendiente() {
        val local = dao?.buscar(cuenta) ?: return
        if (local.estadoLocal == "EN_COLA") {
            enviarPendiente(local)
        }
    }

    LaunchedEffect(vista, token) { operar { actualizar() } }
    LaunchedEffect(estadoLocal, token) {
        while (estadoLocal == "EN_COLA") {
            if (!ocupado) operar { sincronizarPendiente() }
            delay(10_000)
        }
    }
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
            OutlinedButton(enabled = !ocupado, onClick = { operar { actualizar(); sincronizarPendiente() } }) { Text("Actualizar") }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        aviso?.let { Text(it) }
        if (ocupado) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (vista == VistaReservas.SOLICITAR) {
            Text("Condiciones para el huerto · Open-Meteo")
            Text(clima)
            avisoBorrador?.let { Text(it) }
            val inicial = borrador
            if (estadoLocal == "EN_COLA") {
                Text("Solicitud guardada en este dispositivo. Se enviará cuando vuelva la conexión mientras estés en esta pantalla.")
            }
            if (estadoLocal == "SIN_CONFIRMAR" && aviso == null) {
                Text("El envío pudo haber llegado al servidor. Revisa Mis solicitudes antes de volver a enviarlo.")
                TextButton(enabled = !ocupado, onClick = {
                    operar {
                        val almacenamiento = requireNotNull(dao)
                        val local = almacenamiento.buscar(cuenta)
                        if (local != null) {
                            val editable = local.copy(estadoLocal = "BORRADOR")
                            almacenamiento.guardar(editable)
                            borrador = editable
                            estadoLocal = "BORRADOR"
                        }
                    }
                }) { Text("Volver a editar el borrador") }
            }
            if (dao != null && inicial != null && aviso == null && estadoLocal == "BORRADOR") {
                FormularioReserva(
                    espacios = espacios,
                    ocupado = ocupado,
                    guardandoBorrador = guardandoBorrador,
                    borrador = inicial,
                    consultarOcupados = { id, fecha -> api.ocupados(token, id, fecha) },
                    guardarBorrador = { campos ->
                        if (!guardandoBorrador && !ocupado) {
                            guardandoBorrador = true
                            avisoBorrador = null
                            scope.launch {
                                try {
                                    dao.guardar(campos)
                                    avisoBorrador = "Borrador guardado en este dispositivo."
                                } catch (cancelacion: CancellationException) {
                                    throw cancelacion
                                } catch (_: Exception) {
                                    avisoBorrador = "No se pudo guardar el borrador."
                                } finally {
                                    guardandoBorrador = false
                                }
                            }
                        }
                    }
                ) { solicitud ->
                    confirmacion = "¿Enviar esta solicitud de reserva?" to {
                        val local = BorradorReserva(
                            cuenta, solicitud.espacioId, solicitud.fecha, solicitud.inicio,
                            solicitud.termino, solicitud.actividad, solicitud.grupo,
                            solicitud.participantes.toString(), estadoLocal = "EN_COLA"
                        )
                        dao.guardar(local)
                        estadoLocal = "EN_COLA"
                        enviarPendiente(local)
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
    guardandoBorrador: Boolean,
    borrador: BorradorReserva,
    consultarOcupados: suspend (Long, String) -> List<HorarioReserva>,
    guardarBorrador: (BorradorReserva) -> Unit,
    enviar: (SolicitudReserva) -> Unit
) {
    var espacioId by remember(borrador) { mutableStateOf(borrador.espacioId) }
    var fecha by remember(borrador) { mutableStateOf(borrador.fecha) }
    var inicio by remember(borrador) { mutableStateOf(borrador.inicio) }
    var termino by remember(borrador) { mutableStateOf(borrador.termino) }
    var actividad by remember(borrador) { mutableStateOf(borrador.actividad) }
    var grupo by remember(borrador) { mutableStateOf(borrador.grupo) }
    var asistentes by remember(borrador) { mutableStateOf(borrador.asistentes) }
    var error by remember { mutableStateOf<String?>(null) }
    Text("Espacios y capacidad", style = MaterialTheme.typography.titleLarge)
    espacios.forEach { espacio ->
        FilterChip(
            selected = espacioId == espacio.id,
            onClick = { espacioId = espacio.id },
            label = { Text("${espacio.nombre} · hasta ${espacio.capacidad} personas") }
        )
    }
    CampoReserva("Fecha (AAAA-MM-DD)", fecha) { fecha = it }
    val scope = rememberCoroutineScope()
    var disponibilidad by remember(espacioId, fecha) { mutableStateOf<String?>(null) }
    val dia = runCatching { LocalDate.parse(fecha.trim()) }.getOrNull()
    val idConsultado = espacioId
    val consultaActual = rememberUpdatedState(idConsultado to dia)
    OutlinedButton(enabled = idConsultado != null && dia != null && disponibilidad != "Consultando…", onClick = {
        if (idConsultado != null && dia != null) {
            disponibilidad = "Consultando…"
            scope.launch {
                val mensaje = try {
                    val horarios = consultarOcupados(idConsultado, dia.toString())
                    if (horarios.isEmpty()) "Sin solicitudes para esta fecha."
                    else "Horarios ocupados: " + horarios.joinToString { "${it.inicio.take(5)} a ${it.termino.take(5)}" }
                } catch (cancelacion: CancellationException) {
                    throw cancelacion
                } catch (fallo: Exception) {
                    mensajeErrorReserva(fallo)
                }
                if (consultaActual.value == (idConsultado to dia)) disponibilidad = mensaje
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
    OutlinedButton(enabled = !guardandoBorrador && !ocupado, onClick = {
        guardarBorrador(BorradorReserva(borrador.cuenta, espacioId, fecha, inicio, termino, actividad, grupo, asistentes))
    }) { Text(if (guardandoBorrador) "Guardando…" else "Guardar borrador") }
    Button(enabled = !ocupado && !guardandoBorrador && espacios.isNotEmpty(), onClick = {
        val espacio = espacios.find { it.id == espacioId }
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
