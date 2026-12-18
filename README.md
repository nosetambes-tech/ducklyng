# 🦆 Ducklyng

Chat con una IA que corre **100 % en tu teléfono Android**, sin internet y sin enviar nada a ningún servidor.

- Interfaz moderna con Jetpack Compose y Material 3 (modo claro y oscuro automático).
- Motor: [llama.cpp](https://github.com/ggml-org/llama.cpp) (versión fijada en `scripts/fetch-llama.sh`).
- Respuestas que aparecen palabra por palabra, botón de detener, historial de conversaciones guardado en el teléfono.
- Pensada para teléfonos de **4 GB de RAM** (modelos de ~1B parámetros en Q4).

## Conseguir el APK

Cada vez que se sube un cambio a `main`, GitHub Actions compila el APK solo:

1. Pestaña **Releases** → release `latest` → descarga `Ducklyng.apk`, **o**
2. Pestaña **Actions** → última ejecución de *Build APK* → artefacto `Ducklyng-apk`.

También puedes lanzar la compilación a mano desde **Actions → Build APK → Run workflow**.
La primera compilación tarda bastante (compila llama.cpp para varias variantes de CPU ARM).

Para instalarlo, abre el APK en el teléfono y permite "instalar apps de origen desconocido" cuando te lo pida.
Requiere Android 10 o superior y un procesador de 64 bits (arm64).

## Primer uso: elige cómo conseguir el modelo

Al abrir la app por primera vez eliges una de dos opciones (solo se hace una vez):

| Opción | Qué hace | Internet |
|---|---|---|
| **Descargar** | Baja un modelo del catálogo (Gemma 3 1B, Llama 3.2 1B, Qwen 2.5 1.5B o 0.5B). Si se corta, continúa donde quedó. | Solo para la descarga |
| **Importar archivo** | Eliges un `.gguf` que ya tengas en el teléfono y la app lo copia. | No |

Después de eso todo funciona sin conexión. Desde el menú ⋮ → *Cambiar modelo* puedes cambiar, agregar o borrar modelos.

### Modelos recomendados para 4 GB de RAM

| Modelo | Tamaño (Q4_K_M) |
|---|---|
| Gemma 3 1B (recomendado) | ~0.8 GB |
| Llama 3.2 1B | ~0.8 GB |
| Qwen 2.5 1.5B | ~1.1 GB |
| Qwen 2.5 0.5B | ~0.4 GB |

Contexto: 4096 tokens. Cierra otras apps mientras chateas para ir más fluido.

## Estructura

```
app/    App en Kotlin + Compose (pantallas, descarga/importación de modelos, historial)
lib/    Motor de inferencia (JNI + llama.cpp), basado en examples/llama.android de llama.cpp
scripts/fetch-llama.sh      Descarga llama.cpp en ./llama.cpp en la versión fijada
.github/workflows/build-apk.yml   Compila el APK en GitHub Actions
```

`duck-gallery.zip` es un archivo anterior del repositorio y no se usa en este proyecto.

## Compilar en tu computador

Necesitas Android Studio (o JDK 17 + Android SDK con NDK `29.0.13113456` y CMake `3.31.6`):

```bash
./scripts/fetch-llama.sh
./gradlew :app:assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

Para usar otra versión de llama.cpp: `LLAMA_CPP_TAG=bXXXXX ./scripts/fetch-llama.sh`
(las versiones nuevas pueden cambiar su API y requerir ajustes en `lib/src/main/cpp/ai_chat.cpp`).

## Sobre la llave de firma

`app/ducklyng.jks` es una llave de uso personal incluida en el repositorio con contraseña pública. Sirve para que cada APK nuevo
se instale encima del anterior sin desinstalar la app. No protege nada sensible; si publicas la app en una tienda, crea tu propia llave.

## Límites conocidos

- Los modelos de 1B son pequeños: charlan bien pero se equivocan más que los asistentes en la nube.
- Al abrir un chat antiguo, el modelo recibe un resumen del final de esa conversación (no recuerda todo el texto).
- Velocidad esperada en 4 GB de RAM: unas pocas palabras por segundo.
