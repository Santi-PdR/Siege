# SIEGE 5.63.0 — "Ordenar las interfaces" + música personal

**Fecha:** 2026-12-11 · **Base:** 5.62.0 · **Tipo:** cliente (no requiere reinstalar el servidor)

Esta versión hace dos cosas concretas y una transversal:

1. **Ordena el acceso a las interfaces.** El menú de inicio deja de tener fragmentos y
   botones que se reescriben a sí mismos, y pasa a ser **cinco filas uniformes**.
2. **Música personal.** Podés pegar el link de una canción de YouTube o SoundCloud y
   traerla a tu cliente, con un modo de audio seleccionable (mezcla / sólo personal /
   sólo integrada).
3. **Optimización** de los caminos que corren en cada frame.

---

## 1. Menú de inicio: cinco filas uniformes

Antes: la pantalla de título armaba y recortaba botones, y luego dos listeners
(`Siege250MenuEvents`, `SiegeMenuThemeEvents`) volvían a partir filas, renombrar
botones y reemplazar accesos después de creados. Eso producía filas de distinto
ancho, textos que no cerraban y la sensación de "no saber dónde entrar".

Ahora hay **una sola tabla** (`SiegeMainMenu`) que define geometría, etiqueta,
icono y destino. `SiegeTitleScreen` sólo itera esa tabla.

| Fila | Etiqueta | Destino |
|---|---|---|
| 1 | `DESPLIEGUE` | Briefing / despliegue |
| 2 | `OPERACIONES` | Hub de operaciones |
| 3 | `INTEL` | Dossier Intel |
| 4 | `ARCHIVO` (pestañas Archivo\|Arsenal) | Biblioteca de referencia |
| 5 | `AJUSTES` | Ajustes · Salir |

- Un solo acceso por destino: no quedan dos puertas al mismo lugar.
- Las cinco filas comparten alto, ancho y separación; el ancho se adapta
  (138 px mínimo, 176 px compacto, 212 px amplio) y nunca se sale del viewport
  (probado a 320/480/640/960/1280/1920 px de ancho).
- Se eliminaron `splitDeploymentRow`, `splitSettingsRow`,
  `rebuildTitleKnowledgeRow`, `replaceIntelGuideShortcut`,
  `replaceSettingsLoreShortcut` y el borrado del acceso a Diagnóstico.
- `SiegeNavigationCleanupEvents` quedó sólo como defensa: retira el duplicado
  histórico `GUÍA/GUIDE` de Intel y nada más.
- **Ajustes** absorbió el Centro de Comando: la entrada de Sistema es ahora
  única (`DIAGNÓSTICO Y RECUPERACIÓN`) y se sumó **CONTRASTE AUTOMÁTICO**.
- `SiegeGuideScreen` se presenta como **BIBLIOTECA DE REFERENCIA**.

## 2. Música personal por enlace

### Qué hace

- En **Ajustes → Audio** hay **FUENTE DE MÚSICA** (mezcla / sólo personal / sólo
  integrada) y **MIS MÚSICAS · AGREGAR POR ENLACE**.
- La pantalla de música personal permite pegar un link de **YouTube,
  YouTube Music o SoundCloud**, descargarlo, ver el estado de cada pista y
  borrarla. La sala de medios también tiene acceso directo.
- Lo importado vive en **tu** cliente, no en el mod ni en el servidor:
  - lista: `config/siege/siege-personal-music.txt`
  - audio: `config/siege/personal-music/`
- Las pistas se guardan como WAV 44.1 kHz / 16 bit / estéreo y se reproducen con
  el motor PCM del mod (no se falsean como `SoundEvent`).

### Sobre yt-dlp / ffmpeg (importante y honesto)

Igual que el importador experimental de otros mods, **SIEGE no incluye
herramientas de descarga**. Para convertir un link en audio hacen falta
`yt-dlp` y `ffmpeg` instalados y en el `PATH` **suministrados por vos**.

- Si faltan, la pantalla lo dice explícitamente (`yt-dlp + ffmpeg missing` /
  `ffmpeg missing`) y la descarga por enlace queda deshabilitada; el link igual
  se puede guardar.
- Un link **sólo se agrega a la biblioteca cuando el audio real existe en
  disco**. No hay entradas fantasma sonando silencio.
