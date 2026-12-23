# 🎩🦆 Ducklyng Teclado

Un teclado para Android en español, rápido, bonito y **sin internet**: la app ni siquiera tiene permiso de red, así que lo que
escribes nunca sale de tu teléfono ni se guarda en ningún historial.

## Qué tiene

- Distribución QWERTY en español con **ñ**, tema claro/oscuro automático y teclas redondeadas.
- **Acentos con pulsación larga**: mantén `a`, `e`, `i`, `o`, `u`, `n`, `c`... para elegir á é í ó ú ü ñ ç; mantén `?` para `¿` y `!` para `¡`.
- Números rápidos: mantén una letra de la fila superior para escribir su dígito (`q` → 1, `w` → 2...).
- Mayúscula: un toque = una letra, doble toque = bloqueo; mayúscula automática al empezar frase.
- **Apariencia** en los ajustes: modo automático/oscuro/claro y 8 colores de acento (dorado, azul, verde, menta, rosa, morado, rojo, naranja).
- **Diccionario en español sin internet**: mientras escribes, la barra superior muestra 3 sugerencias (completan la palabra o corrigen una letra, p. ej. «kasa» → «casa»). Aprende las palabras nuevas que escribes (se puede apagar o borrar; nunca en contraseñas, correos ni direcciones web). Lista de palabras basada en [FrequencyWords](https://github.com/hermitdave/FrequencyWords) de Hermit Dave, licencia CC BY-SA 4.0 (`app/src/main/assets/es_words.txt`).
- Páginas de **números y símbolos**, y panel de **emojis** por categorías.
- Barra superior (se desliza si no cabe) con: emojis, historial del portapapeles, **deshacer**, **rehacer**, **seleccionar todo**, **copiar**, **pegar**, **flechas del cursor** (mantenidas se repiten) y ajustes. El panel del portapapeles trae su propia barra (cursor ↑↓←→, deshacer, cortar, copiar, pegar, seleccionar todo, cerrar), tarjetas en dos columnas con **pin** para fijar, y abajo ABC, espacio y borrar. **Mantén pulsado pegar** también abre el historial de lo que copiaste (se guarda solo en el teléfono, lo que copias mientras el teclado está activo; se puede apagar o borrar).
- Borrado que se repite al mantener, doble espacio = punto, vibración y vista previa de tecla (todo se puede apagar).
- Fila inferior con coma, espacio, punto y `?` (mantén `?` para `¿`). Mantén pulsada la barra espaciadora para cambiar de teclado.
- Altura ajustable (baja, normal, alta). Se adapta a campos de número/teléfono y a botones de acción (Buscar, Enviar, Ir...).
- Logo: el pato elegante con sombrero y monóculo.

## Conseguir el APK

Cada vez que se sube un cambio a `main`, GitHub Actions compila el APK solo:

1. Pestaña **Releases** → release `latest` → descarga `Ducklyng-Teclado.apk`, **o**
2. Pestaña **Actions** → última ejecución de *Build APK* → artefacto `Ducklyng-Teclado-apk`.

También puedes lanzarlo a mano en **Actions → Build APK → Run workflow**.

## Instalarlo y activarlo

1. Abre el APK en el teléfono y permite "instalar apps de origen desconocido" si te lo pide. Requiere Android 8 o superior.
2. Abre la app **Ducklyng Teclado**. Ahí hay dos botones:
   - **Abrir ajustes de teclados** → enciende «Ducklyng».
   - **Elegir teclado** → selecciona «Ducklyng».
3. Toca cualquier campo de texto y listo. Hay un cuadro de prueba en la misma pantalla.

## Estructura

```
app/src/main/java/com/ducklyng/keyboard/
  DucklyngIME.kt       Servicio del teclado (escribe en el campo de texto)
  KeyboardView.kt      Teclado dibujado con Canvas (toques, acentos, vista previa)
  Layouts.kt           Distribuciones: letras, símbolos, símbolos 2
  EmojiPanel.kt, EmojiData.kt   Panel de emojis
  ClipboardPanel.kt, ClipHistory.kt   Historial del portapapeles
  SettingsActivity.kt  Pantalla de activación y ajustes
  Prefs.kt, Palette.kt Preferencias, colores y medidas
.github/workflows/build-apk.yml   Compila el APK en GitHub Actions
```

`duck-gallery.zip` es un archivo anterior del repositorio y no se usa en este proyecto.

## Compilar en tu computador

Necesitas Android Studio (o JDK 17 + Android SDK 36):

```bash
./gradlew :app:assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

## Sobre la llave de firma

`app/ducklyng.jks` es una llave de uso personal incluida en el repositorio con contraseña pública. Sirve para que cada APK nuevo
se instale encima del anterior. No protege nada sensible; si publicas la app en una tienda, crea tu propia llave.

## Límites actuales

- Sin predicción de palabras ni autocorrección todavía.
- Solo distribución en español (QWERTY).
