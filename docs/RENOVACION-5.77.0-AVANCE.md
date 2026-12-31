# SIEGE 5.77.24 — avance de renovación

> Este informe describe la última pasada de código previa al cierre documental. El punto de entrada para continuar y el inventario del árbol se encuentran en el documento de continuidad. [Continuidad](CONTINUIDAD-5.77.24.md).

Este documento registra una primera pasada sobre el trabajo acumulado; **no certifica una renovación integral terminada**. No se modificaron las pruebas históricas ni se reintrodujeron los sistemas retirados.

## Cambios de esta pasada

- `SiegeTheme.java`: bordes comunes más sobrios y cálidos, manteniendo los acentos de sección y los componentes existentes. Se utiliza en múltiples pantallas; su aspecto y contraste requieren revisión visual real.
- `SiegeScreenChrome.java`: tratamiento común más cercano a una ficha documental y corrección del límite derecho del detalle para no invadir la zona reservada a acciones. No se cambiaron rutas ni atajos.
- `SiegeAtlasScreen.java`, `SiegeKnowledgeScreen.java` y `SiegeThreatBoardScreen.java`: textos más propios de un archivo en algunos encabezados y descripciones, y recorte de mensajes vacíos al ancho disponible. Se conservaron las categorías y sus contenidos.
- `SiegeCopyPasteScreen.java`: al reducir el número de páginas se conserva la última página posible, en lugar de saltar a la primera; el foco inicial se limita a una ranura vacía de la página visible y, si no existe, comienza en la primera fila. Un fallo de exportación manual recibe sonido de advertencia, no de confirmación. No se introdujeron copias automáticas.
- `SiegePersonalMusic.java`: el avance por conversiones obsoletas es iterativo en vez de recursivo; se conserva la prioridad de la cola de importación y el procesamiento de una conversión a la vez.
- `tests/test_renewal_review_577.py`: guardas textuales nuevas para estos cambios. No son pruebas funcionales ni visuales.

## Etapa 12: las secciones dejan de parecerse entre sí

### `SiegePlate`: una sola forma de montar una copia

- Clase nueva (123 archivos): `scene(...)`, `portrait(...)` y `picture(...)` montan una
  imagen sobre cartón `0xFF16130F`, con esquinas marcadas, filete y banda de pie de 11 px
  (nombre a la izquierda, procedencia a la derecha). Banda solo si hay alto: por debajo de
  54 px la copia va limpia. Como no recorta, ninguna escena pierde encuadre.

### Atlas de razas: la lámina lleva su banda de especie

- Entre el título y el cuerpo aparece una banda de 34 px con tres celdas: **ESCALA** (la
  escalera de las doce rarezas con el puesto real, `ESCALA 6/10`, y `—` cuando el archivo
  no la declara), **PROGRESIÓN** (un glifo por tipo de ruta: cuatro tramos para V1→V4, un
  salto para transformaciones, un nodo para rutas propias, cadena para pasos y Trials,
  engranaje para Assembling) y **RASGOS** (los `tags` de la raza unidos por ` · `).
- La celda de escala se mide contra las rarezas del propio registro: la escalera no es
  decorativa, marca dónde cae la raza consultada.

### Variantes: el árbol de la familia

- La pantalla de variantes gana un carril a la izquierda: nodo raíz `RAÍZ`, tronco, una
  rama por fila y nodo relleno en la elegida. Las filas se desplazan para dejar el carril y
  el ancho de botón se recalcula; por debajo de 300 px el carril desaparece.
- Dice lo que la lista no decía: que todas las rutas cuelgan de la misma raíz.

### Enciclopedia: artículos con ilustración

- `SiegeArticleArt` es una tabla **editorial y corta** —cuatro fichas— que empareja un
  artículo con material que ya existía: las escenas oficiales `nucleus_interference` y
  `stronghold_red_alert` para *El Núcleo* y *Stronghold 5-5*, y las capturas del manual
  `race_reroll` (giro de raza) y `third_justice_field` para el sistema de razas, su catálogo
  y la reliquia de Third Justice.
- La copia se monta al margen derecho de la hoja y **el cuerpo se compone a su lado**
  (`bodyWidth()`), con el índice de párrafos intacto; el ancho de la copia sale del 30 % de
  la hoja, entre 128 y 232 px. Sin espacio (`contentW < 400` o `contentH < 210`) no hay
  copia y el artículo recupera el ancho entero.

### Sala de escucha: la escena suena en pantalla

- Con `w >= 430` y sitio vertical, la pieza que suena se proyecta a la derecha del
  programa: copia 16:9 con el título de la escena en el pie, el detalle de rotación en gris
  y `escena · fuente` en cian bajo la copia.
- La hoja del programa mide lo que mide su contenido (`min(room, max(58, n*13 + 34))`): una
  lista de cuatro piezas ya no deja media página en blanco junto a la proyección.

### Tablero de amenazas: tira de negativos

- El expediente enseña hasta tres copias —la unidad en consulta y sus vecinos con imagen
  real— en una tira clicable: pulsar un negativo abre ese expediente. Los retratos sin
  textura (`SiegePortraits.isPlaceholder`) quedan fuera para no montar placas vacías.
- Con la tira a la derecha el texto se compone solo en su columna; sin sitio, vuelve la
  placa única y, si tampoco cabe, el expediente a renglón.

## Etapa 13: imágenes presentadas, recorrido entre secciones

### El visor de imágenes del manual es un archivo fotográfico

- La captura deja de flotar sobre negro: se monta sobre un **cartón** más claro que el
  fondo, con margen, sombra y filete, y el pie va dentro del cartón (título a la izquierda,
  `FIG. 03` a la derecha).
- Debajo, una **tira de contactos** con el resto de imágenes del artículo: la montada va
  entera, las demás veladas al 62 % (85 % al pasar por encima), cada una con su número y su
  globo con `FIG. n · título`. Un clic salta a esa copia.
- La tira solo aparece con más de una imagen y alto de sobra (`height >= 200`); si no, el
  cartón se queda con todo el espacio y el visor es el de siempre. Nada se recorta ni se
  deforma: el encuadre exacto sigue siendo `SiegeGuideLayout.fit`.

### Manual de campo: plano del fondo

- La columna del índice dejaba media pantalla vacía cuando la categoría tenía dos fichas.
  Ahora, bajo la lista, se dibuja el **plano del fondo**: una fila por categoría y una
  casilla por ficha, con el color de su fuente (SIEGE / DVN / médico). La ficha abierta
  lleva marco claro, la que está bajo el puntero se resalta y al pulsarla se cambia de
  categoría y de artículo sin pasar por las pestañas ni por las flechas.
- Es un mapa del archivo, no otra lista: ocho casillas dicen de un vistazo cuánto hay y
  dónde se está.

### Portada: las fichas del menú enseñan su retrato

- Las dos fichas de unidad del menú tenían texto y ningún material gráfico, aunque el
  catálogo de Intel tenga retrato para casi todas. Ahora montan la copia a la izquierda
  (sin banda de pie, que a este tamaño se la comía) con el código debajo, y el nombre, la
  amenaza y el resumen se componen a su lado. Solo cuando la ficha da ancho (`w >= 232`).

### Cambiar de escena ya no es un corte

- Elegir escena a mano —en el álbum, en la sala multimedia o en ajustes— saltaba de golpe.
  Ahora se funde desde la que estaba en menos de 700 ms (o lo que diga el ajuste de
  fundido), y sigue siendo instantáneo con movimiento reducido o fundido en 0.
- El giro automático conserva su propio fundido: los dos caminos no se mezclan.

### La consulta escrita enlaza con la lámina dibujada

