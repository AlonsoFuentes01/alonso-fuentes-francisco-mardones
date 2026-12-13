package com.example.aplicacion_escuela.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import com.example.aplicacion_escuela.R
import kotlinx.coroutines.launch

internal data class DestinoInicio(val etiqueta: String, val titulo: String, val icono: Int,
    val abrir: () -> Unit, val enBarra: Boolean = true)

@Composable
internal fun MarcoInicio(nombre: String, tipoCuenta: String, destinos: List<DestinoInicio>,
    salir: () -> Unit,
    perfil: () -> Unit,
    margenContenido: PaddingValues = PaddingValues(20.dp),
    contenido: @Composable ColumnScope.() -> Unit
) {
    val menu = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val cerrarMenu = { scope.launch { menu.close() }; Unit }
    val inicio = DestinoInicio("Inicio", "Inicio", R.drawable.doc_inicio, cerrarMenu)
    val cuenta = DestinoInicio("Perfil", "Gestionar perfil", R.drawable.doc_perfil, perfil)
    val menuCompleto = listOf(inicio) + destinos + cuenta
    val barra = menuCompleto.filter { it.enBarra }
    MaterialTheme(colorScheme = coloresAcceso) {
        ModalNavigationDrawer(drawerState = menu, drawerContent = {
            ModalDrawerSheet(modifier = Modifier.widthIn(max = 320.dp), drawerContainerColor = Color.White,
                windowInsets = WindowInsets(0)) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    Row(Modifier.fillMaxWidth().background(coloresAcceso.primary).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Image(painterResource(R.drawable.logo_marcela_paz), "Escuela Escritora Marcela Paz",
                            Modifier.size(56.dp).background(Color.White, RoundedCornerShape(10.dp)).padding(4.dp))
                        Column(Modifier.weight(1f)) {
                            Text(nombre, color = Color.White, fontWeight = FontWeight.Bold)
                            Text(tipoCuenta, color = Color.White, modifier = Modifier.clickable { scope.launch { menu.close(); perfil() } })
                        }
                        IconButton(onClick = cerrarMenu) { Icon(painterResource(R.drawable.inspector_cerrar), "Cerrar menú", tint = Color.White) }
                    }
                    Spacer(Modifier.height(16.dp))
                    menuCompleto.forEachIndexed { i, destino ->
                        NavigationDrawerItem(label = { Text(destino.titulo) }, icon = { Icon(painterResource(destino.icono), null) },
                            selected = i == 0, onClick = { scope.launch { menu.close(); destino.abrir() } },
                            modifier = Modifier.padding(horizontal = 12.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = salir, modifier = Modifier.padding(16.dp)) {
                        Text("Cerrar sesión", color = coloresAcceso.error)
                    }
                }
            }
        }) {
            Scaffold(containerColor = Color.White, contentWindowInsets = WindowInsets(0),
                topBar = {
                    Row(Modifier.fillMaxWidth().background(coloresAcceso.primary,
                        RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)).padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { scope.launch { menu.open() } }) {
                            Icon(painterResource(R.drawable.doc_menu), "Abrir menú", tint = Color.White)
                        }
                        Text("¡Hola, $nombre!", Modifier.weight(1f).padding(end = 12.dp), textAlign = TextAlign.End,
                            color = Color.White, style = MaterialTheme.typography.titleLarge)
                    }
                }, bottomBar = {
                    NavigationBar(containerColor = Color.White, windowInsets = WindowInsets(0)) {
                        barra.forEachIndexed { i, destino ->
                            NavigationBarItem(selected = i == 0, onClick = destino.abrir,
                                icon = { Icon(painterResource(destino.icono), null) }, label = { Text(destino.etiqueta, maxLines = 1) })
                        }
                    }
                }) { padding ->
                Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(margenContenido),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    contenido()
                }
            }
        }
        BackHandler(menu.isOpen) { cerrarMenu() }
    }
}


@Composable
internal fun FachadaInicio(contenido: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(264.dp)) {
            Image(
                painter = painterResource(R.drawable.fachada_marcela_paz),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center
            )
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.28f to Color(0xFFF0FAF8).copy(alpha = 0.10f),
                        0.45f to Color(0xFFF0FAF8).copy(alpha = 0.88f),
                        1f to Color.White
                    )
                )
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, top = 108.dp, end = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = contenido
        )
    }
}