# SIEGE 5.77.19 — revisión integral en desarrollo

> **Historial cronológico, no especificación del estado actual.** Trabajo local no publicado en `arena/726d64a1-siege`. Los resultados, implementaciones y limitaciones de cada bloque corresponden a su momento y pueden haber sido reemplazados posteriormente. Para el estado y restricciones vigentes, véase [Continuidad 5.77.19](CONTINUIDAD-5.77.19.md), las auditorías [etapa 3](AUDITORIA-5.77.19-ETAPA3.md), [etapa 4](AUDITORIA-5.77.19-ETAPA4.md), [etapa 5](AUDITORIA-5.77.19-ETAPA5.md) y el [avance de renovación](RENOVACION-5.77.19-AVANCE.md). La última batería registrada tiene 29 aprobados y 11 fallos; las pruebas Java históricas no validan los cambios actuales.

## Música personal: reproducción y recuperación — primera revisión histórica

- WAV mono ahora se duplica a estéreo antes de enviarse al stream OpenAL estéreo. Antes el PCM mono se consumía como pares L/R, alterando la reproducción y duración efectiva.
- El lector acepta solo PCM de 1–2 canales, 8/16/24/32 bits y 8–192 kHz, y comprueba alineación de frames. WAV float, multicanal, profundidad atípica o corrupto aparece como **CONVERTIR**, no como pista lista que puede fallar al sonar.
- El estado de los WAV se inspecciona una vez por revisión del archivo y se conserva en una caché LRU pequeña; las pantallas consultan estados frecuentemente y no deben reabrir todos los archivos en cada cuadro.
- Al convertir, la entrada existente se actualiza conservando ID, título y enlace en vez de crear otra pista y dejar viva la referencia al OGG/WAV original. Si falla el guardado de la libreta, se elimina la salida incompleta, se restaura la referencia anterior y se intenta devolver el original a su carpeta. El master se preserva en `originals/`, fuera de la carpeta de adopción automática, para evitar que reaparezca como pendiente en el próximo inicio.
- La biblioteca adopta ahora WAV, OGG, MP3, M4A, FLAC, OPUS y AAC al explorar la carpeta; OGG y los formatos comprimidos se normalizan con ffmpeg, sin pretender que el mezclador PCM los reproduce directamente.
- La conversión por lotes informa cuántos trabajos aceptó incluso cuando la primera conversión arrancó al instante. Si el jugador quita la ficha mientras ffmpeg trabaja, el cierre no la vuelve a crear: la salida se descarta y el original queda donde estaba. La cola evita perder elementos obsoletos, serializa conversiones y prioriza descargas ya encoladas.
- El pie de la Sala de Música diferencia **descarga** de **normalización local**. Cambios de biblioteca de los workers se reconcilian en el hilo del cliente antes de tocar el motor de audio/OpenAL; el modelo de biblioteca ahora serializa lecturas y escrituras.
- Los reintentos de descarga con plazo ahora vuelven a bombearse desde el tick del cliente; antes no había un llamado que despertara la cola cuando vencía la espera.

## Interfaz, textos y recursos — primera revisión histórica

- Se incorporó estado de operación para que el pie no anuncie una descarga mientras se convierte un archivo local.
- Los 12 overrides regionales de idioma recuperan la etiqueta **Ayuda contextual / Contextual Help**, que faltaba frente a `en_us` y `es_uy`.
- No se alteran sonidos, música ni imágenes suministradas. Third Justice conserva sus dos fotografías originales y no se recupera el reel.

## Validación de la primera revisión histórica (no del árbol actual)

- Pasaron los 28 scripts Python `tests/test_*.py`.
- Los 28 `main` de regresión Java se compilaron en sus conjuntos del workflow con Eclipse Compiler for Java 3.39.0 y se ejecutaron en Temurin JRE 17.0.9. Esto verifica los núcleos Java puros y los dobles de cliente, pero no es `javac` ni valida las APIs binarias de Forge.
- El conjunto `PersonalMusicTest` pasó incluyendo WAV extensible PCM, RIFF truncado, block-align inconsistente, mezcla mono/estéreo, ficheros dañados, cola y conservación de referencias.
- Un humo de FFmpeg con señales sintéticas confirmó que las siete extensiones admitidas se normalizan a WAV PCM estéreo 44,1 kHz. No sustituye una ejecución del importador Java contra la versión de FFmpeg de producción.
- 120 imágenes GUI decodificadas; tras preparar fondos e Intel en directorios temporales, pasaron `GuiResourceRegressionTest` y `RuntimeRegressionTest`; Third Justice queda en exactamente dos fotografías originales.
- No se pudo preparar un JDK completo/Gradle: el JRE disponible es Temurin 17.0.9 sin `jdk.compiler`/`javac`; no hay Gradle ni wrapper. Las descargas de assets de GitHub redirigen a `release-assets.githubusercontent.com`, no permitido en el entorno. Por tanto, Forge/JAR y prueba en Minecraft siguen pendientes. Más detalle en el README.

