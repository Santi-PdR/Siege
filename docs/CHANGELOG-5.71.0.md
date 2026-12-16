# SIEGE 5.71.0 — Ajustes legibles, sin pisarse

Esta tanda mejora la **geometría y la lectura de Ajustes**: las secciones compactas ya no comparten espacio con el encabezado, el nombre de sección y su descripción tienen carriles propios, y el panel respeta el ancho real de la ventana.

## Cambios

- En ventanas compactas, el encabezado queda separado de las pestañas de sección; antes ambas cosas empezaban en la misma línea y se solapaban.
- La descripción de la sección aparece siempre: alineada al extremo derecho en paneles amplios y centrada en una fila propia cuando el contenido es angosto. El texto se recorta antes de tocar el título o el primer control.
- El ancho del panel se limita al área disponible, también en ventanas menores al tamaño lógico habitual; ya no fuerza un ancho mínimo que pueda salir de la pantalla. Las pestañas pasan a una sola columna cuando el rail no admite botones de tamaño seguro.
- `SiegeSettingsLayout` concentra las medidas y el punto de quiebre, para que el render y las pruebas usen las mismas reglas.
- Se agrega `SettingsLayoutTest`, una batería de más de mil combinaciones de ancho, filas de pestañas y textos de descripción para comprobar márgenes, separación y espacio vertical.
- La paleta Ctrl+K conserva todas las coincidencias, muestra el tramo visible y la explicación de la acción, y comunica el estado actual de sus interruptores. Cambiar la búsqueda vuelve a la mejor coincidencia; la rueda sólo desplaza resultados al pasar sobre el panel.
- Se separaron visualmente los rótulos, la explicación de la acción y las filas de resultados, dejando también libre la línea de ayuda del pie en ventanas compactas.
- La ayuda de Ajustes en el menú principal ahora enumera las cinco secciones reales, en vez de repetir los nombres antiguos de categorías retiradas.
- Treinta y una opciones de Ajustes explican en su propio tooltip qué cambian y qué otros ajustes las limitan. Los sliders también reciben ayuda contextual; antes varios controles solo mostraban un nombre y un porcentaje.
- Los controles de música y fondos aclaran por separado qué hacen «Anterior», «Reiniciar», «Siguiente», «Aleatorio», «Galería» y «Reactivar rotación», evitando depender de iconos o de probar cada acción.
- El aviso de pista nueva también aparece en ventanas compactas cuando queda espacio bajo el menú; usa una tarjeta más baja en vez de desaparecer solo por el ancho.
- En las pantallas integradas con el chrome compartido, la aparición conserva duración y opacidad bajas con una curva suave; se desactiva con efectos o movimiento reducido.
- La Sala Multimedia permite filtrar ambientes, referencias musicales y escenas por título y metadatos, conserva búsquedas por pestaña, muestra resultados sobre total, incluye un botón de limpieza y explica cuando no hay coincidencias.
- El tablero de diagnóstico copia al portapapeles prioridad, hallazgos, impacto y recomendaciones con el botón o Ctrl+C; el acceso redundante de Estado del cliente se retiró de la fila inferior.
- La Biblioteca de Referencia permite guardar artículos con B o el botón de estrella, marcar cada favorito en el índice y abrir una vista global de guardados con categoría y búsqueda. La colección persiste en el cliente y sobrevive al restablecimiento de preferencias.
- Atlas, Enciclopedia, Archivo de campo, Tablero de amenazas y Atlas de Razas muestran conteo por vista y limpieza directa de búsqueda; el Archivo conserva la consulta al cambiar de categoría y admite Ctrl+1–3 para saltar entre ellas; Biblioteca, Atlas de Razas y Sala Multimedia aceptan escritura directa para enfocar la búsqueda, y Esc devuelve el foco a la lista sin cerrar; la escritura continua se entrega al campo enfocado. Los resultados exponen su contexto antes de abrirlos, con vistas previas acotadas para amenazas. El visor de Inteligencia anuncia sus controles de zoom, desplazamiento y reajuste también cuando la ayuda se recorta. En CopyPaste, Escape cancela la captura activa o quita el foco del editor; en el campo de enlace musical devuelve primero el foco al resto de la pantalla. El visor de imágenes de Biblioteca también muestra Inicio/Fin para navegar a los extremos. Rutas de raza, Fichas, Briefing, Sistema y Progresión explican también sus rutas y controles de teclado.

## Criterios de diseño revisados

Se revisó el README público de [Mod Menu](https://github.com/TerraformersMC/ModMenu): presenta una lista filtrable, un panel de detalle con metadatos legibles y un acceso directo a la configuración cuando el mod lo ofrece; además contempla nombres y descripciones traducibles. Mod Menu es de Fabric, no una dependencia apropiada para este mod Forge. Se toman solo patrones generales: categorías visibles, acceso directo, texto recortado antes de colisionar y comprobaciones de layout a distintos tamaños. No se añade una integración ni dependencia externa.

## Verificación

- `tests/SettingsLayoutTest.java`: márgenes de panel, separación entre encabezado y pestañas, y etiquetas de la introducción.
- `tests/test_release_571.py`, `tests/test_palette_visibility.py` y `tests/test_settings_help.py`: contratos de Ajustes, sus 31 explicaciones, resultados completos, estados y carriles de presentación de la paleta.
- `CommandPaletteTest` comprueba los límites de las filas y deja espacio real para el pie y la explicación.
- `tests/java_syntax.py` y compilación real de Forge en GitHub Actions.
