package com.example.cajafuerteiot

import android.widget.Toast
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

// PARTE 1: Lógica de login, envío automático de recuperación tras 3 fallos y aviso Toast
@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onIrARegistro: () -> Unit
) {
    val context = LocalContext.current
    val sessionManager = remember { SessionManager(context) }

    var usuarioOCorreo by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var mostrarPassword by remember { mutableStateOf(false) }
    var cargando by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // Contador de intentos fallidos (al llegar a 3, envía el correo y muestra el aviso Toast)
    var intentosFallidos by remember { mutableStateOf(0) }

    // Estados para el cuadro manual de "¿Olvidaste tu contraseña?"
    var mostrarRecuperar by remember { mutableStateOf(false) }
    var correoRecuperar by remember { mutableStateOf("") }
    var mensajeRecuperar by remember { mutableStateOf<String?>(null) }

    LoginContent(
        usuarioOCorreo = usuarioOCorreo,
        password = password,
        mostrarPassword = mostrarPassword,
        cargando = cargando,
        errorMsg = errorMsg,
        onUsuarioChange = {
            usuarioOCorreo = it
            errorMsg = null
        },
        onPasswordChange = {
            password = it
            errorMsg = null
        },
        onToggleMostrarPassword = { mostrarPassword = !mostrarPassword },
        onIngresarClick = {
            val entradaLimpia = usuarioOCorreo.trim()
            val passLimpia = password.trim()
            if (entradaLimpia.isEmpty() || passLimpia.isEmpty()) {
                errorMsg = "Completa usuario/correo y contraseña"
            } else {
                cargando = true
                FirebaseHelper.iniciarSesion(
                    usuarioOCorreo = entradaLimpia,
                    password = passLimpia,
                    onExito = {
                        cargando = false
                        intentosFallidos = 0
                        errorMsg = null
                        sessionManager.iniciarSesion(entradaLimpia)
                        onLoginSuccess()
                    },
                    onError = {
                        cargando = false
                        intentosFallidos += 1
                        if (intentosFallidos >= 3) {
                            intentosFallidos = 0
                            // Envía automáticamente el correo de recuperación sin bloquear el botón
                            FirebaseHelper.recuperarPassword(
                                usuarioOCorreo = entradaLimpia,
                                onExito = {
                                    errorMsg = "3 intentos fallidos. Revisa tu correo o carpeta de Spam"
                                    // Ventanita emergente chiquita (Toast) en el teléfono
                                    Toast.makeText(
                                        context,
                                        "Enlace enviado a tu correo (revisa Spam si no lo ves)",
                                        Toast.LENGTH_LONG
                                    ).show()
                                },
                                onError = {
                                    // Solo ocurre si el usuario/correo no existe o no hay internet
                                    errorMsg = "3 intentos fallidos. Verifica tu usuario o conexión"
                                }
                            )
                        } else {
                            val restantes = 3 - intentosFallidos
                            errorMsg = "Usuario o contraseña incorrectos ($restantes intentos restantes)"
                        }
                    }
                )
            }
        },
        onOlvidePassword = {
            correoRecuperar = usuarioOCorreo.trim()
            mensajeRecuperar = null
            mostrarRecuperar = true
        },
        onIrARegistro = onIrARegistro
    )

    // Ventana emergente para recuperar la contraseña por correo manualmente
    if (mostrarRecuperar) {
        AlertDialog(
            onDismissRequest = { mostrarRecuperar = false },
            title = { Text("Recuperar contraseña") },
            text = {
                Column {
                    Text(
                        text = "Ingresa tu usuario o correo y te enviaremos un enlace para crear una clave nueva:",
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = correoRecuperar,
                        onValueChange = {
                            correoRecuperar = it
                            mensajeRecuperar = null
                        },
                        placeholder = { Text("Usuario o correo") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (mensajeRecuperar != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = mensajeRecuperar!!,
                            fontSize = 13.sp,
                            color = Color(0xFF1565C0)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    FirebaseHelper.recuperarPassword(
                        usuarioOCorreo = correoRecuperar,
                        onExito = { msg -> mensajeRecuperar = "$msg (revisa Spam si no aparece)" },
                        onError = { msg -> mensajeRecuperar = msg }
                    )
                }) {
                    Text("Enviar correo")
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarRecuperar = false }) {
                    Text("Cerrar")
                }
            }
        )
    }
}

// PARTE 2: Solo el diseño visual (visible en Split dentro de Android Studio)
@Composable
fun LoginContent(
    usuarioOCorreo: String,
    password: String,
    mostrarPassword: Boolean,
    cargando: Boolean,
    errorMsg: String?,
    onUsuarioChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onToggleMostrarPassword: () -> Unit,
    onIngresarClick: () -> Unit,
    onOlvidePassword: () -> Unit,
    onIrARegistro: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "SafeLock", fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = "Control de acceso IoT", fontSize = 14.sp, color = Color.Gray)
        Spacer(modifier = Modifier.height(28.dp))

        // Campo 1: Usuario (nickname) o correo electrónico
        OutlinedTextField(
            value = usuarioOCorreo,
            onValueChange = onUsuarioChange,
            placeholder = { Text("Usuario o correo") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Campo 2: Contraseña con botón para ver u ocultar los *****
        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            placeholder = { Text("Contraseña") },
            singleLine = true,
            visualTransformation = if (mostrarPassword) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                TextButton(onClick = onToggleMostrarPassword) {
                    Text(if (mostrarPassword) "Ocultar" else "Ver")
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(18.dp))

        Button(
            onClick = onIngresarClick,
            enabled = !cargando,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text(
                text = if (cargando) "Ingresando..." else "Ingresar",
                fontSize = 16.sp
            )
        }

        if (errorMsg != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = errorMsg, color = Color(0xFFD32F2F), fontSize = 14.sp)
        }

        Spacer(modifier = Modifier.height(12.dp))

        TextButton(onClick = onOlvidePassword) {
            Text("¿Olvidaste tu contraseña?")
        }

        TextButton(onClick = onIrARegistro) {
            Text("¿No tienes cuenta? Regístrate")
        }
    }
}

// Dibujo de prueba para ver la pantalla de Login en Split
@Preview(showSystemUi = true)
@Composable
fun VistaPreviaLogin() {
    MaterialTheme {
        LoginContent(
            usuarioOCorreo = "",
            password = "",
            mostrarPassword = false,
            cargando = false,
            errorMsg = null,
            onUsuarioChange = {},
            onPasswordChange = {},
            onToggleMostrarPassword = {},
            onIngresarClick = {},
            onOlvidePassword = {},
            onIrARegistro = {}
        )
    }
}