## Continuación de revisión — 11 de diciembre de 2026

- La cola de importación valida las plataformas compatibles antes de aceptar un trabajo, deduplica variantes de URL por identidad de pista y limita/controla títulos externos antes de exponerlos a la interfaz.
- Las finalizaciones de workers obsoletas ya no pueden sobrescribir una espera de reintento ni cambiar trabajos que no estén ejecutándose. Los plazos de reintento saturan en el límite de `long` y no vuelven al pasado por overflow.
- La importación de pendientes tolera metadatos/listas ausentes sin interrumpir la pantalla.
- Las rutas de pistas personales resuelven enlaces simbólicos a su destino real y rechazan archivos que escapan de la carpeta musical.
- Se ampliaron los casos de regresión Java para identidad/deduplicación, callbacks obsoletos, límites del reloj y escape por enlace simbólico. **No se ejecutaron/compilaron esos tests Java en esta continuación** por la restricción de no compilar.
- Resultado de esta continuación: los 29 scripts `tests/test_*.py` ejecutados directamente con Python pasaron. `pytest` no está instalado; eso no impidió correr los scripts independientes. No se compiló, generó JAR ni ejecutó Actions.

## Centro de operaciones, escena y referencias — 11 de diciembre de 2026

### 12 mejoras nuevas de esta continuación

**Centro de operaciones / Inicio**
1. **Retomar sección:** Inicio ofrece RESUME para reabrir la última ruta SIEGE realmente visitada durante la sesión; el acceso permanece desactivado si todavía no existe historial. No crea destinos ni progreso ficticios.

**Galería de fondos e identidad**
2. **Favoritos persistentes:** cada escena se guarda por su ID real de catálogo, con reversión en memoria si falla la escritura de configuración; los favoritos se conservan al restablecer preferencias.
3. **Filtro Solo favoritos:** alterna entre catálogo completo y favoritos, tanto desde el control visible como con G; el estado vacío se explica y permite volver a todas las escenas.
4. **Comparación A/B:** muestra lado a lado la selección y el fondo activo con el tratamiento de contraste real, sin fijar ni alterar la selección aplicada.
5. **Vista aleatoria:** R elige otra escena (respetando el filtro actual) para exploración, sin aplicarla automáticamente.

**Biblioteca musical / Sala Multimedia**
6. **Estado de cola a simple vista:** el control del pie refleja en vivo el número de trabajos pendientes y fallidos, antes de abrir el detalle.
7. **Panel de cola individual:** se abre desde el pie de biblioteca y presenta cada trabajo real, estado, último error, intento o espera restante; no borra entradas de la biblioteca.
8. **Reintento por pista fallida:** selecciona un único fallo para reencolarlo, además del reintento global que ya existía.
9. **Cancelación de trabajo individual:** permite retirar un trabajo en espera/fallido/completado sin tocar el archivo de audio o la ficha; el trabajo activo se protege porque el worker no admite interrupción segura.
10. **Control por teclado de la cola:** selección, saltos de página, confirmación, cancelación y rueda; el panel no exige usar solamente el ratón.
11. **Copiar enlace de la cola:** Ctrl+C copia el enlace auténtico de la entrada seleccionada para inspección o gestión externa.
12. **Copiar referencia multimedia completa:** Ctrl+C en Sala Multimedia copia título y metadatos de propósito/uso/notas existentes para ambiente, pista o visual; no inventa disponibilidad ni contenido.

### Capacidades anteriores conservadas (no se cuentan como novedades aquí)

Se mantienen las diez mejoras ya entregadas en la iteración previa: acceso directo a Sala Multimedia desde Inicio; búsqueda, filtro, orden y reordenamiento manual de biblioteca; reproducción de referencias instaladas; activación de ambientes con escena/pista disponibles; y reglas de fijado de escenas instaladas frente a conceptos no disponibles. No se presentan como nuevas en este bloque.

### Archivos tocados en esta continuación

