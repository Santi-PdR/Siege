# SIEGE 5.77.15 — continuidad del trabajo

> **Actualización (décima etapa, 25/12/2026):** las secciones 2, 4 y 6 describen el primer cierre y han quedado superadas. La batería actual es 43/0 y hay 120 archivos con pruebas de símbolos. Los expedientes tienen composición propia (placa de Intel montada como copia, grado de cobertura, franjas de parte, lámina, manual y boletín), el índice abre las referencias del expediente elegido y `SiegeReadingTrail` devuelve cada ficha al renglón donde se dejó; la sala multimedia presenta ambientes, repertorio y escenas como un estante con carátulas; y la entrada de pantalla va de costado al bajar a un expediente y al volver. La rama activa sigue siendo `arena/967211f0-siege`, sin commits. Queda pendiente todo lo que exige compilar: pruebas Java, Forge y OpenAL. **Estado vigente: SIEGE 5.77.15 — estable** ([notas de la publicación](NOTAS-PUBLICACION-5.77.15.md)). La renovación se cierra con esta versión: escritorio único con viñeteado, lámina y encuadre por sección, escena quieta adentro de las hojas, una sola entrada por cambio de pantalla y el transporte de la sala de medios con la marca de pista son las últimas etapas (ver «Etapa 22» y «Etapa 23» del [avance de renovación](RENOVACION-5.77.15-AVANCE.md)). Lo que sigue describe el trabajo acumulado y sus límites; el desarrollo queda congelado salvo fallos reales.

**Correcciones posteriores (audio y limpieza):** lo entregado después del cierre —fallos con nombre de pista, cola visible, atenuación dicha, volumen comprobado de oído, fecha del último fallo, barra de nivel y retiro de seis métodos muertos— está en [Entrega 5.77.15 — correcciones](ENTREGA-5.77.15-CORRECCIONES.md), con el hash del archivo publicado. Sigue pendiente liberar la numeración de versión.

**Punto de entrada para continuar en otro chat.** Este documento es una síntesis del trabajo acumulado y sus límites; no declara terminada la renovación ni certifica la ejecución del mod. La fuente de verdad del código es el árbol de trabajo conservado, no las descripciones históricas. Consulte también el [inventario exacto al cierre](ESTADO-TRABAJO-5.77.15.md), el [changelog cronológico](CHANGELOG-5.77.15.md), las auditorías de [etapa 3](AUDITORIA-5.77.15-ETAPA3.md), [etapa 4](AUDITORIA-5.77.15-ETAPA4.md), [etapa 5](AUDITORIA-5.77.15-ETAPA5.md) y el [avance de renovación](RENOVACION-5.77.15-AVANCE.md). Las afirmaciones antiguas de los changelogs describen únicamente el estado y las comprobaciones de su momento; cuando difieren prevalecen el código actual y el informe más reciente.

## 1. Encargo y restricciones vigentes

El usuario quiere renovar **todo SIEGE 5.77.15** para que se reconozca como el mismo mod, pero con interfaces, funcionamiento, presentación y ambiente más cuidados, inmersivos, coherentes y fiables. Debe sentirse como un archivo, diario o conjunto de expedientes verosímiles de su universo, no como un panel genérico. Revisar contenido, lenguaje, navegación, legibilidad, animación, recursos, rendimiento, persistencia y funcionalidad en todas las secciones; corregir problemas reales, no limitarse a enumerarlos ni agregar funciones de relleno. La primera pasada de renovación es parcial.

