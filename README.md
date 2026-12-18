# Eternal Craft — SIEGE

Mod cliente para **Minecraft Forge 1.20.1**, compilado con Java 17. SIEGE reemplaza la experiencia de menú con una interfaz táctica y reúne Biblioteca de Referencia, Intel, navegación, música personal, herramientas de diagnóstico y accesibilidad. No requiere instalarse en el servidor ni modifica mundos o protocolo.

## Estado de esta rama

**SIEGE 5.73.0 — en desarrollo, no publicada** · [Notas de trabajo](docs/CHANGELOG-5.73.0.md) · [Historial completo](docs/README.md)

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

## Resumen de la publicación 5.71.0 (histórico)

- Navegación adaptable y accesible por teclado; Briefing concentra el material de referencia y se retiraron puertas redundantes.
- Ajustes reorganizados, con ayuda contextual para los controles y distribución que respeta ventanas compactas.
- Biblioteca de Referencia con búsqueda, favoritos locales y navegación entre entradas.
- Intel, atlas, progresión, Sala Multimedia y herramientas de diagnóstico con filtros, orientación y ayudas contextuales.
- Música personal opcional para enlaces compatibles y archivos locales. Las pistas y la biblioteca permanecen en el cliente; los binarios auxiliares se descargan solo tras confirmar y se verifican por SHA-256.
- CopyPasteMod conserva sus ranuras y asignaciones de teclas, accesible desde las pantallas del cliente.

El detalle y el historial de cada tanda están en los [changelogs](docs/README.md). Los detalles concretos de 5.71 están en [CHANGELOG-5.71.0](docs/CHANGELOG-5.71.0.md) y [MEJORAS-5.71.0](docs/MEJORAS-5.71.0.md).

## Desarrollo y compilación

El workflow de validación de Forge es manual y no se ha ejecutado para este trabajo. Si se ejecuta en el futuro, prepara los recursos, corre las verificaciones, compila Forge, audita el JAR construido y lo adjunta como artefacto de esa ejecución. No contiene pasos de publicación de releases ni de escritura en el repositorio.

- [Workflow de validación Forge](https://github.com/Santi-PdR/Siege/actions/workflows/build.yml)
- Esta rama no tiene una compilación de Forge ni un JAR validado; no uses los datos de la publicación 5.71 como evidencia para 5.73.
- Para obtener el JAR de desarrollo de una rama con una build verde, usa `scripts/fetch-branch-jar.sh [rama] [carpeta-destino]`. El artefacto de GitHub se empaqueta como ZIP.

## Documentación

El [índice de documentación](docs/README.md) reúne changelogs históricos, registros de QA, arquitectura, políticas de fuentes y documentación de medios. Los documentos históricos se conservan como referencia; el README resume solo el estado vigente.
