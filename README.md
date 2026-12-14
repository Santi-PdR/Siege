# Eternal Craft — SIEGE

Cliente Forge **1.20.1** para Eternal Craft: SIEGE. Reemplaza y amplía la experiencia de menús de Minecraft con una interfaz táctica propia, Intel, multimedia, fondos operacionales, navegación del servidor y herramientas de diagnóstico.

## SIEGE 5.66 — la música personal se maneja sola

La versión actual en desarrollo es **5.66.0**. La **música personal** gana lo que
faltaba para usarla todos los días: los links se **encolan** (varios seguidos, sin
rebotar), los que fallan se **reintentan** solos y quedan visibles con un botón
para reintentarlos, cada pista se puede **escuchar antes** de dejarla en la
rotación, y **F8** silencia el menú por 90 segundos sin perder la selección.

Sigue vigente lo de 5.65: la ficha de **CopyPasteMod** con cabecera propia y sin
textos encimados, y la instalación automática de `yt-dlp`/`ffmpeg` en
`config/siege/tools` cuando el equipo no las tiene.

### CopyPasteMod (portado de CopyL)

- **Veinte ranuras**: nombre corto, mensaje de una línea y tecla. Un mensaje que empieza con `/` sale como comando.
- **Cualquier tecla vale**: letras, números, teclado numérico, flechas, F1–F12 y los **botones laterales del ratón**.
- La ficha se abre con **AltGr** y también se puede reasignar en **Opciones → Controles → SIEGE** (o desde Ajustes), siempre con el mismo valor en los dos lados.
- Reglas heredadas del original: la tecla de apertura queda reservada, una tecla pertenece a una sola ranura y una tecla sostenida envía una sola vez.
- Vive en `config/siege-copypaste.txt`. Si tenías **CopyL**, sus mensajes se importan una sola vez y sus archivos **nunca** se modifican.
- Se abre desde la portada (**ATAJOS**) y desde **Ajustes → ATAJOS**.

### Navegación (5.63)

- La portada usa **seis filas uniformes** (5.64 sumó ATAJOS) y sigue entrando en ventanas de 240 px.

## SIEGE 5.63 — Orden de interfaces + música personal

Revisión anterior: ordenó el acceso a las pantallas y sumó música propia por enlace.

### Navegación uniforme

- La portada usa **cinco filas uniformes**: `DESPLIEGUE`, `OPERACIONES`, `INTEL`, `ARCHIVO` (Archivo | Arsenal) y `AJUSTES`.
- Una sola tabla (`SiegeMainMenu`) define posición, ancho, etiqueta, icono y destino; ninguna otra clase reescribe botones después de creados.
- Un único acceso por destino: sin fragmentos de fila, sin duplicados y sin botones que se renombran solos.
- `Ajustes` absorbió el Centro de Comando (Sistema conserva `DIAGNÓSTICO Y RECUPERACIÓN`) y ganó `CONTRASTE AUTOMÁTICO`.
- La guía se presenta como `BIBLIOTECA DE REFERENCIA`.

### Música personal (sólo tu cliente)

- `Ajustes → Audio → FUENTE DE MÚSICA`: **mezcla**, **sólo personal** o **sólo integrada**.
- `Ajustes → Audio → MIS MÚSICAS` (también desde la Sala Multimedia): pegás un link de **YouTube / YouTube Music / SoundCloud**, lo descargás y lo escuchás.
- La lista queda en `config/siege/siege-personal-music.txt` y el audio en `config/siege/personal-music/`; nada se envía al servidor.
- La importación por enlace usa **`yt-dlp` + `ffmpeg` que aporta el jugador** (no se incluyen). Si faltan, la pantalla lo explica y la descarga queda deshabilitada; una pista sólo entra a la lista cuando el audio existe de verdad.
- Con `ffmpeg` instalado, las pistas locales se pueden convertir a WAV desde la propia lista.
- La carpeta acepta `.wav` y `.ogg`, pero el mezclador sólo reproduce PCM WAV: un `.ogg` se marca `CONVERTIR` en vez de figurar como listo.

### Optimización

- La lista audible del motor de audio se memoiza por modo y revisión de biblioteca (antes se recalculaba en cada frame).
- El índice de escena de fondo se cachea por slot de rotación.
- La pantalla de música personal no reasigna etiquetas en cada tecla y ya no compite con el motor por detener su propia instancia.

### Continuidad

