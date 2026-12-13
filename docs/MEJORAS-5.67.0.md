# SIEGE 5.67.0 — mejoras acumuladas

Lista numerada de lo que cambió de verdad en la experiencia del jugador o en lo
que el cliente hace por él. No cuenta traducciones sueltas, pruebas ni
refactorizaciones internas: esas van al final, separadas, para no inflar el
número.

Estado: **publicada** el 2026-12-13 (release `v5.67.0`, commit `b9911bb`).

## Interfaz, teclado y navegación

1. **Un solo idioma en todo el cliente.** Las 25 copias del helper español/inglés
   delegan en `SiegeUiText`; una pantalla ya no puede mostrar el mismo mensaje en
   dos idiomas dentro de la misma sesión.
2. **Un solo recorte de texto.** `SiegeTextFit` reemplaza 18 copias de `fit()` y
   33 usos sueltos de `plainSubstrByWidth`; el texto ya no se corta distinto
   según la pantalla.
3. **El recorte respeta el ancho de la elipsis.** Cuando el espacio es menor que
   el propio `…`, se recorta sin el símbolo en vez de desbordar la caja.
4. **Flechas para elegir en el Atlas.** Antes solo la rueda movía la lista; ahora
   arriba/abajo cambian de tema y la página acompaña a la selección.
5. **Enter abre el tema elegido** en el Atlas, la Enciclopedia, el Tablero de
   Amenazas, el Atlas de Razas y, en Diagnóstico, ejecuta la reparación.
6. **AvPág/RePág e Inicio/Fin en todas las listas**, con el mismo paso y el mismo
   tope en cada pantalla (`SiegeListKeys`).
7. **Una página deja una fila de referencia** para no perder el hilo al avanzar.
8. **El Manual de Campo se lee con el teclado**: flechas para el texto, AvPág
   para cambiar de página, Inicio/Fin para los extremos.
9. **Esc suelta el buscador** en cinco pantallas: antes cerraba la ventana y se
   perdía el filtro recién escrito; ahora un segundo Esc cierra.
10. **Ajustes se recorre sin rueda**: AvPág, RePág, Inicio y Fin mueven la
    sección y la posición queda guardada por sección.
11. **El Diagnóstico se recorre con flechas** y mantiene el hallazgo elegido a la
    vista, sin saltos de scroll al reparar.
12. **El Atlas de Razas se maneja con el teclado**, incluido Enter para abrir la
    ficha completa de la raza.
13. **Los estados vacíos dicen qué hacer**: "probá otra palabra", "elegí una raza
    de la lista", "sin coincidencias en este tablero", en lugar de una frase
    genérica igual en todas partes.
14. **La lista de música recuerda qué fila está elegida** y la marca con marco,
    que se distingue incluso en alto contraste.
15. **El pie de la música resume lo que importa**: cuántas pistas suenan y
    cuántas esperan conversión, en vez de repetir la ruta completa de la carpeta.

## CopyPasteMod

16. **Aviso cuando la tecla ya hace algo en el juego**: atar Tab, E o Shift dice
    para qué la usa Minecraft, sin impedir la asignación.
17. **Aviso de mensaje repetido**: escribir el mismo texto que ya tiene otra
    ranura dice cuál es, y el aviso se retira solo al corregirlo.
18. **Ctrl+flechas salta de renglón** en la ficha, para no tabular veinte veces.
19. **Ctrl+Supr vacía la ranura elegida** de una vez, con guardado inmediato.

## Robustez del propio trabajo

20. **El gate 5.67 detecta helpers duplicados** antes de compilar: dos `spanish()`
    o dos `fit()` en la misma clase no vuelven a romper el CI.
21. **El gate 5.67 detecta llamadas a helpers que la clase no define.**
22. **El gate 5.67 exige el teclado en las pantallas de lista** y los estados
    vacíos accionables, para que no se pierdan en la próxima tanda.
23. **`ListKeysTest`** (17 chequeos) cubre la traducción de teclas, los topes y el
    acompañamiento de la selección, sin abrir Minecraft.

## Diagnóstico y soporte

24. **Ningún fallo interno se pierde en silencio.** Los 20 `catch` vacíos del
    cliente ahora anotan su área (MUS, PCM, AUD, CPS, CFG) en un anillo acotado,
    con el mensaje y el momento.
25. **El diagnóstico muestra esos fallos** como entrada `LOG`: cuántos hubo, en
    qué áreas y el último texto. Es la única pista cuando "no suena" y el resto
    del informe dice que todo está bien.
