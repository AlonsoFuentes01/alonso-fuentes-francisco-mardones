package com.example.aplicacion_escuela.screens

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.aplicacion_escuela.R

@Composable
fun AdminHomeScreen(
    name: String,
    onLogout: () -> Unit,
    onAbrirVista: (VistaReservas) -> Unit,
    onGestionarPerfil: () -> Unit,
    pendientesNuevas: Int = 0,
    quejasNuevas: Int = 0
) {
    val destinos = listOf(
        DestinoInicio("Pendientes", VistaReservas.PENDIENTES.titulo, R.drawable.doc_lista, { onAbrirVista(VistaReservas.PENDIENTES) }),
        DestinoInicio("Aceptadas", VistaReservas.ACEPTADAS.titulo, R.drawable.doc_calendario, { onAbrirVista(VistaReservas.ACEPTADAS) }, enBarra = false),
        DestinoInicio("Quejas", "Quejas", R.drawable.doc_lista, { onAbrirVista(VistaReservas.QUEJAS_INSPECTOR) }, enBarra = false),
        DestinoInicio("Historial", VistaReservas.HISTORIAL.titulo, R.drawable.inspector_historial, { onAbrirVista(VistaReservas.HISTORIAL) })
    )
    MarcoInicio(
        name, "Cuenta inspector", destinos, onLogout, onGestionarPerfil,
        margenContenido = PaddingValues(bottom = 20.dp)
    ) {
        FachadaInicio {
            destinos.forEachIndexed { indice, destino ->
                val principal = indice == 0
                Box(Modifier.fillMaxWidth()) {
                    Card(onClick = destino.abrir, modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (principal) coloresAcceso.primary else coloresAcceso.secondaryContainer,
                            contentColor = if (principal) Color.White else coloresAcceso.onSurface
                        )) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (principal) 24.dp else 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.background(coloresAcceso.surfaceVariant, RoundedCornerShape(12.dp)).padding(12.dp)) {
                                Icon(painterResource(destino.icono), null, tint = coloresAcceso.primary)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(destino.titulo, style = if (principal) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium)
                                if (principal) Text("Revisar solicitudes", style = MaterialTheme.typography.bodyMedium)
                            }
                            Text("›", style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                    if (principal) InsigniaNovedades(pendientesNuevas)
                    if (destino.titulo == "Quejas") InsigniaNovedades(quejasNuevas)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.Center) {
            Box(Modifier.graphicsLayer { scaleX = -1f }) { DetalleLaurel() }
            DetalleLaurel()
        }
    }
}