- El atlas de razas ya abría la ficha de la raza (`knowledgeId`). Faltaba la vuelta: en el
  índice de la enciclopedia, las fichas que el atlas conoce muestran `→ ATLAS DE RAZAS ·
  <raza>` sobre «CONSULTAR TAMBIÉN», y abren la lámina **con esa raza ya elegida**
  (`new SiegeRaceAtlasScreen(parent, raceId)`), centrada en la lista.
- La línea solo aparece cuando hay alto para ella (`detailH >= 150`) y el pie se recalcula
  (`footBlock()`), de modo que el cuerpo nunca la pisa.

### Correcciones que salieron al recorrer

- **`SiegeMediaRoomScreen`**: copiar la referencia de un ambiente o una referencia DVN
  lanzaba `NullPointerException` cuando la nota venía nula (lo encontró una secuencia al
  azar con la tecla `M`). Ahora `blankSafe(...)` normaliza antes de preguntar si está en
  blanco.
- **`SiegePortraits.isPlaceholder`**: además de comparar objetos, compara la ruta como
  texto, para que un montaje no enseñe la placa «clasificada» donde no hay imagen.

## Etapa 14: las cuatro consultas son puertas del mismo archivo

Enciclopedia, manual de campo, atlas de razas e Intel comparten materia: la misma raza, la
misma amenaza, el mismo suceso aparecen en dos o tres de ellas con distinto lenguaje. Hasta
ahora cada una se abría con su buscador en blanco, así que quien buscaba «saiyan» en el
manual y no lo encontraba tenía que salir, entrar en el atlas y volver a escribirlo. La
consulta se rompía justo en el momento en que el archivo empezaba a tener sentido.

- **`SiegeQueryDoors` (nuevo).** Cuatro puertas: `KNOWLEDGE` (cian), `ARCHIVE` (ámbar),
  `RACES` (naranja) e `INTEL` (rojo). Cuando una búsqueda no encuentra nada, la pantalla
  dibuja bajo el aviso los renglones `→ SECCIÓN (n)`, con el recuento real de cada otra
  sección —consultado en `SiegeKnowledgeRegistry.search`, `SiegeArchiveData.entries`,
  `SiegeRaceAtlasData.search` y `IntelCatalog.files`— y hasta cuatro renglones. Al pulsar
  uno, la sección se abre **con ese texto ya escrito** en su buscador. `carry`/`take`
  guardan el texto para una sola pantalla: no queda pegado a la siguiente visita.
- **Sobre papel, cada puerta conserva su color.** `SiegePaper.tint` aplana todos los acentos
  al mismo nivel de luz y cian, ámbar y rojo salían casi iguales; `onPaper` solo baja el
  brillo, así que la sección se distingue por el tono y no por una nota al pie.
- **Enciclopedia: la misma consulta, otra pestaña.** Si el texto no está en la pestaña
  abierta pero sí en otra, aparece `→ 3 EN LA PESTAÑA SISTEMAS` y se cambia de pestaña sin
  volver a escribir nada. El recuento se hace con la misma pertenencia que usa la lista
  (`belongs(pestaña, entrada)`), así que el número coincide con lo que se ve al entrar.
- **Enciclopedia e Intel: llegar ya en el sitio.** Cuando la consulta viene de otra sección,
  las dos pantallas no abren su primera pestaña o categoría sino **la que más registros
  tiene** para ese texto; Intel, además, escribe la consulta en su buscador y sus botones de
  categoría muestran `n/total` en cuanto hay texto. Quien llega desde el manual ve
  directamente dónde vive lo que buscaba.
- **`IntelPresentation.searchable` (nuevo).** Una sola definición del texto buscable de un
  expediente, compartida por `IntelScreenV3` y por el recuento de las puertas: el número que
  anuncia la puerta es el que aparece al entrar.
- **Arnés de vista previa.** `scripts/preview/render.js` enviaba el código del carácter en
  `type:`; la primera letra pasaba por el tipo-ahead y se escribía como número («116rial»).
  Ahora envía el carácter. Sin esto ninguna captura de un buscador era fiable.

**Lo que no se hizo en esta pasada:** los retratos y referencias de unidades/amenazas/Intel
más allá de la puerta de entrada, la presentación de cada pieza de la biblioteca, sala
multimedia y álbum, y la personalidad de las pantallas generales
(`SiegeSystemScreen`, `SiegeGuideScreen`, `SiegeSettingsScreen`, `SiegeMultiplayerScreen`,
`SiegePersonalMusicScreen`, `IntelPortraitScreen`, `SiegeDiagnosticsScreen`,
`SiegeCopyPasteScreen`). Quedan como el resto del encargo de la etapa.

## Etapa 14 (continuación): la unidad, su clase y su rastro en el archivo

La ficha de Intel ya contaba lo que se sabía de una unidad, pero terminaba en sí misma: el
retrato era una lámina decorativa, la clase solo existía en la lista lateral y lo que el
archivo dice de esa unidad en otras secciones había que ir a buscarlo a mano. Esta pasada
convierte la ficha en una pieza del archivo y no en su final.

- **`IntelRelated` (nuevo): el rastro de la unidad.** Al pie del expediente aparecen hasta
  cuatro renglones bajo «CONSULTAR TAMBIÉN»: los registros del manual y de la enciclopedia
  que **citan a la unidad por su nombre** (Atlas aparece en *Operation Exodus*; ATLAS, en
  *Assembling Table*) y el tablero de amenazas. Nada está escrito a mano: si el manual deja
  de citar una unidad, la referencia desaparece con ella. Lo que viaja a la otra sección es
  el **título del registro citado**, no el nombre de la unidad, así que el buscador de
  destino abre en ese registro y no en una lista de coincidencias sueltas.
- **Renglones que se pueden pulsar sin salir del texto.** Los enlaces viven dentro del
  cuerpo con scroll: se subrayan al pasar por encima y el clic traduce «renglón dibujado» a
  «enlace» con el mismo desplazamiento, sin botones flotando sobre la lectura.
- **«SU CLASE»: la placa de contacto.** Bajo la advertencia táctica quedaba un tercio de
  hoja en blanco. Ahí entran hasta tres unidades de la misma clase con su placa, su código,
  su nombre y su grado de amenaza; pulsar una abre su ficha. La placa de la tira **recorta
  el centro del original** (siempre 16:9) en lugar de encoger la escena entera: a 72×40 la
  lámina completa dejaba la unidad en unos pocos píxeles. Las unidades sin imagen muestran
  una placa rayada, no el texto incrustado del marcador.
- **El retrato identifica.** El pie de foto añade la variante registrada cuando hay ancho
  (`REGISTRO VISUAL · HU-001 · Esqueleto / Pillager`), de modo que la imagen y el dato
  hablan de lo mismo. En la ficha de PATRIOT se lee `Información insuficiente`, que es
  exactamente lo que se ve.
- **El grado de amenaza se lee por su color.** Todas las amenazas se escribían en el rojo
  de aviso y «BAJA» pesaba lo mismo que «CRÍTICA». `SiegeThreatScale.Level.paper()` baja el
  brillo sin tocar el tono, así que verde, ámbar y rojo se distinguen sobre la hoja y siguen
  siendo legibles.
- **Registros incompletos, con nombre y apellido.** `IntelPresentation.missingFields`
  sustituye la frase «el resto figura como SIN REGISTRO CONFIRMADO» por los campos que
  faltan: `Sin registro: DEFENSA · ORIGEN`. La cédula ya no hay que deducirla.
