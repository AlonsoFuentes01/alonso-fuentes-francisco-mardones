package com.example.aplicacion_escuela.screens

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.aplicacion_escuela.data.AccesoReserva
import com.example.aplicacion_escuela.data.SesionesReservaApi

@Composable
fun AuthScreen(api: SesionesReservaApi, onLoggedIn: (AccesoReserva) -> Unit) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var registrado by remember { mutableStateOf("") }
    val tabs = listOf("Registrarse", "Iniciar sesión")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.size(120.dp), contentAlignment = Alignment.Center) {
            Text("LOGO")
        }

        Spacer(Modifier.height(24.dp))

        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title) }
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        if (selectedTab == 0) {
            RegisterForm(api) { correo ->
                registrado = correo
                selectedTab = 1
            }
        } else {
            LoginForm(api, registrado, onLoggedIn)
        }
    }
}