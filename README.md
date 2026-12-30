# Eternal Craft — SIEGE

Mod cliente para **Minecraft Forge 1.20.1**, compilado con Java 17. SIEGE reemplaza la experiencia de menú con una interfaz táctica y reúne Biblioteca de Referencia, Intel, navegación, música personal, herramientas de diagnóstico y accesibilidad. No requiere instalarse en el servidor ni modifica mundos o protocolo.

## Versión estable

**SIEGE 5.77.0 — estable** · [Notas de la publicación](docs/NOTAS-PUBLICACION-5.77.0.md) · [Continuidad y estado](docs/CONTINUIDAD-5.77.0.md) · [Historial completo](docs/README.md)

Cierra la renovación: 23 etapas sobre interfaz, contenido, legibilidad, movimiento y sonido, sin
funciones nuevas al final y sin recursos inventados. Es de cliente: no se instala en el servidor ni
modifica mundos o protocolo.

- **Descargar el mod (.jar):** [siege-menu-5.77.0.jar](https://github.com/Santi-PdR/Siege/releases/download/v5.77.0/siege-menu-5.77.0.jar)
- **Página de la versión:** [GitHub Releases — v5.77.0](https://github.com/Santi-PdR/Siege/releases/tag/v5.77.0)
- **Tamaño:** 56 835 452 bytes
- **SHA-256:** `6ef426ad4311393453fe9a99e4d1b14bce4d021dcb0b27db7bb7912337dca869`
- **Build:** [GitHub Actions run 52648503946](https://github.com/Santi-PdR/Siege/actions/runs/52648503946),
  compilación completa de Forge y auditoría del JAR en el mismo run que adjuntó el archivo
  (commit `65b5a46`, etiqueta `v5.77.0`). Este archivo reemplaza al publicado antes con el mismo
  número: la etiqueta `v5.77.0` apunta ahora a `c5d670d`.

**Correcciones de esta entrega:** fallos de audio con el nombre de la pista, cola de reproducción
visible, aviso de música atenuada, volumen que se comprueba de oído, fecha del último fallo, barra
de nivel en la sala y retiro de seis métodos sin uso. El detalle, con lo que falta y por qué, está en
[Entrega 5.77.0 — correcciones](docs/ENTREGA-5.77.0-CORRECCIONES.md).

La publicación anterior, **SIEGE 5.71.0**
([notas](https://github.com/Santi-PdR/Siege/releases/tag/v5.71.0)), queda como referencia histórica:
los enlaces y verificaciones de esa versión describen únicamente ese archivo.

## Instalación

1. Instala **Minecraft 1.20.1**, **Forge** y **Java 17** en tu launcher.
2. Descarga el archivo `.jar` del enlace anterior.
3. Con el juego cerrado, coloca el JAR en la carpeta `mods` de esa instancia.
4. Inicia Minecraft con el perfil Forge 1.20.1.

No descomprimas el JAR para instalarlo. Si usas una instalación anterior, quita los JAR viejos `siege-menu-*.jar` de la carpeta `mods` para evitar duplicados. La versión 5.71.0 es de cliente: no hace falta reemplazar el mod del servidor.

El instalador automatizado del repositorio se alimenta de la distribución validada en `main`. Si `main` todavía no se actualizó a la última versión, utiliza el enlace directo de la release de arriba.

Para probar una rama en curso, `scripts/fetch-branch-jar.sh [rama] [carpeta]` baja el JAR de su última compilación correcta. Requiere `gh` autenticado y no publica nada; si la rama no tiene una compilación válida, se detiene sin entregar archivo.

## Resumen de la publicación 5.71.0 (histórico)

- Navegación adaptable y accesible por teclado; Briefing concentra el material de referencia y se retiraron puertas redundantes.
- Ajustes reorganizados, con ayuda contextual para los controles y distribución que respeta ventanas compactas.
- Biblioteca de Referencia con búsqueda, favoritos locales y navegación entre entradas.
- Intel, atlas, progresión, Sala Multimedia y herramientas de diagnóstico con filtros, orientación y ayudas contextuales.
- Música personal opcional para enlaces compatibles y archivos locales. Las pistas y la biblioteca permanecen en el cliente; los binarios auxiliares se descargan solo tras confirmar y se verifican por SHA-256.
- CopyPasteMod conserva sus ranuras y asignaciones de teclas, accesible desde las pantallas del cliente.

El detalle y el historial de cada tanda están en los [changelogs](docs/README.md). Los detalles concretos de 5.71 están en [CHANGELOG-5.71.0](docs/CHANGELOG-5.71.0.md) y [MEJORAS-5.71.0](docs/MEJORAS-5.71.0.md).

## Desarrollo y comprobaciones

La renovación está incompleta. El estado, las restricciones y los resultados vigentes se reúnen en [Continuidad 5.77.0](docs/CONTINUIDAD-5.77.0.md); las cifras de tandas anteriores no validan el árbol actual.

- Última batería registrada, anterior a este cierre documental: **29 scripts Python pasan y 11 fallan**, excluyendo `test_installer.py`; `test_release_577.py` pasa tras preparar los OGG ignorados. Las causas concretas y sus límites están en el documento de continuidad.
- Tree-sitter analizó 114 fuentes Java y 103 pruebas/stubs sin errores sintácticos. No equivale a compilar ni a ejecutar código.
- Existen registros históricos de pruebas Java con ECJ, dobles y FFmpeg en el [changelog](docs/CHANGELOG-5.77.0.md), correspondientes a un estado anterior. **No validan los cambios posteriores**; las pruebas Java preparadas durante las últimas etapas no se compilaron ni ejecutaron.
- No se validaron el build Forge, el cliente, la salida OpenAL/PCM ni las interfaces de la versión actual. La prohibición vigente incluye compilar, generar JAR, iniciar Minecraft y ejecutar Actions.
- Las dos imágenes originales Third Justice se conservaron; los OGG generados se ignoran en Git y pueden faltar en otra sesión. No se deben modificar los masters.

## Documentación

El [índice de documentación](docs/README.md) reúne changelogs históricos, registros de QA, arquitectura, políticas de fuentes y documentación de medios. Los documentos históricos se conservan como referencia; el documento de continuidad identifica el estado vigente y las limitaciones.