- Con `ffmpeg` presente, las pistas locales que no sean WAV se pueden convertir
  desde la propia lista (clic en la fila).
- **Honestidad de formato:** la carpeta acepta `.wav` y `.ogg`, pero el mezclador
  integrado sólo decodifica PCM WAV. Un `.ogg` en disco se muestra como
  `CONVERTIR` (y no entra a la cola) en lugar de figurar `LISTA` y sonar en
  silencio.
- Si la descarga falla, la fila muestra el motivo y la pista queda en
  `PENDING`/`MISSING_FILE`/`INVALID`, nunca `READY` de mentira.

### Modos de audio

| Modo | Se escucha |
|---|---|
| `MIX` (por defecto) | música integrada + tus pistas |
| `PERSONAL_ONLY` | sólo tus pistas |
| `BUNDLED_ONLY` | sólo la banda sonora integrada |

Los cómics/pistas integradas siguen usando el catálogo de siempre; las personales
entran al mismo motor con crossfades largos (8 s natural, 1,25 s manual).

## 3. Optimización

- `SiegeMenuAudio.audibleEntries()` se memoiza por (modo de audio, revisión de la
  biblioteca, cantidad integrada, reducción de movimiento). Antes se filtraban
  dos listas por frame en cada etiqueta de HUD.
- `SiegeBackgrounds.currentIndex()` cachea el slot de escena: se dejó de repetir
  el cálculo de rotación en cada consulta del renderer.
- La pantalla de música personal no reconstruye `Component`s de hint en cada
  tecla, y su instancia de sonido ya no se auto-detiene en `tick()` (esa carrera
  podía silenciar la pista siguiente).
- La resolución de pistas propias quedó con una sola clave (raíz + revisión) en
  lugar de dos arreglos paralelos.
- `SiegeOperationsIndex.all()` se memoiza por idioma: la búsqueda de Operaciones
  y el hub dejaban de reconstruir el índice completo (y de re-unir cada cadena de
  palabras clave) en cada tecla.
- Ajustes → Audio lista sólo las pistas integradas; tus pistas se administran en
  **Mis músicas**. Un jugador con 64 pistas propias ya no convierte esa pestaña en
  un scroll infinito.
- Se quitó el interruptor duplicado de **Contraste automático** en Sistema: un
  ajuste, un lugar (Accesibilidad).
- Con `graphics = PERFORMANCE` (o movimiento reducido) el motor evita trabajo de
  animación y lo declara en la clave de caché.

## 4. Verificación

Gate nuevo y durable: `tests/test_release_563.py`, encadenado desde 5.61 → 5.62 →
5.63 y ejecutado por `.github/workflows/build.yml`.

Cubre:

- versión `5.63.0` y continuidad de contratos previos;
- cinco filas, un acceso por destino, cero duplicados, sin cirugía post-hoc de
  botones, sin segunda puerta al Centro de Comando;
- los tres modos de audio y la memoización;
- biblioteca personal (cabecera, tope de 64, curado de rutas, adopción de
  huérfanos), parser de links (YouTube / YouTube Music / SoundCloud),
  importador (`yt-dlp`, `ffmpeg`, timeout, lectura de duración WAV);
- motor PCM (`fillPcm`, formato 44.1 k/16/2, `SoundSource.MASTER`);
- CI con `PersonalMusicTest`, `MenuAudioEngineTest`, `NavigationIdentityTest`,
  `OperationsIndexTest` y los stubs compilando contra el cliente real.

Además, dos pruebas ejecutables nuevas: `tests/PersonalMusicTest.java` (biblioteca,
importador, WAV, mezcla) y `tests/MenuAudioEngineTest.java` (catálogo, modos,
bombeo PCM, crossfade, publicador de stream).

## 5. Notas de actualización

- No cambia el formato de mundo ni el protocolo. Es una actualización de cliente.
- Los ajustes existentes se conservan; `musicSource` arranca en `MIX`.
- La primera vez que abras **Mis músicas** todavía no hay pistas: pegá un link (con
  `yt-dlp`+`ffmpeg`) o copiá WAV a `config/siege/personal-music/` y tocá
  **REFRESH** — el mod adopta los archivos sueltos.
