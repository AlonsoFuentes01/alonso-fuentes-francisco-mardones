package com.example.aplicacion_escuela.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.aplicacion_escuela.data.EstadoUsuariosApi
import com.example.aplicacion_escuela.data.SesionApp
import java.io.IOException
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(sesion: SesionApp, servicio: EstadoUsuariosApi, onContinue: () -> Unit) {
    val ciclo = LocalLifecycleOwner.current.lifecycle
    var conectado by remember(sesion) { mutableStateOf(sesion.token != null) }

    LaunchedEffect(ciclo, servicio) {
        ciclo.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                conectado = try {
                    val respuesta = servicio.comprobar()
                    try {
                        respuesta.isSuccessful || respuesta.code() in listOf(401, 403)
                    } finally {
                        respuesta.errorBody()?.close()
                    }
                } catch (_: IOException) {
                    false
                }
                delay(15_000)
            }
        }
    }

    MaterialTheme(colorScheme = coloresAcceso) {
        BoxWithConstraints(Modifier.fillMaxSize().background(coloresAcceso.primary)) {
            val alto = maxHeight
            val tamanoEscudo = (alto * 0.21f).coerceIn(88.dp, 158.dp)
            val inspector = sesion.rol == "INSPECTOR"

            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                EncabezadoAcceso(tamanoEscudo)
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = (alto - tamanoEscudo - 48.dp).coerceAtLeast(0.dp))
                        .background(Color.White, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!inspector) AvatarDocente(sesion.nombreVisible, sesion.fotoBase64)
                        Text(
                            text = "¡Bienvenido, ${sesion.nombreVisible}!",
                            style = MaterialTheme.typography.headlineLarge,
                            color = coloresAcceso.primary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (inspector) {
                                "Desde aquí puedes revisar las solicitudes y gestionar las reservas de la escuela."
                            } else {
                                "Desde aquí puedes solicitar un espacio y revisar el estado de tus reservas."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = coloresAcceso.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Row(
                            modifier = Modifier.padding(vertical = 8.dp)
                                .background(
                                    if (conectado) coloresAcceso.secondaryContainer else Color(0xFFEFEBE8),
                                    RoundedCornerShape(16.dp)
                                )
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconoConexion(conectado)
                            Text(
                                text = if (conectado) "Conectado" else "Sin conexión",
                                style = MaterialTheme.typography.titleSmall,
                                color = coloresAcceso.onSurface
                            )
                        }

                        if (sesion.token == null) {
                            Text("Sesión local en este dispositivo.", color = coloresAcceso.onSurface)
                            if (sesion.pendiente) {
                                Text("Registro pendiente de confirmar.", color = coloresAcceso.onSurfaceVariant)
                            }
                            if (conectado) {
                                Text(
                                    "Vuelve a iniciar sesión para acceder a los servicios en línea.",
                                    color = coloresAcceso.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetalleLaurel()
                        Button(
                            onClick = onContinue,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Ir al inicio")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DetalleLaurel() {
    Canvas(Modifier.size(width = 58.dp, height = 40.dp)) {
        val u = size.width / 58f
        val color = Color(0xFFD3E9E4)

        val tallo = Path().apply {
            moveTo(4 * u, 36 * u)
            quadraticTo(30 * u, 34 * u, 51 * u, 6 * u)
        }
        drawPath(tallo, color, style = Stroke(1.5f * u, cap = StrokeCap.Round))

        val hojas = Path().apply {
            moveTo(23 * u, 30 * u)
            quadraticTo(10 * u, 26 * u, 13 * u, 10 * u)
            quadraticTo(27 * u, 16 * u, 23 * u, 30 * u)
            close()
            moveTo(34 * u, 22 * u)
            quadraticTo(43 * u, 12 * u, 57 * u, 16 * u)
            quadraticTo(48 * u, 29 * u, 34 * u, 22 * u)
            close()
        }
        drawPath(hojas, color)
    }
}

@Composable
private fun IconoConexion(conectado: Boolean) {
    val color = if (conectado) coloresAcceso.primary else coloresAcceso.onSurfaceVariant
    Canvas(Modifier.size(22.dp)) {
        val u = size.minDimension / 24f
        val centro = Offset(12 * u, 20 * u)

        for (radio in listOf(8 * u, 15 * u)) {
            drawArc(
                color,
                225f,
                90f,
                false,
                Offset(centro.x - radio, centro.y - radio),
                Size(radio * 2, radio * 2),
                style = Stroke(2 * u, cap = StrokeCap.Round)
            )
        }

        drawCircle(color, 1.7f * u, centro)
        if (!conectado) {
            drawLine(color, Offset(3 * u, 3 * u), Offset(21 * u, 21 * u), 2 * u)
        }
    }
}