- Rama fija `arena/726d64a1-siege`, basada en `f3f86d9a60c34e588f785feb3e1282e48b63cfdc` de `main`. Trabajar solo en la rama activa indicada por el entorno y verificarla al reabrir; no cambiar `main`, crear/cambiar de rama, restaurar versiones antiguas ni descartar cambios ajenos o previos.
- **Sin commits, push, PR, merge, releases, publicaciones ni despliegues.** No ejecutar Actions. Por ahora **no compilar, generar JAR ni iniciar Minecraft**; no presentar comprobaciones estáticas como pruebas funcionales. No ejecutar `test_installer.py` ni el instalador: el test genera JAR falso y copias.
- Conservar cambios y recursos existentes; no crear copias de seguridad automáticas. Existen mecanismos anteriores de exportación manual y recuperación tras un restablecimiento explícito: no confundirlos con autorización para ejecutar procesos de copia ni introducir nuevas copias automáticas.
- Mantener retirados los **cinco sistemas**: perfiles operativos, checklist persistente del Briefing, notas personales, colecciones de referencias y seguimiento por colección. Tampoco recuperar Ctrl+K ni la paleta de comandos. Conservar las funcionalidades originales restantes; no reemplazar sistemas corregibles por interfaces genéricas, ni introducir cosmética o sistemas superfluos.
- Third Justice conserva exactamente sus dos fotografías originales y ningún reproductor. No generar imágenes con IA ni alterar originales sin necesidad. No cuestionar permisos musicales, inventar música, modificar masters ni retirar funciones o recursos originales. Si faltan OGG generados, solo utilizar el procedimiento legítimo y verificar masters; nunca inventar recursos.
- No debilitar ni alterar pruebas históricas para ocultar fallos, ni modificar contratos solo para hacerlas pasar. `test_release_565.py` no debe alterarse para resolver sus expectativas antiguas y se conserva el encabezado musical. El árbol ya contiene cambios históricos en varios tests; no atribuirlos todos a la última etapa ni revertirlos.
- Preservar títulos, metadatos, referencias, selección fijada e IDs existentes de música. No hacer migraciones masivas de IDs ni presentar fixtures sintéticos como bibliotecas reales. Explicar incertidumbre, pruebas fallidas y límites reales.

## 2. Estado de la rama y último punto alcanzado

El HEAD verificado al cierre apunta al commit base anterior; el trabajo acumulado está **sin commit**, con modificaciones, eliminaciones y archivos sin seguimiento que deben conservarse. [ESTADO-TRABAJO-5.77.15.md](ESTADO-TRABAJO-5.77.15.md) lista cada ruta y estado Git en el momento del cierre, incluida la propia documentación; `git status --short -uall` y `git diff` deben repetirse al continuar porque el árbol puede cambiar. Los archivos ignorados no están cubiertos por ese inventario ni por un commit. Las eliminaciones del inventario son preexistentes y no autorizan nuevas eliminaciones o restauraciones.

Última pasada de código: se ajustaron tema y cabecera compartidos, redacción y recorte en Atlas/Enciclopedia/Amenazas, foco y paginación de CopyPaste y avance iterativo de conversiones. A continuación se realizó únicamente este cierre documental. No se ha inspeccionado funcional y visualmente el mod completo. La batería más reciente corresponde a esa pasada de código, **no se volvió a ejecutar durante este cierre documental**.

## 3. Historia sintetizada y componentes

Los informes detallados conservan información de etapas anteriores; no todos los cambios pueden atribuirse con seguridad a una etapa individual porque el árbol ya estaba modificado. Resumen útil para orientarse:

### Revisiones iniciales y fases 2–10 del changelog

- Audio personal: decodificación WAV PCM, conversión mono a estéreo, validación de formatos, caché limitada de veredictos, conversión/importación con herramientas, cola y recuperación. Se evitó tratar un archivo personal ausente como audio empaquetado. Pruebas históricas con ECJ, stubs y FFmpeg se registraron para una versión anterior; **no validan el árbol actual**.
- Música: se revisaron deduplicación y normalización de enlaces, límites de nombres, trabajos con callbacks tardíos, comprobaciones de rutas reales y versiones de herramientas asíncronas. La selección personal se pasó de índice persistido ambiguo a clave estable; el índice es proyección temporal. Sin lista antigua no se puede identificar con seguridad una selección legada basada solo en índice: se pide reselección.
- Biblioteca v1 `siege-personal-music/1`: referencias conservan título, enlace, archivo, duración, fecha e ID, con marcador opcional `legacy`/`exact`. IDs existentes se preservan; IDs nuevos son UUID y duplicados bloquean escritura. Las referencias antiguas ambiguas por mayúsculas no se resuelven por adivinación. El análisis y los casos sintéticos no prueban bibliotecas reales.
- Persistencia: mutaciones revierten memoria al fallar cuando corresponde; archivos ilegibles, filas ambiguas y revisiones no reconocidas se preservan. Las comprobaciones optimistas y publicación sin reemplazo protegen varios casos, pero no constituyen una transacción entre archivos ni un CAS frente a otros procesos. Los comentarios manuales de biblioteca pueden perderse al reserializar.
- Interfaces: revisión de hit-areas y ruedas, límites, selección visible, campos y foco en Briefing, Intel, Guía, Enciclopedia, Atlas, Razas/variantes, Amenazas, Progresión, Ajustes, galería, Biblioteca musical y Multimedia. Se restauró el acceso existente Intel → Guía; se preservan búsqueda/selección en varios regresos y reconstrucciones. `SiegeButton`, `SiegeTheme`, `SiegeScreenChrome`, `SiegeUiLayout`, `SiegeListKeys` y navegación comparten reglas de estilo y teclado. Son cambios por lectura y guardas, no una revisión visual completa.
- Se corrigió el reinicio continuo de la transición compartida; movimiento reducido y reducción de destellos deben seguir respetándose. Ajustes tiene ayuda contextual y scroll acotado, con guardas para cambios no guardados; CopyPaste conserva ranuras y teclas y advierte si falla el guardado. La navegación J/K normal se conserva, pero Ctrl/Alt/Super no deben dispararla ni reactivar la paleta.
- Los detalles por pasada están en `CHANGELOG-5.77.15.md`; algunas descripciones tempranas sobre eliminación de WAV, rollback, falta de OGG, índice y backend fueron reemplazadas por fases posteriores. No interpretarlas como comportamiento actual.

