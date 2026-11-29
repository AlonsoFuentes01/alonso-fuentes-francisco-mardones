package com.example.aplicacion_escuela.screens

import androidx.compose.foundation.layout.Arrangement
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
    var correo by remember { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var ocupado by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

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
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            enabled = !ocupado && correo.isNotBlank() && clave.length in 6..128,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                ocupado = true
                error = null
                scope.launch {
                    try {
                        val usuario = correo.trim()
                        api.registrar(CredencialesReserva(usuario, clave))
                        onRegistered(usuario)
                    } catch (cancelacion: CancellationException) {
                        throw cancelacion
                    } catch (fallo: Exception) {
                        error = when ((fallo as? HttpException)?.code()) {
                            400 -> "Revisa el correo ficticio y el largo de la contraseña."
                            409 -> "Ya existe una cuenta con este correo."
                            else -> mensajeErrorReserva(fallo)
                        }
                    } finally {
                        ocupado = false
                    }
                }
            }
        ) { Text("Registrarme") }
    }
}