`SiegeRouteHistory.java`, `SiegeMainMenu.java`, `SiegeTitleScreen.java`, `SiegeConfig.java`, `SiegeSceneScreen.java`, `SiegeImportQueue.java`, `SiegePersonalMusicScreen.java`, `SiegeMediaRoomScreen.java`, `docs/CHANGELOG-5.77.19.md`; contratos/regresiones en `OperationsIndexTest.java`, `NavigationIdentityTest.java`, `ConfigRegressionTest.java`, `PersonalMusicTest.java` y `tests/test_iteration_577_additions.py`.

### Validación de esta continuación

- Aprobados al ejecutar directamente con Python: `tests/test_iteration_577_additions.py`, `tests/test_new_iteration_features.py`, `tests/test_media_search.py`, `tests/test_surface_tooltips.py`, `tests/test_guide_bookmarks.py`, `tests/test_screen_quality.py`, `tests/test_ui_simplification.py` y `tests/test_settings_help.py`.
- `git diff --check`: limpio.
- Los tests Java añadidos/actualizados no se ejecutaron: compilar está expresamente prohibido. No se ejecutaron Gradle, Forge, juego, JAR ni Actions. No se valida todavía el comportamiento real en Minecraft/Forge; el gate previo `test_release_577.py` sigue pendiente por el recurso de audio generado/ignorado mencionado arriba.

## Revisión final de estabilidad — 11 de diciembre de 2026

- La comprobación de versiones de yt-dlp/ffmpeg se ejecuta en un worker daemon y conserva el último resultado mientras se actualiza. El estado transitorio se refleja en los indicadores ya existentes de Música Personal y Diagnóstico; no se bloquea el hilo de dibujo.
- Los procesos de importación/normalización drenan la salida aunque falle el callback de registro. Ante timeout o interrupción se terminan los procesos descendientes y se espera al proceso principal antes de retirar temporales; la interrupción se conserva para el worker.
- La instalación de herramientas convierte fallos al iniciar el worker o crear el cliente HTTP en un estado de error visible, y aísla fallos del callback de registro para no marcar como fallida una descarga ya verificada.
- Diagnóstico incluye el estado de la comprobación de herramientas en su huella de caché, para que deje de mostrar un resultado transitorio obsoleto cuando termina el sondeo.
- Validación de esta pasada: contratos Python, análisis estático y recursos; **no se compilaron ni ejecutaron las pruebas Java**. El timeout real de los binarios, el manejo de procesos hijos en cada SO y la transición visual deben verificarse en la futura prueba autorizada de Forge/Minecraft.
- Cierre de auditoría: 30 scripts Python aplicables pasaron; `tests/test_release_577.py` se omitió porque faltan los OGG generados `tale_cruel_world.ogg`, `darkest_of_days.ogg`, `kaptain_music_box.ogg` y `heavens_hell_sent_gift.ogg`. Sus masters están en `assets-source/music-full/` (Kaptain se recorta del master `dvn_lobby_music.ogg`); `ffmpeg`/`ffprobe` no están instalados. También pasaron `git diff --check`, AST de 42 scripts Python, JSON de 15 recursos y validación estructural/CRC/IDAT de 120 PNG. Esto no valida Forge ni la ejecución dentro de Minecraft.

## Seguimiento de calidad — 11 de diciembre de 2026

- Se detectó que cada archivo en una cola ya habilitada volvía a lanzar sondeos de versión de yt-dlp y ffmpeg. Importación y conversión ahora reutilizan el resultado cacheado del sondeo asíncrono. Repetir **Convertir todo** durante una normalización tampoco vuelve a añadir a la cola el archivo que ya está procesándose.
- Si fallaba el traslado final tras reservar un nombre `.wav`, quedaba un archivo vacío en la carpeta musical. La ruta de publicación ahora elimina esa reserva si falla el traslado; el WAV solo se conserva tras validar su contenido.
- El vencimiento de los 300 segundos ahora se presenta como timeout explícito en el estado del trabajo, en vez de un código de salida `-1` ambiguo.
- Revalidación de pruebas Python: `tests/test_release_565.py` pasa tras mantener su contrato de reserva de destino. En el conjunto completo, 30 de 31 scripts pasan; el único fallo es `tests/test_release_577.py`, que se ejecutó y falla en la primera referencia faltante (`music/tale_cruel_world.ogg`). No se declara aprobado.
- Se ejecutó `bash scripts/prepare-music.sh`: se detuvo antes de preparar archivos con el mensaje `ffmpeg/ffprobe is required to prepare the SIEGE soundtrack.` Las tres fuentes completas presentes son `tale_cruel_world.ogg`, `darkest_of_days.ogg`, `heavens_hell_sent_gift.ogg`; `kaptain_music_box.ogg` se deriva del segmento aprobado de `dvn_lobby_music.ogg`. No se instalaron herramientas ni modificaron masters.
- El registro actual contiene ocho eventos: cuatro efectos UI con OGG existentes y cuatro eventos musicales cuyos OGG preparados faltan. No se eliminaron las referencias musicales porque eso retiraría pistas originales; el generador de registro de sonidos exige primero preparar los cuatro OGG.
- No hay archivos temporales de importación/conversión/instalación residuales en el workspace. Las pruebas reales de interrupción/timeout de procesos externos y las pruebas Java siguen pendientes: no se compilaron ni ejecutaron.