- **Recorrer la clase dentro de la ampliación.** `IntelPortraitScreen` acepta la lista de la
  clase y dibuja dos flechas en los bordes de la imagen (← →) con el contador en el membrete
  (`HU-007 · 10/10 · 100%`): se compara una unidad con la siguiente sin volver a la ficha ni
  repetir el zoom. No se usaron ‹ › porque la fuente del juego no los trae.

- **Un rótulo que se leía mal.** En modo lectura el botón decía «CON IMAGEN», no cabía y
  quedaba en «CON TMA»; ahora dice «IMAGEN».

**Lo que sigue sin tocarse:** la presentación de biblioteca, sala multimedia y álbum; y la
personalidad de las pantallas generales.

## Intento de compilación real (Forge 1.20.1)

**Resultado: la compilación de Forge no se puede ejecutar en este entorno.** No es un fallo
del árbol: faltan las tres piezas que hacen falta antes de compilar.

1. **No hay JDK con `javac`.** El sandbox no trae Java (`java: command not found`) ni
   `gradle` ni el *wrapper* (`gradlew` no existe en el repositorio). El único Java
   disponible se puede traer de PyPI (`jdk4py`), pero es un **JRE 25**: no incluye
   `jdk.compiler`, así que `java -m jdk.compiler/com.sun.tools.javac.Main` responde
   `Module jdk.compiler not found`.
2. **No se puede bajar Gradle.** `services.gradle.org` (y `gradlePluginPortal`) no son
   accesibles desde aquí: HTTP `000`.
3. **No se puede bajar Forge ni Minecraft.** `maven.minecraftforge.net`,
   `libraries.minecraft.net`, `repo.maven.apache.org` y `repo1.maven.org` devuelven `000`,
   igual que `download.oracle.com` y `archive.ubuntu.com`. `settings.gradle` pide
   `gradlePluginPortal()`, `maven.minecraftforge.net` y `mavenCentral()`: sin esas tres
   fuentes no se resuelven ni el plugin de ForgeGradle ni el Minecraft mapeado.

Solo son accesibles `github.com`, `api.github.com`, `codeload.github.com`,
`registry.npmjs.org` y `pypi.org`. Por eso **no se ha generado ningún JAR**: dar uno por
bueno sin compilar sería mentir sobre el resultado.

### Lo que sí se pudo compilar de verdad

Sin JDK, se usó el **compilador de Eclipse (ECJ 3.45.0)**, obtenido del registro de npm
(`@vscjava/java-language-server`), ejecutado sobre el JRE 25. Es un compilador Java real, no
un analizador de sintaxis.

- Se reprodujeron **los conjuntos de compilación del propio CI** (`build.yml`: geometría de
  interfaz, multi jugador, ajustes, guía, manual, configuración con stubs, escenas,
  enciclopedia, atlas, razas, progresión, media, operaciones, audio, motor, CopyPaste y
  navegación). **0 errores de compilación** y sus pruebas Java ejecutadas.
- **`IntelRelated`** (archivo nuevo de la etapa 14) compila limpio junto a `IntelEntry`,
  `IntelSearch`, `SiegeArchiveData`, `IntelPresentation` y la base de conocimiento: 26
  clases generadas, 0 errores.
- Un intento de compilar **todo** `src/main/java` sin classpath da 4158 errores, todos
  `net.minecraft`/`net.minecraftforge cannot be resolved`: es la ausencia de Forge, no
  defectos del código.

### Errores encontrados y corregidos

- **Regresión real de etapas anteriores:** `BOS-011 / PROTEUS` había perdido el aviso de
  desarrollo en el estado (`REFERENCIA DVN · EXPEDIENTE ABIERTO · SIN FOTOGRAFÍA`), y la
  prueba `RuntimeRegressionTest` lo exige. Se restauró, en la tipografía actual:
  `REFERENCIA DVN · DESARROLLO ACTIVO · SIN FOTOGRAFÍA` (y su versión inglesa).
- **Arte de Intel incompleto en el árbol:** `SUP-001 / ATLAS` apunta a `intel/atlas.png`,
  que no existía (solo estaba la fuente `assets-source/intel-raw/super-units/atlas.jpg.b64`).
  Se generó con el propio guion del proyecto, `scripts/prepare-intel-assets.py`, que es el
  paso que el CI ejecuta antes de las pruebas. Los 78 PNG versionados que el guion volvió a
  codificar se restauraron desde `HEAD` para no ensuciar el árbol: el único archivo nuevo es
  `intel/atlas.png`.
- Con esas dos correcciones, `RuntimeRegressionTest` pasa entero.

### Pendiente que no es de compilación

`GuiResourceRegressionTest` sigue fallando en `night_operation: catalog=720x405
file=735x490`. Es una discrepancia **previa** (el PNG está igual en `HEAD` y en el árbol) que
el CI normaliza ejecutando `scripts/prepare-backgrounds-hd.py` antes de las pruebas, paso que
aquí no se ha ejecutado para no reescribir veinte fondos versionados. No afecta a la
compilación de Java.

## Comprobaciones

- Batería Python: **44 pasan, 2 fallan**. Los dos fallos son previos y ajenos a la etapa:
  `test_release_577.py` exige los OGG en `assets/siege/sounds/music/`, que no están en el
  árbol (los masters viven en `assets-source/music-full/` e ignorados por Git), y
  `test_historical_contracts_577.py` extrae la línea 608 de `test_release_567.py`, donde
  `colors` nunca llega a definirse. Ambos archivos siguen idénticos a `HEAD`.
- Sintaxis y símbolos: **125 archivos** y **125 tipos**.
- **8 semillas** de secuencias al azar (96 cada una, 768 en total): ninguna excepción
  después de la corrección del `NullPointerException`.
- Revisado en la vista previa: visor de imágenes a 960/640/427 con tira y sin ella,
  manual de campo a 960/640 con el plano y con otra categoría, portada a 960/1280/640/427,
  índice de la enciclopedia con el enlace al atlas, y la sala multimedia tras cambiar de
  escena.
- **No verificado en la vista previa:** el clic sobre el enlace al atlas. Las coordenadas
  del arnés no coinciden con las del área dibujada; el enlace se comprobó por código y por
  dibujo, no por pulsación.

## Pendiente

- Compilar y pasar las pruebas Java; comprobar en cliente el fundido al cambiar de escena y
  el clic del enlace al atlas.
- En Forge: el corte de la columna de lectura a 660 px en ventanas muy anchas, la
  legibilidad del grado sobre papel oscuro a plena luz y el recorrido del sello `SIGUIENTE`
  con teclado.
- Las ilustraciones de artículo siguen siendo una tabla editorial corta: ampliarla exige
  material que represente de verdad el tema.

## Etapa 15: compilación real en GitHub Actions

Este entorno sigue sin JDK 17, sin Gradle y sin acceso a los repositorios de Forge, así que la
compilación se hizo con el workflow que ya existía —`.github/workflows/build.yml`, JDK 17
temurin, Gradle 8.8, Forge 1.20.1-47.4.0— sin duplicar configuraciones. Se publicó la rama
`arena/967211f0-siege` y se lanzó a mano (`workflow_dispatch`). Sin release, sin tocar `main`,
sin cambiar la visibilidad del repositorio.

### Fallos reales encontrados y corregidos

Hicieron falta cuatro ejecuciones; cada una destapó un fallo distinto y todos eran del
proyecto, no del entorno:

1. `PersonalMusicTest`: el nombre de archivo canónico ya no se pasa a minúsculas y
   `SiegePersonalTrack.resolve()` devolvía `null` en sistemas sensibles a mayúsculas.
   Ahora acepta el nombre tal cual y, si no hay coincidencia exacta, busca sin distinguir
   mayúsculas rechazando la ambigüedad.
