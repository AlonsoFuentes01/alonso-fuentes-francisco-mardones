package com.example.aplicacion_escuela.screens

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Badge
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.aplicacion_escuela.data.DetalleReserva

internal fun novedadesPorVista(
    reservas: List<DetalleReserva>,
    inspector: Boolean
): Map<VistaReservas, Set<Long>> {
    if (inspector) {
        return mapOf(
            VistaReservas.PENDIENTES to reservas.filter { it.estado == "PENDIENTE" }
                .mapTo(mutableSetOf()) { it.id }
        )
    }
    return mapOf(
        VistaReservas.MIS_SOLICITUDES to reservas.filter { it.estado == "RECHAZADA" }
            .mapTo(mutableSetOf()) { it.id },
        VistaReservas.RESERVADOS to reservas.filter { it.estado == "ACEPTADA" }
            .mapTo(mutableSetOf()) { it.id }
    )
}

@Composable
internal fun recordarNovedades(cuenta: String, inspector: Boolean): NovedadesInicio {
    val contexto = LocalContext.current.applicationContext
    return remember(contexto, cuenta, inspector) {
        NovedadesInicio(
            contexto.getSharedPreferences("novedades_reservas", android.content.Context.MODE_PRIVATE),
            cuenta,
            inspector
        )
    }
}

internal class NovedadesInicio(
    private val preferencias: android.content.SharedPreferences,
    private val cuenta: String,
    private val inspector: Boolean
) {
    private var actuales by mutableStateOf(emptyMap<VistaReservas, Set<Long>>())
    private val vistaQuejas = if (inspector) VistaReservas.QUEJAS_INSPECTOR else VistaReservas.QUEJAS_DOCENTE
    private var vistas by mutableStateOf(
        (novedadesPorVista(emptyList(), inspector).keys + vistaQuejas).associateWith { vista ->
            preferencias.getStringSet(clave(vista), emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
        }
    )

    val cantidades: Map<VistaReservas, Int>
        get() = actuales.mapValues { (vista, ids) -> (ids - vistas[vista].orEmpty()).size }

    fun actualizar(reservas: List<DetalleReserva>) {
        actuales = actuales + novedadesPorVista(reservas, inspector)
    }

    fun actualizarQuejas(quejas: List<com.example.aplicacion_escuela.data.DetalleQueja>) {
        val ids = quejas.filter { if (inspector) it.respondida == null else it.respondida != null }
            .mapTo(mutableSetOf()) { it.reservaId }
        actuales = actuales + (vistaQuejas to ids)
    }

    fun marcarVista(vista: VistaReservas) {
        val ids = actuales[vista] ?: return
        val leidas = vistas[vista].orEmpty() + ids
        vistas = vistas + (vista to leidas)
        preferencias.edit().putStringSet(clave(vista), leidas.mapTo(mutableSetOf()) { it.toString() }).apply()
    }

    private fun clave(vista: VistaReservas) = "${if (inspector) "inspector" else "docente"}:$cuenta:${vista.ruta}"
}

@Composable
internal fun BoxScope.InsigniaNovedades(cantidad: Int) {
    if (cantidad > 0) {
        Badge(
            modifier = Modifier.align(Alignment.TopStart).offset(x = 8.dp, y = (-6).dp).zIndex(1f)
                .semantics { contentDescription = "$cantidad novedades" }
        ) {
            Text(if (cantidad > 99) "99+" else cantidad.toString())
        }
    }
}
