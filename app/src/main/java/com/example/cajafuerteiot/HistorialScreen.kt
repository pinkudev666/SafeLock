package com.example.cajafuerteiot

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Modelo de cada fila de la tabla de historial
data class RegistroHistorial(
    val estado: String,
    val fechaHora: String
)

// PARTE 1: Descarga los registros del usuario conectado desde Firebase (Firestore)
@Composable
fun HistorialScreen(onVolver: () -> Unit) {
    var registros by remember { mutableStateOf<List<RegistroHistorial>>(emptyList()) }
    var cargando by remember { mutableStateOf(true) }

    // Se ejecuta una sola vez al abrir esta pantalla para traer los datos desde la nube
    LaunchedEffect(Unit) {
        FirebaseHelper.obtenerHistorial(
            onResultado = { lista ->
                registros = lista
                cargando = false
            },
            onError = {
                cargando = false
            }
        )
    }

    HistorialContent(
        registros = registros,
        cargando = cargando,
        onVolver = onVolver
    )
}

// PARTE 2: Diseño de la vista con tabla (visible en Split dentro de Android Studio)
@Composable
fun HistorialContent(
    registros: List<RegistroHistorial>,
    cargando: Boolean,
    onVolver: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Historial de Accesos",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(16.dp))

        when {
            cargando -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Cargando historial...", color = Color.Gray, fontSize = 15.sp)
                }
            }
            registros.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Aún no hay movimientos registrados.",
                        color = Color.Gray,
                        fontSize = 15.sp
                    )
                }
            }
            else -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFFBDBDBD))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFEEEEEE))
                            .padding(vertical = 12.dp, horizontal = 12.dp)
                    ) {
                        Text(
                            text = "Estado",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Fecha y hora",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1.5f)
                        )
                    }
                    HorizontalDivider(color = Color(0xFFBDBDBD))

                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(registros) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.estado,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (item.estado == "ABIERTA") Color(0xFF2E7D32) else Color(0xFFC62828),
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = item.fechaHora,
                                    fontSize = 14.sp,
                                    color = Color.DarkGray,
                                    modifier = Modifier.weight(1.5f)
                                )
                            }
                            HorizontalDivider(color = Color(0xFFE0E0E0))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onVolver,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text("Volver al panel", fontSize = 16.sp)
        }
    }
}

// Dibujo de prueba para ver la tabla en Split dentro de Android Studio
@Preview(showSystemUi = true)
@Composable
fun VistaPreviaHistorial() {
    MaterialTheme {
        HistorialContent(
            registros = listOf(
                RegistroHistorial("ABIERTA", "17/11/2026 18:35:10"),
                RegistroHistorial("CERRADA", "17/11/2026 18:32:04"),
                RegistroHistorial("ABIERTA", "17/11/2026 18:10:45")
            ),
            cargando = false,
            onVolver = {}
        )
    }
}