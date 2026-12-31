# SIEGE 5.77.17 — correcciones posteriores a la publicación

> **Estado del documento:** registro de lo entregado después del cierre de la 5.77.17, con su
> comprobación. Describe el archivo que está publicado, no el plan de trabajo futuro. Cuando
> difiera del código, manda el código.

## Archivo publicado

| | |
|---|---|
| Archivo | `siege-menu-5.77.17.jar` |
| Tamaño | 56 835 501 bytes |
| SHA-256 | `51f76961d019172aa0e2d87bfb2b7f5140a53577ae0a790b8082e77d01c9a4ff` |
| Compilación | [run 52652973884](https://github.com/Santi-PdR/Siege/actions/runs/52652973884) |
| Commit | `47b43a8` |
| Etiqueta | `v5.77.17` (movida a ese commit) |

El archivo **reemplaza** al publicado antes con el mismo número. La etiqueta `v5.77.17` apunta al
commit que produjo el JAR adjunto, y el nombre del archivo no cambió: el número de versión es el
mismo porque la numeración todavía no está liberada (ver el final de este documento).

La compilación del mismo run hizo la compilación completa de Forge, la auditoría del JAR
(manifiesto, recursos y sonidos obligatorios) y la batería de pruebas del repositorio.

## Correcciones de sonido

- **El fallo de audio dice qué pista lo causó.** Antes el registro anotaba `AUD` o `PCM` sin
  contexto, y con doscientas pistas propias era imposible saber cuál estaba rota. Ahora los tres
  casos —archivo desaparecido, no se pudo abrir, sin canal de salida— llevan el nombre de la pista.
- **La cola de reproducción se ve.** El motor barajaba la cola y la consumía sin mostrarla. La
  consola del reproductor dice ahora **PRÓXIMAS A › B › C**; como la lista de piezas ya es
  clicable, elegir una la pone a sonar en el acto.
- **La atenuación se dice.** Cuando una pregunta del juego baja la música, la consola muestra
  **ATENUADA** en lugar de «EN EL AIRE». Antes parecía que el volumen fallaba.
- **El volumen se comprueba de oído.** Los controles de volumen de música y de interfaz suenan al
  soltarse, con el valor recién elegido (`SiegeSlider.withReleasePreview`).
- **El informe fecha el último fallo.** «El último: hace 3 min · MUS: …» en lugar de sólo el
  mensaje (`SiegeDiagnosticReport.since`).
- **Barra de nivel.** `SiegePcmMixer.peak()` estaba escrita y sin uso; ahora mide el bloque propio y
  alimenta una barra en la consola de la sala. Con pistas del archivo, cuyas muestras el juego no
  expone, la barra muestra la ganancia aplicada. Son dos medidas distintas y el código lo dice.

## Limpieza

Se retiraron seis métodos privados sin ninguna llamada, detectados comparando cada declaración
privada contra sus usos: `sectionCode` (la tabla de siglas del margen, retirada en la 5.77.17),
`compactVersion`, `clamp` y dos atajos `fit` duplicados.

**Deuda declarada, no limpiada:** el estado `INCOMPATIBLE` sigue existiendo en
`SiegeDeploymentStatus.State` aunque ya no se devuelve desde ninguna ruta. Una prueba histórica de
la 5.14 fija que el enum tenga esos cinco valores; borrarlo obliga a reescribir un contrato viejo y
eso no se hace.

## Revisión de textos

Se compararon los 28 pares español/inglés de la interfaz buscando textos sin traducir (los dos
idiomas idénticos) o inglés con palabras en español. Los 28 son legítimos: siglas («PROG.»,
«TXT», «T+T») y palabras iguales en ambos idiomas («MANUAL», «ENTER:»). Cero textos sin traducir.

## Lo que falta y por qué no está hecho

Subir el número de versión a 5.77.17. No es un reemplazo de cadenas: doce pruebas fijan la versión
vigente y hay que crear la documentación de la versión nueva (notas de publicación, continuidad y
changelog) y añadir las entradas correspondientes al registro de contratos superados
(`tests/historical_contracts_577.json`). Hacerlo a medias deja el repositorio con pruebas en rojo,
que es peor que no hacerlo. Es una tanda propia, separada de los cambios de interfaz.

## Un error cometido en esta tanda

Al retirar el código muerto se borró `belongsToMode` creyendo que nadie lo llamaba: se usaba como
referencia de método (`this::belongsToMode`), forma que el detector no veía porque sólo buscaba
llamadas con paréntesis. La compilación de Forge lo detuvo y se restauró en el mismo turno. El
detector de código muerto no es concluyente: la compilación decide.
