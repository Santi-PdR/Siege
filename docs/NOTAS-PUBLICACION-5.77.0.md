# SIEGE 5.77.20 — versión estable

**Eternal Craft: SIEGE Menu 5.77.20** para **Minecraft 1.20.1 · Forge 47.x · Java 17**.
Mod de cliente: no se instala en el servidor, no cambia el protocolo ni toca los mundos.

Este es el cierre de la renovación: veintitrés etapas de trabajo sobre interfaz, contenido,
legibilidad, movimiento, sonido y estabilidad, sin funciones nuevas en las últimas etapas y sin
recursos inventados. Las 21 escenas, los sonidos, la música aprobada y todas las secciones siguen
siendo las del proyecto.

## Qué cambia frente a 5.71.0

**Portada e identidad**
- La portada funciona como índice del archivo: sigla de cada sección al margen, rótulo del bloque,
  Despliegue como única acción principal con su destino y su estado, y símbolos que no se repiten.
- El membrete, las siglas y el acento de cada sección salen de una sola tabla
  (`SiegeNavigationModel`): una sección no puede llamarse distinto en dos sitios.
- Banda superior, márgenes y pie unificados en todas las hojas; el rótulo de la escena pasó a ser
  una nota al pie sin cronómetro.

**Fondos, escenas y ambientación**
- Un solo escritorio: la escena de la sección, su velo de lectura, viñeteado y pie de mesa. Intel
  y Despliegue dejaron su tratamiento propio y usan el mismo.
- Cada sección tiene su lámina del archivo y su encuadre; la portada conserva la deriva lenta y las
  hojas se quedan quietas para no competir con la lectura.
- Sesgos de penumbra por escena: los carteles DVN y sus tratamientos llevan más velo porque traen
  su propio rótulo dentro de la imagen.
- Las copias montadas (inspector, sala multimedia, boletín, galería) llevan caída de luz y
  filete, como copias puestas bajo el mismo foco.

**Transiciones y accesibilidad**
- Una sola entrada por cambio de pantalla: la hoja se asienta y el velo de la capa de eventos no
  se suma encima. Movimiento reducido y reducir destellos desactivan entrada, deriva y fundidos.
- Contraste, penumbra de paneles y movimiento se pueden ajustar; `autoContrast` y contraste alto
  elevan el velo efectivo por encima de los valores por escena.

**Contenido y sistemas**
- Biblioteca de referencia, Enciclopedia, Intel, Manual de campo, Atlas táctico, Atlas de razas,
  Mapa de progresión, Tablero de amenazas, Diagnóstico y Sala multimedia conservan su composición
  propia y su contenido.
- Música: la biblioteca aprobada sigue igual; la selección se guarda por clave estable y los
  cambios de pista se funden en vez de cortarse. El transporte de la sala multimedia usa la marca
  de pista.
- Música personal (opcional): adopción de WAV/OGG/MP3/M4A/FLAC/OPUS/AAC desde una carpeta local,
  conversión con ffmpeg cuando hace falta, originales preservados y verificación de las herramientas
  antes de descargarlas.
- CopyPasteMod conserva sus ranuras, sus teclas y el guardado con aviso de fallo.

**Estabilidad de esta versión**
- Se corrigió un recorte de la escena que, con el encuadre por sección y la deriva de la portada,
  podía dejar ver una franja del fondo vacío en el canto.
- Se corrigió un sombreado de panel que se dibujaba fuera de su rectángulo.
- El velo de entrada doble, el sonido de transporte fuera de contexto y el sesgo de penumbra de los
  carteles DVN se corrigieron en las etapas finales.

## Requisitos

- Minecraft **1.20.1** con **Forge 47.x** (probado contra 47.4.0).
- **Java 17**.
- Solo cliente. No hace falta el mod en el servidor.

## Instalación

1. Cierra el juego.
2. Quita de `mods/` cualquier `siege-menu-*.jar` anterior: dos versiones a la vez no arrancan bien.
3. Copia el JAR de esta publicación en `mods/`.
4. Inicia el perfil de Forge 1.20.1.

