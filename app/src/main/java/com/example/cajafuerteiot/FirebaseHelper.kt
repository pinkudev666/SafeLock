package com.example.cajafuerteiot

import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Maneja el registro (con nickname + correo), login, recuperación, cambio de clave e historial en Firebase
object FirebaseHelper {

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    // Crea una cuenta nueva verificando primero que el nickname no esté repetido
    fun registrarUsuario(
        nickname: String,
        correo: String,
        password: String,
        onExito: () -> Unit,
        onError: (String) -> Unit
    ) {
        val nickLimpio = nickname.trim().lowercase()
        val correoLimpio = correo.trim()

        firestore.collection("nicknames").document(nickLimpio).get()
            .addOnSuccessListener { doc ->
                if (doc.exists()) {
                    onError("Ese nombre de usuario ya está en uso")
                } else {
                    auth.createUserWithEmailAndPassword(correoLimpio, password.trim())
                        .addOnSuccessListener { resultado ->
                            val uid = resultado.user?.uid ?: ""
                            val datosNick = hashMapOf(
                                "correo" to correoLimpio,
                                "uid" to uid
                            )
                            firestore.collection("nicknames").document(nickLimpio).set(datosNick)
                                .addOnSuccessListener { onExito() }
                                .addOnFailureListener { onExito() }
                        }
                        .addOnFailureListener { e ->
                            val msg = when {
                                e.message?.contains("already in use", true) == true ->
                                    "Este correo ya está registrado"
                                e.message?.contains("badly formatted", true) == true ->
                                    "Ingresa un correo electrónico válido"
                                else -> "No se pudo registrar: ${e.message}"
                            }
                            onError(msg)
                        }
                }
            }
            .addOnFailureListener { e ->
                onError("Error de conexión: ${e.message}")
            }
    }

    // Inicia sesión aceptando tanto nickname como correo electrónico
    fun iniciarSesion(
        usuarioOCorreo: String,
        password: String,
        onExito: () -> Unit,
        onError: (String) -> Unit
    ) {
        val entrada = usuarioOCorreo.trim()
        val clave = password.trim()

        if (entrada.contains("@")) {
            auth.signInWithEmailAndPassword(entrada, clave)
                .addOnSuccessListener { onExito() }
                .addOnFailureListener { onError("Usuario o contraseña incorrectos") }
        } else {
            firestore.collection("nicknames").document(entrada.lowercase()).get()
                .addOnSuccessListener { doc ->
                    val correoAsociado = doc.getString("correo")
                    if (correoAsociado.isNullOrEmpty()) {
                        onError("Usuario o contraseña incorrectos")
                    } else {
                        auth.signInWithEmailAndPassword(correoAsociado, clave)
                            .addOnSuccessListener { onExito() }
                            .addOnFailureListener { onError("Usuario o contraseña incorrectos") }
                    }
                }
                .addOnFailureListener {
                    onError("Error al verificar el usuario")
                }
        }
    }

    // Envía un correo oficial de Firebase para restablecer la contraseña (acepta nickname o correo)
    fun recuperarPassword(
        usuarioOCorreo: String,
        onExito: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val entrada = usuarioOCorreo.trim()
        if (entrada.isEmpty()) {
            onError("Ingresa tu correo o usuario primero")
            return
        }

        if (entrada.contains("@")) {
            auth.sendPasswordResetEmail(entrada)
                .addOnSuccessListener { onExito("Te enviamos un correo para restablecer tu clave") }
                .addOnFailureListener { onError("No se pudo enviar el correo. Verifica que esté bien escrito") }
        } else {
            firestore.collection("nicknames").document(entrada.lowercase()).get()
                .addOnSuccessListener { doc ->
                    val correoAsociado = doc.getString("correo")
                    if (correoAsociado.isNullOrEmpty()) {
                        onError("No encontramos ese nombre de usuario")
                    } else {
                        auth.sendPasswordResetEmail(correoAsociado)
                            .addOnSuccessListener { onExito("Te enviamos un correo para restablecer tu clave") }
                            .addOnFailureListener { onError("No se pudo enviar el correo de recuperación") }
                    }
                }
                .addOnFailureListener { onError("Error al buscar el usuario") }
        }
    }

    // Cambia la contraseña del usuario conectado (primero verifica su clave actual)
    fun cambiarPassword(
        claveActual: String,
        claveNueva: String,
        onExito: () -> Unit,
        onError: (String) -> Unit
    ) {
        val user = auth.currentUser
        val correo = user?.email
        if (user == null || correo == null) {
            onError("No hay una sesión activa")
            return
        }

        val credencial = EmailAuthProvider.getCredential(correo, claveActual.trim())
        user.reauthenticate(credencial)
            .addOnSuccessListener {
                user.updatePassword(claveNueva.trim())
                    .addOnSuccessListener { onExito() }
                    .addOnFailureListener { e ->
                        onError("No se pudo actualizar: ${e.message}")
                    }
            }
            .addOnFailureListener {
                onError("La contraseña actual es incorrecta")
            }
    }

    // Guarda un evento ("ABIERTA" o "CERRADA") en Firestore bajo la cuenta del usuario conectado
    fun registrarEvento(estado: String) {
        val uid = auth.currentUser?.uid ?: return
        val formato = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
        val ahora = formato.format(Date())

        val dato = hashMapOf(
            "estado" to estado,
            "fechaHora" to ahora,
            "timestamp" to System.currentTimeMillis()
        )

        firestore.collection("usuarios")
            .document(uid)
            .collection("historial")
            .add(dato)
    }

    // Descarga los últimos 50 movimientos del usuario conectado desde Firestore
    fun obtenerHistorial(
        onResultado: (List<RegistroHistorial>) -> Unit,
        onError: () -> Unit
    ) {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            onResultado(emptyList())
            return
        }

        firestore.collection("usuarios")
            .document(uid)
            .collection("historial")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(50)
            .get()
            .addOnSuccessListener { docs ->
                val lista = docs.map { doc ->
                    RegistroHistorial(
                        estado = doc.getString("estado") ?: "",
                        fechaHora = doc.getString("fechaHora") ?: ""
                    )
                }
                onResultado(lista)
            }
            .addOnFailureListener { onError() }
    }

    // Cierra la sesión en Firebase
    fun cerrarSesion() {
        auth.signOut()
    }
}