# SIEGE 5.68.0 — mejoras acumuladas

Lista numerada de lo que cambia para el jugador. La tanda abre con lo que 5.67
dejó a medias: pantallas que todavía pedían ratón y detalle que no se podía leer
seguido.

Estado: **en curso**. La versión no se publica hasta completar la tanda.

## Interfaz, teclado y navegación

1. **El Mapa de Progresión se recorre con el teclado.** Flechas, Re/Av Pág,
   Inicio y Fin cambian de nodo dentro de la vía elegida, y Enter abre su ficha
   en la Enciclopedia. Era la última pantalla de lista que exigía apuntar con el
   ratón, nodo por nodo.
2. **El visor de imágenes cambia de captura con las flechas** (o A/D), y el
   título lo dice: `3/5 · caption · ←→`. Los botones y las teclas llaman al mismo
   `step`, así que no pueden desincronizarse.

3. **El detalle del Mapa de Progresión ya no queda vacío**: sin nodo elegido
   dice «Ningún paso seleccionado» y recuerda que las flechas recorren la vía y
   Enter abre la ficha. El botón de la ficha anuncia su tecla.

4. **La Enciclopedia marca dónde coincide la búsqueda**: cada fila lleva `T`,
   `TXT` o `T+T`, con el mismo criterio que la biblioteca. Antes había que abrir
   fichas para descubrir que sólo nombraban el tema de pasada.

5. **El Atlas de Razas marca dónde coincide**: `NOMBRE`, `TXT`, `ETIQ` o `N+T`.
   Son tres formas distintas de encontrar una raza —nombre, resumen y
   etiquetas—, así que la fila dice cuál funcionó.
6. **El Tablero de Amenazas hace lo mismo** con `T`, `TXT` y `T+T`: la fila
   distingue la amenaza que se llama así de la que sólo la menciona.

7. **La ficha de conocimiento abre con su índice de párrafos**: la cabecera
   numera los párrafos por su primera frase (`1 Primera frase · 2 Segunda…`) y
   las teclas `1`–`9` saltan al elegido. Las fichas no usan encabezados —son
   párrafos corridos—, así que el índice numera párrafos en vez de inventar
   títulos que el texto no tiene.

## Estado de la tanda

Siete puntos cerrados sobre una misma idea: lo que ya existía se puede recorrer
sin ratón y la búsqueda dice por qué encontró lo que encontró. Los contratos de
5.67 siguen pasando sin cambios; falta decidir si la tanda continúa antes de
publicar.