No descomprimas el JAR. Los ajustes viven en `config/siege-client.properties` y la biblioteca
personal, si la usas, en su propia carpeta del cliente.

## Qué se comprobó antes de publicar

- Compilación completa de Forge (`gradle build`) sobre 1.20.1-47.4.0, en el mismo run que produjo
  este JAR.
- Auditoría del JAR real: manifiesto, `mods.toml` con la versión expandida, `pack.mcmeta`,
  `sounds.json` contra los OGG incluidos, decodificación de audio, dimensiones de las imágenes, las
  21 escenas del catálogo, los 14 archivos de idioma y los recursos de Third Justice.
- 45 contratos de Python y los conjuntos de pruebas Java del repositorio (diseño adaptable,
  navegación, configuración, catálogo de escenas, contenido de cada sección, recursos de interfaz).
- Comprobación de sintaxis de los 126 archivos Java y de símbolos propios.

## Limitaciones conocidas

- **No se pudo iniciar Minecraft dentro del entorno donde se cerró la versión.** La compilación, la
  auditoría del JAR y las pruebas automáticas son reales; el recorrido jugando no lo es. Queda
  pendiente de una pasada manual: peso del velo y del viñeteado en monitores con brillo alto,
  lectura de las láminas DVN más cargadas detrás del membrete, y el salto de encuadre al pasar entre
  dos secciones opuestas.
- La música personal que llega por enlace necesita `yt-dlp`; la conversión local necesita `ffmpeg`.
  Las herramientas se descargan solo con confirmación y se verifican por SHA-256. Sin ellas, el
  resto del mod funciona igual y la pantalla lo dice.
- Las tres pistas opcionales (`arc_enemy`, `a_stranger_i_remain`, `receive_you_the_hyperactive`) solo
  aparecen si su master está presente al compilar; esta publicación incluye la biblioteca aprobada
  del proyecto y las cuatro pistas base.
- En ventanas extremadamente pequeñas algunas listas muestran menos filas y el rótulo de la portada
  se retira antes que las siglas; es el comportamiento previsto, no un fallo.
- El mod es de cliente: en un servidor con otros mods no valida versiones ajenas
  (`IGNORE_SERVER_VERSION`).

---

## English summary

**SIEGE 5.77.20** is the stable release of the menu overhaul for **Minecraft 1.20.1 / Forge 47.x /
Java 17**. Client-side only. It unifies the shared desk background, gives every section its own
plate and crop, keeps scenes still while reading, removes the double entrance fade, and fixes a
scene-crop gap plus a panel shadow that drew outside its rectangle. All original artwork, sounds,
music and features are preserved. Full Forge build, JAR audit, 45 Python contracts and the Java
suites were run for this exact JAR; **the game itself was not launched in the build environment**,
so an in-game pass is still pending on a real installation.

## Corrección del 23 de diciembre: la causa del damero rosa

Un jugador informó que en su partida la portada, los retratos y las láminas
salían con el cuadriculado rosa de Minecraft. Su registro del juego lo dejó claro:

```text
Failed to load texture: siege:textures/gui/backgrounds/dvn_official_06
java.io.FileNotFoundException: siege:textures/gui/backgrounds/dvn_official_06
  at ...AnimatableTexture.load(...)  at ...GuiGraphics.blit  at SiegeBackgrounds.drawScene
```

### La causa

`SiegeTextures.texture(...)` armaba la ResourceLocation **sin** el prefijo
`textures/` ni la extensión `.png`, con la idea de que el motor los agregaba. No
los agrega: Minecraft pide al `ResourceManager` exactamente la ruta que recibe
(por eso el código de vanila escribe `textures/gui/widgets.png`). Resultado: el
motor no encontraba ningún PNG del mod y pintaba su textura de reemplazo, mientras
`SiegeTextures.exists(...)` **sí** agregaba `.png`, contestaba que el archivo
estaba y el mod dibujaba en lugar de usar su respaldo.

