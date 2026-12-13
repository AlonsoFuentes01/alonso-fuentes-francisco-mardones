package com.example.aplicacion_escuela.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp

@Composable
internal fun PasoNombreRegistro(
    correo: String,
    nombre: String,
    onNombreChange: (String) -> Unit,
    ocupado: Boolean,
    errorRegistro: String?,
    onVolver: () -> Unit,
    onCrearCuenta: (String) -> Unit
) {
    var intento by rememberSaveable { mutableStateOf(false) }
    val nombreLimpio = nombre.trim()
    val errorNombre = when {
        intento && nombreLimpio.isEmpty() -> "Ingresa el nombre que quieres mostrar."
        nombreLimpio.length > 80 -> "El nombre puede tener hasta 80 caracteres."
        else -> null
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("¿Cómo quieres que te llamemos?", style = MaterialTheme.typography.titleLarge)
        Text("Usarás $correo para iniciar sesión.", style = MaterialTheme.typography.bodyMedium)

        OutlinedTextField(
            value = nombre,
            onValueChange = onNombreChange,
            label = { Text("Nombre para mostrar") },
            placeholder = { Text("Ejemplo: Juan") },
            supportingText = errorNombre?.let { mensaje -> { Text(mensaje) } },
            isError = errorNombre != null,
            enabled = !ocupado,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words
            ),
            colors = coloresCampoAcceso(),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )

        errorRegistro?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        Button(
            onClick = {
                intento = true
                if (nombreLimpio.isNotEmpty() && nombreLimpio.length <= 80) {
                    onCrearCuenta(nombreLimpio)
                }
            },
            enabled = !ocupado,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(10.dp)
        ) {
            ContenidoBotonAcceso(ocupado, "Crear cuenta", "Registrando…")
        }

        OutlinedButton(
            onClick = onVolver,
            enabled = !ocupado,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text("Volver")
        }
    }
}