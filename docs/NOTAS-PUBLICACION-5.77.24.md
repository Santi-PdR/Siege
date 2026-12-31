# SIEGE 5.77.24 — notas de la publicación (en preparación)

> Este documento se crea antes de que exista el número: sirve de base para la tanda que libera
> la numeración. **La 5.77.24 todavía no está publicada.** Mientras la etiqueta `v5.77.24` no exista,
> el archivo vigente es `siege-menu-5.77.24.jar` (ver [correcciones de la 5.77.24](ENTREGA-5.77.24-CORRECCIONES.md)).

## Qué va a incluir

Lo acumulado después del cierre de la 5.77.24, ya en el árbol y verificado en la rama:

- Fallos de audio con el nombre de la pista que los causó.
- Cola de reproducción visible en la consola del reproductor; elegir una pieza la adelanta.
- Aviso «ATENUADA» cuando una pregunta del juego baja la música.
- Volumen que se comprueba de oído al soltar el control.
- Fecha del último fallo en el informe de revisión.
- Barra de nivel en la sala, alimentada por la medición de audio que antes no se usaba.
- Retiro de seis métodos privados sin llamadas.

## Qué falta para publicarla

1. Subir la versión en `build.gradle`, en el flujo de construcción y en las pruebas que la fijan.
2. Crear la continuidad y el changelog de la 5.77.24, y enlazarlos desde el índice.
3. Añadir al registro `tests/historical_contracts_577.json` las entradas que correspondan, con su
   motivo, para que los contratos viejos se salten en vez de fallar.
4. Batería completa en verde y flujo de Forge completo antes de crear la etiqueta `v5.77.24`.

No se publica nada hasta que los cuatro pasos estén cerrados.

## Lo que agrega esta versión

- **Rarezas completas:** escala de quince puestos, del común al emblema, con sus colores; la ficha
  de cada raza muestra el puesto («ÉPICO · rareza 5»).
- **Despliegue claro:** el estado dice ABIERTO, CERRADO, SIN RESPUESTA (cerrado o caído) o
  CONSULTANDO, y la ficha explica qué hacer en cada caso.
- **Sin aviso de mods distintos:** se retiró el rótulo y la nota.

## Escalera de rarezas completa

- La escalera del atlas muestra los quince puestos en orden, del común al emblema, con el
  recuento de razas de cada uno. Antes se cortaba en diez.

## La escalera muestra el puesto

- Cada renglón de la escalera lleva delante su número (1 a 15), igual que la ficha de la raza,
  para poder cruzar lo que se lee al abrir una raza con la escalera completa.

## Cuando se vio cada servidor

- La ficha del destino dice «VISTO hace 5 min» o «SIN REGISTRO PREVIO», y el dato se guarda por
  dirección: sobrevive a cerrar el juego. Se anota sólo cuando el servidor contesta.

## Otra versión, sin dramatismo

- Si el servidor está abierto pero declara otro protocolo, el estado dice «ABIERTO · 35 ms ·
  OTRA VERSIÓN». Es un dato, no un bloqueo: no dice «incompatible» ni impide intentar entrar.

## El aviso de búsqueda aproximada no se apaga solo

- Cuando la Biblioteca muestra resultados aproximados, el aviso permanece mientras dure esa
  búsqueda, en vez de desaparecer a los dos segundos y dejar al jugador sin saber por qué la lista
  no coincide con lo escrito.

## Limpieza de restos

- Fuera dos métodos privados sin llamadas que quedaron de las tandas anteriores: la tabla de
  siglas del margen en la portada y un atajo de texto en los eventos del tema.

## La guía se abre donde la dejaste

- Si cerraste la guía en Items, vuelve a Items y no al inicio. Se recuerda mientras el juego esté
  abierto; no se escribe nada en el disco.

## El manual también recuerda su sección

- Cerrar el manual en Razas y reabrirlo devuelve a Razas, además de la sección principal de la
  guía. Mismo criterio: memoria de sesión, sin escribir en disco.

## La hoja deja de verse plana

