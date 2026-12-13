package com.example.aplicacion_escuela.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.aplicacion_escuela.data.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlinx.coroutines.CancellationException

@Composable
fun CalendarioScreen(
    api: ReservasApi,
    token: String?,
    onVolver: () -> Unit,
    onSeleccion: (SeleccionCalendario) -> Unit
) {
    val primeraFecha = primerDiaReservable(LocalDate.now(ZoneId.of("America/Santiago")))
    var fechaTexto by rememberSaveable { mutableStateOf(primeraFecha.toString()) }
    val fecha = LocalDate.parse(fechaTexto)
    val lunes = fecha.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val idioma = Locale.forLanguageTag("es-CL")
    var espacioId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selector by remember { mutableStateOf(false) }
    var reintento by remember { mutableIntStateOf(0) }
    var espacios by remember(token) { mutableStateOf(emptyList<EspacioReserva>()) }
    var errorCatalogo by remember(token) { mutableStateOf<String?>(null) }
    var cargandoCatalogo by remember(token) { mutableStateOf(false) }
    val espacio = espacios.find { it.id == espacioId }

    LaunchedEffect(token, reintento) {
        if (token == null) return@LaunchedEffect
        errorCatalogo = null
        cargandoCatalogo = true
        try {
            espacios = api.espacios(token)
            if (espacios.none { it.id == espacioId }) espacioId = espacios.firstOrNull()?.id
        } catch (cancelacion: CancellationException) {
            throw cancelacion
        } catch (fallo: Exception) {
            errorCatalogo = mensajeErrorReserva(fallo)
        } finally {
            cargandoCatalogo = false
        }
    }

    var bloques by remember(token, espacio?.id, fecha, reintento) {
        mutableStateOf<List<BloqueCalendario>?>(null)
    }
    var errorHorario by remember(token, espacio?.id, fecha, reintento) { mutableStateOf<String?>(null) }
    var elegido by remember(token, espacio?.id, fecha, reintento) { mutableStateOf<BloqueCalendario?>(null) }

    LaunchedEffect(token, espacio?.id, fecha, reintento) {
        if (token == null || espacio == null) return@LaunchedEffect
        try {
            bloques = bloquesCalendario(api.ocupados(token, espacio.id, fecha.toString()))
        } catch (cancelacion: CancellationException) {
            throw cancelacion
        } catch (fallo: Exception) {
            errorHorario = mensajeErrorReserva(fallo)
        }
    }

    MaterialTheme(colorScheme = coloresAcceso) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                Surface(color = coloresAcceso.primary, contentColor = coloresAcceso.onPrimary) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onVolver,
                            colors = ButtonDefaults.textButtonColors(contentColor = coloresAcceso.onPrimary)
                        ) { Text("Volver") }
                        Text("Calendario", style = MaterialTheme.typography.titleLarge)
                    }
                }
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (token == null) {
                        Text("Vuelve a iniciar sesión con conexión para ver los horarios disponibles.")
                    } else {
                        val anterior = lunes.minusWeeks(1)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                enabled = !anterior.plusDays(4).isBefore(primeraFecha),
                                onClick = { fechaTexto = maxOf(anterior, primeraFecha).toString() }
                            ) { Text("Anterior") }
                            Text(
                                fecha.format(DateTimeFormatter.ofPattern("MMMM yyyy", idioma)),
                                style = MaterialTheme.typography.titleMedium
                            )
                            TextButton(onClick = { fechaTexto = lunes.plusWeeks(1).toString() }) {
                                Text("Siguiente")
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            repeat(5) { indice ->
                                val dia = lunes.plusDays(indice.toLong())
                                FilterChip(
                                    selected = dia == fecha,
                                    enabled = !dia.isBefore(primeraFecha),
                                    onClick = { fechaTexto = dia.toString() },
                                    modifier = Modifier.weight(1f),
                                    label = {
                                        Text(
                                            dia.format(DateTimeFormatter.ofPattern("EEE", idioma)).trimEnd('.') +
                                                "`n" + dia.dayOfMonth,
                                            modifier = Modifier.fillMaxWidth(),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                )
                            }
                        }

                        Box {
                            OutlinedButton(
                                onClick = { selector = true },
                                enabled = espacios.isNotEmpty() && !cargandoCatalogo,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(espacio?.nombre ?: "Seleccionar espacio")
                            }
                            DropdownMenu(expanded = selector, onDismissRequest = { selector = false }) {
                                espacios.forEach { opcion ->
                                    DropdownMenuItem(
                                        text = { Text(opcion.nombre) },
                                        onClick = {
                                            espacioId = opcion.id
                                            selector = false
                                        }
                                    )
                                }
                            }
                        }

                        espacio?.let { Text("Capacidad: ${it.capacidad} personas", style = MaterialTheme.typography.bodySmall) }
                        if (cargandoCatalogo || (espacio != null && bloques == null && errorHorario == null)) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                        val error = errorCatalogo ?: errorHorario
                        if (error != null) {
                            Text(error, color = MaterialTheme.colorScheme.error)
                            OutlinedButton(onClick = { reintento += 1 }) { Text("Reintentar") }
                        } else if (!cargandoCatalogo && espacios.isEmpty()) {
                            Text("No hay espacios disponibles para consultar.")
                        } else {
                            bloques.orEmpty().forEach { bloque ->
                                val habilitado = !bloque.ocupado
                                OutlinedCard(
                                    onClick = { elegido = bloque },
                                    enabled = habilitado,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.outlinedCardColors(
                                        containerColor = if (elegido == bloque) coloresAcceso.secondaryContainer
                                        else MaterialTheme.colorScheme.surface
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${bloque.inicio} – ${bloque.termino}", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            if (habilitado) "Libre" else "Ocupado",
                                            color = if (habilitado) coloresAcceso.primary else coloresAcceso.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                val bloque = elegido
                if (bloque != null && espacio != null && errorCatalogo == null && errorHorario == null) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("${bloque.inicio} – ${bloque.termino} seleccionado")
                        Button(
                            onClick = {
                                onSeleccion(SeleccionCalendario(espacio.id, fecha, bloque.inicio, bloque.termino))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Continuar con la reserva") }
                    }
                }
            }
        }
    }
}