Peor: `tests/test_texture_paths.py` afirmaba esa misma convención equivocada en su
cabecera y comprobaba que el ayudante "compusiera y quitara la extensión", así que
la integración continua quedaba en verde con la pantalla rota. Ninguna prueba
miraba lo único que importa: que la ruta que se dibuja sea la que el motor busca.

### La corrección

1. `SiegeTextures.file(...)` devuelve la ruta canónica **con** `.png`
   (`siege:textures/gui/backgrounds/cyborg.png`), y `texture(...)` la usa tal cual.
2. `exists`, `state` y `probe` piden exactamente esa misma ruta: comprobar y
   dibujar ya no pueden discrepar. Se acepta también una ResourceLocation vieja
   sin extensión y se corrige al vuelo.
3. `tests/test_texture_paths.py` se reescribió con el contrato correcto y vigila
   tres cosas: que el ayudante agregue `.png`, que ninguna otra clase arme rutas
   de textura por su cuenta, y que **toda ruta literal que se pide exista de
   verdad** en `assets/siege`. El paso «Verify menu theme scope and drawing bounds»
   del flujo la ejecuta.
4. Se mantienen las dos defensas del intento anterior: si un PNG falta o no se
   puede abrir, la pantalla conserva su fondo oscuro en vez del damero y el
   Diagnóstico lo nombra como `RES`; y la auditoría del JAR exige `pack.mcmeta`
   válido (`pack_format` 15) y un inventario mínimo por familia de imágenes.

### Verificación de este archivo

El JAR adjunto se reconstruyó desde el commit con la corrección. La auditoría
recorre las 22 escenas del catálogo con su medida exacta, los retratos, las
láminas y las fuentes de audio, y falla si falta `pack.mcmeta` o alguna familia de
imágenes. Los datos de este archivo están al final de estas notas.

Mientras tanto, si en una partida cualquiera vuelve a aparecer el damero, la
pantalla de **Diagnóstico** dice cuál es el caso: `RES: falta la textura …` (el
archivo instalado no es este), `RES: no se pudo abrir la textura …` (el PNG está
pero el motor no lo decodifica) o ninguna línea `RES` (los archivos se leen y lo
que falla es el dibujado: paquetes de recursos o sombreadores de terceros).

## Informe del jugador del 29 de diciembre: segunda tanda

Cuatro cosas que se vieron en partida y se corrigieron en el código:

1. **MIS TEXTOS decía «ERROR DE ARCHIVO» y no dejaba guardar.** Un archivo de
   libreta que ya no se puede decodificar (formato viejo o texto cortado) dejaba la
   pantalla bloqueada para siempre. Ahora ese archivo se **aparta con otro nombre**
   —nunca se borra— y la libreta arranca vacía y vuelve a guardar. El motivo queda
   anotado como `CPS` en el informe.
2. **La foto de la hoja de la Biblioteca** no se veía y no había forma de saber por
   qué. Ahora se dibuja con un marco fino y, si el motor no puede montarla, la hoja
   escribe «IMAGEN NO DISPONIBLE» en su lugar en vez de dejar un hueco mudo.
3. **La lista de la Biblioteca** montaba una miniatura de 22 px que se comía las
   primeras letras del título: se quitó. Las imágenes se miran en la hoja y en la
   galería, que es donde se leen.
4. **Despliegue** no decía en la lista si el servidor estaba abierto: el estado
   («EN LÍNEA», «SERVIDOR APAGADO», «VERSIÓN INCOMPATIBLE», «SIN RESPUESTA») ahora
   va en la propia fila, con el color del estado, y la ficha de la derecha sigue
   dando el detalle.

Además, la Sala multimedia explica en una línea qué hace cada pestaña
(ACTUAL / AMBIENTES / REPERTORIO / VISUALES) en el pie del panel, en lugar del
atajo de teclado que no decía nada.
