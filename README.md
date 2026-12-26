# Eternal Craft — SIEGE

Mod cliente para **Minecraft Forge 1.20.1**, compilado con Java 17. SIEGE reemplaza la experiencia de menú con una interfaz táctica y reúne Biblioteca de Referencia, Intel, navegación, música personal, herramientas de diagnóstico y accesibilidad. No requiere instalarse en el servidor ni modifica mundos o protocolo.

## Estado de esta rama

**SIEGE 5.77.0 — en desarrollo, no publicada** · [Continuidad y estado actual](docs/CONTINUIDAD-5.77.0.md) · [Notas de trabajo](docs/CHANGELOG-5.77.0.md) · [Historial completo](docs/README.md)

La última versión publicada que documenta este README sigue siendo **SIEGE 5.71.0**. Los enlaces de descarga y los datos de verificación que siguen pertenecen exclusivamente a esa publicación previa; no describen ni validan el estado de esta rama.

- **Descargar el mod (.jar):** [siege-menu-5.71.0.jar](https://github.com/Santi-PdR/Siege/releases/download/v5.71.0/siege-menu-5.71.0.jar)
- **Página de la versión:** [GitHub Releases — v5.71.0](https://github.com/Santi-PdR/Siege/releases/tag/v5.71.0)
- **SHA-256:** `b3f45a7ac4f878ab1d826f3452a012de672e1629262b52883d72afcc8375e63a`
- **Build:** [GitHub Actions](https://github.com/Santi-PdR/Siege/actions/runs/49812619922), completado correctamente desde el commit `30a0ca455dc08ec9e132cf9c20691c3c3dcfb1f4`.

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