## Segunda fase de mejora original — 11 de diciembre de 2026

- La lista de temas de la Enciclopedia dibujaba filas con paso de 24 px, pero el panel y el área que recibía la rueda se calculaban con 22 px por tema. El último renglón quedaba parcialmente fuera del panel y la rueda dejaba de responder en parte de la última fila. Se unificó el alto de hit-area y panel con el rectángulo real de filas; los deltas nulos/no finitos ya no se consumen como scroll.
- Intel ya construía su botón GUÍA/GUIDE y lo conectaba con la biblioteca original, pero un listener histórico aún lo eliminaba al inicializar la pantalla. Se retiró ese filtro obsoleto para que la navegación existente vuelva a estar disponible; no se añadió un destino ni un control nuevo. El gate durable de 5.63 ahora verifica que la ruta de Intel permanezca visible y accionable.
- El Briefing respondía a la rueda en cualquier punto vertical del panel, incluso sobre el botón Atlas y el margen inferior, y no rechazaba deltas inválidos. La navegación de tarjetas ahora solo consume la rueda dentro de la cuadrícula visible y cuando existe contenido adicional que desplazar.
- En esta fase también se corrigió una etiqueta obsoleta del workflow y se marcó `RECONSTRUCTION.md` como referencia histórica, sin alterar controles ni persistencia de la aplicación.

## Tercera fase: ajustes y flujo de música — 11 de diciembre de 2026

- Ajustes desplazaba la lista al usar la rueda sobre el texto introductorio y escribía toda la configuración en cada evento de soltar el mouse. El scroll ahora está limitado al viewport de controles, rechaza deltas inválidos y usa un cálculo de píxeles acotado; los cambios persistentes siguen guardándose por sus controles responsables.
- En el lector de fichas, la rueda podía dejar el offset temporalmente más allá del máximo; ahora cada paso se limita al contenido disponible. La portada tampoco toma deltas de rueda no finitos como un cambio de expediente.
- En Sala Multimedia, el área vertical de scroll empezaba antes de las filas y terminaba debajo de ellas, por lo que la rueda sobre el encabezado o el pie cambiaba la selección. El hit-area ahora corresponde a la lista real de cada pestaña y solo mueve si hay más filas que las visibles.
- Intel, Atlas, Atlas de Razas, Tablero de Amenazas y Enciclopedia ya no consumen entradas de rueda nulas o no finitas; se conserva su desplazamiento existente para deltas válidos.
- Vaciar la biblioteca musical antes llamaba `reload()`, lo que volvía a leer y restauraba la lista que acababa de vaciarse. Ahora el borrado se persiste antes de confirmar, revierte el estado en memoria ante un fallo de escritura, conserva los archivos de audio y retira trabajos que aún esperaban turno; no declara cancelado un proceso activo.
- Las mutaciones ordinarias de la biblioteca ahora revierten la memoria si falla la persistencia y los temporales de guardado se limpian también al fallar la escritura o el movimiento. Reimportar una pista ya presente con archivo dejó de crear copias huérfanas; si se elimina una entrada mientras descarga, el callback descarta el WAV en vez de recrear esa entrada.
- La pista fijada de la biblioteca musical ahora se remapea por identidad estable al reordenar o quitar otra pista; si el propio tema fijado se elimina, vuelve a selección aleatoria en vez de fijar por accidente la fila que heredó su índice. El feedback de quitar una fila también distingue el éxito de un error al guardar.
- Se ampliaron los contratos Python y las pruebas Java existentes para estas rutas y límites. Las pruebas Java no se ejecutaron porque eso implicaría compilar; los contratos Python sí se ejecutaron después de cada conjunto.

