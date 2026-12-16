# SIEGE 5.70.0 — el menú se explica y se opera solo

**Versión:** `5.70.0`.

Esta tanda tiene un solo tema: **ninguna función del menú depende de adivinar una
tecla, y el estado del cliente se lee igual en todas las pantallas**. No agrega
contenido nuevo de juego; agrega las piezas que faltaban para que lo que ya
existe se pueda descubrir y usar sin el ratón.

Sobre la tanda anterior (5.69) van juntas: el respiro de las interfaces, la
corrección del cierre de la Biblioteca y la retirada del botón BACKUP siguen
incluidos, con su detalle en `docs/CHANGELOG-5.69.0.md`.

## 1. Ayuda de teclas en cada pantalla

Antes cada ficha tenía sus atajos, pero nadie los descubría: la ayuda vivía en
un pie de una línea, en tooltips sueltos y en la memoria de quien ya la había
usado. Ahora hay una pieza común, `SiegeKeyHints`:

- **Línea al pie**: tres o cuatro teclas, las que importan, recortadas al ancho
  disponible; nunca se encima con la etiqueta de sección.
- **Panel completo** con la tecla de ayuda (F1 de fábrica, cambiable en
  *Controles → SIEGE*, y `/` siempre): lista todas las teclas de esa pantalla,
  cada una sobre su placa, y resalta la que está activa en ese momento.
- **Esc cierra la ayuda antes que la pantalla**: es un panel emergente, no una
  ficha nueva.
- La ayuda se cierra sola al entrar a otra pantalla, para no aparecer encima de
  una ficha distinta.

Las veinticuatro superficies del menú declaran sus teclas en un solo lugar
(`keys()`), que es a la vez el texto que se lee y la lista que se dibuja: no
pueden discrepar.

## 2. Escribir para buscar

En todas las listas el buscador existía, pero había que apuntarlo y hacer clic
antes de poder escribir. Ahora el primer carácter imprimible toma el campo y se
escribe ahí, como en el inventario creativo. No roba caracteres cuando ya hay un
campo con foco, mientras se captura una tecla de CopyPasteMod ni cuando el
interruptor de *Escribir para buscar* está apagado.

Vale en Atlas, Tablero de Amenazas, Manual de campo, Enciclopedia, Sala de
Operaciones y Dossiers Intel.

## 3. Un solo estado del cliente

La portada mostraba perfil y escena; Ajustes, perfil y volumen; el diagnóstico,
su propio conteo; la ficha de Intel no mostraba nada. Ahora los cuatro leen
`SiegeStatusLine`, que arma una sola lista de tramos en orden de urgencia:

1. lo que se olvida (audio apagado, silencio temporal con sus segundos, movimiento
   reducido, alto contraste);
2. la salud (fallos de la sesión y preparación del cliente);
3. los números de contenido (expedientes, textos guardados, versión).

El ancho decide cuántos entran; los urgentes nunca se caen. La portada suma un
aviso arriba a la derecha cuando el audio está silenciado o hay fallos: era el
"no suena y no sé por qué" que no tenía dónde leerse.

## 4. Teclado completo

- **J y K** son las flechas verticales en todas las listas, sin tocar ninguna
  pantalla: la regla vive en `SiegeListKeys`.
- **Enter** principal y del teclado numérico se resuelven con una sola función
  (`SiegeListKeys.confirm`), así ninguna ficha olvida una de las dos.
- **Inicio y Fin** llevan al extremo de la lista y dejan la selección a la vista
  en Atlas, Tablero de Amenazas y Enciclopedia; antes movían la ventana y nunca
  llegaban al extremo.
- **Ajustes** responde a las flechas de a un control (antes solo a página
  completa, y en treinta ajustes cada salto se pasaba de largo).
- **Dossiers Intel**: ↑↓ recorren las fichas y Re/Av Pág recorren el texto;
  antes solo había flechas horizontales.
- **Inspector Intel**: por primera vez responde al teclado — `+`/`−` amplían,
  `0` ajusta, las flechas exploran la imagen ampliada (Mayús acelera) y `B`
  cambia el fondo.
- **Visor de imágenes**: Inicio y Fin van directo a la primera y a la última
  captura.
- **Portada**: `1`–`6` abren las puertas, y el número de fila se ve en el borde
  de cada botón. Los botones de volver muestran su `Esc` en el mismo lugar.

## 5. Diagnóstico que lleva a la solución

El botón que decía **CENTRO DE COMANDO** cerraba la ficha: ahora abre el centro
de comando de verdad. Suma una fila de accesos (estado del cliente, paleta de
comandos, ajustes), la línea de estado común y la tira de mando al pie, para que
lo que se lee y lo que se arregla estén en la misma pantalla.

## 6. Interruptores y paleta

Dos ajustes nuevos en *Ajustes → Atajos*, también en la paleta `Ctrl+K`:

| Ajuste | Qué hace | Por defecto |
| --- | --- | --- |
| Ayuda de teclas en pantalla | la línea al pie de cada ficha | activada |
| Escribir para buscar | el primer carácter toma el buscador | activado |

Apagar la ayuda de teclas no apaga las teclas: el panel completo sigue
disponible con la tecla de ayuda, y queda un chip `F1 AYUDA` al pie para
recordarlo.

## 7. Verificación

- `tests/test_release_570.py`: gate de la tanda (ayuda, estado, atajos,
  traducciones y cobertura de las veinticuatro pantallas).
- `tests/KeyHintsTest.java`: el resumen, el recorte por ancho, el panel y el
  modelo de estado, compilados y ejecutados sin ventana ni GPU.
- `tests/java_syntax.py`: revisa la sintaxis de los 124 archivos Java en
  segundos, ahora también en el CI.

## Instalación

La línea 5.70 quedó superada por 5.71.0. Para descargar e instalar la versión vigente, consulta el [README principal](../README.md). Para probar un build verde de una rama de desarrollo, usa `scripts/fetch-branch-jar.sh [rama] [carpeta-destino]`.
