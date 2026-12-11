package com.example.aplicacion_escuela.screens

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import com.example.aplicacion_escuela.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.aplicacion_escuela.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException

@Composable
fun RegisterForm(api: AccesoLocal, onRegistered: (String, Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    val resolver = LocalContext.current.contentResolver
    var documento by remember { mutableStateOf<Uri?>(null) }
    var nombre by remember { mutableStateOf("") }
    var correo by remember { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var ocupado by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val selector = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            nombre = runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            }.getOrNull().orEmpty()
            documento = uri.takeIf { nombre.substringAfterLast('.').lowercase() in setOf("pdf", "doc", "docx") }
            error = if (documento == null) "Selecciona un archivo PDF o Word." else null
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = correo,
            onValueChange = { correo = it },
            label = { Text("Correo Institucional (@escuela.cl)") },
            colors = coloresCampoAcceso(),
            shape = RoundedCornerShape(10.dp),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = clave,
            colors = coloresCampoAcceso(),
            shape = RoundedCornerShape(10.dp),
            onValueChange = { clave = it },
            label = { Text("Contraseña") },
            supportingText = { Text("Entre 6 y 128 caracteres") },
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = { visible = !visible }) { Text(if (visible) "Ocultar" else "Mostrar") }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        val borde = MaterialTheme.colorScheme.outline
        Box(
            modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(1.dp)
                .drawBehind {
                    drawRoundRect(
                        color = borde, cornerRadius = CornerRadius(10.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx())))
                    )
                }
                .clickable(enabled = !ocupado) {
                    selector.launch(arrayOf("application/pdf", "application/msword",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(R.drawable.ic_adjunto_acceso), contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp))
            Text(
                if (documento != null) nombre else "Adjunta el respaldo docente (PDF o Word de ejemplo)",
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 44.dp)
            )
            if (documento != null) {
                TextButton(onClick = { documento = null; nombre = "" }, enabled = !ocupado,
                    modifier = Modifier.align(Alignment.CenterEnd)) { Text("✕") }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            colors = if (ocupado) ButtonDefaults.buttonColors(
                disabledContainerColor = MaterialTheme.colorScheme.primary,
                disabledContentColor = MaterialTheme.colorScheme.onPrimary
            ) else ButtonDefaults.buttonColors(),
            enabled = !ocupado && documento != null && correo.isNotBlank() && clave.length in 6..128,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(10.dp),
            onClick = {
                val seleccionado = documento ?: return@Button
                ocupado = true
                error = null
                scope.launch {
                    try {
                        val usuario = correo.trim()
                        val adjunto = withContext(Dispatchers.IO) {
                            leerRespaldo(resolver, seleccionado)
                        }
                        val archivo = "respaldo." + nombre.substringAfterLast('.').lowercase()
                        val pendiente = api.registrar(usuario, clave, archivo, adjunto)
                        onRegistered(usuario, pendiente)
                    } catch (cancelacion: CancellationException) {
                        throw cancelacion
                    } catch (fallo: Exception) {
                        error = when ((fallo as? HttpException)?.code()) {
                            400 -> "Revisa el correo, la contraseña y el archivo PDF o Word."
                            413 -> "El archivo supera los 5 MB."
                            409 -> "Ya existe una cuenta con este correo."
                            else -> if (fallo is IllegalArgumentException) fallo.message else mensajeErrorReserva(fallo)
                        }
                    } finally {
                        ocupado = false
                    }
                }
            }
        ) { ContenidoBotonAcceso(ocupado, "Registrarme", "Registrando…") }
    }
}

private fun leerRespaldo(resolver: ContentResolver, uri: Uri): ByteArray {
    val limite = 5 * 1024 * 1024
    val contenido = try {
        resolver.openInputStream(uri)?.use { it.readNBytes(limite + 1) }
    } catch (_: IOException) {
        null
    }
    require(contenido != null && contenido.isNotEmpty()) { "No fue posible leer el archivo." }
    require(contenido.size <= limite) { "El archivo supera los 5 MB." }
    return contenido
}
