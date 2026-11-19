package com.example.cajafuerteiot

import android.content.Context

// Maneja el tiempo de duración de la sesión (30 minutos) usando SharedPreferences
class SessionManager(context: Context) {

    private val prefs = context.getSharedPreferences("sesion_caja_fuerte", Context.MODE_PRIVATE)

    // 30 minutos en milisegundos (puedes cambiar el 30 por los minutos que prefieras)
    private val duracionMs = 30 * 60 * 1000L

    // Guarda el usuario conectado y la hora exacta en que inició sesión
    fun iniciarSesion(usuario: String) {
        prefs.edit()
            .putString("usuario_activo", usuario.trim().lowercase())
            .putLong("hora_inicio", System.currentTimeMillis())
            .apply()
    }

    // Revisa si hay una sesión guardada y si todavía no han pasado los 30 minutos
    fun sesionActiva(): Boolean {
        val usuario = prefs.getString("usuario_activo", null) ?: return false
        val horaInicio = prefs.getLong("hora_inicio", 0L)
        if (usuario.isEmpty() || horaInicio == 0L) return false

        val tiempoTranscurrido = System.currentTimeMillis() - horaInicio
        return if (tiempoTranscurrido <= duracionMs) {
            true
        } else {
            cerrarSesion() // Si ya expiró, limpia la sesión automáticamente
            false
        }
    }

    // Devuelve el nombre del usuario que tiene la sesión abierta
    fun obtenerUsuarioActivo(): String {
        return prefs.getString("usuario_activo", "admin") ?: "admin"
    }

    // Borra la sesión inmediatamente al tocar "Cerrar sesión"
    fun cerrarSesion() {
        prefs.edit().clear().apply()
    }
}