## Cuarta fase: continuidad de lectura y navegación — 11 de diciembre de 2026

- El desplazamiento del Briefing en pantallas de dos columnas ahora avanza por filas completas; el tope también queda alineado a esa cuadrícula. Las flechas revelan la tarjeta enfocada sin partir columnas y el clic/rueda sincronizan foco y resaltado. Los clics fuera de las tarjetas visibles no seleccionan pasos ocultos, y el tooltip conserva el título completo aunque la etiqueta deba ajustarse al ancho. La rueda fuera de la cuadrícula sigue sin consumirse, y Volver emite el sonido de navegación ya usado por las demás pantallas.
- Intel guarda categoría, expediente y búsqueda al salir o saltar a GUÍA/GUIDE. Así se conserva el contexto real del dossier sin cambiar el destino ni añadir controles. La guía destaca exactamente la fila pulsada, incluso si dos etiquetas coinciden.
- Al abrir desde una ruta directa un artículo que está al final de la Enciclopedia, el listado limita el offset a la última página completa; el tema permanece seleccionado y visible junto con los artículos anteriores en vez de dejar casi toda la lista vacía.
- Validación de esta fase: `tests/test_screen_quality.py`, `tests/test_release_563.py` y `tests/test_new_iteration_features.py` pasaron. No se compilaron ni ejecutaron pruebas Java, Forge o Minecraft.

## Quinta fase: coherencia visual e interacción — 11 de diciembre de 2026

- Paneles y botones compartidos usan tonos oscuros petróleo y bordes gris acero, con texto secundario más claro. Las pistas de teclas no pisan etiquetas ni estados; el estilo de Inicio también dibuja su pista cuando cabe sin solaparse.
- Briefing entrega el título completo al control para ajustarlo una sola vez y conserva la tarjeta abierta con teclado al regresar o cambiar el tamaño. Enciclopedia conserva su consulta al reconstruir la pantalla y Enter respeta los botones enfocados sin quitar la apertura directa de artículos.
- La lectura de Guía utiliza pasos de píxeles adecuados para sus filas y páginas, y conserva la posición al navegar con teclado.
- Sala Multimedia deja accesible el último filtro de uso, conserva y revela la referencia seleccionada tras reconstruir la pantalla, respeta los botones enfocados con Enter/Espacio y limita los clics al mismo viewport que la rueda. Los textos de listas respetan la sangría y el ancho disponible.
- Validación: 30 scripts Python aprobados; `test_release_577.py` falla por el OGG generado ausente `tale_cruel_world.ogg`. El instalador no se ejecutó por generar un JAR y copias. `git diff --check` y el análisis sintáctico de 114 archivos Java pasaron; no se compiló ni ejecutó Java, Forge o Minecraft.

## Sexta fase: interacción y estabilidad — 11 de diciembre de 2026

- Atlas, Razas, Amenazas y Enciclopedia respetan el botón realmente enfocado al pulsar Enter; al volver a navegar la lista se retira el foco anterior. El mapa de progresión y la biblioteca personal también entregan Enter al control enfocado. Sala Multimedia y música personal limpian el foco de un botón anterior al pulsar una fila.
- Atlas, Razas y Amenazas conservan la búsqueda al reconstruirse. La biblioteca personal conserva búsqueda y enlace en edición, remapea la selección por identidad cuando cambian orden, filtro o resultados y limita los clics a las filas efectivamente dibujadas. Cuando hay un filtro sin resultados ya no dice que la biblioteca está vacía.
- La cola muestra y acepta únicamente las filas que caben en su panel, limita la selección al cambiar el número de trabajos y no toma clics sobre el encabezado como clics en la primera fila. Un historial completado deja reimportar una pista retirada; quitar una pista descarta su trabajo en espera sin fingir que cancela el activo. Un enlace cancelado o con archivo ausente puede volver a encolarse desde su fila.
- Si falla la lectura de la biblioteca, se preserva el estado en memoria, se bloquea su escritura y se informa el fallo; ACTUALIZAR permite reintentar. Al recargar se captura también la identidad de la pista fijada antes de remapearla.
- Audio: los cuatro masters necesarios están en `assets-source/music-full/`; los OGG preparados y su fichero de duración están ignorados por Git. El script requiere `ffmpeg` y `ffprobe`, ausentes aquí. El workflow dispone `prepare-music.sh`, luego `write-sounds-json.py` y finalmente `test_release_577.py`. Sin ejecutar el workflow ni generar audio, el gate local falla en `music/tale_cruel_world.ogg`; para resolverlo debe prepararse el conjunto desde los masters con las herramientas requeridas y repetir el gate.
- Se agregaron contratos estáticos y casos de regresión Java para la cola; estos últimos no se ejecutaron. No se compilaron ni ejecutaron Java, Forge o Minecraft.