### Segunda etapa de conservación y audio

Se revisaron selección y foco en Guía y listas reutilizadas, estado inicial de Progresión, selección real en Multimedia y detección de cambios externos en biblioteca/CopyPaste. Se conservaron sectores PCM no consumidos y se limitaron buffers y recuperación. La preparación de fondos se aplicó en copia para no transformar las fuentes. Todo sin validación funcional actual de Forge.

### Etapa 3: auditoría y recursos

Se revisaron rutas de múltiples pantallas, paginación, selección por identidad y foco de filas recicladas. Se identificaron discrepancias de gates históricos y riesgos de afinidad OpenAL, concurrencia y persistencia. El informe conserva la **implementación PCM anterior**: etapa 4 la reemplazó. En una preparación aislada, 21 escenas concordaron con el catálogo; las dos fotos Third Justice coincidieron píxel a píxel. Se verificó que no cambiaron los cuatro masters musicales. No hubo build Gradle.

### Etapa 4: PCM, cola y persistencia

- `SiegePcmSink`, `SiegeMenuAudio`, `SiegeAudioHealth`, `SiegePcmStream` y `SiegeCopyPasteSetup`: integración tentativa de PCM con `ChannelAccess.createHandle(STREAMING)` y `handle.execute`, nombres SRG comprobados contra mappings, generación y `PCM_LOCK`, sectores hasta 50 ms, señal de estado observado y recuperación limitada. Estado `playing` no demuestra audio audible; `flush` puede descartar tareas/futures; no se demostró afinidad, limpieza ni funcionamiento en Forge/OpenAL.
- `SiegeImportQueue` y pantalla: IDs UUID de trabajo, no índices o enlaces, protegen contra acciones obsoletas/ABA; preview, Anterior/Reiniciar y lista audible se reconcilian por identidad. Volumen y modo influyen en el estado mostrado.
- `SiegeConfig`, biblioteca musical y CopyPaste: comparación de contenido observada antes de publicar y creación sin reemplazo para archivos nuevos; persiste ventana TOCTOU para archivos existentes. La descarga tardía que podría tener referencias externas se conserva en vez de borrarse. Presets, selección y escena revierten cambios de memoria al fallar guardado cuando corresponde. Un reset explícito de configuración corrupta puede conservar una copia previa: no ejecutarlo sin indicación.
- Se revisaron foco, scroll, navegación de listas, advertencias de salida con datos no guardados, favoritos, escenas y ruta Retomar. Se prepararon pruebas `Stage4*` y stubs, sin ejecución Java. Batería histórica: 27 pasan / 11 fallan.

### Etapa 5: seguridad de datos y plataformas

`SiegeConfig` rechaza revisión futura, negativa o ilegible sin sobrescribir; `SiegeCopyPasteKeys` limita reintentos de guardado de tecla nativa a cinco segundos. Exportación manual de CopyPaste usa UUID y creación sin reemplazo. El diagnóstico WAV no se cachea si falta `fileKey`; el sink limita fallos repetitivos de disponibilidad. `SiegeAudioToolchain` distingue Darwin/Windows y evita elegir x86-64 para arquitecturas desconocidas; la pantalla no afirma que el explorador se abrió solo por iniciar el comando. Se corrigió ayuda de scanlines y se advirtió de la readopción musical, aún sin solución. Se prepararon `Stage5ConfigVersionTest`, `Stage5PcmAvailabilityTest` y `Stage5PlatformTest` sin compilarlos ni ejecutarlos. Batería histórica: 28 pasan / 11 fallan.

