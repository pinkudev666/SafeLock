package com.example.cajafuerteiot

import java.security.MessageDigest

object SecurityUtils {

    // Hash SHA-256 de "Caja123!" (cumple las 4 reglas por si se usa en pruebas locales)
    private const val PASSWORD_HASH_ESPERADO =
        "3484c59cc17b5bcdf776ab8ac6eacb4cb9fcf548a322f7ab8dca89263d4e94ca"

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
}