- Sin cambios de mundo ni de protocolo: actualización de cliente.
- Se mantiene todo lo de 5.62: rotación destacada justa, procedencia de fondos, Intel y Sala Multimedia.


### Presentación y fondos

- 21 fondos normales auditados, incluyendo seis escenas oficiales de Dummies vs Noobs a su resolución nativa `768×432` y tres tratamientos SIEGE construidos sobre fuentes verificadas.
- Cada fondo tiene procedencia explícita: **DVN OFICIAL**, **TRATAMIENTO SIEGE** o **ARCHIVO SIEGE**.
- La Galería, la Sala Multimedia y el estado del cliente leen esa procedencia desde el mismo catálogo; no la deducen por el nombre del archivo.
- Rotación automática sin depender de un orden fijo repetitivo.
- Las escenas destacadas son inserciones: no consumen ni saltean posiciones de la bolsa normal. Todos los fondos estándar aparecen antes de repetir una bolsa completa.
- La interfaz puede mostrar la escena actual, la próxima escena y el tiempo restante de la rotación.
- Duración de escena configurable entre **12 y 60 segundos**.
- Crossfade configurable entre **0 y 10 segundos**.
- Movimiento cinematográfico configurable entre **0 y 100%**, con overscan seguro y sin deformar la imagen.
- `Reduced Motion`, `Reduce Flashes` y `Performance` tienen prioridad y pueden anular el movimiento visual.
- La galería permite navegar, fijar una escena, reactivar la rotación, deshacer la última selección y usar vista limpia.
- El modo Contraste de la galería usa la misma oscuridad efectiva del menú, incluyendo sesgo por escena y Auto/High Contrast.

### Portada

- Título centrado `ETERNAL CRAFT / SIEGE` usando la tipografía de Minecraft.
- Interferencia opcional cuyo slider de intensidad controla realmente frecuencia, duración, desplazamiento y visibilidad del efecto.
- Columna de navegación compacta a la izquierda.
- Intel de portada limitado a Unidades y Avanzados cuando el espacio lo permite.
- `Ctrl+S` conserva el acceso oculto a Singleplayer; no se agregan atajos nuevos sin una necesidad explícita.
- El aviso `REC` aparece únicamente durante el aviso inicial de una pista y junto a su nombre.

### Intel y conocimiento

- Expedientes navegables para Unidades, Avanzados, Tanques, Bosses, Élites y Super Units.
- Búsqueda, lectura, visor de imágenes y navegación anterior/siguiente.
- Atlas, progresión, razas y guía operativa separados de los dossiers de combate.
- La capa de conocimiento actual cubre el frente de 2044, El Núcleo, Stronghold 5-5, facciones, clases de amenaza y la diferencia entre Gates, Rifts y Agreements.
- Los campos desconocidos permanecen explícitamente desconocidos: el cliente no rellena capacidades o estadísticas sin información confirmada.
- Los controles Intel retirados en revisiones anteriores no se recuperan accidentalmente mediante actualizaciones nuevas.

### Third Justice

Las capturas de Third Justice se restauran desde fuentes canónicas **full-color** y el reel completo se reconstruye durante el build. CI rechaza imágenes posterizadas/de pocos colores y protege el video completo de **313 frames / ~31.33 s**.

### Audio y Sala Multimedia

La playlist normal utiliza únicamente archivos que existen realmente dentro del build. No se crean entradas silenciosas para una canción ausente.

Pistas actualmente obligatorias del pipeline:

1. `Tale of a Cruel World`
2. `Darkest of Days`
3. `Kaptain Music Box`
4. `Heaven's Hell-Sent Gift`
5. `Arc - Enemy · Potoe`

Dos incorporaciones fueron aprobadas para 5.60:

- `A Stranger I Remain (Maniac Agenda Mix)`
- `Receive You The Hyperactive`

Son slots **opcionales**: sólo aparecen como pistas jugables cuando el build contiene un master preparado legítimamente. El repositorio y CI no descargan ni ripean esas bandas sonoras comerciales.

La Sala Multimedia ofrece anterior, reiniciar, siguiente, aleatorio sin repetir / pista fijada, progreso y reloj real de reproducción. Los presets Stronghold, Núcleo y Tesla cambian sólo la escena; no fuerzan música.

Desde 5.61 la parte visual de la Sala Multimedia también enseña la procedencia de la escena activa y la siguiente escena de la rotación. La pestaña de fondos ya no se etiqueta únicamente como DVN porque contiene material DVN y SIEGE.