### Renovación actual: primera pasada, incompleta

`SiegeTheme` y `SiegeScreenChrome`: tratamiento común más sobrio y documental; corrección del límite del detalle frente a acciones. Atlas, Enciclopedia y Amenazas: algunas descripciones más inmersivas y recorte de mensajes vacíos. CopyPaste: página válida en redimensionamiento, foco inicial dentro de la página y advertencia sonora si falla exportación manual. `SiegePersonalMusic`: drenaje iterativo de conversiones obsoletas con prioridad de importaciones. `tests/test_renewal_review_577.py` contiene guardas textuales. Ver [informe de renovación](RENOVACION-5.77.15-AVANCE.md). No se ha renovado ni verificado integralmente cada pantalla.

## 4. Pruebas y auditorías: último resultado registrado

Última batería anterior al cierre documental: se ejecutaron directamente scripts `tests/test_*.py`, salvo instalador: **29 pasan, 11 fallan**. Pasaron expresamente `test_release_577.py`, `test_settings_help.py`, `test_settings_scroll_contract.py` y `test_renewal_review_577.py`. La tabla indica la **primera aserción observada**, no necesariamente todos los fallos de cada archivo:

| Prueba fallida | Primera discrepancia observada |
| --- | --- |
| `test_audit_regressions_577.py` | Literal `archived == null && Files.isRegularFile(source)` de un rollback anterior. |
| `test_integration_quality_577.py` | Expresión anterior `sourceRestored` para restaurar un original movido. |
| `test_interaction_stability_577.py` | Clamp literal de índice de cola; se introdujo selección por ID de trabajo. |
| `test_iteration_577_additions.py` | Eliminación de cola por enlace en vez de acción por identidad de trabajo. |
| `test_new_iteration_features.py` | Exige descartar salida de descarga tardía; se conserva ante posible referencia externa. |
| `test_release_563.py` | Adquisición directa `Library.Pool.STREAMING` anterior a `ChannelAccess`. |
| `test_release_565.py` | Dos llamadas literales a `reserveTarget`; publicación actual usa enlace/copia sin reemplazo. |
| `test_release_568.py` | Llamada de navegación sin modificadores; la actual recibe modificadores. |
| `test_session_regressions_577.py` | Descarta salida tras retirar pista; ahora se retiene por posible referencia externa. |
| `test_stage3_review_577.py` | Reconciliación anterior de cola por enlace, sustituida por identidad de trabajo. |
| `test_visual_interaction_577.py` | Literal anterior de resaltado Multimedia por nombre, cambiado a identidad. |

Las explicaciones proceden de inspección estática, no prueban que la alternativa sea correcta. Se deben investigar los fallos y otros posibles errores sin falsear resultados ni modificar las pruebas para ocultarlos. Etapas previas informaron resultados distintos porque el código, las pruebas y los recursos eran distintos: no combinarlos como si fueran simultáneos.

Tree-sitter analizó **114 fuentes Java y 103 archivos Java de pruebas/stubs** sin errores de sintaxis; no verifica tipos ni ejecución. En etapa 5 se parsearon 16 JSON y se inspeccionaron cabeceras de 120 PNG; en etapa 4 se comprobó la preparación aislada de 21 escenas y las fotos. `git diff --check` pasó en la última pasada de código. Hay casos Java preparados en `tests/Stage4*.java`, `tests/Stage5*.java`, `tests/SessionRegressionTest.java` y otros, **sin compilar ni ejecutar en las etapas recientes**. `tests/java_syntax.py` puede salir sin verificar si falta Tree-sitter: comprobar el recuento real, no solo el código de salida.

