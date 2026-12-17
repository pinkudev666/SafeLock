#include <Servo.h>
#include <SoftwareSerial.h>
#include <Keypad.h>
#include <EEPROM.h> // Memoria permanente del Arduino para el PIN

// --- 1. PINES DE CONEXIÓN ---
const int PIN_REED_SWITCH = 2;   // Sensor magnético de la puerta (KY-021 o KY-025)
const int PIN_BUZZER      = 8;   // Alarma sonora
const int PIN_SERVO       = 9;   // Servomotor del pestillo
const int PIN_BT_RX       = 10;  // Conectar al TX del módulo HC-05
const int PIN_BT_TX       = 11;  // Conectar al RX del módulo HC-05

// --- 2. CONFIGURACIÓN DEL TECLADO 4x4 ---
const byte FILAS = 4;
const byte COLUMNAS = 4;
char teclas[FILAS][COLUMNAS] = {
        {'1', '2', '3', 'A'},
        {'4', '5', '6', 'B'},
        {'7', '8', '9', 'C'},
        {'*', '0', '#', 'D'}
};
byte pinesFilas[FILAS] = {4, 5, 6, 7};
byte pinesColumnas[COLUMNAS] = {A0, A1, A2, A3};

Keypad teclado = Keypad(makeKeymap(teclas), pinesFilas, pinesColumnas, FILAS, COLUMNAS);

// --- 3. OBJETOS Y VARIABLES DEL SISTEMA ---
Servo servoPestillo;
SoftwareSerial btSerial(PIN_BT_RX, PIN_BT_TX);

String pinTeclado = "";
String claveIngresada = "";

bool cajaDesbloqueada = false;   // false = CERRADA, true = ABIERTA
bool alarmaActiva = false;
bool puertaForzadaYaAvisada = false;
unsigned long inicioAlarma = 0;
unsigned long ultimoPitido = 0;
bool estadoBuzzer = false;

// Duración de la alarma: 10000 ms = 10 segundos
const unsigned long DURACION_ALARMA_MS = 10000;

// Control de intentos fallidos en el teclado físico
int intentosFallidosTeclado = 0;
bool tecladoBloqueado = false;
bool alertaTecladoPendiente = false;

// --- PROTOCOLO DE INTEGRIDAD (CHECKSUM XOR) ---
String calcularChecksum(String payload) {
  byte xorVal = 0;
  for (unsigned int i = 0; i < payload.length(); i++) {
    xorVal ^= (byte)payload[i];
  }
  char hex[3];
  sprintf(hex, "%02X", xorVal);
  return String(hex);
}

void enviarTrama(String payload) {
  payload.trim();
  payload.toUpperCase();
  String cs = calcularChecksum(payload);
  btSerial.println(payload + "*" + cs);
}

bool validarTrama(String raw, String &payloadOut) {
  raw.trim();
  int idx = raw.indexOf('*');
  if (idx <= 0 || idx >= (int)raw.length() - 1) return false;

  String payload = raw.substring(0, idx);
  String csRecibido = raw.substring(idx + 1);
  payload.trim();
  csRecibido.trim();
  payload.toUpperCase();
  csRecibido.toUpperCase();

  if (csRecibido.length() != 2) return false;

  if (csRecibido == calcularChecksum(payload)) {
    payloadOut = payload;
    return true;
  }
  return false;
}

void setup() {
  Serial.begin(9600);
  btSerial.begin(9600);

  pinMode(PIN_REED_SWITCH, INPUT_PULLUP);
  pinMode(PIN_BUZZER, OUTPUT);
  digitalWrite(PIN_BUZZER, LOW);

  cargarPinDesdeMemoria();

  servoPestillo.attach(PIN_SERVO);
  bloquearCaja(false);

  Serial.println("SafeLock Arduino listo (con Checksum XOR).");
}

void loop() {
  revisarBluetooth();
  revisarTeclado();
  //revisarAperturaForzada();
  manejarAlarma();
}

// --- LEE EL PIN GUARDADO EN MEMORIA EEPROM ---
void cargarPinDesdeMemoria() {
  if (EEPROM.read(0) == 0x42) {
    String pinGuardado = "";
    for (int i = 1; i <= 4; i++) {
      pinGuardado += (char)EEPROM.read(i);
    }
    pinTeclado = pinGuardado;
  }
}

// --- GUARDA UN NUEVO PIN EN MEMORIA PERMANENTE ---
void guardarPinEnMemoria(String nuevoPin) {
  EEPROM.update(0, 0x42);
  for (int i = 0; i < 4; i++) {
    EEPROM.update(i + 1, nuevoPin[i]);
  }
  pinTeclado = nuevoPin;
  Serial.println("Nuevo PIN guardado en EEPROM.");
}

