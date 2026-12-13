# SIEGE 5.67.0 — Despliegue como eje, una sola biblioteca

**Fecha:** 2026-12-11 · **Base:** 5.66.0 · **Tipo:** cliente

5.66 dejó la música personal en condiciones. 5.67 no agrega una pantalla nueva:
reduce las que había. La puerta de entrada es el despliegue al servidor oficial;
todo lo demás —biblioteca, manual, perfiles, diagnóstico— se alcanza desde ahí
sin ventanas paralelas que muestren lo mismo. El listado numerado completo está
en [`MEJORAS-5.67.0.md`](MEJORAS-5.67.0.md) (66 puntos).

---

## 1. Despliegue es la interfaz

La fila de Despliegue ya no describe una pantalla: dice **a dónde se va y cómo
está ese destino**. El subtítulo se arma con el último servidor conocido y su
estado guardado; si no hay ninguno, lo dice en lugar de inventar un servidor.

| Situación | Antes | Ahora |
|---|---|---|
| Servidor conocido y sin conexión | «Servidor oficial, estado y conexión.» | `Nombre del servidor · Sin conexión` |
| Sin destino guardado | La misma frase genérica | «Sin destino registrado · abrir despliegue» |

Dentro del control de despliegue, cada fila muestra estado, latencia y
compatibilidad antes de conectar.

## 2. Una sola biblioteca, con el manual adentro

Archivo, Arsenal y el Manual de Campo eran tres ventanas para el mismo tipo de
lectura. Ahora son **ocho pestañas de una sola biblioteca**: las siete familias
de datos más `MANUAL · MISIONES | ESTADOS | PROTOCOLOS`, que se recorre con `M`.

Cada expediente largo abre con su **índice de bloques** (hasta siete por ficha) en
dos renglones, y las teclas `1`–`9` saltan al bloque numerado.

La búsqueda no se queda muda:

- cada fila marca **dónde** coincide: `T` (título), `TXT` (cuerpo) o `T+T`;
- sin resultados, el panel de lectura explica la consulta fallida y recuerda que
  `×` devuelve el índice completo;
- flechas, `Re Pág`/`Av Pág`, `Inicio`/`Fin` recorren índice o artículo según
  dónde esté el ratón, y el pie anuncia esas teclas.

## 3. El Centro de Comando deja de ser una ventana

Sus dos bloques —perfiles completos y estado/acciones— se abren desde
**Ajustes → Sistema**, y `Tab` pasa de uno a otro. La cabecera de Ajustes ya no
ofrece una puerta aparte al mismo contenido.

Nada se perdió: los seis perfiles, las tarjetas de prioridad, el resumen de
build/render/Intel, el diagnóstico, los ajustes nativos y la preparación del
cliente siguen ahí.

## 4. Un solo sitio por interruptor

Contraste automático y Reducir destellos estaban duplicados: dos interruptores
para el mismo valor, cada uno escribiendo su propia copia. Ahora se ajustan sólo
en **Ajustes → Visuales**; el centro de comando resume su estado y lleva allí, y
la paleta `Ctrl+K` los conmuta sin abrir la pantalla.

La paleta pasó de 16 a 18 acciones. Su tope ya no es un número fijo: es el tamaño
del catálogo, para que una acción nueva no quede fuera del listado en silencio.

## 5. Lenguaje y lectura

Toda la interfaz habla en **registro documental**. Se corrigieron las últimas
frases en segunda persona que quedaban fuera de las fichas: música personal,
diagnóstico, multijugador, CopyPasteMod, atajos, entrada y base de conocimiento.
Un gate recorre el código y falla si vuelve el voseo.

## 6. El JAR

Publicado como release con el jar validado:

- https://github.com/Santi-PdR/Siege/releases/tag/v5.67.0 →
  `siege-menu-5.67.0.jar` (SHA-256 `4f80f303…e226`)
- instalación verificada: `bash <(gh api repos/Santi-PdR/Siege/contents/scripts/install-latest.sh --jq .content | base64 -d)`

Para tandas sin publicar sigue disponible `scripts/fetch-branch-jar.sh`, que baja
el artefacto de la última ejecución verde de una rama y se niega si no está en
verde.

## 7. Traducciones y pruebas

Sin cambios de alcance: el gate `tests/test_release_567.py` crece con cada punto
(66 mejoras numeradas) y el resto de los contratos —040 a 566— sigue pasando.

---

**Estado:** publicado. Merge a `main` en `b9911bb`, CI en verde y release
`v5.67.0` con `dist/` actualizado al jar validado.