**Decimoprimera etapa (información táctica y presentación).** Se reescribió el cuerpo
del expediente de Intel como cédula con renglones de guía (`DetailLine` gana `head` y
`headColor`), nota de registro y pie de foto; el tablero de amenazas estrenó
`SiegeThreatScale` (seis grados compartidos con Intel), cédula del parte, placa visual y
franja con el grado; el mapa de progresión cambió la lista numerada por un carril de
estaciones cuyo trazo indica la certeza documental de cada hito, con clave del itinerario
y folio de la ficha enlazada; el briefing marca lecturas (`READ_STEPS`), cuenta avance y
cierra con un sello `SIGUIENTE` pulsable. Batería **43/0**, sintaxis y símbolos en **121
archivos y 121 tipos**, 124 capturas y 480 secuencias al azar sin excepciones. Sigue **sin
compilar** y sin probar en Forge; la captura no aplica `darkIntelPaper` desde
`SIEGE_SETUP`, el modo oscuro se verificó con un archivo `siege-client.properties`
temporal (`darkIntelPaper=true`, `intelReadingMode=true`).

La etapa 12 no añadió otra capa documental: cambió la forma de cada sección. Una clase
nueva, `SiegePlate`, monta copias (escena, retrato o imagen del mod) con cartón, esquinas y
pie de nombre y procedencia, y es la única pieza que dibuja imágenes. Con ella, la sala de
escucha proyecta la escena que suena al lado del programa —cuya hoja ahora mide lo que mide
su contenido—; el tablero de amenazas enseña una tira de hasta tres negativos clicables y
descarta los retratos sin textura; el atlas de razas abre con una banda de especie que sitúa
la rareza en su escalera de doce (`ESCALA 6/10`), dibuja la ruta de progresión según su tipo
y lista los rasgos; las variantes cuelgan de un tronco con nodo raíz y una rama por fila; y
la enciclopedia ilustra cuatro artículos con material existente, montado al margen y con el
cuerpo compuesto a su lado. Batería **43/0**, sintaxis y símbolos en **123 archivos y 123
tipos**, 20 capturas nuevas y 288 secuencias al azar (tres semillas) sin excepciones.

La etapa 13 trabajó la presentación de las imágenes y el recorrido entre secciones. El
visor del manual pasó a ser un archivo fotográfico: cartón, pie con número de figura y una
tira de contactos clicable con el resto de imágenes del artículo. El manual de campo estrenó
un plano del fondo —una casilla por ficha, por categoría— que ocupa la columna vacía y sirve
para saltar de artículo. Las fichas de unidad de la portada montan su retrato de Intel y
componen el texto a su lado. Cambiar de escena a mano se funde en menos de 700 ms (respeta
movimiento reducido y fundido en 0). La consulta escrita enlaza ahora con la lámina dibujada
de la misma raza, con esa raza ya elegida. Al recorrer las pantallas al azar apareció un
`NullPointerException` real al copiar la referencia de un ambiente con nota nula; quedó
corregido. Batería **43/0**, sintaxis y símbolos en **123 archivos y 123 tipos**, 768
secuencias al azar en ocho semillas sin excepciones.

**No hay validación funcional actual** de Forge, Minecraft, OpenAL, audio audible, UI real, compatibilidad de tipos o empaquetado. Los resultados de ECJ/FFmpeg históricos descritos en el changelog fueron de un árbol anterior y no deben repetirse como evidencia de los cambios actuales.

## 5. Recursos y entorno

- Cuatro masters están en `assets-source/music-full/`: `tale_cruel_world.ogg`, `darkest_of_days.ogg`, `dvn_lobby_music.ogg`, `heavens_hell_sent_gift.ogg`. `kaptain_music_box` procede de un segmento autorizado del master DVN. En la pasada anterior se usó `scripts/prepare-music.sh` y SHA-256 antes/después confirmó que los masters no cambiaron.
- Los cuatro OGG preparados estaban presentes al cierre anterior y están **ignorados por Git**; pueden desaparecer entre sesiones. `test_release_577.py` puede fallar por ausencia de esos recursos hasta prepararlos legítimamente. No tratar su presencia ni la de herramientas temporales como garantizada; no añadir artefactos innecesarios al repositorio.
- Fotografías Third Justice: `third_justice_field.png` 1024×579 y `third_justice_tooltip.png` 762×207, verificadas anteriormente contra originales. Sin reel/reproductor. Las eliminaciones preexistentes de vídeo/reel figuran en el inventario; no restaurarlas por inercia.
- Forge objetivo 1.20.1. Se consultaron fuentes de Minecraft, MCPConfig y LWJGL; enlaces y razonamiento concretos en `AUDITORIA-5.77.15-ETAPA4.md`. Las herramientas en `/tmp` son efímeras. No se debe inferir que una falta o presencia anterior de JDK, ffmpeg o dependencias siga vigente: comprobar entorno, respetando la prohibición de compilar.

