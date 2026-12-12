package com.example.aplicacion_escuela.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.aplicacion_escuela.R
import com.example.aplicacion_escuela.data.DetalleReserva
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val idiomaReserva = Locale.forLanguageTag("es-CL")
private val fechaBreve = DateTimeFormatter.ofPattern("d MMM yyyy", idiomaReserva)
private val mesBreve = DateTimeFormatter.ofPattern("MMM", idiomaReserva)

@Composable
internal fun MarcoReservas(vista: VistaReservas, ocupado: Boolean, volver: () -> Unit,
    actualizar: () -> Unit, contenido: @Composable ColumnScope.() -> Unit) {
    if (vista.inspector) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(vista.titulo, style = MaterialTheme.typography.headlineMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = volver) { Text("Volver") }
                OutlinedButton(enabled = !ocupado, onClick = actualizar) { Text("Actualizar") }
            }
            contenido()
        }
        return
    }
    Column(Modifier.fillMaxSize().background(Color.White)) {
        Row(Modifier.fillMaxWidth().background(coloresAcceso.primary).padding(4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = volver) {
                Icon(painterResource(R.drawable.perfil_volver), "Volver", tint = Color.White)
            }
            Text(vista.titulo, Modifier.weight(1f), color = Color.White,
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            IconButton(onClick = actualizar, enabled = !ocupado) {
                Icon(painterResource(R.drawable.reserva_actualizar), "Actualizar",
                    tint = Color.White.copy(alpha = if (ocupado) .55f else 1f))
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp), content = contenido)
    }
}

@Composable
internal fun ClimaHuerto(clima: String) {
    Row(Modifier.fillMaxWidth().background(coloresAcceso.secondaryContainer, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(painterResource(R.drawable.reserva_sol), null, Modifier.size(28.dp), tint = coloresAcceso.primary)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Clima del huerto", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Text("Open-Meteo", color = coloresAcceso.primary, style = MaterialTheme.typography.labelSmall)
            }
            Text(clima, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun DatoSolicitud(icono: Int, dato: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icono), null, Modifier.size(18.dp), tint = coloresAcceso.onSurfaceVariant)
        Text(dato, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun TarjetaDocente(reserva: DetalleReserva, espacio: String, agenda: Boolean) {
    val fecha = runCatching { LocalDate.parse(reserva.fecha) }.getOrNull()
    val horario = "${reserva.inicio.take(5)} a ${reserva.termino.take(5)}"
    val grupo = "${reserva.actividad} · ${reserva.grupo}"
    val participantes = "${reserva.participantes} participantes · ${reserva.solicitante}"
    OutlinedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.White)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (agenda) {
                Column(Modifier.background(coloresAcceso.secondaryContainer, RoundedCornerShape(10.dp)).padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    if (fecha == null) Text(reserva.fecha) else {
                        Text(fecha.dayOfMonth.toString().padStart(2, '0'), style = MaterialTheme.typography.headlineMedium,
                            color = coloresAcceso.primary, fontWeight = FontWeight.Bold)
                        Text(fecha.format(mesBreve).trimEnd('.').uppercase(idiomaReserva), style = MaterialTheme.typography.titleSmall)
                        Text(fecha.year.toString(), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (agenda) espacio else "#${reserva.id} · $espacio", Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (agenda) {
                        Icon(painterResource(R.drawable.reserva_aceptada), "Aceptada", Modifier.size(20.dp), tint = coloresAcceso.primary)
                    } else {
                        val fondo = when (reserva.estado) {
                            "ACEPTADA" -> coloresAcceso.secondaryContainer
                            "PENDIENTE" -> Color(0xFFFFEBC2)
                            "RECHAZADA" -> coloresAcceso.errorContainer
                            else -> coloresAcceso.surfaceVariant
                        }
                        Text(reserva.estado.lowercase(idiomaReserva).replaceFirstChar { it.titlecase(idiomaReserva) },
                            Modifier.background(fondo, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (!agenda) DatoSolicitud(R.drawable.doc_calendario, fecha?.format(fechaBreve) ?: reserva.fecha)
                DatoSolicitud(R.drawable.reserva_reloj, horario)
                DatoSolicitud(R.drawable.doc_lista, grupo)
                DatoSolicitud(R.drawable.doc_perfil, if (agenda) "#${reserva.id} · $participantes" else participantes)
                reserva.justificacion?.takeIf { it.isNotBlank() }?.let {
                    Text("Justificación: $it", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