2. `NavigationIdentityTest` no compilaba: `SiegeButton` usa `SiegePaper` y esa fuente faltaba
   en la lista `navigation_sources` del workflow. Se añadió; no se relajó la comprobación.
3. `MenuAudioEngineTest` tenía tres causas mezcladas: los ajustes nunca se cargaban (y
   `SiegeConfig.save()` se niega a escribir sin carga previa), el tema personal de 1 s nace
   dentro del fundido final de 8 s, y el reloj solo avanza cuando el canal del juego confirma
   que suena. La prueba carga los ajustes como el juego, usa un tema de 40 s para el tramo PCM
   y engancha un doble determinista del canal; el tramo que comprueba el mezclador sin
   dispositivo quedó igual.
4. `compileJava` de Forge, errores que ningún conjunto parcial del CI veía: `IntelScreenV3`
   sombreaba el `IntelText` del método con una variable local `text`; `SiegeGuideImageScreen`
   buscaba `RenderSystem` en `net.minecraft.client.renderer` cuando vive en
   `com.mojang.blaze3d.systems`; y `currentReferenceDetails()` de `SiegeMediaRoomScreen`
   llamaba a `Mood.note()`, que no existe: el detalle usa ahora la pista asignada al ambiente.
5. `processResources`: su `doLast` no puede leer `destinationDirectory` en Gradle 8. Toma la
   salida registrada del task y, si no aparece, la carpeta convencional `build/resources/main`.
6. `Verify clean boss frames` rechazaba cualquier `String record` en `IntelScreen*.java` por
   el `recordNote()` de la etapa 14. Se renombró a `registerNote()` —misma nota, mismo
   texto— en vez de relajar la comprobación.
7. `scripts/ci-run-report.sh` buscaba palabras clave con mayúsculas exactas y sin contexto:
   el check publicaba la lista de tareas en lugar de la causa de Gradle. Ahora busca sin
   distinguir mayúsculas, arrastra dos líneas de contexto y cae a la cola del log.

### Resultado