## 6. Pendientes prioritarios y estrategia

1. **Readopción musical:** `SiegePersonalMusic.ensureLoaded()` llama a `SiegePersonalLibrary.adoptOrphans`; eliminar o vaciar entradas deja sus archivos y un refresco/recarga puede volver a incorporarlos. La advertencia visible NO lo corrige. Diseñar una solución persistente y compatible con bibliotecas existentes, sin perder IDs, títulos, referencias, selección ni archivos y sin desactivar la adopción legítima. Estudiar archivos del mismo nombre/caso, enlaces, conversiones, reapertura, edición externa, sincronización y fallos antes de modificar formato o comportamiento; evitar migración masiva. Añadir pruebas honestas, sin afirmar ejecución prohibida.
2. **PCM/OpenAL:** verificar y corregir cuando esté autorizado: afinidad de hilo/contexto, reflexión SRG en desarrollo y producción, `flush` y tareas descartadas, locks/posibles esperas, pausas, EOF, fundidos, volumen, underruns, recarga, cambio de dispositivo, cierre, convivencia con otros mods y liberación de recursos. Los bloques directos dependen de GC; no sustituirlos por memoria nativa sin demostrar liberación. No afirmar audio audible por un estado lógico.
3. **Renovación completa:** inspeccionar todas las pantallas y trayectos, no solo el menú o los componentes compartidos. Mantener lenguaje natural e inmersivo sin engañar sobre acciones reales. Validar foco, teclado, hit-areas, escalas, textos largos, accesibilidad, estados de error y transiciones; se necesita revisión en cliente cuando se autorice.
4. **Persistencia y concurrencia:** pruebas de conflictos entre procesos, posibles cambios entre comparar y reemplazar, cortes, carga fallida, operaciones repetidas, archivos sin `fileKey`, recuperación de conversiones y pérdida potencial de comentarios. No inventar garantías transaccionales.
5. **Regresiones:** analizar cada una de las 11 pruebas fallidas y todas sus aserciones; contrastar contratos originales y comportamiento deseado, sin adaptar pruebas para ocultar fallos. Ejecutar `test_release_577.py` y demás comprobaciones permitidas individualmente y en conjunto, reportando resultados y omisiones. No ejecutar instalador.

## 7. Cómo retomar

En el nuevo chat, disponer del **mismo árbol de trabajo completo**, incluidos archivos sin seguimiento, no solo el commit base ni este documento. Los OGG ignorados pueden requerir preparación legítima de nuevo. Comprobar rama, `git status --short -uall`, diferencias e instrucciones vigentes; leer este documento, el inventario y los informes enlazados antes de editar. Continuar con ciclos de inspección, causa, corrección, revisión y comprobaciones permitidas, conservando lo existente y registrando resultados. Las pruebas Java/Forge y la inspección visual real requieren autorización posterior para compilar y ejecutar el cliente.

## 8. Etapa 14 (en curso): cohesión entre las cuatro consultas

La etapa 14 trabaja la sensación de archivo único. Cerrado en esta pasada el eje de
**consulta**: `SiegeQueryDoors` (nuevo) dibuja, cuando una búsqueda no encuentra nada, qué
otras secciones sí tienen el texto —con su recuento real— y las abre **con el texto ya
escrito**. La enciclopedia ofrece además la pestaña donde el texto sí aparece y, al llegar de
otra sección, enciclopedia e Intel aterrizan en la pestaña o categoría con más registros.
`IntelPresentation.searchable` unifica el texto buscable de un expediente. Sobre papel, las
puertas usan un oscurecido que conserva el tono de cada sección (`onPaper`), porque
`SiegePaper.tint` los igualaba.

Comprobado en la vista previa (sin excepciones): puertas en enciclopedia (640/960/1280),
manual (960/1280) y atlas de razas (960); salto real enciclopedia → Intel con «stronghold»
—entra escrito y en JEFES, `4/11`— y salto de pestaña en la enciclopedia. Batería Python
**44/2** con dos fallos previos y ajenos (OGG ignorados y una línea extraída de
`test_release_567.py`); sintaxis y símbolos en **124**. `git diff --check` limpio.

