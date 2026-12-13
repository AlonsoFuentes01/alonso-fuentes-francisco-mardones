package com.example.aplicacion_escuela.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.example.aplicacion_escuela.R
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.KeyboardType
import com.example.aplicacion_escuela.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import retrofit2.HttpException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class VistaReservas(val ruta: String, val titulo: String, val inspector: Boolean, val estado: String? = null) {
    SOLICITAR("solicitar", "Solicitar reserva", false),
    MIS_SOLICITUDES("mis-solicitudes", "Mis solicitudes", false),
    RESERVADOS("mis-reservas", "Espacios reservados", false, "ACEPTADA"),
    PENDIENTES("pendientes", "Solicitudes pendientes", true, "PENDIENTE"),
    ACEPTADAS("aceptadas", "Reservas aceptadas", true, "ACEPTADA"),
    HISTORIAL("historial", "Historial de reservas", true),
    CALENDARIO("calendario", "Calendario", false),
    QUEJAS_DOCENTE("quejas-docente", "Quejas", false),
    QUEJAS_INSPECTOR("quejas-inspector", "Quejas", true)
}

@Composable
fun ReservasScreen(
    api: ReservasApi,
    token: String?,
    vista: VistaReservas,
    cuenta: String,
    seleccionCalendario: SeleccionCalendario? = null,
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
    LaunchedEffect(dao, cuenta, seleccionCalendario) {
        if (dao != null) {
            borrador = try {
                val local = dao.buscar(cuenta) ?: BorradorReserva(cuenta)
                estadoLocal = local.estadoLocal
                local.conSeleccionCalendario(seleccionCalendario)
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (_: Exception) {
                avisoBorrador = "No se pudo recuperar el borrador local."
                BorradorReserva(cuenta).conSeleccionCalendario(seleccionCalendario)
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

    fun tokenRemoto() = token ?: throw java.io.IOException("Sesión local")

    suspend fun actualizar() {
        espacios = try {
            api.espacios(tokenRemoto())
        } catch (fallo: Exception) {
            if (permiteModoLocal(fallo) && dao != null) {
                espacios = dao.buscarEspacios(cuenta).map { EspacioReserva(it.id, it.nombre, it.capacidad) }
            }
            throw fallo
        }
        dao?.guardarEspacios(cuenta, espacios)
        if (vista != VistaReservas.SOLICITAR) reservas = api.consultar(tokenRemoto())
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
            api.espacios(tokenRemoto())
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
            api.solicitar(tokenRemoto(), solicitud)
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

    MaterialTheme(colorScheme = coloresAcceso) {
        MarcoReservas(vista, ocupado, onVolver, actualizar = { operar { actualizar(); sincronizarPendiente() } }) {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            aviso?.let { Text(it) }
            if (ocupado) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (vista == VistaReservas.SOLICITAR) {
                ClimaHuerto(clima)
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
                        consultarOcupados = { id, fecha -> api.ocupados(tokenRemoto(), id, fecha) },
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
                val filtradas = reservas.filter { vista.estado == null || it.estado == vista.estado }
                val agenda = vista == VistaReservas.RESERVADOS || vista == VistaReservas.ACEPTADAS
                val visibles = if (agenda) filtradas.sortedWith(compareBy({ it.fecha }, { it.inicio }, { it.id })) else filtradas
                if (visibles.isEmpty() && !ocupado && error == null) {
                    if (vista == VistaReservas.PENDIENTES) {
                        Column(Modifier.fillMaxWidth().background(coloresAcceso.surfaceVariant, RoundedCornerShape(14.dp)).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(painterResource(R.drawable.doc_lista), null, tint = coloresAcceso.primary)
                            Text("No hay solicitudes pendientes")
                        }
                    } else Text(when (vista) {
                        VistaReservas.ACEPTADAS -> "No hay reservas aceptadas."
                        VistaReservas.RESERVADOS -> "Aún no tienes espacios reservados."
                        else -> "No hay solicitudes en esta vista."
                    })
                }
                visibles.forEach { reserva ->
                    key(reserva.id) {
                        val espacio = espacios.find { it.id == reserva.espacioId }?.nombre ?: "Espacio ${reserva.espacioId}"
                        TarjetaDetalleReserva(reserva, espacio, agenda, vista.inspector)
                        if (vista == VistaReservas.PENDIENTES) {
                            ControlesDecision(!ocupado) { decision ->
                                val pregunta = if (decision.aceptada) "¿Aceptar la solicitud?" else "¿Rechazar la solicitud?"
                                confirmacion = pregunta to {
                                    val resuelta = api.resolver(tokenRemoto(), reserva.id, decision)
                                    reservas = reservas.map { if (it.id == resuelta.id) resuelta else it }
                                }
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
    var campos by remember(borrador) { mutableStateOf(borrador) }
    var intentoEnvio by remember(borrador) { mutableStateOf(false) }
    var menuEspacios by remember { mutableStateOf(false) }
    val contexto = LocalContext.current
    val zona = ZoneId.of("America/Santiago")
    val hoy = LocalDate.now(zona)
    val espacio = espacios.find { it.id == campos.espacioId }
    val validacion = validarSolicitud(campos, espacio, hoy)
    val errores = if (intentoEnvio) validacion.errores else emptyMap()
    val dia = runCatching { LocalDate.parse(campos.fecha) }.getOrNull()
    val fechaVisible = dia?.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    val editable = !ocupado && !guardandoBorrador
    val scope = rememberCoroutineScope()
    val consulta = espacio?.id to dia
    val consultaActual = rememberUpdatedState(consulta)
    var disponibilidad by remember(consulta) { mutableStateOf<String?>(null) }

    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = coloresAcceso.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Espacio y horario", color = coloresAcceso.primary, style = MaterialTheme.typography.titleMedium)
            Box {
                SelectorReserva(
                    etiqueta = "Espacio",
                    valor = espacio?.let { "${it.nombre} · hasta ${it.capacidad} personas" },
                    error = errores[CampoSolicitud.ESPACIO],
                    habilitado = editable && espacios.isNotEmpty(),
                    onClick = { menuEspacios = true }
                )
                DropdownMenu(expanded = menuEspacios, onDismissRequest = { menuEspacios = false }) {
                    espacios.forEach { opcion ->
                        DropdownMenuItem(
                            text = { Text("${opcion.nombre} · hasta ${opcion.capacidad} personas") },
                            onClick = {
                                campos = campos.copy(espacioId = opcion.id)
                                menuEspacios = false
                            }
                        )
                    }
                }
            }
            if (espacios.isEmpty()) {
                Text("Actualiza el catálogo para elegir un espacio.", style = MaterialTheme.typography.bodySmall)
            }
            SelectorReserva("Fecha", fechaVisible, errores[CampoSolicitud.FECHA], editable) {
                val minimo = primerDiaReservable(LocalDate.now(zona))
                val seleccion = dia?.takeUnless { it.isBefore(minimo) } ?: minimo
                DatePickerDialog(
                    contexto,
                    { _, anio, mes, diaMes ->
                        campos = campos.copy(fecha = LocalDate.of(anio, mes + 1, diaMes).toString())
                    },
                    seleccion.year, seleccion.monthValue - 1, seleccion.dayOfMonth
                ).apply {
                    datePicker.minDate = minimo.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                }.show()
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SelectorReserva(
                    "Inicio", campos.inicio.takeIf { it.isNotBlank() },
                    errores[CampoSolicitud.INICIO], editable, Modifier.weight(1f)
                ) {
                    val hora = runCatching { LocalTime.parse(campos.inicio) }.getOrDefault(LocalTime.of(8, 0))
                    TimePickerDialog(
                        contexto,
                        { _, h, m -> campos = campos.copy(inicio = LocalTime.of(h, m).toString()) },
                        hora.hour, hora.minute, true
                    ).show()
                }
                SelectorReserva(
                    "Término", campos.termino.takeIf { it.isNotBlank() },
                    errores[CampoSolicitud.TERMINO], editable, Modifier.weight(1f)
                ) {
                    val hora = runCatching { LocalTime.parse(campos.termino) }.getOrElse {
                        runCatching { LocalTime.parse(campos.inicio).plusHours(1) }.getOrDefault(LocalTime.of(9, 0))
                    }
                    TimePickerDialog(
                        contexto,
                        { _, h, m -> campos = campos.copy(termino = LocalTime.of(h, m).toString()) },
                        hora.hour, hora.minute, true
                    ).show()
                }
            }
            val id = espacio?.id
            if (id != null && dia != null && validacion.errores[CampoSolicitud.FECHA] == null) {
                TextButton(enabled = editable && disponibilidad != "Consultando…", onClick = {
                    disponibilidad = "Consultando…"
                    scope.launch {
                        val resultado = try {
                            val horarios = consultarOcupados(id, dia.toString())
                            if (horarios.isEmpty()) "Sin solicitudes para esta fecha."
                            else "Ocupado: " + horarios.joinToString { "${it.inicio.take(5)} a ${it.termino.take(5)}" }
                        } catch (cancelacion: CancellationException) {
                            throw cancelacion
                        } catch (fallo: Exception) {
                            mensajeErrorReserva(fallo)
                        }
                        if (consultaActual.value == consulta) disponibilidad = resultado
                    }
                }) { Text("Consultar horarios ocupados") }
            }
            disponibilidad?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }

    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = coloresAcceso.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Datos de la reserva", color = coloresAcceso.primary, style = MaterialTheme.typography.titleMedium)
            CampoReserva("Actividad", campos.actividad, errores[CampoSolicitud.ACTIVIDAD], editable, colores = coloresDatosReserva()) {
                campos = campos.copy(actividad = it)
            }
            CampoReserva("Curso o grupo", campos.grupo, errores[CampoSolicitud.GRUPO], editable, colores = coloresDatosReserva()) {
                campos = campos.copy(grupo = it)
            }
            CampoReserva(
                "Participantes", campos.asistentes, errores[CampoSolicitud.ASISTENTES], editable,
                KeyboardType.Number, colores = coloresDatosReserva()
            ) { campos = campos.copy(asistentes = it) }
        }
    }

    Button(
        enabled = editable,
        onClick = {
            intentoEnvio = true
            val hoyActual = LocalDate.now(zona)
            validarSolicitud(campos, espacio, hoyActual).solicitud?.let(enviar)
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    ) { Text("Enviar solicitud") }

    OutlinedButton(
        enabled = editable,
        onClick = { guardarBorrador(campos) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    ) { Text(if (guardandoBorrador) "Guardando…" else "Guardar borrador") }
}

@Composable
private fun SelectorReserva(
    etiqueta: String,
    valor: String?,
    error: String?,
    habilitado: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(modifier) {
        Text(etiqueta, style = MaterialTheme.typography.labelLarge)
        OutlinedButton(
            onClick = onClick,
            enabled = habilitado,
            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(valor ?: "Seleccionar", Modifier.weight(1f))
            Icon(painterResource(R.drawable.reserva_desplegar), null, Modifier.size(16.dp))
        }
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ControlesDecision(habilitado: Boolean, decidir: (DecisionReserva) -> Unit) {
    var justificacion by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CampoReserva("Justificación para rechazar", justificacion, habilitado = habilitado) { justificacion = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = habilitado, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp),
                onClick = { decidir(DecisionReserva(true, null)) }) { Text("Aceptar") }
            OutlinedButton(enabled = habilitado && justificacion.isNotBlank(), modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                onClick = { decidir(DecisionReserva(false, justificacion.trim())) }) { Text("Rechazar") }
        }
    }
}

@Composable
private fun coloresDatosReserva() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White
)

@Composable
internal fun CampoReserva(
    etiqueta: String,
    valor: String,
    error: String? = null,
    habilitado: Boolean = true,
    teclado: KeyboardType = KeyboardType.Text,
    colores: TextFieldColors = OutlinedTextFieldDefaults.colors(),
    cambiar: (String) -> Unit
) {
    OutlinedTextField(
        value = valor,
        onValueChange = cambiar,
        colors = colores,
        label = { Text(etiqueta) },
        isError = error != null,
        supportingText = error?.let { mensaje -> { Text(mensaje) } },
        enabled = habilitado,
        keyboardOptions = KeyboardOptions(keyboardType = teclado),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}
