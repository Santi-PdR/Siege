# Eternal Craft — SIEGE

Cliente Forge **1.20.1** para Eternal Craft: SIEGE. Reemplaza y amplía la experiencia de menús de Minecraft con una interfaz táctica propia, Intel, multimedia, fondos operacionales, navegación del servidor y herramientas de diagnóstico.

## Estado actual de desarrollo (base 5.71.0)

Esta rama simplifica navegación y ajustes sin cambiar mundos ni protocolo:

- La portada ofrece Briefing, Despliegue, Biblioteca, opciones nativas de Minecraft, Intel, Atajos y Ajustes. La puerta **Operations** se retiró; su material de referencia vive en Briefing.
- Ajustes ya no expone perfiles/presets de lectura ni métricas de ajuste del perfil. El tipo a búsqueda está siempre activo y no tiene interruptor.
- La ayuda emergente de **F1** y el atajo global para abrir CopyPaste se retiraron. CopyPaste sigue disponible desde **Atajos** en la portada y Ajustes; las teclas asignadas envían mensajes durante la partida.
- La música personal conserva los modos mezcla / solo personal / solo SIEGE. **INSTALAR** explica el tamaño aproximado (~110 MB) y pide confirmación antes de bajar herramientas a `config/siege/tools`; versiones, tamaños y SHA-256 quedan fijados, y las pistas siguen siendo locales al cliente.
- El silencio temporal del menú sigue en **F8**; no se confunde con la ayuda de F1, que ya no existe.

### CopyPasteMod

- Veinte ranuras guardan nombre, mensaje de una línea y tecla; un mensaje que empieza con `/` se envía como comando.
- Las teclas se activan por pulsación nueva, no se repiten al mantenerlas. Los duplicados se resuelven al asignar una tecla.
- La libreta se guarda automáticamente en `config/siege-copypaste.txt`; los mensajes de CopyL se importan sin modificar los archivos de origen.

### Navegación y música personal (histórico)

- La portada conserva geometría adaptable y accesos directos. La tabla de acciones es la única fuente de etiquetas y destinos.
- La biblioteca personal admite enlaces compatibles y archivos locales; sus datos y audio permanecen en el cliente.
- Para instalar las herramientas grandes, la pantalla informa del tamaño aproximado antes de descargar. Los binarios se validan por hash antes de poder ejecutarse.

## Historia: SIEGE 5.63 — Orden de interfaces + música personal

Revisión anterior: ordenó el acceso a las pantallas y sumó música propia por enlace.

### Navegación uniforme

- La portada usa **cinco filas uniformes**: `DESPLIEGUE`, `OPERACIONES`, `INTEL`, `ARCHIVO` (Archivo | Arsenal) y `AJUSTES`.
- Una sola tabla (`SiegeMainMenu`) define posición, ancho, etiqueta, icono y destino; ninguna otra clase reescribe botones después de creados.
- Un único acceso por destino: sin fragmentos de fila, sin duplicados y sin botones que se renombran solos.
- `Ajustes` absorbió el Centro de Comando (Sistema conserva `DIAGNÓSTICO Y RECUPERACIÓN`) y ganó `CONTRASTE AUTOMÁTICO`.
- La guía se presenta como `BIBLIOTECA DE REFERENCIA`; guarda entradas con `B` y filtra los guardados de toda la biblioteca desde la estrella junto a la búsqueda. Los favoritos quedan en la configuración del cliente incluso al restablecer preferencias.

### Música personal (sólo tu cliente)

- `Ajustes → Audio → FUENTE DE MÚSICA`: **mezcla**, **sólo personal** o **sólo integrada**.
- `Ajustes → Audio → MIS MÚSICAS` (también desde la Sala Multimedia): pegás un link de **YouTube / YouTube Music / SoundCloud**, lo descargás y lo escuchás.
- La lista queda en `config/siege/siege-personal-music.txt` y el audio en `config/siege/personal-music/`; nada se envía al servidor.
- En 5.63, la importación por enlace requería `yt-dlp` + `ffmpeg` aportados por el jugador. Desde 5.65 la pantalla ofrece instalarlos en `config/siege/tools`; no se incluyen en el JAR y sólo se descargan tras confirmar.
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

### Ajustes y diagnóstico

- Ajustes se organiza en cinco secciones: **Visuales, Audio, Lectura, Atajos y Sistema**.
- Se retiraron los perfiles/presets visuales y sus porcentajes de ajuste; cada control se edita directamente.
- Sistema conserva acciones de diagnóstico, reparación y opciones nativas de Minecraft, sin una ventana separada de Operations.
- Los indicadores de escena y procedencia se mantienen en las pantallas de visuales; no se duplican como métricas de perfil en encabezados o pies.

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