**Queda de la etapa:** retratos y referencias coherentes de unidades/amenazas/Intel;
presentación y transiciones de biblioteca, sala multimedia y álbum; personalidad de las
pantallas generales (`SiegeSystemScreen`, `SiegeGuideScreen`, `SiegeSettingsScreen`,
`SiegeMultiplayerScreen`, `SiegePersonalMusicScreen`, `IntelPortraitScreen`,
`SiegeDiagnosticsScreen`, `SiegeCopyPasteScreen`). Sigue sin compilar ni probar en Forge, por
indicación expresa.

### Eje de unidades, amenazas e Intel (continuación de la etapa 14)

La ficha de Intel deja de terminar en sí misma: `IntelRelated` (retirado en la etapa 16: las
consultas cruzadas no aportaban a la lectura) generaba al pie
«CONSULTAR TAMBIÉN» con los registros del manual y de la enciclopedia que citan la unidad
—calculados desde los datos, no escritos a mano— más el tablero de amenazas; lo que viaja es
el título del registro citado, así que el destino abre en él. Los renglones se subrayan y se
pulsan dentro del texto con scroll. Bajo la advertencia táctica hay ahora «SU CLASE»: hasta
tres unidades de la clase con placa recortada al centro, código, nombre y grado; pulsar una
abre su ficha. El pie del retrato añade la variante registrada, el grado de amenaza usa su
color sobre papel (`SiegeThreatScale.Level.paper()`), la nota de registro nombra los campos
que faltan (`IntelPresentation.missingFields`) y el inspector permite pasar de ficha con
← → conservando el encuadre y con el contador en el membrete.

Comprobado en la vista previa: INFANTRY y PATRIOT a 960 (pie con variante, campos ausentes,
tira de clase), ATLAS en superunidades (referencias a *Assembling Table* y *Cómo leer las
amenazas*, tira con SAURON/HEDALUS sin imagen), el clic de un renglón que abre la
enciclopedia en *Assembling Table*, el tablero de amenazas a 960/640 y el inspector pasando
de 1/10 a 10/10 con la flecha. Batería Python 44/2 (los dos fallos previos: OGG ignorados y
la línea extraída de `test_release_567.py`), sintaxis y símbolos en **125**, `git diff
--check` limpio.

Queda de la etapa: biblioteca, sala multimedia, álbum y pantallas generales.

## 9. Compilación: resuelta por GitHub Actions

**Actualizado en la etapa 15: la compilación de Forge ya está hecha y verificada en CI.**
El workflow `.github/workflows/build.yml` (JDK 17 temurin, Gradle 8.8, Forge 1.20.1-47.4.0)
compiló la rama `arena/967211f0-siege` de punta a punta en el run 52002781735: `compileJava`,
`build`, auditoría del JAR y artefacto `siege-menu-be4b256…` de 54,1 MB. Se corrigieron por el
camino seis fallos reales (pruebas de música y motor de audio, `SiegePaper` fuera del conjunto
de navegación, tres errores de `compileJava`, `processResources` en Gradle 8 y el guardia de
frames Boss). Detalle en [RENOVACION-5.77.15-AVANCE.md](RENOVACION-5.77.15-AVANCE.md).

Sigue siendo cierto que *este* entorno no compila:

No hay JDK con `javac` (solo un JRE 25 de PyPI, sin `jdk.compiler`), no hay Gradle ni
`gradlew`, y las fuentes que ForgeGradle necesita —`maven.minecraftforge.net`,
`libraries.minecraft.net`, `repo.maven.apache.org`, `gradlePluginPortal`— no son accesibles
desde este entorno (HTTP `000`). Por eso la comprobación local se hace con el compilador de
Eclipse y la compilación de verdad se delega en Actions, que es la única que cuenta.

Lo verificado de verdad, con el compilador de Eclipse (ECJ 3.45.0) desde npm: todos los
conjuntos Java del CI compilan con **0 errores** y sus pruebas corren; `IntelRelated`
(etapa 14) compila limpio. Se corrigieron dos cosas encontradas al hacerlo: `BOS-011 /
PROTEUS` había perdido el aviso `DESARROLLO ACTIVO` en el estado (regresión de una etapa
anterior) y faltaba `intel/atlas.png`, generado ahora con `scripts/prepare-intel-assets.py`
(los 78 PNG que el guion recodificó se restauraron desde `HEAD`; el único archivo nuevo es
ese). Sigue en pie, ajena a Java, la discrepancia de `night_operation` (720x405 declarado,
735x490 en disco) que el CI resuelve con `prepare-backgrounds-hd.py`.
