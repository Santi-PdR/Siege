# SIEGE 5.71.0 — Ajustes legibles, sin pisarse

Esta tanda mejora la **geometría y la lectura de Ajustes**: las secciones compactas ya no comparten espacio con el encabezado, los nombres de sección y perfil tienen carriles propios, y el panel respeta el ancho real de la ventana.

## Cambios

- En ventanas compactas, el encabezado queda separado de las pestañas de sección; antes ambas cosas empezaban en la misma línea y se solapaban.
- El perfil activo se dibuja en una fila propia cuando el ancho del contenido no alcanza para compartirla con el nombre de sección. En paneles amplios se conserva el diseño en una sola fila, recortado antes de que los rótulos se toquen.
- El ancho del panel se limita al área disponible, también en ventanas menores al tamaño lógico habitual; ya no fuerza un ancho mínimo que pueda salir de la pantalla. Las pestañas pasan a una sola columna cuando el rail no admite botones de tamaño seguro.
- `SiegeSettingsLayout` concentra las medidas y el punto de quiebre, para que el render y las pruebas usen las mismas reglas.
- Se agrega `SettingsLayoutTest`, una batería de más de mil combinaciones de ancho, filas de pestañas y textos de perfil para comprobar márgenes, separación y espacio vertical.

## Criterios de diseño revisados

Se revisó el README público de [Mod Menu](https://github.com/TerraformersMC/ModMenu): presenta una lista filtrable, un panel de detalle con metadatos legibles y un acceso directo a la configuración cuando el mod lo ofrece; además contempla nombres y descripciones traducibles. Mod Menu es de Fabric, no una dependencia apropiada para este mod Forge. Se toman solo patrones generales: categorías visibles, acceso directo, texto recortado antes de colisionar y comprobaciones de layout a distintos tamaños. No se añade una integración ni dependencia externa.

## Verificación

- `tests/SettingsLayoutTest.java`: márgenes de panel, separación entre encabezado y pestañas, y etiquetas de la introducción.
- `tests/test_release_571.py`: versión, changelog, README y uso de las reglas geométricas compartidas.
- `tests/java_syntax.py` y compilación real de Forge en GitHub Actions.