// --- RECIBE Y VALIDA COMANDOS DESDE APP SAFELOCK ---
void revisarBluetooth() {
  if (btSerial.available()) {
    String tramaCruda = btSerial.readStringUntil('\n');
    String comando = "";

    if (!validarTrama(tramaCruda, comando)) {
      Serial.print("TRAMA INVALIDA DESCARTADA: ");
      Serial.println(tramaCruda);
      return;
    }

    if (comando == "OPEN") {
      desbloquearCaja();
    } else if (comando == "CLOSE") {
      bloquearCaja(true);
    } else if (comando == "STATUS") {
      if (alertaTecladoPendiente) {
        enviarTrama("ALERTA_TECLADO");
        alertaTecladoPendiente = false;
      }
    } else if (comando == "UNLOCK_KEYPAD") {
      // Reactiva el teclado físico y apaga la alarma sin abrir la caja
      tecladoBloqueado = false;
      intentosFallidosTeclado = 0;
      alertaTecladoPendiente = false;
      alarmaActiva = false;
      noTone(PIN_BUZZER);
      enviarTrama("KEYPAD_OK");
      Serial.println("Teclado físico reactivado desde la app.");
    } else if (comando.startsWith("SETPIN:") && comando.length() == 11) {
      String nuevoPin = comando.substring(7);
      guardarPinEnMemoria(nuevoPin);
      enviarTrama("PIN_OK");
    }
  }
}

// --- LEE EL TECLADO MATRICIAL 4x4 ---
void revisarTeclado() {
  char tecla = teclado.getKey();
  if (!tecla) return;

  if (tecla == '*') {
    if (tecladoBloqueado) return;
    if (claveIngresada.length() > 0) {
      claveIngresada = "";
      Serial.println("PIN borrado");
    } else if (cajaDesbloqueada) {
      bloquearCaja(true);
    }
  } else if (tecla == '#') {
    if (tecladoBloqueado) return;
    if (pinTeclado.length() == 4 && claveIngresada == pinTeclado) {
      desbloquearCaja();
    } else {
      intentosFallidosTeclado++;
      Serial.print("PIN incorrecto. Intentos: ");
      Serial.println(intentosFallidosTeclado);

      if (intentosFallidosTeclado >= 3) {
        tecladoBloqueado = true;
        alertaTecladoPendiente = true;
        activarAlarma(); // Suena el buzzer al 3er fallo
        enviarTrama("ALERTA_TECLADO");
        Serial.println("TECLADO BLOQUEADO por 3 intentos fallidos!");
      }
    }
    claveIngresada = "";
  } else {
    if (!tecladoBloqueado) {
      claveIngresada += tecla;
    }
  }
}

// --- DETECTA APERTURA FORZADA CON EL REED SWITCH ---
void revisarAperturaForzada() {
  bool puertaFisicaAbierta = (digitalRead(PIN_REED_SWITCH) == HIGH);

  if (!cajaDesbloqueada && puertaFisicaAbierta) {
    if (!puertaForzadaYaAvisada) {
      puertaForzadaYaAvisada = true;
      activarAlarma(); // Suena el buzzer si fuerzan la puerta
      Serial.println("ALERTA: Apertura forzada detectada!");
    }
  } else {
    puertaForzadaYaAvisada = false;
  }
}

// --- ENCIENDE Y APAGA EL BUZZER CON LÍMITE DE 10 SEGUNDOS ---
void activarAlarma() {
  alarmaActiva = true;
  inicioAlarma = millis();
}

void manejarAlarma() {
  if (alarmaActiva) {
    if (millis() - inicioAlarma >= DURACION_ALARMA_MS) {
      alarmaActiva = false;
      noTone(PIN_BUZZER);
      digitalWrite(PIN_BUZZER, LOW);
      return;
    }
    if (millis() - ultimoPitido >= 300) {
      ultimoPitido = millis();
      estadoBuzzer = !estadoBuzzer;
      if (estadoBuzzer) {
        tone(PIN_BUZZER, 2000);
      } else {
        noTone(PIN_BUZZER);
      }
    }
  } else {
    noTone(PIN_BUZZER);
    digitalWrite(PIN_BUZZER, LOW);
  }
}

// --- ACCIONES DE APERTURA Y CIERRE ---
void desbloquearCaja() {
  cajaDesbloqueada = true;
  alarmaActiva = false;
  puertaForzadaYaAvisada = false;
  tecladoBloqueado = false;
  intentosFallidosTeclado = 0;
  alertaTecladoPendiente = false;
  noTone(PIN_BUZZER);
  servoPestillo.write(90);
  enviarTrama("ABIERTA");
  Serial.println("Caja ABIERTA");
}

void bloquearCaja(bool avisarApp) {
  cajaDesbloqueada = false;
  puertaForzadaYaAvisada = false;
  servoPestillo.write(0);
  if (avisarApp) {
    enviarTrama("CERRADA");
  }
  Serial.println("Caja CERRADA");
}