package com.example.cajafuerteiot

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.util.UUID

class BluetoothController(context: Context) {

    // UUID estándar para comunicación serial SPP (Serial Port Profile) que usa el HC-05
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    private val bluetoothAdapter: BluetoothAdapter? =
        context.getSystemService(BluetoothManager::class.java)?.adapter

    private val mainHandler = Handler(Looper.getMainLooper())
    private var socket: BluetoothSocket? = null

    @Volatile
    private var conectado = false

    @Volatile
    private var cerrandoIntencional = false

    fun estaActivo(): Boolean = bluetoothAdapter != null && bluetoothAdapter.isEnabled

    @SuppressLint("MissingPermission")
    fun obtenerEmparejados(): List<BluetoothDevice> {
        return bluetoothAdapter?.bondedDevices?.toList() ?: emptyList()
    }

    @SuppressLint("MissingPermission")
    fun conectar(
        device: BluetoothDevice,
        onConectado: (String) -> Unit,
        onMensajeRecibido: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        cerrandoIntencional = false

        Thread {
            var intentosReconexion = 0
            val maxReintentos = 5

            while (!cerrandoIntencional) {
                var nuevoSocket: BluetoothSocket? = null
                try {
                    // Socket RFCOMM seguro (cifrado/autenticado a nivel de enlace Bluetooth)
                    nuevoSocket = device.createRfcommSocketToServiceRecord(sppUuid)
                    bluetoothAdapter?.cancelDiscovery()
                    nuevoSocket.connect()

                    socket = nuevoSocket
                    conectado = true
                    intentosReconexion = 0

                    mainHandler.post { onConectado(device.name ?: "HC-05") }

                    val reader = BufferedReader(InputStreamReader(nuevoSocket.inputStream))
                    while (conectado && !cerrandoIntencional) {
                        val lineaCruda = reader.readLine()?.trim()
                            ?: throw IOException("Conexión cerrada por el módulo")

                        // Verificación de integridad (checksum XOR) y lista blanca
                        val payloadValidado = SecurityUtils.validarTrama(lineaCruda)
                        if (payloadValidado != null) {
                            mainHandler.post { onMensajeRecibido(payloadValidado) }
                        } else {
                            mainHandler.post {
                                onError("Trama inválida o corrupta descartada")
                            }
                        }
                    }
                } catch (_: IOException) {
                    val estabaConectado = conectado
                    // Estado fail-safe: invalida conexión y cierra recursos
                    conectado = false
                    try {
                        nuevoSocket?.close()
                    } catch (_: IOException) { }
                    socket = null

                    // Si el usuario cerró sesión o apagó el Bluetooth, detiene todo
                    if (cerrandoIntencional || !estaActivo()) {
                        break
                    }

                    // Si la conexión ya estaba activa y se cayó, reintenta cada 2s hasta 5 veces
                    if (estabaConectado || intentosReconexion > 0) {
                        intentosReconexion++
                        if (intentosReconexion > maxReintentos) {
                            mainHandler.post {
                                onError("No se pudo reconectar con la caja fuerte")
                            }
                            break
                        }
                        mainHandler.post {
                            onError("Conexión perdida. Reintentando ($intentosReconexion/$maxReintentos)...")
                        }
                        try {
                            Thread.sleep(2000)
                        } catch (_: InterruptedException) {
                            break
                        }
                    } else {
                        mainHandler.post {
                            onError("No se pudo conectar de forma segura. Verifica emparejamiento y encendido")
                        }
                        break
                    }
                }
            }
        }.start()
    }

    fun enviarComando(
        comando: String,
        onExito: () -> Unit,
        onError: () -> Unit
    ) {
        val activeSocket = socket
        if (!conectado || activeSocket == null) {
            mainHandler.post { onError() }
            return
        }

        // Empaqueta el comando con checksum XOR antes de enviarlo (ej: "OPEN*05\n")
        val trama = SecurityUtils.empaquetarTrama(comando)

        Thread {
            try {
                activeSocket.outputStream.write(trama.toByteArray(Charsets.UTF_8))
                activeSocket.outputStream.flush()
                mainHandler.post { onExito() }
            } catch (_: IOException) {
                // Fail-safe inmediato si falla el envío
                conectado = false
                try {
                    activeSocket.close()
                } catch (_: IOException) { }
                socket = null

                if (!cerrandoIntencional) {
                    mainHandler.post { onError() }
                }
            }
        }.start()
    }

    fun desconectar() {
        cerrandoIntencional = true
        conectado = false
        try {
            socket?.close()
        } catch (_: IOException) { }
        socket = null
    }
}