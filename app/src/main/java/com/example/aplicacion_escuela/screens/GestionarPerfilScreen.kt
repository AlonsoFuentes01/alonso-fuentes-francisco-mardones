package com.example.aplicacion_escuela.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.aplicacion_escuela.R
import com.example.aplicacion_escuela.data.mensajeErrorReserva
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import retrofit2.HttpException

private const val MIN_LARGO = 6

@Composable
fun GestionarPerfilScreen(
    onChangePassword: suspend (actual: String, nueva: String) -> Unit,
    onBack: () -> Unit,
    nombrePerfil: String = "",
    fotoPerfil: String? = null,
    guardarPerfil: (suspend (nombre: String, fotoBase64: String?) -> Unit)? = null
) {
    var actual by remember { mutableStateOf("") }
    var nueva by remember { mutableStateOf("") }
    var confirmar by remember { mutableStateOf("") }

    var actualError by remember { mutableStateOf<String?>(null) }
    var nuevaError by remember { mutableStateOf<String?>(null) }
    var confirmarError by remember { mutableStateOf<String?>(null) }
    var exito by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    var ocupado by remember { mutableStateOf(false) }

    fun guardar() {
        exito = false
        actualError = if (actual.isEmpty()) "Ingresa tu contraseña actual" else null
        nuevaError = when {
            nueva.length < MIN_LARGO -> "Mínimo $MIN_LARGO caracteres"
            nueva == actual -> "La nueva contraseña debe ser distinta a la actual"
            else -> null
        }
        confirmarError = if (confirmar != nueva) "Las contraseñas no coinciden" else null

        if (actualError != null || nuevaError != null || confirmarError != null) return

        ocupado = true
        scope.launch {
            try {
                onChangePassword(actual, nueva)
                actual = ""
                nueva = ""
                confirmar = ""
                exito = true
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (fallo: Exception) {
                actualError = if ((fallo as? HttpException)?.code() == 403) {
                    "La contraseña actual es incorrecta"
                } else mensajeErrorReserva(fallo)
            } finally {
                ocupado = false
            }
        }
    }

    MaterialTheme(colorScheme = coloresAcceso) {
        Column(Modifier.fillMaxSize().background(coloresAcceso.primary)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.perfil_volver), "Volver", tint = Color.White)
                }
                Text("Gestionar perfil", color = Color.White, style = MaterialTheme.typography.titleLarge)
            }
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = Color.White
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (guardarPerfil != null) {
                        EditorPerfilDocente(nombrePerfil, fotoPerfil, guardarPerfil)
                        HorizontalDivider()
                    }
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.size(54.dp).background(coloresAcceso.secondaryContainer, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.perfil_candado), null, Modifier.size(32.dp), tint = coloresAcceso.primary)
                        }
                        Text("Cambiar contraseña", style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold)
                    }
                    PasswordField("Contraseña actual", actual, actualError) {
                        actual = it; actualError = null; exito = false
                    }
                    PasswordField("Nueva contraseña", nueva, nuevaError) {
                        nueva = it; nuevaError = null; exito = false
                    }
                    PasswordField("Confirmar nueva contraseña", confirmar, confirmarError) {
                        confirmar = it; confirmarError = null; exito = false
                    }

                    if (exito) {
                        Text(
                            "Contraseña actualizada correctamente",
                            color = Color(0xFF2E7D32),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }


                    Button(onClick = ::guardar, enabled = !ocupado, shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("Guardar contraseña")
                    }
                    OutlinedButton(onClick = onBack, shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, coloresAcceso.primary),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("Volver")
                    }
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.align(Alignment.End)) { DetalleLaurel() }
                }
            }
        }
    }
}

@Composable
private fun PasswordField(
    label: String,
    value: String,
    error: String?,
    onChange: (String) -> Unit
) {
    Column {
        Box {
            OutlinedTextField(
                value = value,
                onValueChange = onChange,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = coloresAcceso.primary),
                visualTransformation = PasswordVisualTransformation(),
                isError = error != null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 9.dp).semantics { contentDescription = label }
            )
            Text(label, style = MaterialTheme.typography.labelMedium,
                color = if (error == null) coloresAcceso.primary else coloresAcceso.error,
                modifier = Modifier.padding(start = 12.dp).background(Color.White)
                    .padding(horizontal = 4.dp).clearAndSetSemantics {})
        }
        if (error != null) {
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 16.dp, top = 2.dp)
            )
        }
    }
}


