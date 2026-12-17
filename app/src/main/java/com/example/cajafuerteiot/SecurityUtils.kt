package com.example.cajafuerteiot

import java.security.MessageDigest

object SecurityUtils {

    // Hash SHA-256 de "Caja123!" (cumple las 4 reglas por si se usa en pruebas locales)
    private const val PASSWORD_HASH_ESPERADO =
        "3484c59cc17b5bcdf776ab8ac6eacb4cb9fcf548a322f7ab8dca89263d4e94ca"

    // Lista blanca de respuestas válidas desde el Arduino Uno
    private val RESPUESTAS_VALIDAS = setOf(
        "ABIERTA",
        "CERRADA",
        "BLOQUEADO",
        "ALERTA",
        "ALERTA_TECLADO",
        "KEYPAD_OK",
        "PIN_OK",
        "OK_OPEN",
        "OK_CLOSE"
    )

    // Verifica que la contraseña tenga: mínimo 8 caracteres, 1 mayúscula, 1 número y 1 carácter especial
    fun esPasswordSegura(clave: String): Boolean {
        if (clave.length < 8) return false
        val tieneMayuscula = clave.any { it.isUpperCase() }
        val tieneNumero = clave.any { it.isDigit() }
        val tieneEspecial = clave.any { !it.isLetterOrDigit() && !it.isWhitespace() }
        return tieneMayuscula && tieneNumero && tieneEspecial
    }

    // Convierte un texto cualquiera en su huella SHA-256 en formato hexadecimal
    fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    // --- Protocolo Serial Seguro  ---

    // Calcula checksum XOR de 1 byte en formato hexadecimal (2 caracteres)
    fun calcularChecksum(payload: String): String {
        var xor = 0
        for (ch in payload) {
            xor = xor xor ch.code
        }
        return "%02X".format(xor)
    }

    // Empaqueta un comando saliente con integridad: ej. "OPEN" -> "OPEN*05\n"
    fun empaquetarTrama(comando: String): String {
        val limpio = comando.trim().uppercase()
        val checksum = calcularChecksum(limpio)
        return "$limpio*$checksum\n"
    }

    // Valida una trama entrante: formato "PAYLOAD*CS", checksum correcto y lista blanca
    fun validarTrama(rawLine: String): String? {
        val linea = rawLine.trim()
        if (linea.isBlank() || !linea.contains("*")) return null

        val partes = linea.split("*")
        if (partes.size != 2) return null

        val payload = partes[0].trim().uppercase()
        val csRecibido = partes[1].trim().uppercase()

        if (payload.isEmpty() || csRecibido.length != 2) return null

        val csEsperado = calcularChecksum(payload)
        if (csRecibido != csEsperado) return null // Trama corrupta

        return if (payload in RESPUESTAS_VALIDAS) payload else null
    }
}