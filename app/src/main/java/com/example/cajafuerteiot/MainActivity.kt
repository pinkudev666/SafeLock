package com.example.cajafuerteiot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.google.firebase.auth.FirebaseAuth

class MainActivity : ComponentActivity() {

    private lateinit var btController: BluetoothController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        btController = BluetoothController(this)
        val sessionManager = SessionManager(this)

        // Verifica que tanto la sesión de 30 minutos como Firebase sigan activos
        val sesionValida = sessionManager.sesionActiva() &&
                FirebaseAuth.getInstance().currentUser != null
        if (!sesionValida) {
            FirebaseHelper.cerrarSesion()
            sessionManager.cerrarSesion()
        }

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var pantallaActual by remember {
                        mutableStateOf(if (sesionValida) "dashboard" else "login")
                    }

                    // Estados compartidos del Bluetooth para no desconectarse al navegar entre vistas
                    var conectado by remember { mutableStateOf(false) }
                    var estadoTexto by remember { mutableStateOf("Caja desconectada") }
                    var cajaAbierta by remember { mutableStateOf(false) }

                    when (pantallaActual) {
                        "login" -> LoginScreen(
                            onLoginSuccess = { pantallaActual = "dashboard" },
                            onIrARegistro = { pantallaActual = "registro" }
                        )
                        "registro" -> RegistroScreen(
                            onRegistroExitoso = { pantallaActual = "dashboard" },
                            onVolverALogin = { pantallaActual = "login" }
                        )
                        "dashboard" -> DashboardScreen(
                            btController = btController,
                            conectado = conectado,
                            estadoTexto = estadoTexto,
                            cajaAbierta = cajaAbierta,
                            onEstadoConexionChange = { nuevoConectado, nuevoTexto ->
                                conectado = nuevoConectado
                                estadoTexto = nuevoTexto
                            },
                            onCajaAbiertaChange = { cajaAbierta = it },
                            onVerHistorial = { pantallaActual = "historial" },
                            onCambiarPassword = { pantallaActual = "cambiar_password" },
                            onLogout = {
                                btController.desconectar()
                                conectado = false
                                estadoTexto = "Caja desconectada"
                                sessionManager.cerrarSesion()
                                FirebaseHelper.cerrarSesion()
                                pantallaActual = "login"
                            }
                        )
                        "historial" -> HistorialScreen(
                            onVolver = { pantallaActual = "dashboard" }
                        )
                        "cambiar_password" -> CambiarPasswordScreen(
                            onVolver = { pantallaActual = "dashboard" }
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::btController.isInitialized) {
            btController.desconectar()
        }
    }
}