Las pistas sintéticas experimentales `Black Signal`, `Silent Carrier` y `Tesla Breach` fueron retiradas y sus generadores ya no forman parte del proyecto.

### Centro de Comando y configuración

- Perfiles completos para distintos objetivos visuales y de rendimiento.
- Estado real de música, modo aleatorio/fijado y número de pistas disponibles.
- Estado de fondo, procedencia, escena actual, próxima escena, tiempos y movimiento efectivo.
- Diagnóstico y recuperación de preferencias del cliente.
- Configuración dividida en Apariencia, Movimiento, Audio, Intel, Accesibilidad, Fondos y Sistema.
- Los encabezados muestran la versión real instalada en vez de números escritos a mano.
- El Centro de Operaciones conserva la búsqueda al cambiar de área, reconstruir la interfaz o volver desde un dossier/ficha dentro de la misma sesión.

## Principios de medios

SIEGE conserva algunas reglas de calidad que el build comprueba automáticamente:

- no inventar detalle mediante fake-HD;
- no introducir fondos normales desde fuentes no verificadas;
- distinguir explícitamente una captura oficial DVN de un tratamiento visual SIEGE;
- `Tempest Jutcherson` permanece aislado como easter egg y no entra en la rotación normal;
- Third Justice debe permanecer full-color y completo;
- ninguna pista nueva se trata como instalada si el archivo preparado no existe;
- la información de gameplay no se inventa para completar expedientes.

## Instalación — Fedora KDE / SKLauncher

Con Minecraft cerrado, desde Konsole:

```bash
bash <(gh api repos/Santi-PdR/Siege/contents/scripts/install-latest.sh --jq .content | base64 -d)
```

El instalador usa el JAR validado y publicado desde `main`, verifica la descarga y reemplaza versiones anteriores dentro de la instancia configurada. El entorno de uso actual es Forge 1.20.1 / Java 17.

### Build de una rama, sin publicar

Para una versión ya publicada no hace falta: la release trae el jar validado.
Este atajo sirve mientras una tanda está en curso.

Mientras una versión está en curso no existe release: el único binario es el artefacto de la última ejecución verde. Este comando lo baja, comprueba que sea el mod SIEGE y lo guarda con su nombre canónico:

```bash
bash scripts/fetch-branch-jar.sh arena/20949bf6-siege ~/Descargas
```

Se niega a bajar nada si la última compilación de esa rama no terminó en verde, e informa versión, commit y SHA-256 del archivo resultante.

## Build y validación

GitHub Actions es el entorno autoritativo de build. El workflow prepara los recursos, audita fondos, reconstruye medios derivados, valida audio Ogg Vorbis, ejecuta contratos de regresión y finalmente compila el mod Forge.

Un PR no se considera listo sólo porque el código compile: también deben pasar las protecciones de Intel, navegación, fondos, Third Justice, audio y recursos GUI.

## Documentación actual

- [Cambios de SIEGE 5.71](docs/CHANGELOG-5.71.0.md)
- [Cambios de SIEGE 5.70](docs/CHANGELOG-5.70.0.md)
- [Cambios de SIEGE 5.68](docs/CHANGELOG-5.68.0.md)
- [Cambios de SIEGE 5.67](docs/CHANGELOG-5.67.0.md)
- [Cambios de SIEGE 5.66](docs/CHANGELOG-5.66.0.md)
- [Cambios de SIEGE 5.65](docs/CHANGELOG-5.65.0.md)
- [Cambios de SIEGE 5.64](docs/CHANGELOG-5.64.0.md)
- [Cambios de SIEGE 5.63](docs/CHANGELOG-5.63.0.md)
- [Cambios de SIEGE 5.62](docs/CHANGELOG-5.62.0.md)
- [Cambios de SIEGE 5.61](docs/CHANGELOG-5.61.0.md)
- [Cambios de SIEGE 5.60](docs/CHANGELOG-5.60.0.md)
- [Política/candidatos musicales de 5.60](docs/MUSIC-CANDIDATES-5.60.md)
- [Reconstrucción y restricciones históricas](docs/RECONSTRUCTION.md)

Los changelogs anteriores permanecen en `docs/` como historial. El README describe el comportamiento actual y no pretende repetir todas las funciones transitorias de versiones antiguas.
