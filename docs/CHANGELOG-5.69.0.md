# SIEGE 5.69.0 — respiro en las interfaces

**Estado:** publicada como parte de la línea 5.71.0. Esta versión se conserva como registro histórico de cambios.

Esta tanda no agrega contenido: corrige el cierre inesperado de la Biblioteca y
reordena el espacio de las pantallas que quedaban apretadas, empezando por la
ficha de Inteligencia y por Mis Textos.

## 1. Corrección del cierre inesperado de la Biblioteca

Al abrir una ficha de conocimiento con índice de párrafos (mejora de 5.68), el
juego podía cerrarse con:

```
java.lang.NullPointerException: Cannot invoke
"it.unimi.dsi.fastutil.ints.Int2ObjectMap.get(int)" ... p_273322_ is null
    at ... SiegeGuideScreen.renderArticle(SiegeGuideScreen.java:486)
```

El índice insertaba un bloque divisor sin texto (sólo una línea de color) y el
dibujo le pasaba esa línea nula al renderizador de fuentes. Ahora el divisor se
pinta como relleno, sin pasar por el texto, y ningún `drawString` de la pantalla
puede recibir un valor nulo. El gate `tests/test_release_569.py` fija la regla.

## 2. Mis Textos: fuera el botón de copia de seguridad

El encabezado de la ficha tenía dos botones (tecla de apertura y **COPIA /
BACKUP**). El segundo desaparece:

- La libreta se guarda sola en cada edición, así que la copia manual no era
  necesaria para el uso diario.
- La exportación legible sigue disponible en la capa de datos
  (`SiegeCopyPaste.exportBackup()`), con su propio gate en 5.67.
- El encabezado recupera el ancho para el título y deja de mostrar el mismo
  conteo dos veces: el número de ranuras con texto vive ahora en la cabecera de
  columnas, junto a las columnas que describe.

El detalle del encabezado pasa a informar lo único que la pantalla no puede
deducir: si la libreta está guardada o tiene cambios pendientes
(`TEXTO GUARDADO` / `SIN GUARDAR`).

## 3. Mis Textos: más atajos de teclado

Se suman a los que ya existían (Tab, Mayús+Tab, Ctrl+flechas, Ctrl+Supr):

| Atajo | Acción |
| --- | --- |
| Intro sobre una fila | empieza a escuchar la tecla de esa ranura |
| Ctrl+Inicio / Ctrl+Fin | salta a la primera o a la última fila de la página |
| Mayús+Supr | suelta la tecla de la fila y conserva el mensaje |
| Re/Av Pág | cambia de página |
| Esc | cancela la escucha o cierra la ficha |

El pie resume los tres atajos nuevos y las filas ganan altura: 21 px de campo
con 7 px de aire (antes 20 y 6). Las ranuras sin texto ya no dibujan un punto
gris, que se leía como parte del marco.

## 4. Inteligencia: el texto manda sobre el retrato

Con el 43 % del ancho para el retrato, la ficha dejaba el texto en una columna
de unos 180 px en ventanas normales y cada párrafo se partía en seis renglones.
Ahora:

- El retrato toma el 38 % del ancho de la ficha (34 % en pantallas muy anchas),
  con el mismo tope de 292 px, así que en 1920 sigue igual de grande.
- La separación entre retrato y texto pasa de 14 a 18 px.
- La interlinea de la ficha sube de 11 a 12 px (15 con lectura cómoda activa).
- La cabecera de la ficha gana 4 px antes del cuerpo, así el código y el nombre
  no se apoyan sobre el primer renglón.

El test de regresión de layout (`UiRegressionTest`) sigue exigiendo que el
retrato y la franja táctica entren completos a cualquier escala de GUI.

## 5. Resto de las interfaces del menú

- **Menú principal**: 5 px de aire entre filas en ventanas compactas y 6 px en
  las normales (antes 4 y 5). El bloque sigue entrando completo en 240 px de
  alto.
- **Ajustes**: las cabeceras de grupo pasan de 15 a 18 px y el aire entre
  controles de 5/6 a 6/7; los controles ganan 1 px de alto. Dos grupos seguidos
  ya no se leen como un solo bloque.
- **Biblioteca**: la lista lateral usa filas de 21 px con paso de 24 (antes 19 y
  22), así las siete entradas no se tocan entre sí.

## Instalación

Esta revisión quedó incluida en la línea publicada. Para instalar la versión vigente, consulta el enlace y las instrucciones del [README principal](../README.md). Las descargas de ramas de desarrollo se hacen con `scripts/fetch-branch-jar.sh`; requieren una ejecución verde de GitHub Actions.