@Composable
private fun EditorPerfilDocente(
    nombreActual: String,
    fotoActual: String?,
    guardar: suspend (String, String?) -> Unit
) {
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()
    var nombre by remember(nombreActual) { mutableStateOf(nombreActual) }
    var adjunto by remember { mutableStateOf<String?>(null) }
    var ocupado by remember { mutableStateOf(false) }
    var errorNombre by remember { mutableStateOf<String?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var errorOperacion by remember { mutableStateOf(false) }

    val selector = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            ocupado = true
            aviso = null
            scope.launch {
                try {
                    adjunto = withContext(Dispatchers.IO) {
                        prepararFotoPerfil(contexto.contentResolver, uri)
                    }
                } catch (cancelacion: CancellationException) {
                    throw cancelacion
                } catch (_: Exception) {
                    errorOperacion = true
                    aviso = "No se pudo preparar la imagen. Elige otra foto."
                } finally {
                    ocupado = false
                }
            }
        }
    }

    Text("Datos del docente", style = MaterialTheme.typography.headlineSmall)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        AvatarDocente(nombre, adjunto ?: fotoActual)
        OutlinedButton(
            enabled = !ocupado,
            onClick = {
                selector.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        ) { Text(if (fotoActual == null && adjunto == null) "Elegir foto" else "Cambiar foto") }
    }
    OutlinedTextField(
        value = nombre,
        onValueChange = {
            nombre = it
            errorNombre = null
            aviso = null
        },
        label = { Text("Nombre para mostrar") },
        supportingText = errorNombre?.let { mensaje -> { Text(mensaje) } },
        isError = errorNombre != null,
        enabled = !ocupado,
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Button(
        enabled = !ocupado && (nombre.trim() != nombreActual || adjunto != null),
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            val limpio = nombre.trim()
            if (limpio.length !in 1..80) {
                errorNombre = "Escribe un nombre de 1 a 80 caracteres."
            } else {
                ocupado = true
                aviso = null
                scope.launch {
                    try {
                        guardar(limpio, adjunto)
                        adjunto = null
                        errorOperacion = false
                        aviso = "Perfil actualizado."
                    } catch (cancelacion: CancellationException) {
                        throw cancelacion
                    } catch (fallo: Exception) {
                        errorOperacion = true
                        aviso = when ((fallo as? HttpException)?.code()) {
                            400 -> "Revisa el nombre y la imagen."
                            401 -> "Tu sesión venció. Vuelve a iniciar sesión para guardar el perfil."
                            403 -> "La edición está disponible para cuentas docentes registradas."
                            404 -> "El servicio de Usuarios todavía no tiene disponible la edición de perfil."
                            else -> mensajeErrorReserva(fallo)
                        }
                    } finally {
                        ocupado = false
                    }
                }
            }
        }
    ) { Text(if (ocupado) "Procesando…" else "Guardar perfil") }
    aviso?.let {
        Text(it, color = if (errorOperacion) MaterialTheme.colorScheme.error else coloresAcceso.primary)
    }
}

@Composable
internal fun AvatarDocente(nombre: String, fotoBase64: String?) {
    val foto = remember(fotoBase64) {
        fotoBase64?.let { texto ->
            runCatching {
                val bytes = Base64.getDecoder().decode(texto)
                val opciones = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opciones)
                val lado = maxOf(opciones.outWidth, opciones.outHeight)
                var muestra = 1
                while (lado / muestra > 512) muestra *= 2
                opciones.inJustDecodeBounds = false
                opciones.inSampleSize = muestra
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opciones)?.asImageBitmap()
            }.getOrNull()
        }
    }
    Box(
        Modifier.size(72.dp).clip(CircleShape).background(coloresAcceso.secondaryContainer),
        contentAlignment = Alignment.Center
    ) {
        if (foto == null) {
            Text(nombre.trim().take(1).uppercase(), style = MaterialTheme.typography.headlineMedium)
        } else {
            Image(foto, "Foto de perfil", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

private fun prepararFotoPerfil(resolver: android.content.ContentResolver, uri: Uri): String {
    val imagen = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
        val ancho = info.size.width
        val alto = info.size.height
        val ladoMayor = maxOf(ancho, alto)
        if (ladoMayor > 512) {
            decoder.setTargetSize(
                (ancho.toLong() * 512 / ladoMayor).toInt().coerceAtLeast(1),
                (alto.toLong() * 512 / ladoMayor).toInt().coerceAtLeast(1)
            )
        }
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }

    val salida = ByteArrayOutputStream()
    if (!imagen.compress(Bitmap.CompressFormat.JPEG, 85, salida) || salida.size() > 512 * 1024) {
        throw IOException("No se pudo preparar la imagen.")
    }
    return Base64.getEncoder().encodeToString(salida.toByteArray())
}