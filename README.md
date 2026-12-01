# Prompter

App de teleprompter para Android. Muestra tu guion en letra grande y avanza **línea por línea** con un control remoto *shutter* Bluetooth (de los que se usan para tomar selfies), así puedes leer mientras grabas sin tocar el teléfono.

## Funciones

- **Escribe, pega o importa tu texto** desde un archivo `.txt`.
- **Elige la fuente** (Sans Serif, Serif, Monoespaciada, Condensada o Negra) y el **tamaño de letra** (de 16 a 96 sp).
- **Guarda tus ajustes:** el texto, la fuente y el tamaño se conservan para la próxima vez.
- **Teleprompter a pantalla completa**, sin barras del sistema y sin que la pantalla se apague.
- **Marcador amarillo** sobre la línea actual y contador `Línea x / y`.
- **Girar:** cambia entre vertical y horizontal sin perder la línea en la que ibas.

## Controles en el teleprompter

| Acción | Cómo |
|---|---|
| Siguiente línea | Una pulsación del shutter, Subir volumen, Enter, ↓ o Av Pág |
| Línea anterior | Doble pulsación rápida del shutter, Bajar volumen, ↑ o Re Pág |
| Saltar a una línea | Tocar la línea en la pantalla |
| Botones ▲ ▼ | Arrastrar hacia arriba la manija inferior (o tocarla) |
| Volver / Girar | Arrastrar hacia abajo la manija superior (o tocarla) |

> La mayoría de los shutters Bluetooth envían la tecla *Subir volumen*, *Cámara* o *Play/Pausa*; todas avanzan una línea.

## Requisitos

- Android 7.0 (API 24) o superior.
- Opcional: un control shutter Bluetooth emparejado con el teléfono.

## Compilar

1. Clona el repositorio:
   ```bash
   git clone https://github.com/programadornovato/pronter.git
   ```
2. Ábrelo en Android Studio y ejecútalo en un dispositivo, o compila desde la terminal:
   ```bash
   ./gradlew assembleDebug
   ```
   El APK queda en `app/build/outputs/apk/debug/`.

## Estructura

- `MainActivity.kt` — pantalla principal: texto, fuente, tamaño e importación de `.txt`.
- `TeleprompterActivity.kt` — teleprompter, manejo del shutter, marcador y giro de pantalla.
- `FontCatalog.kt` — lista de fuentes disponibles.
