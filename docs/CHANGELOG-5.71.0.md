# SIEGE 5.71.0 — Ajustes legibles, navegación clara

**Estado:** publicada como `v5.71.0` · **Tipo:** mod cliente para Forge 1.20.1.

- [Descargar el JAR directamente](https://github.com/Santi-PdR/Siege/releases/download/v5.71.0/siege-menu-5.71.0.jar) · [Página de la release](https://github.com/Santi-PdR/Siege/releases/tag/v5.71.0)
- [Build de GitHub Actions](https://github.com/Santi-PdR/Siege/actions/runs/49812619922): terminó correctamente desde `30a0ca455dc08ec9e132cf9c20691c3c3dcfb1f4`.
- SHA-256 del JAR: `b3f45a7ac4f878ab1d826f3452a012de672e1629262b52883d72afcc8375e63a`.

La tanda mejora la geometría de Ajustes, la visibilidad de controles y la experiencia de búsqueda y navegación. No requiere reinstalar el servidor ni cambia mundos o protocolo.

## Cambios destacados

- En ventanas compactas, el encabezado queda separado de las pestañas de sección; antes ambos empezaban en la misma línea y se solapaban.
- La descripción de cada sección aparece siempre: alineada a la derecha en paneles amplios y centrada en una fila propia cuando el contenido es angosto. El texto se recorta antes de tocar el título o el primer control.
- El ancho del panel se limita al área disponible, también en ventanas menores al tamaño lógico habitual. Las pestañas pasan a una columna cuando el espacio no admite botones de tamaño seguro.
- `SiegeSettingsLayout` centraliza las medidas y los puntos de quiebre para que el render y las pruebas apliquen las mismas reglas.
- La paleta `Ctrl+K` conserva las coincidencias, muestra el tramo visible y explica cada acción y el estado de sus interruptores.
- Las 31 opciones de Ajustes y los controles de medios ofrecen explicaciones contextuales de su efecto y sus límites.
- La Sala Multimedia filtra ambientes, referencias musicales y escenas por título y metadatos; conserva búsquedas por pestaña, muestra coincidencias sobre el total e informa cuando no hay resultados.
- La Biblioteca de Referencia permite guardar artículos, filtrar favoritos y combinarlos con la búsqueda; los favoritos persisten localmente.
- Las pantallas de referencia, inteligencia, música personal, CopyPaste, Briefing, Sistema y Progresión comunican sus rutas y controles de teclado, incluso en layouts compactos.
- Se amplían los contratos de regresión de layout, búsqueda, tooltips, navegación y recursos. La compilación Forge de GitHub Actions valida el JAR publicado.

## Criterios de diseño

Se revisó el README de [TerraformersMC/ModMenu](https://github.com/TerraformersMC/ModMenu). Mod Menu es de Fabric, no una dependencia apropiada para este mod Forge. Se tomaron solo patrones generales —lista filtrable, detalle legible, acceso directo, texto que no colisiona y comprobaciones en distintos tamaños—. No se añade una integración ni dependencia externa.

El listado detallado de ayudas y cambios de navegación está en [MEJORAS-5.71.0](MEJORAS-5.71.0.md). El estado actual, instalación y documentación histórica se mantienen en el [README](../README.md) y el [índice de documentación](README.md).