26. **Los mensajes del informe no llevan rutas del jugador**: la carpeta personal
    se recorta a `~` y el texto se acota a 120 caracteres.
27. **`FaultsTest`** (14 chequeos) cubre el anillo, el orden, los lugares y el
    recorte de rutas.

28. **La Sala de Medios se recorre con el teclado** y el pie nombra la referencia
    que se está viendo, en lugar de repetir "RUEDA:" como única forma de moverse.

29. **Las fichas de lectura se recorren con el teclado** y el aviso del pie ya no
    habla solo de la rueda: dice "flechas o rueda".
30. **La lista de música muestra el rango visible siempre**, no solo cuando el
    mouse está encima: quien navega con flechas también necesita saber dónde está.
31. **Un gate impide volver a ofrecer la rueda como único camino** en cualquier
    pantalla con desplazamiento.

32. **El video de evidencia se maneja con el teclado**: espacio pausa, flechas
    mueven cuadro a cuadro, AvPág/RePág saltan diez e Inicio/Fin van a los
    extremos, con las teclas escritas en la propia pantalla.

33. **El Briefing se recorre con el teclado**, con el mismo paso que usa su rueda
    (una columna en compacto, dos en el resto) para no perder tarjetas.

34. **El Centro de Comando se maneja con el teclado**: flechas eligen el
    resultado, Enter lo abre, AvPág/RePág saltan la ventana y Esc suelta el
    buscador. La selección se recorta al cambiar la búsqueda en vez de perderse.

35. **Restablecer Ajustes deja una copia fechada** del archivo anterior en la
    carpeta `config`, y la pantalla dice su nombre: deshacer ya no depende de
    haber respaldado antes a mano.

36. **El diagnóstico dice qué hace Enter** sobre el hallazgo elegido, con el
    nombre de la reparación, y el encabezado se corta al ancho real en vez de
    desbordar sobre el botón de la derecha.

37. **El informe de Diagnóstico se arma una vez y se reutiliza**: antes se
    recalculaba hasta seis veces por cuadro (encabezado, lista, detalle, botones,
    teclado y clic) y cada pasada recorría veinte comprobaciones con acceso a
    disco. Ahora hay una versión que solo cambia al reparar o guardar.

38. **El silencio total se explica**: si el volumen general del juego está en 0%
    o los efectos de SIEGE están apagados, la pantalla de música lo dice en vez
    de dejar creer que la pista está rota.

39. **Copia legible de la libreta de CopyPasteMod**: un botón COPIA al lado de
    ABRIR guarda `siege-copypaste-backup-<fecha>.txt` con una línea por ranura
    (número, tecla, nombre y mensaje). El archivo interno sigue siendo compacto,
    pero ahora hay algo que se puede leer, revisar y mover a mano.

40. **Las rutas de raza se recorren con teclado y ya no se salen del panel**:
    antes cada variante era un botón apilado hacia abajo, sin ventana ni rueda,
    así que con una ventana baja el último quedaba fuera. Ahora se calcula cuántas
    caben, la rueda y AvPág/RePág mueven la lista, Inicio/Fin van a los extremos y
    Enter abre la ficha; sin rutas conocidas se dice en vez de dejar el hueco.

41. **El centro de comando se maneja sin mouse**: ←/→ (o ↑/↓) recorren los
    perfiles completos, el marco sigue al teclado y Enter aplica el elegido. Antes
    los diez botones (cinco perfiles y cinco acciones) no respondían a nada que no
    fuera el mouse, y el encabezado ahora lo dice.

42. **La galería de fondos se recorre con teclado**: ←/→ eligen, AvPág/RePág
    cambian de página, Inicio/Fin van al primero y al último, y F fija el fondo.
    Además, cambiar de página ahora lleva la selección a esa página: antes se
    cambiaba la ventana y quedaba elegido un fondo que no se estaba viendo.

43. **Ajustes pasa de ocho secciones a cinco**: Apariencia, Movimiento y Fondos
    se juntan en APARIENCIA (una escena se elige y se ajusta en el mismo lugar);
    Intel y Accesibilidad se juntan en LECTURA; Atajos y Sistema quedan como
    cierre. Los catorce controles siguen ahí, ahora separados por bloques con su
    propio encabezado.
44. **Los seis perfiles caben en una fila**: antes eran seis botones de ancho
    completo repartidos en dos secciones distintas para una sola decisión. Ahora
    se muestra el activo y se cambia con un clic, sin perder ninguno de los seis.
