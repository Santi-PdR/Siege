# SIEGE 5.64.0 — CopyPasteMod

**Fecha:** 2026-12-11 · **Base:** 5.63.0 · **Tipo:** cliente

Porta a SIEGE el sistema de **CopyL** tal como lo implementa GripeVerde: veinte
textos guardados, cada uno atado a **cualquier tecla**, y al apretarla el mensaje
sale al chat. La ficha se abre con **AltGr**, también configurable desde
**Controles**.

---

## 1. Qué es

El sistema no es un portapapeles de Minecraft: es una **biblioteca de mensajes
rápidos**. Cada ranura guarda:

| Campo | Qué es | Límite |
|---|---|---|
| Nombre | cómo la llamás en la ficha | 24 caracteres |
| Mensaje | el texto que se envía | 256 caracteres, una sola línea |
| Tecla | la que dispara el envío | cualquier tecla o botón del ratón |

- Si el mensaje empieza con `/` sale como **comando**; si no, como **chat**.
- Nada se envía mientras hay una pantalla abierta: los mensajes salen **en
  partida**, con el HUD limpio. La ficha sirve para escribir y para atar teclas.
- Al enviar aparece un aviso breve (`ENVIADO · nombre`) en la acción de barra.

## 2. Cualquier tecla

Acepta de forma explícita:

- letras y números de la fila normal,
- teclado numérico (`NUM 1` … `NUM 9`, con nombre propio para no confundirlo con
  el `1` de arriba),
- teclas de función, flechas, RePág/AvPág, Inicio/Fin, Supr, etc.,
- **botones laterales del ratón** (4 y 5), que es donde queda la mano cuando ya
  estás jugando.

Reglas que se conservan del original porque evitan mensajes duplicados:

- **La tecla de apertura está reservada**: no puede atarse a un mensaje, o querer
  enviar abriría la ficha.
- **Una tecla pertenece a una sola ranura.** Atarla a otra la libera de la
  anterior y la ficha avisa (`Tecla movida desde otra ranura`).
- **Los modificadores sueltos no cuentan** como atajo: apretar Shift o AltGr ya
  forma parte de cualquier combinación.
- **Una tecla sostenida envía una sola vez.** El estado anterior de cada tecla se
  guarda, así el dedo apoyado no manda el mismo texto treinta veces por segundo.

## 3. Cómo se abre

Tres caminos, todos al mismo lugar:

1. **AltGr** en partida o en el menú de título (Alt derecho de fábrica).
2. **Opciones → Controles → SIEGE → “Abrir CopyPasteMod”**: la entrada estándar
   de Minecraft, así que se puede cambiar como cualquier otra tecla y se ve en
   Controles.
3. **Menú de SIEGE → ATAJOS**, y **Ajustes → ATAJOS**.

La tecla de apertura se puede editar desde la propia ficha
(`ABRIR: ALT GR · CAMBIAR`) o desde Ajustes; los dos caminos escriben **el mismo
valor**, en Controles y en el modelo, así nunca quedan desincronizados.

## 4. Dónde vive

- Archivo propio: `config/siege-copypaste.txt` (una línea por ranura, texto
  codificado para que acentos y tuberías no rompan el formato).
- **Importación desde CopyL, una sola vez:** si existe `config/copyl-messages.json`
  se copian nombres, mensajes y teclas, y de `copyl.json` / `lclient.json` se toma
  la tecla de apertura. **Nunca se escribe ni se borra nada de CopyL**, y una vez
  creada la copia propia el mod ya no necesita a CopyL instalado.
- Si no hay nada de CopyL ni archivo propio, la lista arranca **vacía**: no se
  inventan mensajes.
- Guardado atómico y autoguardado (medio segundo después de la última tecla, y al
  cerrar la ficha).

## 5. Integración con el menú de SIEGE

- Nueva fila **ATAJOS** en la portada (sexta), con su propio acceso.
- Nueva sección **ATAJOS** en Ajustes: abrir la ficha, interruptor
  **ATAJOS EN PARTIDA** y cambio de la tecla de apertura sin salir.
