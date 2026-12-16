# SIEGE 5.71.0 — 27 mejoras concretas de información en Ajustes

**Publicada:** `v5.71.0` · [Descargar el JAR](https://github.com/Santi-PdR/Siege/releases/download/v5.71.0/siege-menu-5.71.0.jar) · [Índice de documentación](README.md)

Esta tanda responde a una pregunta práctica: **¿qué cambia si activo esto?** No cuenta refactorizaciones, seguridad, pruebas ni cambios internos. Cada punto es una explicación bilingüe nueva o sustancialmente más precisa en el control que describe.

## 27 ayudas contextuales nuevas o precisadas

1. **Oscuridad del panel:** aclara que cambia las placas bajo el texto, no toda la escena.
2. **Fondos animados:** informa que apagarlo deja fija la escena actual.
3. **Oscuridad del fondo:** explica que ajusta la sombra de toda la escena.
4. **Efectos tácticos:** identifica barridos y respuestas animadas; indica que Movimiento reducido prevalece.
5. **Intensidad de interferencia:** explica la fuerza del efecto y que 0 % lo elimina.
6. **Volumen de música:** distingue la banda sonora del volumen UI y del volumen general de Minecraft.
7. **Fuente de música:** aclara las opciones (banda SIEGE, pistas propias o ambas) y que cambiar de modo no borra la biblioteca.
8. **Aviso de nueva pista:** explica dónde aparece la tarjeta y qué anuncia.
9. **Duración del aviso:** indica qué temporiza el slider.
10. **Volumen UI:** aclara que afecta clics y confirmaciones, no música ni volumen general.
11. **Sonido al señalar:** explica cuándo se reproduce el aviso de hover.
12. **Sonidos de interfaz:** enumera clics, confirmaciones y navegación que controla.
13. **Modo lectura al abrir:** distingue la vista de texto de la imagen inicial del dossier.
14. **Lectura cómoda:** explica el aumento de interlineado.
15. **Papel oscuro:** precisa que solo cambia el papel de los dossiers Intel.
16. **Intel en portada:** explica que muestra tarjetas y que se pueden abrir.
17. **Animaciones de Intel:** identifica el efecto animado de las fichas de jefes y sus límites de accesibilidad.
18. **Rotación automática:** explica el avance de tarjetas y recuerda que las flechas manuales siguen funcionando.
19. **Pausa al leer:** explica que el hover detiene la rotación.
20. **Progreso de rotación:** aclara que la barra aplica con la rotación automática activa.
21. **Estado del dossier:** indica dónde aparece el estado configurado.
22. **Contraste automático:** explica que refuerza la sombra detrás del texto.
23. **Alto contraste:** describe su efecto en la interfaz y aclara que no altera el arte de los dossiers.
24. **Reducir destellos:** explica su prioridad frente a otros efectos.
25. **Movimiento reducido:** comunica su alcance en movimiento y transiciones.
26. **Atajos en partida:** aclara que habilita las teclas de mensajes guardados sin borrar los textos.
27. **Confirmar al salir:** informa que pregunta antes de cerrar Minecraft desde el menú SIEGE.

## Mejoras adicionales (no incluidas en los 27)

- Los sliders ahora tienen tooltip contextual; ya no dependen solo de su etiqueta y porcentaje.
- Anterior, Reiniciar, Siguiente, Aleatorio, Galería y Reactivar rotación explican su acción individual.
- El selector de fuente de música actualiza tanto su mensaje accesible como la etiqueta visible al cambiar de modo.
- Los avisos de pista también se muestran en ventanas compactas cuando queda espacio, con una tarjeta más baja. El botón de música del título explica que avanza la pista y anuncia el tema actual al pasar el cursor; el dato se sincroniza también cuando cambia la rotación automática.

## 25 ayudas nuevas en otras pantallas

1. Sala Multimedia: volver.
2. Sala Multimedia: abrir la Galería.
3. Sala Multimedia: pestaña de pista actual.
4. Sala Multimedia: pestaña de ambientes.
5. Sala Multimedia: pestaña de música y referencias.
6. Sala Multimedia: pestaña visual.
7. Reproducción: pista anterior.
8. Reproducción: reiniciar la pista actual.
9. Reproducción: pista siguiente.
10. Reproducción: fijar la pista o volver al azar.
11. Acceso a la biblioteca de música propia.
12. Fijar la escena anterior.
13. Reanudar rotación automática.
14. Fijar la escena siguiente.
15. Preset Stronghold: informa qué fondo fija y que no altera la música.
16. Preset Núcleo: informa qué fondo fija y que no altera la música.
17. Preset Tesla: informa qué fondo fija y que no altera la música.
18. Mis Textos: volver y guardar cambios pendientes.
19. Mis Textos: mostrar las ranuras anteriores.
20. Mis Textos: mostrar las ranuras siguientes.
21. Reel de evidencia: salir del visor.
22. Visor de imágenes: volver al artículo de origen.
23. Visor de imágenes: ver la captura anterior.
24. Visor de imágenes: ver la captura siguiente.
25. Archivo: volver a la biblioteca principal.

Además, la Sala Multimedia ya no permite desplazar la selección más allá de la última página completa; el título del pie acompaña al primer elemento realmente visible.

## 13 ayudas contextuales adicionales

26. Música propia: volver sin detener descargas en cola.
27. Música propia: validar y encolar un enlace compatible.
28. Música propia: abrir la carpeta local de pistas.
29. Música propia: reintentar enlaces fallidos guardados.
30. Música propia: convertir en lote los archivos pendientes.
31. Música propia: diferenciar instalar, actualizar y releer carpeta.
32. Música propia: vaciar la biblioteca con confirmación.
33. Diagnósticos: volver sin aplicar reparaciones.
34. Diagnósticos: indicar que la reparación es segura, limitada al elemento y puede no estar disponible.
35. Diagnósticos: acceder a controles de estado del cliente.
36. Diagnósticos: acceso rápido a estado y recuperación.
37. Diagnósticos: acceso rápido a búsqueda de pantallas y acciones.
38. Diagnósticos: acceso rápido a preferencias de interfaz, accesibilidad y medios.

## 18 detalles de acción al pasar por resultados de Ctrl+K

En la paleta, cada una de las 18 acciones ahora revela su explicación específica al pasar el cursor, sin reemplazar la selección ni ejecutar nada. Esto permite comparar destinos y conmutadores antes de activar uno, incluso cuando aún no está seleccionado.

## 9 ayudas para la biblioteca de referencia

1. Entrada: recorrido recomendado y conceptos iniciales.
2. Lore: mundo, facciones y contexto.
3. Dificultad: reglas y modificadores.
4. Crónicas: desenlaces históricos.
5. Inspiración: referencias y su influencia.
6. Objetos: armas y funciones conocidas.
7. Volver: conserva la posición de lectura de la sesión.
8. Buscar: filtra títulos y contenido.
9. Spoilers: revela la entrada solo durante esta sesión.

## 8 ayudas en tableros conectados

- Tablero de amenazas: salida de solo lectura, búsqueda por campos y apertura de la ficha de origen.
- Atlas de razas: regreso, búsqueda por atributos y enlace a progresión.
- Mapa de progresión: regreso sin alterar el estado del servidor y enlace a razas.

Con las 27 ayudas de Ajustes documentadas arriba, esta tanda añade 73 explicaciones contextuales específicas en pantallas y acciones: el registro alcanza 100 mejoras diferenciables de información y navegación. La paginación completa de referencias multimedia añade además una corrección funcional.

## Acción adicional: copiar el informe de diagnóstico

El control duplicado de «Estado del cliente» en la fila inferior se reemplazó por «Copiar informe»; el acceso a Estado sigue disponible en la fila de navegación rápida. La acción copia un resumen de prioridad y cada hallazgo, impacto y recomendación en texto plano, en el idioma actual. El botón y el atajo Ctrl+C confirman temporalmente «Copiado» y no ejecutan reparaciones ni cambian ajustes.

## Filtros de búsqueda en Sala Multimedia

Las pestañas de ambientes, referencias musicales y visuales ahora incluyen búsqueda propia. El filtro revisa título y metadatos pertinentes (propósito, tipo, notas o identificador), conserva una consulta distinta por pestaña y reinicia la posición de la lista al cambiar el texto. Cada pestaña muestra coincidencias sobre total y ofrece un botón × para limpiar el filtro. El pie, el título visible y los límites de rueda/teclado siguen la lista filtrada. Si no hay coincidencias, se explica cómo recuperar todas las entradas. Las flechas del teclado quedan en manos del campo mientras se escribe.

## Biblioteca personal: favoritos persistentes

Se puede guardar o quitar cualquier artículo de la Biblioteca de Referencia con **B** o la estrella del visor. La lista muestra una estrella junto al título; el filtro de favoritos reúne artículos guardados de todas las secciones, con la categoría indicada delante del título, y se combina con la búsqueda global. El estado se almacena en la configuración del cliente, se valida y sobrevive al restablecimiento de preferencias, que ya no borra este dato personal. Al quitar el favorito desde el filtro, la entrada desaparece del listado y la selección pasa a la siguiente disponible.

## Revisión transversal de pantallas de referencia

- **Atlas:** limpiar búsqueda con ×, mostrar coincidencias frente al total, y obtener en cada resultado título, dominio y resumen antes de abrirlo.
- **Archivo de campo:** conserva la búsqueda al cambiar de categoría, muestra resultados sobre total, orienta cuando la consulta no tiene coincidencias y permite saltar entre categorías con Ctrl+1–3.
- **Búsqueda por escritura directa:** Biblioteca, Atlas de Razas y Sala Multimedia enfocan su buscador visible al empezar a escribir, sin exigir un clic previo; los campos de edición ya enfocados conservan prioridad. En las tres, Esc devuelve el foco a la lista sin cerrar la pantalla. Los caracteres posteriores al primero siguen llegando al campo ya enfocado.
- **Visor de imágenes de Inteligencia:** la ayuda visible y el tooltip al recortarse anuncian zoom con rueda o +/-; las flechas exploran la imagen ampliada, Mayús acelera el desplazamiento y 0 reajusta la vista. Volver aclara que retorna a la ficha.
- **Visor de imágenes de Biblioteca:** la cabecera hace visibles las flechas y los atajos Inicio/Fin para recorrer galerías; el título completo sigue disponible al pasar el cursor si el ancho lo recorta.
- **Campos de edición:** en CopyPaste, Escape cancela la captura activa o quita el foco del editor; en el campo de enlace musical quita primero el foco. Después se conserva el cierre normal de la pantalla.
- **Enciclopedia:** comparte búsqueda limpiable y contador por sección; el hover de cada entrada ofrece dominio y resumen.
- **Tablero de amenazas y Atlas de Razas:** limpieza directa y conteo `coincidencias/total`; el hover de cada amenaza ofrece título, estado y una vista previa acotada, y el de una raza añade rareza, progresión y resumen.
- **Rutas de raza:** las variantes muestran su resumen al pasar el cursor y explican que volver no altera al personaje.
- **Fichas de conocimiento:** los enlaces siguientes aclaran a qué tema conducen y que solo continúan la lectura; el índice de párrafos anuncia que 1–9 salta directamente.
- **Briefing y Sistema:** salidas y enlaces explican qué pantalla abren y separan lectura de cambios; Diagnósticos y opciones nativas tienen ayuda también en modo compacto.
- **Mapa de progresión:** cada etapa expone resumen y nivel de certeza en su tooltip, tanto en disposición compacta como amplia.

## Verificación

- `tests/test_settings_help.py` verifica las 31 explicaciones y los controles con tooltip.
- `tests/test_surface_tooltips.py` cubre las 73 ayudas nuevas y el límite de página de la Sala Multimedia.
- `tests/test_palette_visibility.py`, `tests/test_release_571.py`, `tests/test_ui_simplification.py` y `tests/test_installer.py`.
- `git diff --check`.