45. **Crear mundo recupera sus pestañas**: la barra de SIEGE borraba la banda
    superior, donde Minecraft pone Mundo / Más / Reglas. Ahora detecta controles
    propios ahí, no toca nada y deja su identidad como etiqueta de esquina.

46. **El registro visual NOP se rehace**: la placa era un PNG de 320×180 de
    1 KB con el texto incrustado y en un solo idioma; al dibujarla a 640×360
    salía borrosa y repetía en inglés lo que la ficha ya decía. Ahora es una
    retícula documental de 640×360 en RGB y el texto lo escribe la pantalla en el
    idioma activo, con el código real de la unidad en vez de una frase genérica.

47. **Archivo, Arsenal y Briefing son una sola Biblioteca**: tres puertas del
    menú con tres navegaciones distintas para el mismo material pasan a una
    pantalla con seis secciones (Entrada, Lore, Operaciones, Dificultad, Crónicas,
    Inspiración) más Objetos, el antiguo arsenal. Entrada se arma con el recorrido
    real de 14 pasos resuelto contra el conocimiento actual, así que no hay una
    segunda copia del texto que pueda quedar desactualizada.
48. **El menú principal queda en seis filas sin perder destinos**: Información y
    Despliegue arriba, Biblioteca, Operaciones, Intel y Atajos en medio, Ajustes y
    Salir al pie. Los expedientes de unidades siguen teniendo su propia puerta
    porque son fichas por amenaza, no artículos de referencia.

49. **La ficha de Atajos se lee como una orden de despacho**: cabecera N.º /
    MENSAJE / TECLA con su contador `01 / 08`, separadores cada cinco ranuras con
    el tramo (`TRAMO 06–08`) y un punto de estado por fila. Antes era una pila de
    ocho cajas idénticas donde nada decía a qué correspondía cada columna.

50. **Las capturas de Third Justice vuelven a su color original**: de las cinco
    imágenes, cuatro se habían degradado a PNG indexados de 1 o 2 bits (2 KB para
    una captura de 1024×579), así que se veían posterizadas. Se reconstruyeron las
    dos grandes desde su fuente de transporte en WebP y los tres fotogramas del
    reel se pasaron a RGB de 8 bits. El gate ahora rechaza cualquier captura
    indexada o de menos de 8 bits.