## Séptima fase: integración y calidad interna — 11 de diciembre de 2026

- El código compartido de transición conservaba la marca temporal solo hasta terminar y la eliminaba; al siguiente cuadro iniciaba otra transición. La marca ahora dura lo que viva la pantalla, usando la misma referencia débil, y se respeta también Reducir destellos.
- En la biblioteca personal, el fallo al guardar una descarga restauraba el archivo anterior llamando `attachFile`, que rechaza nombres vacíos. Se restaura la instantánea completa. La conversión también restaura todas las duraciones e identidades originales; si no puede devolver el master personal desde `originals/`, conserva además la conversión e informa la recuperación necesaria. La adopción y curación de archivos se revierten si no pueden persistirse y no se ejecutan si la carpeta no puede abrirse.
- La adopción de audio ya no incorpora directorios con extensión musical ni enlaces simbólicos fuera de la carpeta; el resolvedor usado por la conversión aplica la misma comprobación de ruta real. La cola puede recuperar enlaces cuyo archivo ya no existe y una biblioteca llena permite reintentar sus enlaces existentes.
- La biblioteca personal actualiza los controles existentes de reintento/conversión cuando cambia el estado asíncrono, preservando ambos campos de texto y su foco. La ficha de conocimiento calcula el límite de scroll con el mismo alto útil que dibuja e incluye los separadores de párrafo en sus saltos.
- CopyPaste no importa sobre un archivo propio ilegible ni lo sobrescribe; una recarga fallida conserva la biblioteca anterior. Los cambios de teclas fallidos quedan pendientes y el encabezado comunica el error. Ajustes también marca como fallida la lectura de una ruta inaccesible e invalida su caché de guardado al cargar.
- Los masters de audio requeridos permanecen en `assets-source/music-full/`, sin alterar; `ffmpeg` y `ffprobe` no están disponibles aquí. El workflow prepara audio antes de regenerar `sounds.json` y ejecutar el gate. La prueba local 5.77 sigue fallando por el primer OGG preparado ausente.
- Pendiente de decisión compatible con datos existentes: `SiegeMusicLink.linkId` convierte identificadores de YouTube a minúsculas y usa un hash de 32 bits; corregir sus posibles colisiones requiere migrar identidades de biblioteca y cola sin romper las selecciones guardadas. No se cambiaron identidades en esta fase. Un contrato histórico también impide mapear directamente la pantalla de música personal en `SiegeNavigationModel`; se mantuvo intacto en lugar de debilitar la prueba.

## Octava fase: identidad y compatibilidad — 11 de diciembre de 2026

- La comparación de enlaces usa la identidad completa y respeta las mayúsculas de los IDs de YouTube; las formas de vídeo conocidas se agrupan. SoundCloud conserva ruta y parámetros para evitar fusionar enlaces distintos. Los enlaces demasiado largos se rechazan, sin truncarlos.
- Los IDs existentes se conservan en disco. Las entradas nuevas usan IDs independientes de los enlaces; la búsqueda por enlace equivalente localiza también registros antiguos y la descarga conserva el ID registrado al iniciar el trabajo. Cola y pantalla comparten la comparación por enlace. Se añadieron casos Java sintéticos de formato antiguo, colisiones y equivalencias; no se ejecutaron.
- Música personal y Sala Multimedia comparten descriptor de navegación, sin caso independiente ni cambios a la prueba histórica 5.65.
- El gate 5.77 sigue fallando por el OGG preparado ausente; los masters no se alteraron y faltan ffmpeg y ffprobe. No se compilaron ni ejecutaron Java, Forge o Minecraft.

## Novena fase: compatibilidad y regresiones acumuladas — 11 de diciembre de 2026

