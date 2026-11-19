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

    // Obtiene el adaptador físico de Bluetooth del celular
    private val bluetoothAdapter: BluetoothAdapter? =
        context.getSystemService(BluetoothManager::class.java)?.adapter

    // Handler para devolver resultados desde el hilo secundario hacia la pantalla (hilo principal)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var socket: BluetoothSocket? = null

    @Volatile
    private var conectado = false

    @Volatile
    private var cerrandoIntencional = false

    // Verifica si el teléfono tiene Bluetooth y si está encendido
    fun estaActivo(): Boolean = bluetoothAdapter != null && bluetoothAdapter.isEnabled

    // Devuelve la lista de dispositivos que ya fueron emparejados en los Ajustes de Android
    @SuppressLint("MissingPermission")
    fun obtenerEmparejados(): List<BluetoothDevice> {
        return bluetoothAdapter?.bondedDevices?.toList() ?: emptyList()
    }

    // Abre la conexión RFCOMM con el módulo y se queda escuchando lo que responda el Arduino
    @SuppressLint("MissingPermission")
    fun conectar(
        device: BluetoothDevice,
        onConectado: (String) -> Unit,
        onMensajeRecibido: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        cerrandoIntencional = false

        Thread {
            var nuevoSocket: BluetoothSocket? = null
            try {
                nuevoSocket = device.createRfcommSocketToServiceRecord(sppUuid)
                bluetoothAdapter?.cancelDiscovery()
                nuevoSocket.connect()

                socket = nuevoSocket
                conectado = true

                mainHandler.post { onConectado(device.name ?: "HC-05") }

                val reader = BufferedReader(InputStreamReader(nuevoSocket.inputStream))
                while (conectado && !cerrandoIntencional) {
                    val linea = reader.readLine()?.trim() ?: break
                    mainHandler.post { onMensajeRecibido(linea) }
                }
            } catch (_: IOException) {
                val estabaConectado = conectado
                conectado = false
                try {
                    nuevoSocket?.close()
                } catch (_: IOException) { }

                if (!cerrandoIntencional) {
                    val mensajeUsuario = if (estabaConectado) {
                        "Se perdió la conexión con la caja fuerte"
                    } else {
                        "No se pudo conectar. Verifica que la caja fuerte esté encendida y cerca"
                    }
                    mainHandler.post { onError(mensajeUsuario) }
                }
            }
        }.start()
    }

    // Envía un comando de texto (ej. "OPEN\n" o "CLOSE\n") hacia el módulo HC-05
    fun enviarComando(
        comando: String,
        onExito: () -> Unit,
        onError: () -> Unit
    ) {
        val activeSocket = socket
        if (!conectado || activeSocket == null) return

        Thread {
            try {
                activeSocket.outputStream.write(comando.toByteArray())
                mainHandler.post { onExito() }
            } catch (_: IOException) {
                if (!cerrandoIntencional) {
                    mainHandler.post { onError() }
                }
            }
        }.start()
    }

    // Cierra el socket de forma segura para no dejar el Bluetooth bloqueado
    fun desconectar() {
        cerrandoIntencional = true
        conectado = false
        try {
            socket?.close()
        } catch (_: IOException) { }
        socket = null
    }
}