51. **El lenguaje de todo el archivo pasa a registro documental**: las fichas de
    entrada, el Atlas, la Progresión y las dificultades hablaban en segunda
    persona ("podés empezar", "elegí una raza", "mirá su ficha", "conviene
    asumir"). Ahora describen el servidor como expediente, sin voz de jugador ni
    términos de gameplay ("mob normal"). Cuando un registro no tiene respaldo
    suficiente, se cierra con "No further records are currently available." en vez
    de dejar el texto como si faltara contenido por cargar.

52. **Ctrl+K abre una paleta de acciones** en cualquier pantalla de SIEGE: se
    escribe el destino y Enter lo abre; sin texto aparecen los catorce destinos en
    orden de uso. Incluye los interruptores de música y alto contraste, que antes
    obligaban a entrar a Ajustes. Las flechas mueven la selección, AvPág/RePág la
    paginan, Esc cierra y un clic fuera también. Mientras CopyPasteMod espera una
    tecla, Ctrl+K es una tecla candidata y no abre nada.

53. **Crear mundo recupera las opciones avanzadas**: las pestañas Mundo / Más /
    Reglas no son widgets normales, así que la detección de "banda ocupada" no
    las veía y la cabecera de SIEGE las tapaba. Ahora cualquier control propio de
    la pantalla conserva la banda (SIEGE deja solo su marca de esquina), la tira
    de mando deja de dibujarse en los flujos nativos y el pie de Crear mundo queda
    libre. Ninguna opción de Minecraft se oculta: se quitó solo la tira de SIEGE.

54. **El Manual de Campo entra en la biblioteca**: misiones, estados de trauma y
    protocolos eran la última ventana suelta de esa familia. Ahora es una octava
    pestaña de la misma biblioteca y la tecla M recorre sus tres bloques sin
    cambiar de pantalla. La sala de operaciones y la paleta Ctrl+K abren la
    sección directamente, así que no se pierde ningún acceso.

55. **La placa NOP deja de ser un rectángulo vacío**: ahora dibuja una hoja de
    contacto de archivo (dos tiras de marcos con cruz de registro, la última
    velada), reglas de medición en los bordes, marcas de esquina y un sello
    circular, todo sin texto incrustado. El aviso de "sin registro visual" se
    escribe en la franja central que la placa deja libre, así que sigue legible a
    cualquier tamaño y en los dos idiomas.

56. **Los expedientes largos abren con su índice**: 28 fichas tienen entre cinco
    y siete bloques con encabezado propio y solo se veía el primero. Ahora la
    ficha empieza con la lista de sus secciones y las teclas 1-9 saltan a
    cualquiera. El índice usa los encabezados que ya estaban en el texto: no añade
    contenido ni repite el resumen.

57. **El Centro de Comando deja de ser una ventana**: sus dos bloques (perfiles y
    estado/acciones) se abren desde Ajustes > Sistema y Tab pasa de uno a otro.
    La cabecera de Ajustes ya no ofrece un botón aparte, así que no hay dos
    puertas al mismo contenido. Todo lo que había sigue ahí: los seis perfiles,
    contraste, destellos, diagnóstico, ajustes nativos y preparación del cliente.

58. **Despliegue se anuncia con su estado**: la fila del menú ya no describe la
    pantalla, dice a dónde se va y cómo está ese destino ahora mismo (nombre del
    servidor y estado guardado). Sin destino registrado lo dice en lugar de
    inventar un servidor.

59. **Un solo sitio por interruptor**: contraste y destellos se ajustan en
    Ajustes > Visuales; el centro de comando sólo resume su estado y lleva allí,
    y la paleta (Ctrl+K) los conmuta sin pasar por la pantalla. Antes había dos
    interruptores para el mismo valor y podían desincronizarse.

60. **El tope de la paleta acompaña al catálogo**: con 18 acciones, un tope fijo
    de 16 habría dejado las dos últimas fuera del listado sin avisar. Ahora el
    tope es el tamaño del catálogo y la pantalla sigue recortando a sus filas.

61. **Toda la interfaz habla en registro documental**: se revisaron las últimas
    frases en segunda persona que quedaban fuera de las fichas (música personal,
    diagnóstico, multijugador, CopyPasteMod, atajos, briefing y base de
    conocimiento). Un gate recorre el código y falla si vuelve el voseo.

62. **La biblioteca se lee con el teclado**: flechas, Re Pág/Av Pág, Inicio y Fin
    recorren el índice o el artículo según dónde esté el ratón, con la misma
    regla que el resto de las listas. Antes un texto largo obligaba a volver al
    ratón.

63. **El índice dice dónde coincide la búsqueda**: con texto activo, cada fila
    lleva una marca (`T`, `TXT`, `T+T`) que distingue si el expediente aparece por
    su título o sólo por el cuerpo. Antes había que abrirlos a ciegas.

64. **Sin resultados el artículo explica el estado**: si la búsqueda no encuentra
    nada, el panel de lectura ya no queda en blanco: dice que no hay
    coincidencias, repite la consulta y recuerda que × devuelve el índice entero.

65. **El pie de la biblioteca anuncia sus teclas**: los botones de página y de
    lectura dicen en su tooltip qué tecla hace lo mismo (`Inicio`, `Fin`, `Re Pág`,
    `Av Pág` y flechas). Una tecla que existe y no se anuncia es una tecla que no
    se usa.

66. **El JAR de una tanda se descarga sin publicar**: `scripts/fetch-branch-jar.sh`
    baja el artefacto de la última ejecución verde de una rama, comprueba que sea
    el mod SIEGE, lee su versión de `mods.toml` y lo guarda como
    `siege-menu-<versión>.jar` con su SHA-256. Se niega si la compilación no está
    en verde. Así se entrega un binario verificable sin crear tag ni release.

67. **El changelog de 5.67 existe y está enlazado**: `docs/CHANGELOG-5.67.0.md`
    cuenta la tanda por ejes (despliegue, biblioteca, centro de comando,
    interruptores, lenguaje, entrega del JAR) y el README lo enlaza en el lugar
    de la documentación actual.

## Estado de la tanda

Los siete puntos pedidos quedaron cubiertos: interfaces fusionadas con
Despliegue como eje, lenguaje documental, placa NOP, opciones de Minecraft en
Crear mundo, ficha de atajos, capturas de Third Justice y jerarquía de lectura.

La tanda se cerró con 67 mejoras y se publicó como **5.67.0**: release
`v5.67.0`, `siege-menu-5.67.0.jar` adjunto y `dist/` actualizado al build
validado.
