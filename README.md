# SafeLock — Control de Acceso IoT

Aplicación móvil Android desarrollada en **Kotlin** y **Jetpack Compose (Material Design 3)** para el control inalámbrico y monitoreo de una caja fuerte electrónica basada en **Arduino Uno** y módulo Bluetooth **HC-05** (Asignatura **TI3042 - Aplicaciones Móviles para IoT**, INACAP).

## Funcionalidades principales
- **Registro e inicio de sesión:** creación de cuenta con *nickname* único, correo electrónico y contraseña segura; login flexible con *nickname* o correo.
- **Control Bluetooth IoT:** conexión punto a punto (perfil serial SPP) hacia el módulo **HC-05**, envío de comandos (`OPEN` / `CLOSE`), detección en tiempo real del estado del Bluetooth del teléfono y visualización del estado de la caja (`ABIERTA` / `CERRADA`).
- **Historial en la nube:** registro automático de cada apertura y cierre en **Cloud Firestore**, consultable en tabla desde la app sin pérdida de datos al desinstalar.
- **Gestión de cuenta:** vista para cambiar contraseña con reautenticación previa, botón *Ver/Ocultar* clave y recuperación por correo electrónico.
- **Mockup funcional:** disponible en la carpeta `mockup/index.html` (abrir en cualquier navegador web).

## Estructura del proyecto (`com.example.cajafuerteiot`)
- `MainActivity.kt`: punto de entrada, tema claro y navegación entre pantallas.
- `FirebaseHelper.kt`: integración con Firebase Authentication y Cloud Firestore.
- `BluetoothController.kt`: comunicación serial Bluetooth RFCOMM con el módulo HC-05.
- `SecurityUtils.kt`: utilidades de hash SHA-256 y validación de contraseña robusta.
- `SessionManager.kt`: control local de expiración de sesión (30 minutos).
- `LoginScreen.kt`, `RegistroScreen.kt`, `DashboardScreen.kt`, `HistorialScreen.kt`, `CambiarPasswordScreen.kt`: vistas de la interfaz en Jetpack Compose.

## Seguridad aplicada (Norma ISO 27400)
- **Sin credenciales en texto plano:** autenticación gestionada mediante Firebase Authentication bajo HTTPS/TLS y utilidades SHA-256.
- **Política de contraseña segura:** mínimo 8 caracteres, al menos 1 mayúscula, 1 número y 1 carácter especial.
- **Protección contra fuerza bruta:** bloqueo temporal de 30 segundos tras 3 intentos fallidos y envío automático de correo de recuperación.
- **Control de sesión y hardware:** cierre de sesión con desconexión inmediata del socket Bluetooth y solicitud de permisos en tiempo de ejecución (`BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN`).
- **Configuración protegida:** el archivo `app/google-services.json` está excluido mediante `.gitignore` para no exponer configuraciones del proyecto en el repositorio.

## Requisitos para compilar
1. Abrir el proyecto en **Android Studio** (Kotlin DSL / Gradle).
2. Colocar el archivo `google-services.json` de Firebase dentro de la carpeta `app/`.
3. Sincronizar Gradle y ejecutar o generar el APK (`Build > Generate APKs`).