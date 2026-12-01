package com.example.aplicacion_escuela.screens

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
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
fun RegisterForm(api: SesionesReservaApi, onRegistered: (String) -> Unit) {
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
        CampoReserva("Correo ficticio (@escuela.cl)", correo) { correo = it }
        OutlinedTextField(
            value = clave,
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
        Box(
            modifier = Modifier.fillMaxWidth().height(120.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                .clickable(enabled = !ocupado) {
                    selector.launch(arrayOf("application/pdf", "application/msword",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
                },
            contentAlignment = Alignment.Center
        ) {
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
            enabled = !ocupado && documento != null && correo.isNotBlank() && clave.length in 6..128,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val seleccionado = documento ?: return@Button
                ocupado = true
                error = null
                scope.launch {
                    try {
                        val usuario = correo.trim()
                        val adjunto = withContext(Dispatchers.IO) {
                            leerRespaldo(resolver, seleccionado, nombre)
                        }
                        val texto = "text/plain".toMediaType()
                        api.registrar(usuario.toRequestBody(texto), clave.toRequestBody(texto), adjunto)
                        onRegistered(usuario)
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
        ) { Text("Registrarme") }
    }
}

private fun leerRespaldo(resolver: ContentResolver, uri: Uri, nombre: String): MultipartBody.Part {
    val limite = 5 * 1024 * 1024
    val contenido = try {
        resolver.openInputStream(uri)?.use { it.readNBytes(limite + 1) }
    } catch (_: IOException) {
        null
    }
    require(contenido != null && contenido.isNotEmpty()) { "No fue posible leer el archivo." }
    require(contenido.size <= limite) { "El archivo supera los 5 MB." }
    return MultipartBody.Part.createFormData(
        "documento",
        "respaldo." + nombre.substringAfterLast('.').lowercase(),
        contenido.toRequestBody("application/octet-stream".toMediaType())
    )
}