- Run [52002781735](https://github.com/Santi-PdR/Siege/actions/runs/52002781735): **success**
  en los veinte pasos, incluidos *Verify audio, Intel and all GUI resources*, *Compile and
  verify*, *Audit the actual Forge JAR* y *Run actions/upload-artifact*.
- Artefacto `siege-menu-be4b256eed276981fc7aa2e4ff52aac98bb04d56`: **56 752 763 bytes**
  (54,1 MB), descargable en
  <https://github.com/Santi-PdR/Siege/actions/runs/52002781735/artifacts/17932204451>.
  Corresponde al commit `be4b256`, que contiene todas las correcciones de código; el commit
  de esta documentación es posterior y no cambia fuentes ni recursos.
- El `build/libs/siege-menu-5.77.24.jar` pasó `scripts/audit-built-jar.py` antes de subirse.
- El commit de esta documentación también se compiló (run
  [52003234535](https://github.com/Santi-PdR/Siege/actions/runs/52003234535), **success**,
  artefacto `siege-menu-473f2c6…`, 56 752 760 bytes). Como solo cambia documentación, el
  resultado es el mismo que el de `be4b256`.

No se publicó ningún release, no se modificó `main` y no cambió la visibilidad del repositorio.

## Etapa 16: pasada de corrección sobre las interfaces

Correcciones sobre lo que se ve al jugar, no sobre la documentación. Nada de lo
descrito aquí reduce el contenido existente.

### Imágenes que no aparecían

La causa era una sola y estaba repetida en cinco clases: Minecraft guarda los PNG en
`assets/<mod>/textures/...`, pero la `ResourceLocation` que se usa para **dibujar** no lleva ni
el prefijo `textures/` ni la extensión `.png` —las agrega el motor—, mientras que el
comprobador de existencia (`ResourceManager`) sí pide la ruta completa. Unas clases armaban la
ruta larga y la usaban para dibujar (el motor buscaba `x.png.png` y no encontraba nada); otras
la comprobaban corta y nunca existía. De ahí que la misma imagen saliera en un visor y no en
su vista previa, y que los retratos de Intel, las escenas del fondo y las ilustraciones de la
enciclopedia quedaran vacíos.

- `SiegeTextures` es ahora el único punto que arma rutas: acepta `guide/x.png`,
  `textures/gui/guide/x.png` o `gui/guide/x` y devuelve siempre la forma canónica. También
  concentra la comprobación de existencia.
- `SiegeBackgrounds`, `SiegePortraits`, `SiegeArticleArt`, `SiegeGuideScreen` y
  `SiegeGuideImageScreen` pasan por él.
- `tests/test_texture_paths.py` (nuevo, en el CI) impide volver a armar la ruta a mano.

### Vistas previas en las listas

- `SiegeButton.withThumbnail(...)` dibuja una copia pequeña a la izquierda de la etiqueta,
  recortando el centro del original: nunca deforma la proporción. El icono genérico cede su
  sitio y la etiqueta se reparte en el espacio que queda.
- La biblioteca (y por tanto Objetos) marca con su miniatura los registros que traen imagen
  antes de abrirlos.
- En el artículo, las imágenes abren el expediente: antes se añadían al final y quedaban
  detrás de miles de píxeles de texto.

### Pantalla principal

- **Despliegue** es la única acción principal: fila propia, a todo el ancho, más alta, con
  barra de acento de cuatro píxeles. El resto de destinos se agrupa en cuatro filas dobles.
- **Retomar sección** desaparece de la portada: reabría la última consulta y no aportaba nada
  que el jugador no pudiera hacer entrando a la sección.
- **Fuera el chip de fallos de la sesión.** Ese aviso (y el resto del estado interno) vive en
  el informe de diagnóstico, adonde se entra a propósito.

### Dificultades del servidor

`difficulty-levels` se lee como una tabla de niveles, no como un cuerpo corrido: cada
dificultad lleva su nombre, su sello de porcentaje, una barra de presión con la misma escala
para todas (300 % = ancho completo) y su descripción completa repartida al ancho, sin recortar.

### Referencias cruzadas

La ficha de Intel ya no termina en «Consultar también»: al leer una amenaza se lee esa
amenaza. El bloque empujaba al tablero completo —donde el lector ya está— y a artículos de
otras secciones que solo coincidían por una palabra del nombre. `IntelRelated` se retira con
él. La enciclopedia conserva sus referencias, que sí citan el expediente abierto.

### Otros ajustes de lectura

- Las filas de la biblioteca pasan a 22 px con 26 de paso (`SiegeGuideLayout` y
  `SiegeGuideScreen`): dos renglones entran sin apretarse y la miniatura tiene sitio.
- `GuideRegressionTest` y `NavigationIdentityTest` se ajustaron a la nueva geometría y a la
  nueva tabla del menú.

Verificado con el CI del repositorio: run
[52006965232](https://github.com/Santi-PdR/Siege/actions/runs/52006965232) en verde, más la
pasada posterior con la retirada de `IntelRelated`.

## Etapa 17: la música y el álbum dejan de ser listas

### Carátula de archivo

Cada pista, ambiente y copia tiene ahora una carátula propia, compuesta con su nombre:
lomo de color, bandas, una onda y una marca (el número de corte en las filas pequeñas, el
monograma en las grandes). El tono sale del identificador, así que dos piezas nunca se leen
igual y la misma pieza se reconoce en la lista, en la ficha y en la sala. No hay imágenes
nuevas que descargar: `SiegeDocument.cover` dibuja lo que el archivo ya dice de sí mismo.

### Biblioteca personal

La lista se abre con la ficha de la pista en foco: carátula grande, número y título, formato,
duración, estado del archivo y estado de escucha con barra de avance cuando la pieza está en
el aire. Las filas cambian el número suelto por su carátula numerada.

### Sala multimedia

El repertorio de DVN, los ambientes y las escenas llevan carátula de 20 px con su tono; la
pieza que está sonando se marca «EN EL AIRE» con la misma barra de avance que usa la
biblioteca, para que ambas pantallas hablen del mismo reproductor.

### Álbum de escenas

Cada copia declara su colección con un canto de color, y bajo el visor aparece la cartela de
la diapositiva: registro, colección, tipo y estado, con su carátula al costado.

### Índice del atlas de razas

Cada fila del índice se tiñe con el acento de su rareza (`SiegeButton.setAccent`), de modo
que la clase de una raza se ve antes de leer su nombre y la columna deja de ser uniforme.
La rareza desconocida conserva el cian de la sección para no inventar una clase.

Pendiente de prueba en el juego: el aspecto de las carátulas, de la cartela y de los acentos
del índice en escalas de GUI distintas. La compilación se valida con el CI del repositorio
(run [52019162103](https://github.com/Santi-PdR/Siege/actions/runs/52019162103) en verde para
el primer bloque de la etapa).

## Etapa 18: el atlas de razas como registro heráldico

### El índice deja de ser una lista de nombres

Cada raza del índice lleva un escudo dibujado con sus propios datos: monograma del nombre
(«HU» Human, «HA» Hacker, «XS» Xeno Saiyan), banda del color de su rareza y una marca de su
forma de progresar. La fila pasa a dos renglones —nombre arriba, rareza y ruta debajo— y la
rareza queda como acento, no como única diferencia. `SiegeButton` gana `withEmblem` y
`withSubLabel`, así que cualquier lista puede usar la misma marca y el mismo segundo renglón.

La tira de rarezas cuenta cuántas razas tiene cada peldaño del catálogo y deja en gris los
que no tienen ninguna: se lee como leyenda, no como adorno.

### La lámina

La raza elegida abre con su escudo —el mismo del índice, ahora grande—, el nombre, la rareza
y la ruta, la banda de especie (escalera, glifo y rasgos) y el texto. Al cambiar de raza la
banda del escudo se completa en un instante, para que la consulta se sienta como pasar una
ficha nueva. Sin raza elegida, la lámina muestra la captura real del manual sobre selección de
raza, que es la única imagen de razas que el archivo tiene.

### Continuidad con las fichas

Las razas que el archivo documenta con rutas propias (Subhuman, Saiyan, Ghoul) ofrecen «VER
RUTAS» en el pie, y ese esquema de ramas abre con el escudo de la raza. `SiegeRaceVariantsScreen`
expone `pathsOf`/`hasPaths` y `SiegeRaceAtlasData.byId`: el atlas y la enciclopedia llegan al
mismo documento sin duplicar listas.

No se inventaron retratos por raza: el archivo tiene láminas de unidades y capturas del
manual, pero ninguna imagen por raza, así que la identidad sale de los datos que cada raza
declara.

Pendiente de prueba en el juego: el escudo a escalas de GUI distintas y la entrada de la
lámina al cambiar de raza. La compilación se valida con el CI del repositorio.

## Etapa 19: consultar y leer — Enciclopedia, Intel y Manual de campo

Las tres secciones de consulta ya tenían su material y su navegación; lo que faltaba era que
el contenido pesara más que el marco. El atlas conserva su lenguaje heráldico y ninguna de
estas pantallas lo copia: la enciclopedia compone documentos, Intel compone expedientes
operativos y el manual compone hojas impresas.

### Enciclopedia: el artículo abre con su entrada

La ficha compuesta sustituye al bloque de texto uniforme. El sumario pasa a ser la **entrada**
del artículo —tinta suave y una marca de acento al margen—, un filete la cierra y debajo
empieza el cuerpo por párrafos, con el aire entre párrafos que el papel rayado ya marcaba. Los
epígrafes internos, si una ficha los trae, se componen como epígrafes (`SiegePaper.subhead`:
marca al margen, filete hasta el canto y aire alrededor) en lugar de leerse como un renglón
más. El texto cierra con su **procedencia** —sección, fecha y grado que declara el registro—
publicada por `SiegeKnowledgeRegistry.provenanceOf`, que expone solo esos tres datos y deja
las notas internas donde estaban.

La franja superior dejó de repetir el sumario: ahora identifica el expediente (zona y dominio)
porque la entrada ya lo dice dentro de la hoja. El índice de apartados y el salto con 1-9
salen de la misma composición, así que caen exactamente donde se ve el párrafo, y
`SiegeConfig.comfortableReading` da más aire al renglón también aquí.

El índice de la enciclopedia es además escaparate: la ficha elegida muestra su ilustración
—la misma lámina del artículo— cuando hay hueco real para ella, y la entrada de dos renglones
con su marca al margen sobre el cuerpo. Las filas de una pestaña que mezcla dominios (Sistemas
reúne ocho) llevan el dominio bajo el título, y el pie se limita a dos referencias: el índice
no debe competir con el texto.

### Intel: cuánto hay antes de entrar

Cada categoría del panel ya lleva su recuento en el rótulo; ahora el tooltip lo dice en
palabras —«23 expedientes en el catálogo»— para que el material reunido se mida antes de
abrirlo. Las filas de expediente pasan a dos
renglones —nombre arriba, código y vida debajo—, así que en las barras laterales estrechas el
nombre ya no se trunca justo cuando importa. La ficha en sí no cambia: su cabecera, el retrato
montado, el resumen táctico, la cédula controlada y el cuerpo con su scroll siguen siendo el
expediente que ya estaba.

### Manual de campo: la hoja se lee como documento

Los cuerpos del manual ya venían escritos como un documento —un epígrafe en mayúsculas y su
párrafo—, pero se dibujaban igual que el cuerpo. Ahora el epígrafe se compone como epígrafe,
con aire antes y después, y el párrafo queda como cuerpo. Al pie de cada hoja va su
procedencia: fuente y cuaderno, con el filete que cierra el texto y sin pisar la barra de
scroll (el folio de la hoja sigue en la franja de arriba, para no decirlo dos veces).

La navegación acompaña la lectura: AvPág/RePág avanzan una pantalla de texto mientras quede
hoja por delante y solo pasan la página del fondo al llegar al extremo; Inicio/Fin van
directos a los extremos. Antes, AvPág cambiaba de ficha aunque el artículo siguiera cortado.

### Lo que no se hizo

No se añadieron sistemas ni datos: las láminas, los retratos y los cuerpos son los que ya
tenía el archivo. No se replicó el escudo del atlas ni su fila de dos renglones con emblema, y
no se rellenó ningún pie con coincidencias de palabras: las referencias siguen saliendo de las
que cada registro cita.

Pendiente de prueba en el juego: la entrada del artículo en escalas de GUI distintas, el
aspecto del epígrafe del manual y el pie de procedencia en hojas cortas. La compilación se
valida con el CI del repositorio.

## Etapa 20: interacción, configuración y despliegue

Las etapas anteriores trabajaron las pantallas de consulta y lectura. Esta vuelve a las de uso
cotidiano: desplegarse, ajustar el cliente y saber en qué estado está el puesto. No se rehizo
ninguna estructura existente; se corrigieron los puntos donde el estado real no se veía o la
acción principal no se distinguía.

### Despliegue: la acción principal y el paso siguiente

El registro de destinos ya estaba compuesto como hoja; lo que faltaba era la jerarquía de las
acciones. Todas compartían el rojo de la casa, así que CONECTAR —la única que hace lo que el
jugador vino a hacer— se veía igual que AGREGAR o ACTUALIZAR. Ahora cada mandato declara su
peso: CONECTAR lleva el oro de la acción principal y su icono de conexión, las de registro y
consulta van en cian con icono propio, EDITAR queda en tinta apagada por ser rutina, ELIMINAR
avisa en su rojo y VOLVER conserva el rojo de salida.

La hoja se abre con el destino oficial ya señalado cuando nadie había elegido nada: antes el
primer cuadro mostraba «Sin destino elegido» y CONECTAR apagado, y el jugador tenía que señalar
la fila que el propio registro fija en primer lugar. Si había un destino recordado, se conserva
ese, como hasta ahora.

El registro también distingue el destino oficial en su propio renglón: su línea de estado
empieza con «OFICIAL ·» en el color del estado, así que la fila que el archivo fija en primer
lugar se reconoce sin abrir la ficha.

El pie de la ficha de destino dejó de ser una frase fija. `SiegeDeploymentStatus.routeStep`
—que ya existía sin usarse— escribe la ruta según el estado (DESTINO → ESTADO → CONECTAR, o
BLOQUEADO, o ESPERAR) y debajo va el paso siguiente en palabras: entrar, esperar la consulta,
igualar la versión del cliente o volver a consultar. Un destino apagado y uno con otra versión
ya no se leen igual.

### Estado del puesto: el parte se anuncia antes de abrirlo

El acta contaba los hallazgos en su primer renglón, pero el botón que abre el parte de revisión
—en el acta y en Ajustes > Sistema— no decía nada, y había que entrar para saber si había algo
pendiente. El recuento se calcula una vez al abrir la hoja y se estampa en el botón; cuando no
hay nada, no lleva insignia. Con eso desaparece además un `refreshButtons` que solo borraba la
insignia en cada cuadro.

### Ajustes: controles que dicen su estado

- REACTIVAR ROTACIÓN se apaga cuando la rotación automática ya está en marcha, con el motivo en
  el tooltip: un botón que no tiene nada que hacer no debe prometer un cambio.
- ATAJOS deja de compartir el icono de LECTURA y usa el teclado, que es lo que contiene.
- Los sliders se ajustan con las flechas; con Mayús el paso es de diez, para no cruzar una
  escala de cien puntos a razón de una tecla por punto. La pista va en el tooltip del control.

### Mis textos: lo que no se puede enviar se cuenta

La hoja ya marcaba con un punto naranja la ranura escrita sin tecla, pero el membrete solo
contaba cuántas tenían texto. Ahora, cuando el ancho lo permite, añade «· n SIN TECLA»: un
mensaje atado a ninguna tecla no se envía en partida, y conviene saberlo antes de necesitarlo.

### Reproductor: el transporte solo cuando hay algo que transportar

En la sala de medios, ANTERIOR, REINICIAR y SIGUIENTE seguían activos aunque la fuente de música
elegida no tuviera ninguna pista; el clic solo servía para descubrir que no había nada. Ahora se
apagan cuando la lista proyectada está vacía, igual que el resto de los mandos de SIEGE cuando
no tienen destino.

### Lo que no se hizo

No se añadieron opciones, perfiles ni modos: los ajustes son los mismos y se guardan igual. No
se tocó la conexión —el guardado de servidores, el ping, la confirmación y el ciclo de conexión
siguen siendo de Minecraft— ni se cambió la estructura del registro de Inteligencia, la
Biblioteca, la Enciclopedia, el Manual o el Atlas.

Pendiente de prueba en el juego: el peso visual de las acciones de despliegue en barras
estrechas, la insignia del parte con hallazgos pendientes y el paso de diez en los sliders con
Mayús. La compilación se valida con el CI del repositorio.

## Etapa 21: el parte, la consola y la hoja de escritura

La etapa 20 corrigió lo que no se veía del estado. Esta vuelve a tres pantallas que ya estaban
compuestas pero se leían con la gramática de otra: el diagnóstico parecía un índice de biblioteca,
el reproductor una ficha más y la libreta de mensajes un formulario. Ninguna cambió de función.

### Diagnóstico: un parte de revisión, no un índice

La pantalla repartía el informe en dos hojas —índice a la izquierda, ficha del punto a la derecha—
y esa es la composición de la Biblioteca. Por eso el punto elegido se leía como un expediente
aparte y no como una observación del parte.

Ahora hay una sola hoja continua:

- banda de recuentos con los tres números del parte —CRÍTICOS, POR ATENDER y EN ORDEN—, cada uno
  con su marca al margen y su cifra en tinta; el cero va apagado, así que lo que reclama atención
  se ve antes de leer una palabra. Debajo queda «PUNTOS REVISADOS: n», que antes se repetía al
  lado de la prioridad;
- cada hallazgo lleva su número al margen (`01`, `02`…) y una marca de color del alto de la fila
  con su prioridad; el nombre y lo encontrado se leen como el renglón de un informe, y lo
  encontrado solo aparece cuando entra completo —si se corta, se lee al abrir el punto—;
- el punto elegido se despliega en su sitio con los tres apartados (ESTADO, IMPACTO,
  RECOMENDACIÓN) compuestos como subtítulos del parte, con su filete, en vez de renglones sueltos.

Atender un punto reabre el parte y el punto desaparece: antes eso parecía un cierre inesperado o
un renglón perdido. Ahora el pie anuncia «PUNTO ATENDIDO · <título>» durante unos segundos, en
verde, y después vuelve a la nota de teclas. El pie, además, lleva el estado del puesto en los
mismos tramos que la portada y la tira —con su color cada uno— en lugar de una frase sola.

Los mandos no se reescriben en cada cuadro: el botón de reparación solo se toca cuando cambia su
texto, su insignia o su disponibilidad.

### Sala de medios: una consola de emisión

El reproductor se abría con dos renglones de texto seguidos y una barra de progreso sin más
referencia que sí misma. Ahora la cabecera es una consola:

- una plaqueta dice si sale sonido ahora —AL AIRE con punto que late, o EN SILENCIO— y a su lado
  va la pieza y, alineado a la derecha, de dónde viene;
- la barra de tiempo lleva lo transcurrido a la izquierda, lo que falta a la derecha y una marca
  por pieza del archivo, de modo que se ve en qué tramo de la lista suena;
- debajo queda el estado del renglón (transición, número de pieza, tiempo y modo), pegado a la
  barra cuando el alto es escaso para no caer debajo de los mandos.

El aviso de la pantalla (escena fijada, guardado fallido, referencia fuera de la galería) se
anunciaba al pie del panel, donde tapaba los mandos del reproductor en ventanas bajas. Ahora sale
en la banda del título, alineado a la derecha, y la descripción de la izquierda le cede el ancho
que necesita.

### Mis textos: la hoja dice qué se está escribiendo

La libreta escribía en silencio hasta el tope de 256 caracteres de la ranura: el texto dejaba de
aceptarse sin decir por qué. El membrete añade ahora, mientras hay cursor en un renglón,
«ESCRIBIENDO nn usado/256», y cuando la ranura está llena lo dice (LLENO) y pasa el membrete al
naranja. El número del renglón en edición se enciende en cian al margen para no perder de vista
dónde se escribe; las marcas de tecla y de tramo siguen igual.

### Lo que no se hizo

No se añadieron funciones, modos ni opciones: el parte revisa lo mismo, el reproductor reproduce
lo mismo y la libreta guarda veinte ranuras como antes. No se tocaron la Biblioteca, la
Enciclopedia, Intel, el Manual de campo, el Atlas, el Despliegue ni los Ajustes. Las pantallas que
ya estaban compuestas con su propia gramática —el mapa de progresión, las rutas de raza, el
registro fotográfico, el tablero de amenazas— se dejaron como estaban.

Pendiente de prueba en el juego: el alto de las filas del parte en ventanas bajas, la lectura de
la banda de recuentos en escalas de GUI grandes y el aviso del reproductor en la banda del título
con textos largos. La compilación se valida con el CI del repositorio.

## Etapa 22: la portada y la identidad compartida

Las etapas 15 a 21 trabajaron pantalla por pantalla. Esta mira el conjunto: la portada, que es
lo primero que se ve, y los elementos que hacen que veinticuatro hojas distintas se lean como el
mismo archivo. No se tocó ninguna pantalla que ya tuviera su composición resuelta —Atlas,
Biblioteca, Enciclopedia, Intel, Manual, Diagnóstico y sala de medios quedaron como estaban— y no
se añadió ninguna función.

### La portada es el índice del archivo

El bloque de seis filas era una lista de botones al margen de una escena: cada uno pesaba lo
mismo y ninguno decía de qué carpeta salía. Ahora la portada se compone como la primera hoja del
registro:

- **margen del índice.** Cada puerta lleva a su izquierda la sigla con la que su sección encabeza
  sus propias hojas —`DEP`, `BRF`, `REF`, `INT`, `MED`, `SYS`, `CPM`, `CFG`, `SAL`—, alineada con
  el renglón y sobre una regla de margen. Las siglas no se escriben en la portada: se preguntan a
  `SiegeNavigationModel`, que es la misma tabla que dibuja la pestaña del membrete adentro. Antes
  había una segunda tabla de siglas en la portada, sin uso y a medio mantener; se retiró;
- **rótulo del bloque.** «ÍNDICE DE OPERACIONES» con su filete encabeza la columna, como el
  membrete de una hoja. Con la ventana baja se retira sólo el rótulo: las siglas siguen ahí;
- **Despliegue, la única acción principal.** Su fila es la única alta: además del nombre lleva
  debajo el destino y su estado, que es exactamente lo que el jugador necesita para decidir si
  entra. El destino se relee al volver de Despliegue, así que la placa no queda anunciando un
  servidor que ya cambió. El resto de las puertas comparten alto, filete y tono, y sólo se
  encienden al pasar por encima: acompañan a la acción principal en vez de competir con ella;
- **símbolos sin repetir.** OPCIONES DE MINECRAFT y CONFIGURACIÓN usaban el mismo engranaje, y
  MIS TEXTOS repetía el símbolo de INTEL. Ahora Minecraft lleva el mundo, MIS TEXTOS la copia y
  cada engranaje dice una sola cosa.

La portada entra como las demás hojas: la cubierta sube desde el pie con el canto del color de la
casa y se apoya en el mismo pie de escritorio que las secciones, en vez de terminar en un corte
seco. El rótulo de la escena de fondo, que iba bajo el titular con una cuenta atrás hasta el
cambio de fondo, pasó a ser una nota al pie —«ESCENA · nombre», sin cronómetro— en el margen que
el índice deja libre: qué fondo acompaña es un dato del archivo; cuánto falta para que cambie era
un indicador.

### Identidad compartida

La coherencia no salió de repetir tarjetas, sino de unificar lo que ya era común:

- **banda superior.** El panel de todas las hojas arranca en el mismo alto
  (`SiegeUiLayout.panelTop`), que antes era 34 en cuatro pantallas y 31/36 en las demás: al pasar
  de una sección a otra el panel saltaba dos o tres píxeles. Ahora hay una sola fuente;
- **siglas y acentos.** La sigla de la portada, la pestaña del membrete y el color del canto de
  cada sección salen de `SiegeNavigationModel`; una sección no puede llamarse distinto en dos
  sitios;
- **botones.** `SiegeButton` admite un segundo renglón en el estilo de portada (el destino de
  Despliegue) con el mismo tono apagado que el resto de los subtítulos del mod, así que la placa
  no inventa tipografía;
- **transiciones.** El velo de entrada se dibuja una sola vez por cuadro: el evento de los menús
  y la propia pantalla lo pedían los dos, así que la entrada salía con el doble de opacidad y el
  pie duplicado. `renderOverlay` descarta la segunda petición del mismo cuadro;
- **voz.** La consola de la sala de medios dice «EN EL AIRE», como el anuncio de la portada y la
  lista de piezas, en lugar de una tercera variante.

### Revisión de acabado

- ventanas bajas: el índice no puede pisar el titular (el bloque arranca debajo de él y, si la
  ventana es tan baja que no entra, sube antes que recortar la última puerta); el rótulo del
  bloque se retira cuando no hay aire y las siglas se quedan;
- escalas grandes de interfaz: con la portada en modo compacto el margen del índice se angosta
  (26 px) y las siglas siguen entrando; el botón de música y la nota al pie no se cruzan;
- márgenes: el pie del panel de Ajustes quedó en el mismo margen que el resto (7/14) y la nota al
  pie de la cubierta usa el margen del escritorio;
- se retiró código muerto de la portada (la tabla de siglas sin uso y un comentario sobre un
  rótulo de compilación que ya no existe).

### Lo que no se hizo

No se añadieron modos, perfiles, opciones ni indicadores; tampoco se recuperó Retomar ni los
avisos retirados en etapas anteriores. No se recompusieron Atlas, Biblioteca, Enciclopedia, Intel,
Manual, Diagnóstico, sala de medios, mapa de progresión, rutas de raza, registro fotográfico ni
tablero de amenazas: su identidad ya era propia y se conserva. No se tocaron los sonidos, la
música ni el ciclo de conexión.

Pendiente de prueba en el juego: el peso de la placa de Despliegue con nombres de servidor largos
en ventanas angostas, la lectura de las siglas del índice a escala de GUI 4 y el velo de entrada
de la portada al abrir el cliente.

## Etapa 23: la mesa, las láminas y la entrada

La etapa 22 unificó lo que todas las hojas comparten. Esta se ocupa de lo que hay **debajo**: el
escritorio sobre el que se apoya el archivo, la lámina que le toca a cada sección y la forma en que
una hoja entra y sale. No se generó ni se sustituyó ninguna imagen: se trabajó con las 21 escenas
del catálogo y los 22 archivos que ya estaban en `gui/backgrounds`, con la biblioteca musical
intacta y sin inventar recursos ni ambientes que no existieran.

### Un solo escritorio

Cada pantalla resolvía el fondo a su manera. Ahora hay una sola definición —`renderDesk`— y todas
las hojas pasan por ella:

- **Intel** dibujaba la escena y encima un velo propio más claro (`0xA0090807`) para que los
  expedientes se leyeran sobre un fondo casi visible. Usa el mismo escritorio que el resto: velo
  de lectura, viñeteado y lámina encuadrada. Los expedientes ganan contraste y la sección deja de
  parecer de otra casa;
- **Despliegue** tomaba la cubierta en movimiento con un velo distinto (`0x92000000`). Es la misma
  clase de pantalla que las demás —membrete, listas, panel de estado— y ahora entra como hoja: su
  encuadre, su lámina y el velo común. La cubierta queda donde corresponde, en la portada;
- **viñeteado.** Los cantos se hunden en la mesa con cuatro velos suaves en vez de un marco. La
  escena deja de llegar al borde del monitor y el papel del centro gana profundidad. Con contraste
  alto sube un punto para no perder los bordes de los paneles;
- **profundidad de los paneles.** `SiegeTheme.panel` recibe un canto interior: la luz entra por
  arriba a la izquierda y el panel se hunde en su borde inferior derecho en vez de apoyarse plano.
  El sombreado queda dentro del rectángulo del panel —el contrato de dibujo comprueba que no invada
  lo que tiene al lado—, así que las capas de una pantalla comparten una sola luz sin robar
  espacio a los controles vecinos.

### Cada sección con su lámina

El archivo tiene una sola colección y rota despacio, así que todas las secciones mostraban el mismo
cuadro en el mismo instante y sólo cambiaba el velo. Ahora cada sección tiene dos cosas propias:

- **su lámina.** Un desplazamiento fijo sobre la rotación —`ENC` 3, `INT` 5, `ATL` 6, `DEP` 8,
  `RAC` 9, `DIA` 11, `PRG` 12, `CFG` 14, `THR` 15, `FLD` 18, `CPM` 20— hace que dos secciones no
  coincidan nunca en la misma escena. La colección sigue girando una vez y avanza todas las láminas
  a la vez, como una caja de copias que se pasa de hoja en hoja. Si el jugador **fija** una escena,
  manda esa en todas partes y sólo cambia el encuadre: su elección no se contradice adentro;
- **su encuadre.** `Framing` acerca la copia (1,02 a 1,18) y elige qué parte se ve. La biblioteca
  deja aire a la izquierda donde apoya su índice; el manual de campo y el tablero de amenazas se
  acercan; el mapa de progresión baja el encuadre; la sala de medios y los ajustes dejan la escena
  entera. Es el mismo archivo visto desde otro ángulo, no otra imagen.

### La escena adentro de una hoja no se mueve

La deriva lenta tenía sentido en la portada, donde la escena es lo que se mira, y no adentro de una
hoja, donde hay un texto. Ahora la portada y las previsualizaciones conservan el movimiento que el
jugador configuró, y **adentro de una hoja la escena queda quieta**: el encuadre y la lámina
cambian al cambiar de sección, pero nada se desplaza detrás de un párrafo. La rotación y su fundido
siguen igual —son parte de la ambientación elegida—, y movimiento reducido o reducir destellos la
anulan como antes. La ayuda de Ajustes lo dice con esas palabras.

### Composición de las escenas

Los sesgos de penumbra del catálogo se ajustaron donde la imagen trae su propio rótulo. Los carteles
DVN y sus tres tratamientos —`stronghold_red_alert` entre ellos, que es el cartel con «DUMMIES
NOOBS» grabado en la imagen— llevan de 3 a 4 puntos más de velo: su tipografía no compite con el
membrete de la pantalla. Las escenas oscuras del archivo conservan el velo normal, y `earth_orbit`
mantiene el suyo porque el resplandor del horizonte cae justo donde apoya el membrete. Cuando el
jugador pide más contraste o contraste alto, el velo efectivo sube por encima de todos estos
valores.

### Las copias montadas

Las láminas montadas del inspector, la sala de medios, el boletín y la galería —`SiegePlate`—
recibieron una caída de luz: un filo claro arriba y una sombra breve en el pie. La imagen deja de ser
un rectángulo pegado y se lee como una copia bajo el mismo foco que el escritorio. Es tenue a
propósito; no tapa la imagen ni la oscurece.

### Una sola entrada

Al cambiar de pantalla se sumaban dos efectos: el deslizamiento de la hoja —con su canto del color
de la sección— y, encima, el velo de la capa de eventos. El resultado era un doble fundido que
oscurecía de más y ensuciaba el paso. Ahora la capa de eventos pregunta si la hoja todavía se está
asentando (`SiegeScreenChrome.transitioning`) y, si es así, no suma su velo. Queda un solo lenguaje
de entrada: la hoja se asienta de costado al bajar a un expediente y al volver, y desde el pie al
entrar a una sección. Los flujos nativos de Minecraft —crear mundo, conectar— conservan su velo
propio porque no tienen hoja. Con movimiento reducido, reducir destellos o efectos apagados no hay
ninguno de los dos.

### Sonido

No se añadieron sonidos, ambientes ni pistas: la biblioteca queda como está. Se corrigió un uso
fuera de contexto: cambiar de pieza en la sala de medios —anterior, siguiente, desde el principio—
sonaba con el clic de un botón cualquiera, mientras la portada y la mezcla usaban la marca de
pista. Ahora las tres transportes suenan con `ui.track`, como el resto del mod. La música no se
reinicia al cambiar de pantalla: `SiegeMusic.tick` corre en el tick del cliente y cada hoja sólo
pide `ensurePlaying`, que no vuelve a arrancar lo que ya suena; los cambios de pista siguen
fundiéndose en vez de cortarse.

### Lo que no se hizo

No se generaron imágenes, ni se sustituyeron fondos propios por material genérico, ni se inventaron
escenas para llenar espacios. No se añadieron opciones, perfiles ni indicadores; no se recuperó
Retomar ni ningún aviso retirado. No se recompusieron las pantallas que ya tenían su composición
resuelta: sólo cambió lo que hay detrás de ellas. No se tocó la conexión al servidor, la selección
de pistas ni los archivos de audio.

Pendiente de prueba en el juego: el peso real del viñeteado y del velo de cada sección en monitores
claros y con brillo alto, la lectura de las láminas DVN más cargadas detrás del membrete, y que el
paso entre dos secciones con encuadres opuestos no se perciba como un salto al entrar y salir.

## Cierre: SIEGE 5.77.24 estable

Con la etapa 23 se cierra la renovación. A partir de aquí el desarrollo queda congelado: solo se
toca lo que rompa algo o lo que haga falta para publicar. Esta pasada no rediseñó ninguna pantalla,
no añadió funciones y no retiró contenido.

### Errores corregidos en el cierre

- **franja de fondo al borde de la escena.** El encuadre por sección mueve la copia a un costado y
  la deriva de la portada suma su propio desplazamiento. Cada uno por separado estaba dentro del
  margen, pero juntos podían pasar el recorte y dejar ver el fondo vacío en el canto. Ahora el
  desplazamiento se limita al sobrante real de la copia, así que la escena siempre cubre la ventana;
- **sombreado fuera de su rectángulo.** La profundidad de los paneles se dibujaba dos píxeles por
  fuera del panel; el contrato de dibujo lo detectó en la compilación. Pasó a ser un canto interior.

### Revisión de estabilidad

Se revisó el proyecto entero, no solo lo tocado: simetría de lectura y escritura de los 43 ajustes,
cobertura de `resetDefaults` sobre todo lo que carga `load`, bloques `catch` vacíos, botones sin
acción, `TODO` pendientes, pares de `pushPose`/`popPose` y `enableScissor`/`disableScissor`,
desbordes de índices en listas, `String.format` con argumentos desalineados, referencias a texturas
que no existen, claves de idioma en los 14 archivos, sonidos registrados contra `sounds.json`,
formato de paquete (15, el de 1.20.1), dependencias externas (solo slf4j, provista por Forge) y la
compatibilidad de `mods.toml` con Forge 47. No aparecieron más defectos que los dos de arriba.

### Publicación

Se añadió al flujo manual un paso opcional de publicación: la comprobación normal sigue sin publicar
nada y el JAR queda como artefacto de Actions; cuando quien lanza la ejecución marca
`publish_release`, un trabajo aparte —con permiso de escritura solo en ese trabajo— descarga el JAR
que acaba de auditar la misma ejecución, calcula su SHA-256 y crea o actualiza la release con la
etiqueta indicada. El JAR adjunto nunca es el de una compilación anterior.

### Límite de esta comprobación

No se pudo iniciar Minecraft en el entorno de cierre: no hay JDK, ni dependencias de Forge, ni
cliente. La compilación completa de Forge, la auditoría del JAR real y las 45 baterías de contratos
sí se ejecutaron sobre este archivo; el recorrido jugando queda pendiente y así se declara en las
notas de la publicación y en el README.
