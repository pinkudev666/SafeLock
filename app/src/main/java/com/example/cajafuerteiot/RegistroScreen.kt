package com.example.cajafuerteiot

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// PARTE 1: Lógica para registrar usuario (nickname + correo + clave segura) en Firebase
@Composable
fun RegistroScreen(
    onRegistroExitoso: () -> Unit,
    onVolverALogin: () -> Unit
) {
    val context = LocalContext.current
    val sessionManager = remember { SessionManager(context) }

    var nickname by remember { mutableStateOf("") }
    var correo by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmar by remember { mutableStateOf("") }
    var verPassword by remember { mutableStateOf(false) }
    var verConfirmar by remember { mutableStateOf(false) }
    var cargando by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    RegistroContent(
        nickname = nickname,
        correo = correo,
        password = password,
        confirmar = confirmar,
        verPassword = verPassword,
        verConfirmar = verConfirmar,
        cargando = cargando,
        errorMsg = errorMsg,
        onNicknameChange = { nickname = it; errorMsg = null },
        onCorreoChange = { correo = it; errorMsg = null },
        onPasswordChange = { password = it; errorMsg = null },
        onConfirmarChange = { confirmar = it; errorMsg = null },
        onToggleVerPassword = { verPassword = !verPassword },
        onToggleVerConfirmar = { verConfirmar = !verConfirmar },
        onRegistrarClick = {
            val nickLimpio = nickname.trim()
            val correoLimpio = correo.trim()
            val passLimpia = password.trim()
            val confLimpia = confirmar.trim()

            when {
                nickLimpio.isEmpty() || correoLimpio.isEmpty() || passLimpia.isEmpty() || confLimpia.isEmpty() -> {
                    errorMsg = "Completa todos los campos"
                }
                nickLimpio.contains("@") || nickLimpio.contains(" ") -> {
                    errorMsg = "El nombre de usuario no debe tener espacios ni @"
                }
                !SecurityUtils.esPasswordSegura(passLimpia) -> {
                    errorMsg = "Debe tener al menos 8 caracteres, una mayúscula, un número y un carácter especial"
                }
                passLimpia != confLimpia -> {
                    errorMsg = "Las contraseñas no coinciden"
                }
                else -> {
                    cargando = true
                    FirebaseHelper.registrarUsuario(
                        nickname = nickLimpio,
                        correo = correoLimpio,
                        password = passLimpia,
                        onExito = {
                            cargando = false
                            sessionManager.iniciarSesion(correoLimpio)
                            onRegistroExitoso()
                        },
                        onError = { msg ->
                            cargando = false
                            errorMsg = msg
                        }
                    )
                }
            }
        },
        onVolverALogin = onVolverALogin
    )
}

// PARTE 2: Solo el diseño visual (visible en Split dentro de Android Studio)
@Composable
fun RegistroContent(
    nickname: String,
    correo: String,
    password: String,
    confirmar: String,
    verPassword: Boolean,
    verConfirmar: Boolean,
    cargando: Boolean,
    errorMsg: String?,
    onNicknameChange: (String) -> Unit,
    onCorreoChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmarChange: (String) -> Unit,
    onToggleVerPassword: () -> Unit,
    onToggleVerConfirmar: () -> Unit,
    onRegistrarClick: () -> Unit,
    onVolverALogin: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "SafeLock", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = "Crear cuenta nueva", fontSize = 14.sp, color = Color.Gray)
        Spacer(modifier = Modifier.height(22.dp))

        OutlinedTextField(
            value = nickname,
            onValueChange = onNicknameChange,
            placeholder = { Text("Nombre de usuario") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = correo,
            onValueChange = onCorreoChange,
            placeholder = { Text("Correo electrónico") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            placeholder = { Text("Contraseña") },
            singleLine = true,
            visualTransformation = if (verPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = onToggleVerPassword) {
                    Text(if (verPassword) "Ocultar" else "Ver")
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = confirmar,
            onValueChange = onConfirmarChange,
            placeholder = { Text("Confirmar contraseña") },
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

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Debe tener al menos 8 caracteres, una mayúscula, un número y un carácter especial",
            fontSize = 12.sp,
            color = Color.Gray
        )

        Spacer(modifier = Modifier.height(18.dp))

        Button(
            onClick = onRegistrarClick,
            enabled = !cargando,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text(if (cargando) "Creando cuenta..." else "Registrarse", fontSize = 16.sp)
        }

        if (errorMsg != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = errorMsg, color = Color(0xFFD32F2F), fontSize = 14.sp)
        }

        Spacer(modifier = Modifier.height(12.dp))

        TextButton(onClick = onVolverALogin) {
            Text("¿Ya tienes cuenta? Inicia sesión")
        }
    }
}

// Dibujo de prueba para ver la pantalla en Split dentro de Android Studio
@Preview(showSystemUi = true)
@Composable
fun VistaPreviaRegistro() {
    MaterialTheme {
        RegistroContent(
            nickname = "",
            correo = "",
            password = "",
            confirmar = "",
            verPassword = false,
            verConfirmar = false,
            cargando = false,
            errorMsg = null,
            onNicknameChange = {},
            onCorreoChange = {},
            onPasswordChange = {},
            onConfirmarChange = {},
            onToggleVerPassword = {},
            onToggleVerConfirmar = {},
            onRegistrarClick = {},
            onVolverALogin = {}
        )
    }
}