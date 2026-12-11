package com.example.aplicacion_escuela.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.aplicacion_escuela.data.EstadoUsuariosApi
import com.example.aplicacion_escuela.data.SesionApp
import java.io.IOException
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun HomeScreen(sesion: SesionApp, servicio: EstadoUsuariosApi, onContinue: () -> Unit) {
    val ciclo = LocalLifecycleOwner.current.lifecycle
    var conectado by remember(sesion) { mutableStateOf(sesion.token != null) }
    LaunchedEffect(ciclo, servicio) {
        ciclo.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                conectado = try {
                    // La ruta de identidad exige un token. Un 401/403 indica que el servicio respondió.
                    val respuesta = servicio.comprobar()
                    try { respuesta.isSuccessful || respuesta.code() in listOf(401, 403) }
                    finally { respuesta.errorBody()?.close() }
                } catch (_: IOException) { false }
                delay(15_000)
            }
        }
    }
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp, androidx.compose.ui.Alignment.CenterVertically)
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Reservas MPAZ", style = MaterialTheme.typography.headlineLarge)
                    Text("Escuela Escritora Marcela Paz", style = MaterialTheme.typography.titleMedium)
                    Text(sesion.usuario, style = MaterialTheme.typography.bodyMedium)
                    Text(if (conectado) "Conectado a Render" else "Sin conexión con Render",
                        style = MaterialTheme.typography.titleSmall)
                    if (sesion.token == null) {
                        Text(if (sesion.pendiente) "Sesión local · Registro pendiente de confirmar."
                            else "Sesión local en este dispositivo.")
                        if (conectado) Text("Vuelve a iniciar sesión para acceder a los servicios en línea.")
                    }
                }
            }
            Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
                Text("Ir al inicio")
            }
        }
    }
}
