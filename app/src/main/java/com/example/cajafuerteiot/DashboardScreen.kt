package com.example.cajafuerteiot

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

// PARTE 1: Lógica de conexión Bluetooth, permisos y registro en Firebase
@SuppressLint("MissingPermission")
@Composable
fun DashboardScreen(
    btController: BluetoothController,
    conectado: Boolean,
    estadoTexto: String,
    cajaAbierta: Boolean,
    onEstadoConexionChange: (Boolean, String) -> Unit,
    onCajaAbiertaChange: (Boolean) -> Unit,
    onVerHistorial: () -> Unit,
    onCambiarPassword: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current

    var btEncendido by remember { mutableStateOf(btController.estaActivo()) }

    // Guarda el último dispositivo conectado para poder reconectar tras Modo Avión
    var ultimoDispositivo by remember { mutableStateOf<BluetoothDevice?>(null) }
    var reconexionPendiente by remember { mutableStateOf(false) }

    // Estados para ventanas emergentes
    var mostrarAlertaBluetooth by remember { mutableStateOf(false) }
    var mostrarAlertaTeclado by remember { mutableStateOf(false) }
    var dispositivosEmparejados by remember { mutableStateOf<List<BluetoothDevice>>(emptyList()) }
    var mostrarSelector by remember { mutableStateOf(false) }

    // Estados para configurar el PIN físico de 4 dígitos del teclado 4x4
    var mostrarDialogoPin by remember { mutableStateOf(false) }
    var nuevoPin by remember { mutableStateOf("") }
    var errorPin by remember { mutableStateOf<String?>(null) }

    // Guarda el evento en Firebase (Firestore) cada vez que la caja se abre o se cierra
    fun registrarCambioEstado(abierta: Boolean) {
        onCajaAbiertaChange(abierta)
        FirebaseHelper.registrarEvento(if (abierta) "ABIERTA" else "CERRADA")
    }

    // Conecta el teléfono con la caja y escucha sus respuestas validadas por checksum
    fun iniciarConexion(device: BluetoothDevice) {
        ultimoDispositivo = device
        reconexionPendiente = false
        onEstadoConexionChange(false, "Conectando de forma segura a la caja fuerte...")
        btController.conectar(
            device = device,
            onConectado = {
                onEstadoConexionChange(true, "Caja fuerte conectada (enlace seguro)")
                Toast.makeText(context, "Caja fuerte conectada", Toast.LENGTH_SHORT).show()
                // Pregunta al Arduino si el teclado físico se bloqueó mientras estaba desconectado
                btController.enviarComando("STATUS", onExito = {}, onError = {})
            },
            onMensajeRecibido = { payload ->
                when (payload) {
                    "ABIERTA", "OK_OPEN" -> {
                        registrarCambioEstado(true)
                    }
                    "CERRADA", "OK_CLOSE" -> {
                        registrarCambioEstado(false)
                    }
                    "PIN_OK" -> {
                        Toast.makeText(context, "PIN del teclado guardado en la caja", Toast.LENGTH_SHORT).show()
                    }
                    "ALERTA_TECLADO" -> {
                        // Registra el incidente en Firebase y abre la alerta en pantalla
                        FirebaseHelper.registrarEvento("TECLADO BLOQUEADO")
                        mostrarAlertaTeclado = true
                    }
                    "KEYPAD_OK" -> {
                        Toast.makeText(context, "Teclado físico reactivado", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onError = { error ->
                if (error.startsWith("Trama inválida")) {
                    // Fail-safe de integridad: no cambia el estado real ni tumba el enlace
                    Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
                } else {
                    // Fail-safe de conexión: bloquea controles en la interfaz
                    onEstadoConexionChange(false, error)
                    if (error.startsWith("No se pudo")) {
                        ultimoDispositivo = null
                        Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    // Busca la caja entre los dispositivos Bluetooth guardados en el celular
    fun buscarYConectar() {
        val lista = btController.obtenerEmparejados()
        if (lista.isEmpty()) {
            Toast.makeText(context, "Vincula la caja en Ajustes de Bluetooth primero", Toast.LENGTH_LONG).show()
            return
        }
        val hc05 = lista.firstOrNull { it.name.equals("HC-05", ignoreCase = true) }
        if (hc05 != null) {
            iniciarConexion(hc05)
        } else {
            dispositivosEmparejados = lista
            mostrarSelector = true
        }
    }

    // Ventana que pide permiso de Bluetooth en teléfonos Android 12 o superior
    val permisosLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->
        if (permisos.values.all { it }) {
            buscarYConectar()
        } else {
            Toast.makeText(context, "Se requieren permisos de Bluetooth", Toast.LENGTH_SHORT).show()
        }
    }

    // Revisa si el Bluetooth está encendido y si tiene permiso antes de conectar
    fun verificarPermisosYConectar() {
        btEncendido = btController.estaActivo()
        if (!btEncendido) {
            mostrarAlertaBluetooth = true
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val faltaConnect = ContextCompat.checkSelfPermission(
                context, Manifest.permission.BLUETOOTH_CONNECT
            ) != PackageManager.PERMISSION_GRANTED
            val faltaScan = ContextCompat.checkSelfPermission(
                context, Manifest.permission.BLUETOOTH_SCAN
            ) != PackageManager.PERMISSION_GRANTED

            if (faltaConnect || faltaScan) {
                permisosLauncher.launch(
                    arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
                )
                return
            }
        }
        buscarYConectar()
    }

    // Escucha en tiempo real si el usuario prende o apaga el Bluetooth (o Modo Avión)
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    when (state) {
                        BluetoothAdapter.STATE_OFF, BluetoothAdapter.STATE_TURNING_OFF -> {
                            btEncendido = false
                            if (ultimoDispositivo != null) {
                                reconexionPendiente = true
                                onEstadoConexionChange(false, "Bluetooth apagado. Esperando reconexión...")
                            } else {
                                onEstadoConexionChange(false, "Caja desconectada")
                            }
                            btController.desconectar()
                        }
                        BluetoothAdapter.STATE_ON -> {
                            btEncendido = true
                            if (reconexionPendiente && ultimoDispositivo != null) {
                                reconexionPendiente = false
                                iniciarConexion(ultimoDispositivo!!)
                            }
                        }
                    }
                }
            }
        }
        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        context.registerReceiver(receiver, filter)

        onDispose {
            context.unregisterReceiver(receiver)
        }
    }

    // Dibuja la pantalla pasándole los datos y acciones
    DashboardContent(
        btEncendido = btEncendido,
        conectado = conectado,
        estadoTexto = estadoTexto,
        cajaAbierta = cajaAbierta,
        onConectar = { verificarPermisosYConectar() },
        onDesbloquear = {
            btController.enviarComando(
                comando = "OPEN",
                onExito = {},
                onError = {
                    onEstadoConexionChange(false, "Error al enviar. Controles bloqueados (fail-safe)")
                    Toast.makeText(context, "Error al enviar comando", Toast.LENGTH_SHORT).show()
                }
            )
        },
        onBloquear = {
            btController.enviarComando(
                comando = "CLOSE",
                onExito = {},
                onError = {
                    onEstadoConexionChange(false, "Error al enviar. Controles bloqueados (fail-safe)")
                    Toast.makeText(context, "Error al enviar comando", Toast.LENGTH_SHORT).show()
                }
            )
        },
        onCambiarPinTeclado = {
            nuevoPin = ""
            errorPin = null
            mostrarDialogoPin = true
        },
        onVerHistorial = onVerHistorial,
        onCambiarPassword = onCambiarPassword,
        onLogout = {
            reconexionPendiente = false
            ultimoDispositivo = null
            onLogout()
        }
    )

    // Alerta si el teclado físico se bloqueó por 3 intentos fallidos
    if (mostrarAlertaTeclado) {
        AlertDialog(
            onDismissRequest = { mostrarAlertaTeclado = false },
            title = { Text("Alerta de seguridad") },
            text = {
                Text(
                    "El teclado físico fue bloqueado por 3 intentos fallidos. " +
                            "El incidente quedó guardado en tu historial. ¿Qué deseas hacer?"
                )
            },
            confirmButton = {
                TextButton(
                    enabled = conectado,
                    onClick = {
                        mostrarAlertaTeclado = false
                        btController.enviarComando(
                            comando = "UNLOCK_KEYPAD",
                            onExito = {},
                            onError = {
                                onEstadoConexionChange(false, "Error al enviar. Controles bloqueados (fail-safe)")
                                Toast.makeText(context, "Error al reactivar teclado", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                ) {
                    Text("Reactivar teclado")
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarAlertaTeclado = false }) {
                    Text("Dejar bloqueado")
                }
            }
        )
    }

    // Ventana para configurar el PIN de emergencia de 4 dígitos del teclado físico
    if (mostrarDialogoPin) {
        AlertDialog(
            onDismissRequest = { mostrarDialogoPin = false },
            title = { Text("PIN del teclado físico") },
            text = {
                Column {
                    Text(
                        text = "Ingresa un PIN de 4 números para abrir la caja desde el teclado en caso de emergencia:",
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = nuevoPin,
                        onValueChange = { texto ->
                            if (texto.length <= 4 && texto.all { it.isDigit() }) {
                                nuevoPin = texto
                                errorPin = null
                            }
                        },
                        placeholder = { Text("Ej: 4829") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (errorPin != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = errorPin!!, color = Color(0xFFD32F2F), fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = conectado,
                    onClick = {
                        if (nuevoPin.length != 4) {
                            errorPin = "El PIN debe tener exactamente 4 números"
                        } else {
                            btController.enviarComando(
                                comando = "SETPIN:$nuevoPin",
                                onExito = {
                                    mostrarDialogoPin = false
                                    Toast.makeText(context, "PIN enviado a la caja fuerte", Toast.LENGTH_SHORT).show()
                                },
                                onError = {
                                    onEstadoConexionChange(false, "Error al enviar. Controles bloqueados (fail-safe)")
                                    errorPin = "Error al enviar el PIN por Bluetooth"
                                }
                            )
                        }
                    }
                ) {
                    Text("Guardar PIN")
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogoPin = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Alerta si el Bluetooth del teléfono está apagado
    if (mostrarAlertaBluetooth) {
        AlertDialog(
            onDismissRequest = { mostrarAlertaBluetooth = false },
            title = { Text("Bluetooth desactivado") },
            text = { Text("Debes activar el Bluetooth de tu teléfono para conectarte a la caja fuerte.") },
            confirmButton = {
                TextButton(onClick = {
                    mostrarAlertaBluetooth = false
                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                }) {
                    Text("Ir a Ajustes")
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarAlertaBluetooth = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Ventana para elegir manualmente el dispositivo si tiene otro nombre
    if (mostrarSelector) {
        AlertDialog(
            onDismissRequest = { mostrarSelector = false },
            title = { Text("Selecciona tu caja fuerte") },
            text = {
                Column {
                    dispositivosEmparejados.forEach { device ->
                        TextButton(
                            onClick = {
                                mostrarSelector = false
                                iniciarConexion(device)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${device.name ?: "Sin nombre"} (${device.address})")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { mostrarSelector = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

// PARTE 2: Solo el diseño visual (visible en Split dentro de Android Studio)
@Composable
fun DashboardContent(
    btEncendido: Boolean,
    conectado: Boolean,
    estadoTexto: String,
    cajaAbierta: Boolean,
    onConectar: () -> Unit,
    onDesbloquear: () -> Unit,
    onBloquear: () -> Unit,
    onCambiarPinTeclado: () -> Unit,
    onVerHistorial: () -> Unit,
    onCambiarPassword: () -> Unit,
    onLogout: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Text("Panel de Control SafeLock", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = if (btEncendido) "Bluetooth del teléfono: Encendido" else "Bluetooth del teléfono: Apagado",
            fontSize = 14.sp,
            color = if (btEncendido) Color(0xFF2E7D32) else Color(0xFFC62828),
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = estadoTexto,
            fontSize = 14.sp,
            fontWeight = if (estadoTexto.contains("Reintentando") || estadoTexto.contains("Esperando") || estadoTexto.contains("fail-safe")) {
                FontWeight.Bold
            } else {
                FontWeight.Normal
            },
            color = when {
                conectado -> Color(0xFF2E7D32)
                estadoTexto.contains("Reintentando") || estadoTexto.contains("Esperando") -> Color(0xFFE65100)
                estadoTexto.contains("fail-safe") -> Color(0xFFC62828)
                else -> Color.Gray
            }
        )
        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onConectar,
            enabled = !conectado,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (conectado) "Caja conectada" else "Conectar caja fuerte")
        }

        Spacer(modifier = Modifier.height(22.dp))
        Text("Estado actual de la caja:", fontSize = 16.sp)
        Spacer(modifier = Modifier.height(8.dp))

        Card(
            colors = CardDefaults.cardColors(
                containerColor = when {
                    !conectado -> Color(0xFF757575) // Fail-safe: estado no confirmado
                    cajaAbierta -> Color(0xFF2E7D32)
                    else -> Color(0xFFC62828)
                }
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 22.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when {
                        !conectado -> "NO CONFIRMADO"
                        cajaAbierta -> "ABIERTA"
                        else -> "CERRADA"
                    },
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        Button(
            onClick = onDesbloquear,
            enabled = conectado,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text("Desbloquear", fontSize = 16.sp)
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onBloquear,
            enabled = conectado,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF455A64)),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text("Bloquear", fontSize = 16.sp)
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
            onClick = onCambiarPinTeclado,
            enabled = conectado,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Configurar PIN del teclado")
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = onVerHistorial,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Ver historial de accesos")
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = onCambiarPassword,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Cambiar contraseña")
        }

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedButton(
            onClick = onLogout,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFC62828)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Cerrar sesión")
        }
    }
}

// Dibujo de prueba para ver cómo queda la pantalla dentro de Android Studio
@Preview(showSystemUi = true)
@Composable
fun VistaPreviaDashboard() {
    MaterialTheme {
        DashboardContent(
            btEncendido = false,
            conectado = false,
            estadoTexto = "Caja desconectada",
            cajaAbierta = false,
            onConectar = {},
            onDesbloquear = {},
            onBloquear = {},
            onCambiarPinTeclado = {},
            onVerHistorial = {},
            onCambiarPassword = {},
            onLogout = {}
        )
    }
}