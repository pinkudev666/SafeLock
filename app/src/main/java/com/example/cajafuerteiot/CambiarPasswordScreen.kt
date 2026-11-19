package com.example.cajafuerteiot

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// PARTE 1: Lógica para validar la clave actual y actualizarla en Firebase
@Composable
fun CambiarPasswordScreen(onVolver: () -> Unit) {
    var actual by remember { mutableStateOf("") }
    var nueva by remember { mutableStateOf("") }
    var confirmar by remember { mutableStateOf("") }

    var verActual by remember { mutableStateOf(false) }
    var verNueva by remember { mutableStateOf(false) }
    var verConfirmar by remember { mutableStateOf(false) }

    var cargando by remember { mutableStateOf(false) }
    var mensajeError by remember { mutableStateOf<String?>(null) }
    var mensajeExito by remember { mutableStateOf<String?>(null) }

    CambiarPasswordContent(
        actual = actual,
        nueva = nueva,
        confirmar = confirmar,
        verActual = verActual,
        verNueva = verNueva,
        verConfirmar = verConfirmar,
        cargando = cargando,
        mensajeError = mensajeError,
        mensajeExito = mensajeExito,
        onActualChange = { actual = it; mensajeError = null; mensajeExito = null },
        onNuevaChange = { nueva = it; mensajeError = null; mensajeExito = null },
        onConfirmarChange = { confirmar = it; mensajeError = null; mensajeExito = null },
        onToggleVerActual = { verActual = !verActual },
        onToggleVerNueva = { verNueva = !verNueva },
        onToggleVerConfirmar = { verConfirmar = !verConfirmar },
        onGuardarClick = {
            val actualLimpia = actual.trim()
            val nuevaLimpia = nueva.trim()
            val confirmarLimpia = confirmar.trim()

            when {
                actualLimpia.isEmpty() || nuevaLimpia.isEmpty() || confirmarLimpia.isEmpty() -> {
                    mensajeError = "Completa todos los campos"
                }
                !SecurityUtils.esPasswordSegura(nuevaLimpia) -> {
                    mensajeError = "La nueva clave debe tener mínimo 8 caracteres, mayúscula, minúscula y número"
                }
                nuevaLimpia != confirmarLimpia -> {
                    mensajeError = "Las contraseñas nuevas no coinciden"
                }
                else -> {
                    cargando = true
                    FirebaseHelper.cambiarPassword(
                        claveActual = actualLimpia,
                        claveNueva = nuevaLimpia,
                        onExito = {
                            cargando = false
                            mensajeError = null
                            mensajeExito = "Contraseña actualizada"
                            actual = ""
                            nueva = ""
                            confirmar = ""
                        },
                        onError = { msg ->
                            cargando = false
                            mensajeError = msg
                        }
                    )
                }
            }
        },
        onVolver = onVolver
    )
}

// PARTE 2: Solo el diseño visual (visible en Split dentro de Android Studio)
@Composable
fun CambiarPasswordContent(
    actual: String,
    nueva: String,
    confirmar: String,
    verActual: Boolean,
    verNueva: Boolean,
    verConfirmar: Boolean,
    cargando: Boolean,
    mensajeError: String?,
    mensajeExito: String?,
    onActualChange: (String) -> Unit,
    onNuevaChange: (String) -> Unit,
    onConfirmarChange: (String) -> Unit,
    onToggleVerActual: () -> Unit,
    onToggleVerNueva: () -> Unit,
    onToggleVerConfirmar: () -> Unit,
    onGuardarClick: () -> Unit,
    onVolver: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Text("Cambiar Contraseña", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Debe tener al menos 8 caracteres, una mayúscula, un número y un carácter especial",
            fontSize = 12.sp,
            color = Color.Gray
        )
        Spacer(modifier = Modifier.height(24.dp))

        // Campo 1: Contraseña actual con botón Ver / Ocultar
        OutlinedTextField(
            value = actual,
            onValueChange = onActualChange,
            placeholder = { Text("Contraseña actual") },
            singleLine = true,
            visualTransformation = if (verActual) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = onToggleVerActual) {
                    Text(if (verActual) "Ocultar" else "Ver")
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Campo 2: Nueva contraseña con botón Ver / Ocultar
        OutlinedTextField(
            value = nueva,
            onValueChange = onNuevaChange,
            placeholder = { Text("Nueva contraseña") },
            singleLine = true,
            visualTransformation = if (verNueva) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = onToggleVerNueva) {
                    Text(if (verNueva) "Ocultar" else "Ver")
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Campo 3: Confirmar nueva contraseña con botón Ver / Ocultar
        OutlinedTextField(
            value = confirmar,
            onValueChange = onConfirmarChange,
            placeholder = { Text("Confirmar nueva contraseña") },
            singleLine = true,
            visualTransformation = if (verConfirmar) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = onToggleVerConfirmar) {
                    Text(if (verConfirmar) "Ocultar" else "Ver")
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = onGuardarClick,
            enabled = !cargando,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text(if (cargando) "Guardando..." else "Guardar nueva contraseña", fontSize = 16.sp)
        }

        if (mensajeError != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = mensajeError, color = Color(0xFFD32F2F), fontSize = 14.sp)
        }

        if (mensajeExito != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = mensajeExito, color = Color(0xFF2E7D32), fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }

        Spacer(modifier = Modifier.weight(1f))

        OutlinedButton(
            onClick = onVolver,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Volver al panel")
        }
    }
}

// Dibujo de prueba para ver la pantalla en Split dentro de Android Studio
@Preview(showSystemUi = true)
@Composable
fun VistaPreviaCambiarPassword() {
    MaterialTheme {
        CambiarPasswordContent(
            actual = "",
            nueva = "",
            confirmar = "",
            verActual = false,
            verNueva = false,
            verConfirmar = false,
            cargando = false,
            mensajeError = null,
            mensajeExito = null,
            onActualChange = {},
            onNuevaChange = {},
            onConfirmarChange = {},
            onToggleVerActual = {},
            onToggleVerNueva = {},
            onToggleVerConfirmar = {},
            onGuardarClick = {},
            onVolver = {}
        )
    }
}