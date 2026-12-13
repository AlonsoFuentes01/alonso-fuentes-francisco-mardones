package com.example.aplicacion_escuela.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.aplicacion_escuela.data.AccesoLocal
import com.example.aplicacion_escuela.data.CredencialesReserva
import com.example.aplicacion_escuela.data.SesionApp
import com.example.aplicacion_escuela.data.mensajeErrorReserva
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun LoginForm(api: AccesoLocal, usuarioInicial: String, onLoggedIn: (SesionApp) -> Unit) {
    val scope = rememberCoroutineScope()
    var usuario by remember(usuarioInicial) { mutableStateOf(usuarioInicial) }
    var clave by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var ocupado by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = usuario,
            onValueChange = { usuario = it },
            label = { Text("Correo docente o usuario de Inspectoría") },
            colors = coloresCampoAcceso(),
            shape = RoundedCornerShape(10.dp),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = clave,
            onValueChange = { clave = it },
            label = { Text("Contraseña") },
            colors = coloresCampoAcceso(),
            shape = RoundedCornerShape(10.dp),
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Button(
            colors = if (ocupado) {
                ButtonDefaults.buttonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.primary,
                    disabledContentColor = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                ButtonDefaults.buttonColors()
            },
            enabled = !ocupado && usuario.isNotBlank() && clave.isNotBlank(),
            onClick = {
                ocupado = true
                error = null
                scope.launch {
                    try {
                        onLoggedIn(api.iniciar(CredencialesReserva(usuario.trim(), clave)))
                    } catch (cancelacion: CancellationException) {
                        throw cancelacion
                    } catch (fallo: Exception) {
                        error = mensajeErrorReserva(fallo)
                    } finally {
                        ocupado = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(10.dp)
        ) {
            ContenidoBotonAcceso(ocupado, "Iniciar sesión", "Ingresando…")
        }
    }
}