- El canto de color de cada hoja ya no corta en seco: las dos filas siguientes se desvanecen hacia
  el papel. Afecta a todas las pantallas a la vez, porque se pinta en un solo lugar.

## Si está en otra sección, lo dice

- Buscar «escudo» con la sección de informes abierta avisa «ESTÁ EN LORE · ITEMS» en vez de dejar
  un «sin resultados» que era mentira: no faltaba el dato, faltaba cambiar de pestaña.

## Una sola paleta

- Nueve colores estaban escritos a mano en tres pantallas: el cian, el rojo y el ámbar
  del tema viviían duplicados. Ahora todos nombran al tema, así que un ajuste de paleta alcanza a
  todo el menú en vez de dejar pantallas atrás.

## El parte del diagnóstico lleva su hora

- La cabecera dice «PUNTOS REVISADOS: 12 · PARTE DE LAS 14:32». El diagnóstico se arma al abrir la
  pantalla: sin la hora, un parte de hace media hora se leía como si fuera de ahora.

## La verificación ahora ve campos repetidos

- El chequeo de símbolos guardaba los nombres de campo en un conjunto, así que un mismo nombre
  declarado dos veces en un tipo desaparecía sin aviso. Ahora lo señala con archivo, línea y el
  lugar donde estaba el primero, y una prueba fija el comportamiento.

## Los apartados de la ficha se leen como apartados

- «FUNCIÓN», «OBTENCIÓN», «SUERTE Y BLOODLUCK» salían como un renglón dorado más, del mismo
  tamaño que el texto. Ahora llevan marca al margen y filete hasta el canto, igual que los epígrafes
  del manual.

## El aviso de sección ahora lleva

- «ESTÁ EN LORE · ITEMS» sigue avisando y además dice «Intro abre Lore»: con la consulta puesta,
  Intro salta a esa sección conservando lo escrito, en vez de dejar el aviso como texto muerto.

## Intro suelta la búsqueda

- Con resultados en pantalla, Intro saca el cursor del buscador y las flechas pasan a recorrer la
  ficha. Antes había que pulsar Escape para dejar de escribir, que es un paso que nadie adivina.

## El aviso miraba media guía

- «ESTÁ EN…» solo consultaba una de las dos fuentes de la biblioteca. Una sección con textos de
  apoyo podía figurar como vacía y el salto de Intro no aparecía.

## El aviso de sección tampoco se apaga solo

- «ESTÁ EN LORE · ITEMS» duraba dos segundos y medio, el mismo defecto que tenía el aviso de
  búsqueda aproximada antes de la 5.77.7. Ahora acompaña a la consulta que lo provocó.

## «Visto ahora», no «visto hace cinco minutos»

- Con el servidor contestando, la ficha decía «ABIERTO · 34 ms» y, dos renglones abajo, «VISTO hace
  cinco minutos». Las dos cosas eran ciertas por separado y juntas sonaban a contradicción. Ahora,
  mientras contesta, dice «VISTO AHORA».

## Mientras consulta, no afirma nada

- Con el ping todavía en curso, la línea decía «SIN REGISTRO PREVIO»: afirmaba que nunca se lo vio
  cuando en realidad la consulta no había respondido. Ahora dice «VISTO —».

## La escala de rarezas sube a veintidós puestos

- Tabla nueva del servidor: los ocultos ECLIPSED (15), Heirloom (16), FROSTVEIL (17), SOLEMNED (18),
  SPADES (19), CHROMATIC (20) y SOVEREIGN (21) se intercalan antes del emblema Badge, que pasa a 22.
- La ficha, la lista y el recuento del atlas toman el número de la escala, así que no hubo que
  tocar la pantalla: cambia el dato y el menú acompaña.

## Oculto, visible o emblema

- La tabla del servidor separa once visibles, diez ocultos y un emblema. La ficha ahora lo dice en
  la misma línea del puesto: «FROSTVEIL · rareza 17 · OCULTO», «Badge · rareza 22 · EMBLEMA».
