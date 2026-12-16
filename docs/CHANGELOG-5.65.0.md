# SIEGE 5.65.0 — CopyPasteMod legible y música personal sin preparar nada

**Fecha:** 2026-12-11 · **Base:** 5.64.0 · **Tipo:** cliente

Dos deudas de 5.64 quedaban a la vista: la ficha de CopyPasteMod dibujaba textos
encimados y la música personal sólo funcionaba si el jugador ya tenía `yt-dlp` y
`ffmpeg` instalados. 5.65 arregla las dos y limpia el resto del camino.

---

## 1. La ficha, ordenada

Lo que se veía y por qué:

| Antes | Por qué pasaba | Ahora |
|---|---|---|
| `SIEGE // SISTEMA` arriba de CopyPasteMod | la ficha caía en la sección nativa por defecto | sección propia `MIS TEXTOS` / `MY TEXTS` (`CPM`) |
| `ABRIR: ALT GR` encimado con el botón | el encabezado dibujaba el detalle alineado a la derecha sin saber que había un botón ahí | `renderHeaderWithAction` reserva el hueco y recorta título y detalle |
| subtítulo pisando el título | el detalle no tenía ancho máximo | el detalle se recorta a la mitad del ancho y el título se ajusta al resto |
| `sin tecla` en minúscula | etiqueta genérica de la biblioteca | `asignar` / `assign`, y `listening` mientras escucha |
| ranura 05 vacía con `–` | no había fondo de fila | cada fila es una unidad con número, fondo tenue y barra de estado |
| ayuda desbordada en el pie | dos renglones fijos | una sola línea que cambia según lo que estés haciendo |
| `PÁGINA 1/3 · Importado de copyl-messages.json` | detalle interno de la migración | sólo `1/3` a la derecha, y sólo si hay más de una página |
| `*Congelar ejecutor*` sin jerarquía | el texto se dibujaba tal cual | el campo es el mensaje; el formato se ve en el chat de Minecraft |

Decisiones de interacción:

- **Clic** en la tecla: se escucha la próxima. **Supr** la borra, **Esc** cancela,
  **clic derecho** también borra, **botones 4 y 5** se atan como tecla.
- La **tecla de apertura está reservada**: atarla a un mensaje abriría la ficha
  en vez de mandar el texto, así que se avisa y se sigue escuchando.
- Si la tecla ya estaba en otra ranura, el aviso dice cuál: es lo único que el
  jugador no puede deducir mirando la fila.
- Autoguardado a los 600 ms de la última tecla, reintento a los 3 s si falla, y
  guardado forzado al cerrar. No se avisa cuando guardar sale bien.

## 2. Música personal sin preparar nada

Antes: sin `yt-dlp` y `ffmpeg`, pegar un link guardaba el enlace y no bajaba
nada; la pantalla pedía instalarlos a mano.

Ahora hay un botón **INSTALAR** que:

1. dice exactamente qué va a bajar, cuánto ocupa (~110 MB) y dónde queda
   (`config/siege/tools`), y pide confirmación;
2. descarga en un hilo aparte, con progreso en el botón y en el pie;
3. verifica que lo descargado sea un ejecutable de verdad (ELF, Mach-O, PE) o un
   gzip válido antes de guardarlo con su nombre final;
4. le da permisos de ejecución en sistemas POSIX;
5. relee la toolchain al terminar, así el primer link siguiente funciona sin
   reiniciar el juego.

Si el jugador ya tiene las herramientas en el PATH, se usan ésas y no se baja
nada. El jar no incluye ni redistribuye binarios de terceros: los baja el
cliente a la carpeta de configuración del jugador, que puede borrar cuando
quiera.

## 3. Lo demás que se arregló

- **Nombres de archivo atómicos**: `reserveTarget` crea el archivo destino o
  falla; dos imports con el mismo título ya no se pisan (`tema.wav`,
  `tema-2.wav`).
- **Dibujo sin disco**: la lista de música arma un único listado de carpeta por
  cuadro en vez de dos llamadas al sistema por fila y por frame.
- **Abrir carpeta sin procesos colgados**: la salida y el error del explorador
  se descartan explícitamente.
- **Búsqueda sin regex por tecla**: el texto normalizado de cada entrada se
  precalcula; `normalize` hace una sola pasada.
- **Ajustes**: los dos botones que hacían lo mismo para la tecla de apertura
  quedaron en uno.
- **Convertir** un `.wav` que ya era PCM no depende de que ffmpeg produzca algo:
  si la fuente ya es válida, se copia.

## 4. Compatibilidad

- Versión anterior: **5.64.0**. No cambia el formato de
  `config/siege-copypaste.txt` ni el de la lista de música.
- Los atajos, ranuras y límites de 5.64 siguen igual: 20 ranuras, `UNBOUND -1`,
  ratón desde 1000, 256 caracteres por mensaje.
- El instalador sólo se ejecuta si el jugador lo pide con confirmación.