- La identidad de vídeo conserva parámetros desconocidos, listas y fragmentos; solo descarta parámetros de presentación conocidos. Rutas adicionales, puertos, credenciales de URL y parámetros `v` repetidos no se confunden con un vídeo ordinario. Se añadieron casos Java sintéticos, incluido un par que realmente colisiona en `String.hashCode`.
- La recarga automática conserva rutas y metadatos de archivos ausentes. Se comunica el fallo al abrir la carpeta o persistir su adopción. Una descarga de una pista eliminada deja de figurar como completada; conversiones verifican referencias y cambios del original, conservan la salida si el original desapareció y rechazan un directorio `originals/` externo. También se comprueba que el resultado siga presente antes de guardar.
- Intel descarta el foco de botones reconstruidos; Progresión alinea clic y botón y distribuye nodos en dos columnas cuando la altura es insuficiente. El workflow comprueba la ausencia de la clase de navegación retirada en lugar de exigir un archivo eliminado. No se ejecutaron Actions.
- Las pruebas Python del árbol actual pasan salvo el gate 5.77, que sigue fallando por el primer OGG preparado ausente. El instalador se omitió. El archivo local `test_release_565.py` ya tenía modificaciones previas a esta auditoría: esa versión pasa, pero la versión del commit base falla en su línea 62, cuyo contrato de encabezado CopyPaste difiere. No se modificó ni restauró la prueba histórica en esta fase.
- No hay `java` ni `javac` disponibles y no se compiló ni ejecutó Java, Forge o Minecraft. La sintaxis se analizó con tree-sitter; las pruebas sintéticas, los fallos reales de E/S y la validación visual siguen pendientes. Los cuatro masters permanecen intactos; faltan `ffmpeg` y `ffprobe` para ejecutar la preparación local y repetir el gate.
- Límites pendientes: `selectedTrack` se guarda como índice filtrado y solo se remapea por identidad durante la sesión; si cambia la lista fuera del juego puede fijar otra pista al reiniciar. Los nombres locales se guardan en minúsculas y su resolución ignora mayúsculas, por lo que dos archivos que solo difieren en ellas siguen siendo ambiguos. No se cambió el formato persistido sin una migración y pruebas de ejecución adecuadas. La escritura temporal usa reemplazo no atómico como alternativa cuando el sistema de archivos no soporta `ATOMIC_MOVE`; no garantiza supervivencia ante corte de energía.

## Décima fase: identidad persistente y seguridad de archivos — 11 de diciembre de 2026

- La preferencia musical usa `selectedTrackKey` con identidad estable; el índice es solo una proyección en memoria. Se conserva una selección antigua que solo tenga índice, pero no se resuelve automáticamente: sin la lista anterior no se puede demostrar qué pista representaba. La interfaz solicita elegirla otra vez. Claves ausentes, duplicadas o no disponibles no fijan otra canción.
- Las nuevas referencias a archivos conservan mayúsculas y se serializan con un marcador `exact`; los registros v1 sin marcador mantienen tratamiento `legacy`. Una referencia antigua con varias coincidencias físicas por mayúsculas queda sin resolver y se avisa, sin renombrar ni elegir arbitrariamente. La adopción y conversión comparan archivos físicos y no agrupan nombres diferentes por minúsculas. IDs duplicados en biblioteca bloquean su escritura y se informan.
- Bibliotecas, configuración y CopyPaste sincronizan el archivo temporal antes de publicarlo. Si no hay reemplazo atómico, se rechaza la sustitución de archivos existentes; un archivo nuevo se publica sin reemplazar. Esto no garantiza integridad ante apagones ni sincronización del directorio; otras modificaciones externas concurrentes siguen requiriendo pruebas.
- Los resultados tardíos se vinculan a la identidad, referencia y generación de carga originales; cambios o recargas invalidan el resultado. Salidas verifican identidad antes de adjuntarse o borrarse. La publicación no reemplaza archivos existentes; el archivado usa enlace sin reemplazo. Sistemas de archivos sin identidad de archivo o sin enlaces seguros pueden rechazar operaciones; una copia interrumpida puede dejar salida parcial sin referencia. La conversión sigue comprendiendo varios archivos y no es una transacción resistente a un cierre inesperado entre pasos.
- El workflow comprueba la ausencia de la clase retirada. `test_release_565.py` no se alteró en esta fase: su versión actual difiere de la del commit base, que ya fallaba en el encabezado CopyPaste. Ahora la prueba actual falla en la línea 169 porque exige dos llamadas al antiguo mecanismo de reserva y reemplazo, sustituido por publicación que no sobrescribe. `test_release_560.py` falla por exigir el antiguo saneamiento por índice. No se debilitaron esos gates.
- No se ejecutaron Java, Forge, Minecraft ni Actions; faltan `java` y `javac`. Los casos sintéticos son pendientes y el análisis sintáctico no demuestra su ejecución. El gate real 5.77 continúa fallando por los OGG preparados ausentes; faltan `ffmpeg` y `ffprobe`, y los masters no se modificaron.
- Cuando varios registros antiguos comparten un enlace equivalente, la búsqueda devuelve un estado ambiguo en vez de elegir el primero; se bloquean el reencolado y la descarga automática y se avisa al jugador. La prueba Java sintética añadida para este caso no se ejecutó.

