# SIEGE 5.77.0 — versión estable

**Eternal Craft: SIEGE Menu 5.77.0** para **Minecraft 1.20.1 · Forge 47.x · Java 17**.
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

**SIEGE 5.77.0** is the stable release of the menu overhaul for **Minecraft 1.20.1 / Forge 47.x /
Java 17**. Client-side only. It unifies the shared desk background, gives every section its own
plate and crop, keeps scenes still while reading, removes the double entrance fade, and fixes a
scene-crop gap plus a panel shadow that drew outside its rectangle. All original artwork, sounds,
music and features are preserved. Full Forge build, JAR audit, 45 Python contracts and the Java
suites were run for this exact JAR; **the game itself was not launched in the build environment**,
so an in-game pass is still pending on a real installation.

## Revisión del 23 de diciembre: la pantalla en magenta

Un jugador informó que, en su partida, la portada y la Biblioteca mostraban el
cuadriculado rosa de Minecraft en lugar de las escenas, los retratos y las
láminas. Ese cuadriculado es la textura de reemplazo que el motor pinta cuando no
puede usar la textura pedida, así que el informe fue directo a los recursos.

### Lo que se comprobó del archivo publicado

- Las 126 imágenes de `assets/siege/textures` están en Git y las 126 se abren sin
  error desde el propio repositorio (ninguna es un puntero ni un archivo cortado).
- El JAR de 5.71 guardado en `dist/` tenía 437 PNG: la diferencia con el árbol
  actual son las 316 copias del carrete de Third Justice (retirado, en
  `.gitignore`) y los OGG, no recursos de la interfaz que falten.
- La auditoría del JAR recorre el catálogo de escenas completo (legacy, DVN,
  generadas, compactas y tejado) y exige la medida exacta de cada una; el archivo
  se construyó con esa auditoría en verde.
- `src/main/resources/pack.mcmeta` está versionado y llega a la raíz del JAR.

Con eso, el archivo publicado contiene los recursos. Que la partida del jugador
los pintara rosa deja tres causas posibles y muy distintas entre sí, y la mod no
las distinguía: se veía igual un PNG ausente, un PNG que el motor no puede
decodificar y una textura que el motor sí carga pero el dibujado pierde (por
ejemplo con sombreadores de terceros).

### Lo que cambia en el mod

1. `SiegeTextures.state(...)` abre el PNG una vez por textura y por sesión y
   distingue **presente**, **ausente** e **ilegible**. Se repite la consulta cada
   cinco segundos para que recargar recursos (F3+T) no deje el resultado viejo.
2. `SiegeTextures.drawable(...)` es la puerta única: quien va a dibujar pregunta
   antes. Si la textura no se puede usar, se queda el fondo oscuro del panel en
   lugar del cuadriculado rosa, que hacía ilegible la pantalla entera.
3. El motivo queda en el anillo de fallos con el lugar `RES` y el nombre de la
   textura, así que la pantalla de Diagnóstico y el informe lo nombran sin que el
   jugador tenga que buscar en el registro del juego.
4. La auditoría del JAR exige ahora `pack.mcmeta` (JSON válido, `pack_format` 15,
   con descripción) y un inventario mínimo por familia —22 escenas, 24 retratos y
   fichas, 12 láminas, 1 marco de portada, 115 imágenes en total—. Sin
   `pack.mcmeta` en la raíz, Minecraft descarta el paquete de recursos del mod: el
   código anda y todas las texturas propias salen rosa. Ese caso ya no puede
   publicarse sin que la auditoría lo detenga.

### El archivo adjunto se reconstruyó

La release `v5.77.0` conserva la etiqueta y el número: lo que cambió es el JAR
adjunto, que ahora incluye esta defensa y pasa la auditoría más estricta. El
archivo publicado queda identificado así y conviene compararlo antes de instalarlo:

```text
Nombre:  siege-menu-5.77.0.jar
Tamaño:  56831047 bytes
SHA-256: 595406a65fdfb41a8f07d7d7010688cbda2a249874ba4927e331b3e5ccdcecc5
Build:   run 52616601818 sobre 8a0bf19
```

El anterior (56 827 592 bytes, `ac449a…df5506`, run 52316250775) auditaba en verde
pero no distinguía por qué una textura no se dibujaba; no hace falta conservarlo.

### Cómo se lee ahora desde el juego

En la portada, abrir **Diagnóstico**: si aparece `RES: falta la textura …`, el
archivo instalado no es el publicado (o le falta el paquete); si aparece
`RES: no se pudo abrir la textura …`, el PNG está pero el motor no lo decodifica;
si no aparece ninguna línea `RES`, los archivos se leen y lo que falla es el
dibujado (sombreadores, paquetes de recursos de terceros, o el propio archivo
instalado, que conviene comparar por SHA-256 con el publicado).
