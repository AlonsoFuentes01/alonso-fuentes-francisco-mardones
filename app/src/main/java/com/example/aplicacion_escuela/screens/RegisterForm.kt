package com.example.aplicacion_escuela.screens

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.aplicacion_escuela.R
import com.example.aplicacion_escuela.data.AccesoLocal
import com.example.aplicacion_escuela.data.mensajeErrorReserva
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException

@Composable
fun RegisterForm(api: AccesoLocal, onRegistered: (String, Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    val resolver = LocalContext.current.contentResolver
    var documento by remember { mutableStateOf<Uri?>(null) }
    var nombreArchivo by remember { mutableStateOf("") }
    var correo by remember { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }
    var nombreVisible by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var ocupado by remember { mutableStateOf(false) }
    var pasoNombre by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val selector = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            nombreArchivo = runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            }.getOrNull().orEmpty()

            val extension = nombreArchivo.substringAfterLast('.').lowercase(Locale.ROOT)
            documento = uri.takeIf { extension in setOf("pdf", "doc", "docx") }
            error = if (documento == null) "Selecciona un archivo PDF o Word." else null
        }
    }

    if (pasoNombre) {
        PasoNombreRegistro(
            correo = correo.trim(),
            nombre = nombreVisible,
            onNombreChange = { nombreVisible = it },
            ocupado = ocupado,
            errorRegistro = error,
            onVolver = {
                error = null
                pasoNombre = false
            },
            onCrearCuenta = crearCuenta@{ nombre ->
                if (ocupado) return@crearCuenta
                val seleccionado = documento ?: return@crearCuenta
                val usuario = correo.trim().lowercase(Locale.ROOT)
                val claveRegistro = clave
                val archivo = "respaldo." + nombreArchivo.substringAfterLast('.').lowercase(Locale.ROOT)

                ocupado = true
                error = null
                scope.launch {
                    try {
                        val adjunto = withContext(Dispatchers.IO) {
                            leerRespaldo(resolver, seleccionado)
                        }
                        val pendiente = api.registrar(usuario, claveRegistro, archivo, adjunto, nombre)
                        onRegistered(usuario, pendiente)
                    } catch (cancelacion: CancellationException) {
                        throw cancelacion
                    } catch (fallo: Exception) {
                        error = when ((fallo as? HttpException)?.code()) {
                            400 -> "Revisa el correo, el nombre, la contraseña y el respaldo."
                            413 -> "El archivo supera los 5 MB."
                            409 -> "Ya existe una cuenta con este correo."
                            else -> if (fallo is IllegalArgumentException) {
                                fallo.message ?: "Revisa los datos del registro."
                            } else {
                                mensajeErrorReserva(fallo)
                            }
                        }
                    } finally {
                        ocupado = false
                    }
                }
            }
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = correo,
            onValueChange = { correo = it },
            label = { Text("Correo institucional (@escuela.cl)") },
            colors = coloresCampoAcceso(),
            shape = RoundedCornerShape(10.dp),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = clave,
            onValueChange = { clave = it },
            label = { Text("Contraseña") },
            supportingText = { Text("Entre 6 y 128 caracteres") },
            colors = coloresCampoAcceso(),
            shape = RoundedCornerShape(10.dp),
            visualTransformation = if (visible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                TextButton(onClick = { visible = !visible }) {
                    Text(if (visible) "Ocultar" else "Mostrar")
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        val borde = MaterialTheme.colorScheme.outline
        Box(
            modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(1.dp)
                .drawBehind {
                    drawRoundRect(
                        color = borde,
                        cornerRadius = CornerRadius(10.dp.toPx()),
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(5.dp.toPx(), 3.dp.toPx())
                            )
                        )
                    )
                }
                .clickable {
                    selector.launch(
                        arrayOf(
                            "application/pdf",
                            "application/msword",
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                        )
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painterResource(R.drawable.ic_adjunto_acceso),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp)
            )

            Text(
                if (documento != null) nombreArchivo else "Adjunta el respaldo docente (PDF o Word)",
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 44.dp)
            )

            if (documento != null) {
                TextButton(
                    onClick = {
                        documento = null
                        nombreArchivo = ""
                    },
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) { Text("✕") }
            }
        }

        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Button(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(10.dp),
            onClick = {
                val usuario = correo.trim().lowercase(Locale.ROOT)
                error = when {
                    !Regex("[a-z0-9._-]{1,64}@escuela\\.cl").matches(usuario) ->
                        "Ingresa un correo @escuela.cl."
                    clave.length !in 6..128 ->
                        "La contraseña debe tener entre 6 y 128 caracteres."
                    documento == null ->
                        "Adjunta el respaldo docente en PDF o Word."
                    else -> null
                }

                if (error == null) pasoNombre = true
            }
        ) { Text("Continuar") }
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