### Reconciliación de selección y recuperación

- El índice de selección fuera de rango se limpia en runtime y se vuelve a resolver únicamente por clave; la preferencia por clave no se descarta ni se asigna una canción por un índice legado sin contexto.
- Una biblioteca con registros no representables, versión desconocida o IDs duplicados se conserva sin reescritura automática; requiere revisión antes de editarla.
- La conversión verifica origen y salida, crea un enlace de archivo del original, guarda las referencias nuevas y solo después intenta retirar el origen de la carpeta vigilada. Si el guardado resulta incierto, conserva ambos archivos. Al recargar, los originales todavía enlazados se detectan y no se adoptan como pistas huérfanas; se muestra un aviso.
- Esto reduce ventanas de pérdida, no garantiza atomicidad entre archivos, directorios y biblioteca ni elimina carreras externas. Archivos convertidos huérfanos o incompletos de interrupciones anteriores todavía pueden requerir inspección manual. El guardado solo permite reemplazar un destino existente mediante movimiento atómico; el fallback no atómico es para destinos ausentes.

### Revisión integral de interacción y recuperación

- Atlas, Amenazas, Razas y Enciclopedia ajustan las filas compactas al alto disponible y evitan recortes de texto invertidos. Progresión reserva espacio al resumen y no ofrece una ficha inexistente como acción activa.
- AvPág/RePág en Amenazas y Enciclopedia mantiene visible la selección que abrirá Enter; Retomar Enciclopedia vuelve a esa sección. Ajustes reconstruye la lista musical al cambiar el filtro de fuentes, evitando seleccionar una pista por una fila obsoleta.
- CopyPaste conserva sin reescribir archivos con filas o asignaciones ambiguas y comunica errores de guardado. La biblioteca musical también rechaza la escritura automática de URL y escapes ambiguos en filas antiguas.
- La cola ignora callbacks que no pertenecen exactamente al trabajo activo. La conversión no acepta un WAV aparentemente válido producido por ffmpeg si este terminó con error, salvo copia verificada del original reproducible. El porcentaje admite decimales.
- El motor no trata como sonido empaquetado un archivo personal desaparecido, invalida la proyección obsoleta y evita informar reproducción si no se pudo abrir el canal PCM. El reloj de audio cuenta los sectores como estéreo remuestreado y el lector no reinicia al buscar el final.
- Son cambios conservadores sin ejecución funcional Java/Forge; la interoperabilidad con OpenAL, las ventanas reales y las interrupciones del sistema siguen pendientes de validación.

### Segunda etapa: conservación y audio

- Ajustes conserva el foco y actualiza etiqueta y ayuda al cambiar la fuente musical; Guía mueve la selección, no solo la página, al recorrer el índice por teclado. Las listas con filas reutilizadas descartan el foco obsoleto al usar la rueda; Amenazas y Razas acotan el desplazamiento del detalle.
- Progresión marca el nodo inicial también antes del primer clic. Multimedia resuelve los nombres conocidos de pistas preparadas, no fija una pista arbitraria cuando no hay pista actual y distingue selección de reproducción confirmada.
- La biblioteca personal y CopyPaste detectan cambios externos observados antes de reemplazar su archivo; todavía existe una ventana de carrera entre esa comprobación y el reemplazo atómico. Una importación con guardado incierto conserva el WAV descargado.
- El PCM conserva sectores no consumidos, limita el tamaño de los búferes solicitados por Minecraft y conserva la identidad y el límite de reintentos al recuperar el backend. La inicialización usa los nombres SRG de Forge y se encola en el trabajo de cliente. No se ejecutó el juego: la afinidad del hilo OpenAL, el ciclo del dispositivo y la reproducción audible siguen pendientes de validación y corrección.
- La preparación de las tres escenas de tamaño distinto se aplica sobre la salida copiada de recursos en builds locales; no modifica las fuentes y omite imágenes ya preparadas. La integración con Gradle no se ejecutó en esta sesión.
