# SIEGE · documentación completa

Estado del mod al **23 de diciembre de 2026**, versión **5.77.24**.

Este documento reúne, en un solo lugar, qué es el modmenu, qué hace cada pantalla, cómo se arma la
escala de rarezas, qué cambió en la serie 5.77, cómo se compila y publica, qué se comprueba
automáticamente y qué queda pendiente. Las notas de cada versión están en
`docs/NOTAS-PUBLICACION-<version>.md` y su resumen en `docs/RESUMEN-SERIE-5.77.md`.

---

## 1. Qué es

SIEGE es un **modmenu de cliente** para el servidor SIEGE: una capa de consulta que se abre sobre el
menú de Minecraft y reúne, en pantallas propias, lo que el jugador necesita saber antes de entrar y
mientras juega. No cambia el juego ni el servidor: **dibuja todo con su propio código**, sin usar las
texturas de interfaz de Minecraft, y reproduce sus propios sonidos de interacción.

Consecuencia de diseño: el mod habla **un solo idioma visual y sonoro** en cualquier escala de
interfaz, y puede decir la verdad sobre lo que no sabe (un dato ausente se muestra como ausente, no
se rellena con un valor inventado).

## 2. JAR publicado

| | |
|---|---|
| Archivo | `siege-menu-5.77.24.jar` |
| Tamaño | 56 838 556 bytes |
| SHA-256 | `3e80648e12b6a97e017e0e8a280ac954b24509cf01fa43c3cc6342316a110012` |
| Compilación | run [53051844085](https://github.com/Santi-PdR/Siege/actions/runs/53051844085) |
| Etiqueta | `v5.77.24` |

Cada release se adjunta sólo después de que la compilación de Forge y la auditoría del JAR hayan
pasado en el mismo trabajo. El README fija tamaño, hash, número de run y commit de cada entrega.

## 3. Cómo está organizado el código

`src/main/java/uy/santipdr/siege/client/` contiene 125 clases. Se agrupan así:

**Navegación y armazón**
`SiegeTitleScreen` (portada), `SiegeNavigationModel`, `SiegeScreenRouter`, `SiegeScreenChrome`,
`SiegeVanillaChrome`, `SiegeMainMenu`, `SiegeCommandStrip`, `SiegeStatusLine`, `SiegeBackgrounds`.

**Pintura y tipografía**
`SiegeTheme` (paleta), `SiegePaper` (hojas, filetes, epígrafes), `SiegePlate`, `SiegeSheet`,
`SiegeButton`, `SiegeSlider`, `SiegeTextFit`, `SiegeTextures`, `SiegeScreenChrome`.

**Despliegue y multijugador**
`SiegeMultiplayerScreen`, `SiegeDeploymentStatus` (estados y etiquetas en palabras),
`SiegeMultiplayerLayout`.

**Guía, manual y conocimiento**
`SiegeGuideScreen`, `SiegeGuideData`, `SiegeGuideSupplemental`, `SiegeGuideLayout`,
`SiegeGuideImageScreen`, `SiegeArchiveScreen`, `SiegeArchiveData`, `SiegeArticleArt`,
`SiegeKnowledgeScreen`, `SiegeKnowledgeData`, `SiegeKnowledgeRegistry`, `SiegeKnowledgeCorpus50`,
`SiegeKnowledgeExpansion40`, `SiegeKnowledgeExpansion50`, `SiegeKnowledgeFileScreen`,
`SiegeKnowledgePlayer510`, `SiegeKnowledgePlayer540`, `SiegeOperationsIndex`, `SiegeAtlasIndex`,
`SiegeReadingTrail`, `SiegeQueryDoors`, `SiegeTypeAhead`.

**Atlas de razas**
`SiegeRaceAtlasScreen`, `SiegeRaceAtlasData` (razas y escala de rarezas), `SiegeRaceVariantsScreen`,
`SiegeRaceSeal`, `SiegeAtlasScreen`.

**Biblioteca multimedia**
`SiegeMediaRoomScreen`, `SiegeMediaReferenceData`, `SiegeMediaPresets`, `SiegeMusic`, `SiegeMusicLink`,
`SiegeAudioHealth`, `SiegeAudioImporter`, `SiegeAudioProbe`, `SiegeAudioToolchain`,
`SiegeBundledTrackSource`, `SiegeTrackSound`, `SiegeSoundTrackSource`, `SiegeWavDecoder`,
`SiegePcmSink`, `SiegePcmStream`, `SiegePcmMixer`, `SiegeImportQueue`, `SiegePreviewClock`,
`SiegeMenuAudio`.

**Música y textos propios del jugador**
`SiegePersonalLibrary`, `SiegePersonalMusic`, `SiegePersonalTrack`, `SiegePersonalPaths`,
`SiegePersonalTrackSource`, `SiegePersonalMusicScreen`, `SiegeCopyPasteScreen`, `SiegeCopyPaste`,
`SiegeCopyPasteLibrary`, `SiegeCopyPasteKeys`, `SiegeCopyPasteHotkeys`, `SiegeCopyPasteSetup`,
`SiegeCopyPasteTrigger`.

**Diagnóstico y estado**
`SiegeDiagnosticsScreen`, `SiegeDiagnosticReport`, `SiegeRuntimeStatus`, `SiegeAudioHealth`,
`SiegeFaults`, `SiegeThreatBoardScreen`, `SiegeThreatScale`, `AgreementReport`.

**Ajustes y preferencias**
`SiegeSettingsScreen`, `SiegeSettingsLayout`, `SiegeSettingsScroll`, `SiegeConfig`, `SiegeMenuPolicy`,
`SiegeListKeys`, `SiegeKeyCapture`, `SiegeUiLayout`, `SiegeUiSounds`, `SiegeUiText`,
`SiegeControlLayout`, `SiegeField`, `SiegeDocument`.

**Progresión, escenas y datos de apoyo**
`SiegeProgressionData`, `SiegeProgressionMapScreen`, `SiegeSceneCatalog`, `SiegeSceneSchedule`,
`SiegeSceneScreen`, `SiegePortraits`, `IntelScreenV3`, `IntelCatalog`, `IntelCurrentData`,
`IntelEntry`, `IntelPresentation`, `IntelPortraitScreen`, `IntelSearch`, `SiegeIntelLayout`,
`SiegeGalleryLayout`, `SiegeImageViewport`, `SiegeRouteHistory`, `SiegeEasterEggVault`,
`Siege250MenuEvents`, `SiegeMenuThemeEvents`, `SiegeBriefingScreen`, `SiegeCommandNetwork`,
`SiegeClientEvents`.

## 4. Pantallas y qué resuelven

- **Portada.** Título con su referencia y una única acción principal: el despliegue, con su destino y
  su estado a la vista.
- **Despliegue.** Elegir destino y saber, antes de entrar, si está abierto, cerrado o caído; la
  latencia; si declara otra versión; y desde cuándo se sabe algo de él.
- **Guía.** Secciones temáticas con búsqueda tolerante, índice de apartados, copias de imagen,
  favoritos y lectura por páginas.
- **Manual.** Documento extenso con epígrafes, tablas de nivel y recordatorio de la última sección
  abierta.
- **Atlas de razas.** Ficha por raza con su rareza, su puesto en la escala y su grupo.
- **Sala multimedia.** Biblioteca de pistas con enlaces (yt-dlp y SoundCloud), cola visible,
  previsualización de volumen y quince tooltips explicativos.
- **Diagnóstico.** Parte con recuentos por severidad, hallazgo elegido y su estado, impacto y
  recomendación; se copia como informe y lleva la hora en que se armó.
- **Ajustes.** Preferencias del menú, incluido papel oscuro, alto contraste y volumen.

## 5. Estados del servidor, en palabras

`SiegeDeploymentStatus` traduce el ping a frases sin jerga:

| Situación | Etiqueta |
|---|---|
| Contestando | `ABIERTO · 34 ms` |
| Contestando con otro protocolo | `ABIERTO · 34 ms · OTRA VERSIÓN` |
| Sin respuesta | `SIN RESPUESTA · CERRADO O CAÍDO` |
| Marcado como apagado | `CERRADO` |
| Ping en curso | `CONSULTANDO…` |

Y sobre el registro de «visto», la ficha no afirma de más:

- `VISTO AHORA` mientras contesta.
- `VISTO hace 3 h` si no contesta pero hay historial.
- `VISTO —` mientras la consulta no respondió.
- `SIN REGISTRO PREVIO` sólo si respondió y nunca se lo había visto.

El registro se guarda por dirección (las doce últimas) y sobrevive a cerrar el juego.

## 6. Escala de rarezas (veintidós puestos)

Tabla vigente del servidor. Los once primeros son visibles; del 12 al 21 son ocultos; el 22 es
emblema. La ficha muestra el nombre, el puesto y el grupo.

| Puesto | Nombre | Grupo | Color |
|---|---|---|---|
| 1 | Común | Visible | `#4FC3F7` |
| 2 | No común | Visible | `#F57C00` |
| 3 | Raro | Visible | `#FFD400` |
| 4 | Ultra-raro | Visible | `#E53935` |
| 5 | Épico | Visible | `#9C4DFF` |
| 6 | Legendario | Visible | `#FFC93C` |
| 7 | Obsidian | Visible | `#6B7280` |
| 8 | Mítico | Visible | `#C62828` |
| 9 | GOOLY | Visible | `#F2C6D4` |
| 10 | ETERNAL | Visible | `#FF8A00` |
| 11 | FAKLED | Visible | `#7FE3D4` |
| 12 | Galaxy | Oculto | `#C79A4E` |
| 13 | Exotic | Oculto | `#E040FB` |
| 14 | Secret | Oculto | `#D5D8DC` |
| 15 | ECLIPSED | Oculto | `#E8C34A` |
| 16 | Heirloom | Oculto | `#D4A63C` |
| 17 | FROSTVEIL | Oculto | `#9FD8F5` |
| 18 | SOLEMNED | Oculto | `#E6E6EF` |
| 19 | SPADES | Oculto | `#D14A5E` |
| 20 | CHROMATIC | Oculto | `#59C8F0` |
| 21 | SOVEREIGN | Oculto | `#8E7BEF` |
| 22 | Badge | Emblema | `#7CDB4A` |

Nombres internos en código: `GODLY` = GOOLY, `FABLED` = FAKLED, `OBSAINAN` = Obsidian,
`BADGE` = Emblema. `HIDDEN` y `UNKNOWN` existen sin puesto y no entran en la escala.

La pantalla no lleva el número escrito: lee el tamaño de la escala, así que una tabla nueva se
integra cambiando sólo el dato.

## 7. Serie 5.77, versión por versión

| Versión | Cambio |
|---|---|
| 5.77.0 | Cierre de contratos: pie de cada hoja, ayuda de teclas, diagnóstico con hora del último fallo. |
| 5.77.1 | Corrección de la ronda de pruebas. |
| 5.77.2 | Multijugador con estados en palabras y sin el aviso de mods distintos. |
| 5.77.3 | Escala de quince rarezas en orden de puesto, con prueba que la fija. |
| 5.77.4 | El puesto se lee en la lista: `5 · ÉPICO`. |
| 5.77.5 | «Visto hace X» por servidor, guardado y persistente. |
| 5.77.6 | `ABIERTO · 34 ms · OTRA VERSIÓN`, sin bloquear. |
| 5.77.7 | El aviso de búsqueda aproximada dura lo que la búsqueda. |
| 5.77.8 | Fuera dos métodos privados sin llamadas. |
| 5.77.9 | La guía se reabre en su última sección. |
| 5.77.10 | El manual también recuerda su sección. |
| 5.77.11 | El canto de color de la hoja se desvanece en el papel. |
| 5.77.12 | La búsqueda avisa en qué sección sí está lo que no encuentra. |
| 5.77.13 | Nueve colores copiados a mano pasan a nombrar al tema. |
| 5.77.14 | El parte del diagnóstico lleva su hora. |
| 5.77.15 | La verificación detecta campos repetidos en un mismo tipo. |
| 5.77.16 | Los apartados de la ficha usan el epígrafe del manual. |
| 5.77.17 | Intro salta a la sección que sí tiene resultados, conservando la consulta. |
| 5.77.18 | Intro suelta el buscador para que las flechas recorran la ficha. |
| 5.77.19 | El aviso de sección consulta las dos fuentes de la guía. |
| 5.77.20 | El aviso de sección dura lo que la consulta. |
| 5.77.21 | «VISTO AHORA» en vez de contradecir al estado. |
| 5.77.22 | «VISTO —» mientras el ping está en curso. |
| 5.77.23 | La escala sube a veintidós puestos con los siete ocultos nuevos. |
| 5.77.24 | La rareza dice si es visible, oculta o emblema. |

## 8. Cómo se comprueba

Antes de cada publicación, en local:

```bash
pip install -q --break-system-packages tree_sitter tree_sitter_java pillow
python3 tests/java_syntax.py        # sintaxis de los 126 archivos
python3 tests/test_java_symbols.py  # cada símbolo propio usado está declarado
for f in tests/test_*.py; do python3 "$f" || echo "FALLA $f"; done
```

`tests/java_symbols.py` no compila: resuelve los símbolos propios del proyecto y ahora también
detecta un campo declarado dos veces en el mismo tipo, con archivo y línea
(`tests/test_duplicate_fields.py` fija ese comportamiento, incluido el caso que debe fallar).

Lo único que **no** se puede verificar en local es el audio: `tests/test_release_577.py` exige los
OGG maestros y falla sin ellos. No es una regresión, y el CI sí los tiene.

En cada publicación, el CI ejecuta además la compilación completa de Forge y la auditoría del JAR
(`scripts/audit-built-jar.py`) en el mismo trabajo que adjunta el archivo al release.

## 9. Cómo se publica

1. Subir la versión en `build.gradle`, `.github/workflows/build.yml`, `README.md`, `docs/` y tests.
2. Crear `docs/CHANGELOG-<version>.md` (debe contener la cadena «en desarrollo») y
   `docs/NOTAS-PUBLICACION-<version>.md`. Sin el segundo, el paso «Create the official release»
   falla aunque el build esté verde.
3. Batería local.
4. Commit y push a la rama de trabajo.
5. Lanzar el trabajo:

```bash
gh workflow run build.yml --ref <rama> -f publish_release=true \
  -f release_tag=v5.77.N -f release_name="SIEGE 5.77.N"
gh run watch <id> --interval 25 --exit-status
```

6. Mover la etiqueta al commit verificado y fijar en el README tamaño, hash, run y commit.

## 10. Decisiones que sostienen el mod

- **No inventar datos.** Si un valor no está en las fuentes, se muestra como ausente.
- **Estados honestos.** El despliegue dice lo que sabe y no más: cuatro etiquetas de «visto» según
  lo que la consulta haya respondido.
- **Sin voz de jugador.** Los textos describen el estado del servidor; no hablan en primera persona.
- **Un cambio por entrega, verificado.** Preferir tandas chicas y comprobadas antes que ediciones
  amplias: dos ediciones grandes rompieron la compilación en la serie.
- **Los contratos históricos se respetan.** Si una prueba debe adaptarse, se adapta dejando escrito
  por qué (precedentes: la escala de rarezas de 10 a 15 y a 22, y la firma del bloque de la ficha en
  la 5.77.16).

## 11. Pendientes, con su motivo

1. **Rareza por ítem.** El código no guarda qué ítem ocupa qué puesto de la escala. Falta la lista.
2. **Tipo de ítem en la ficha** (arma, consumible, material). El dato no existe en las fuentes; los
   textos describen función y obtención, no clase.
3. **Orden de la lista de servidores por «el último que respondió».** El dato ya se guarda
   (`SiegeConfig.serverSeenAt`), pero la lista es el widget de Minecraft: reordenarla exige
   reemplazarlo entero.
4. **Cosmético menor.** El registro de «visto» se anota al dibujar la ficha, con guarda de un minuto
   para no escribir el disco en cada cuadro; lo correcto es anotarlo donde se consulta el estado.

## 12. Documentos relacionados

- `docs/RESUMEN-SERIE-5.77.md` — tabla breve de la serie y de los pendientes.
- `docs/NOTAS-PUBLICACION-<version>.md` — qué cambió en cada entrega, para el release.
- `docs/CHANGELOG-<version>.md` — historial completo desde la 0.10.0.
- `docs/AUDITORIA-5.77.0-ETAPA*.md` — auditorías de la ronda de contratos.
- `README.md` — estado del JAR vigente.
