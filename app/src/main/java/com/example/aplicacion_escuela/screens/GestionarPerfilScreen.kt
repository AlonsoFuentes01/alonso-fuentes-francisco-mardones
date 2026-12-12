package com.example.aplicacion_escuela.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException

private const val MIN_LARGO = 6

@Composable
fun GestionarPerfilScreen(
    onChangePassword: suspend (actual: String, nueva: String) -> Unit,
    onBack: () -> Unit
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
