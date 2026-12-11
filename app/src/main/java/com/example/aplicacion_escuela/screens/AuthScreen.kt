package com.example.aplicacion_escuela.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.aplicacion_escuela.R
import com.example.aplicacion_escuela.data.SesionApp
import com.example.aplicacion_escuela.data.AccesoLocal

internal val coloresAcceso = lightColorScheme(
    primary = Color(0xFF006B69),
    onPrimary = Color.White,
    surface = Color.White,
    onSurface = Color(0xFF183332),
    onSurfaceVariant = Color(0xFF405957),
    surfaceVariant = Color(0xFFEBF7F5),
    secondaryContainer = Color(0xFFD9F5EF),
    outline = Color(0xFF78ABA6)
)

@Composable
internal fun coloresCampoAcceso() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
)

@Composable
fun AuthScreen(api: AccesoLocal, onLoggedIn: (SesionApp) -> Unit) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var registrado by remember { mutableStateOf("") }
    var altaPendiente by remember { mutableStateOf(false) }
    val tabs = listOf("Registrarse", "Iniciar sesión")
    MaterialTheme(colorScheme = coloresAcceso) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                EncabezadoAcceso(154.dp)
                Column(
                    modifier = Modifier.fillMaxWidth().background(coloresAcceso.primary)
                        .background(Color.White, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .padding(horizontal = 20.dp, vertical = 24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().selectableGroup()
                            .background(coloresAcceso.secondaryContainer, RoundedCornerShape(12.dp))
                            .padding(4.dp)
                    ) {
                        tabs.forEachIndexed { index, title ->
                            val selected = selectedTab == index
                            Tab(
                                selected = selected,
                                onClick = { selectedTab = index },
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(9.dp))
                                    .background(if (selected) coloresAcceso.primary else Color.Transparent),
                                selectedContentColor = Color.White,
                                unselectedContentColor = coloresAcceso.onSurface,
                                text = { Text(title) }
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    if (selectedTab == 0) {
                        RegisterForm(api) { correo, pendiente ->
                            altaPendiente = pendiente
                            registrado = correo
                            selectedTab = 1
                        }
                    } else {
                        if (altaPendiente) Text("Registro guardado en este dispositivo. Inicia sesión para continuar. Se reintentará el registro cuando ingreses con conexión.")
                        LoginForm(api, registrado, onLoggedIn)
                    }
                }
            }
        }
    }
}

@Composable
internal fun EncabezadoAcceso(tamano: Dp) {
    Box(
        modifier = Modifier.fillMaxWidth().background(coloresAcceso.primary)
            .padding(vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.logo_marcela_paz),
            contentDescription = "Escuela Escritora Marcela Paz",
            modifier = Modifier.size(tamano).clip(RoundedCornerShape(22.dp))
                .background(Color.White).padding(10.dp)
        )
    }
}

@Composable
internal fun ContenidoBotonAcceso(ocupado: Boolean, accion: String, espera: String) {
    if (ocupado) {
        CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp,
            color = LocalContentColor.current
        )
        Spacer(Modifier.width(10.dp))
    }
    Text(if (ocupado) espera else accion)
}