- La ficha usa el lenguaje visual existente (`SiegeTheme`, `SiegeScreenChrome`,
  fondo de SIEGE, `SiegeButton`), no un panel aparte.
- Con seis filas, el bloque del menú se recolocó para seguir entrando en una
  ventana de 240 px de alto.

## 6. Verificación

- **`tests/CopyPasteModTest.java`** (ejecutable, compile-and-run en CI): valores
  por defecto, límites de texto y emojis, colisiones de teclas, reserva de la
  tecla de apertura, botones del ratón, ida y vuelta del archivo, import desde
  CopyL sin tocar sus archivos, envío real de chat y comandos, recorte a 256,
  pestillo anti repetición y registro en Controles.
- **`tests/test_release_564.py`**: gate durable encadenado desde 5.63.
- Traducciones: `key.siege.copypaste.open`, `key.categories.siege` y las cadenas
  de la sección existen en los **14** archivos de idioma.

## 7. Correcciones detectadas al preparar el CI

- **AltGr es 346, no 345.** 345 es *Control derecho* en GLFW: la ficha se habría
  abierto con Ctrl derecho. Se corrigió el código por defecto y la etiqueta.
- **El lector de teclas ya no conoce pantallas.** Se separó en
  `SiegeKeyCapture` (quién escucha la próxima tecla) y un `ScreenOpener`
  registrado desde `SiegeClientWiring`. Así el modelo, el lector y la lógica se
  compilan y prueban **sin arrastrar medio cliente**, y el CI puede ejecutar
  `CopyPasteModTest` de verdad.
- **Dos temas distintos de YouTube eran el mismo tema.** El identificador de un
  enlace descartaba toda la consulta, y en YouTube el video vive en `v=`: el
  segundo link se rechazaba como duplicado. Ahora la identidad conserva el
  identificador del tema y sigue ignorando `list`, `t`, `si` y demás adornos.
- **Un archivo con mayúsculas no se encontraba.** La biblioteca guarda los
  nombres en minúsculas y en Linux `Existing.ogg` y `existing.ogg` son archivos
  distintos. Ahora se resuelve también sin distinguir mayúsculas, siempre dentro
  de la carpeta personal.
- **La música propia se habría escuchado en silencio.** El `SoundInstance` que
  alimentaba PCM no sirve en 1.20.1: el motor de sonido resuelve el stream por
  la **ruta del recurso** y nunca le pide bytes a la instancia. Se reemplazó por
  un canal OpenAL del propio juego (`SiegePcmSink`): mismo dispositivo, mismas
  librerías, y el mezclador de SIEGE llena los buffers. Si el canal no está
  disponible, el motor lo dice en vez de fingir que suena.
- `TickableSoundInstance.isStopped()` faltaba y `getVolume()`/`getPitch()` se
  habían escrito como `SampledFloat`: en esta versión devuelven `float` (el
  `SampledFloat` está en el constructor de `Sound`). El build real ya compila.
- `FMLClientSetupEvent` vive en `fml.event.lifecycle`.
- El paso de CI se separó en dos conjuntos honestos: **núcleo** (sin pantallas)
  y **navegación** (modelo, geometría y botón). Las pantallas las compila el
  build real de Forge, donde existen todas las clases de Minecraft.

## 8. Notas

- Es una actualización de cliente; no cambia mundo ni protocolo.
- El envío usa el chat normal, así que las reglas del servidor (longitud, spam,
  comandos permitidos) se aplican igual que si lo escribieras a mano.
- `config/siege-copypaste.txt` es el archivo a copiar si querés llevar tus
  mensajes a otra instalación.

## 9. Estado de verificación

`Build Forge mod` en GitHub Actions: **verde** (compilación de los motores sin
pantallas, contratos 5.40–5.64, recursos de audio/GUI y `gradle build` real con
Forge 1.20.1). Mientras se estabilizaba, el paso de compilación y el build real
publican el error completo como anotación del check: los logs de los jobs no se
pueden descargar, las anotaciones sí.
