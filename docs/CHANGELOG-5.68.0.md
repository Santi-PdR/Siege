# SIEGE 5.68.0 — teclado completo y búsqueda que se explica

**Fecha:** 2026-12-13 · **Base:** 5.67.0 · **Tipo:** cliente

5.67 dejó tres cosas a medias: dos pantallas que seguían pidiendo ratón, y una
búsqueda que encontraba resultados sin decir por qué. 5.68 cierra eso.

---

## 1. El teclado llega a las últimas listas

- **Mapa de Progresión**: flechas, Re/Av Pág, Inicio y Fin recorren los nodos de
  la vía elegida; Enter abre la ficha del nodo en la Enciclopedia.
- **Visor de imágenes**: flechas (o A/D) cambian de captura y el título lo dice:
  `3/5 · caption · ←→`. Botones y teclas comparten el mismo `step`.
- Si el mapa no tiene nodo elegido, el panel lo explica en vez de quedar vacío.

## 2. La búsqueda dice dónde coincidió

| Pantalla | Marcas |
|---|---|
| Enciclopedia | `T`, `TXT`, `T+T` |
| Atlas de Razas | `NOMBRE`, `TXT`, `ETIQ`, `N+T` |
| Tablero de Amenazas | `T`, `TXT`, `T+T` |

Con eso se deja de abrir fichas para descubrir que sólo mencionaban el tema de
pasada.

## 3. La ficha de conocimiento abre con índice de párrafos

Las fichas no tienen encabezados: son párrafos corridos. En vez de inventar
títulos, la cabecera numera los párrafos por su primera frase
(`1 Primera frase · 2 Segunda…`) y las teclas `1`–`9` saltan al elegido. Las
fichas de un solo párrafo no muestran índice.

## 4. Estado

Publicada como **5.68.0**:

- https://github.com/Santi-PdR/Siege/releases/tag/v5.68.0 →
  `siege-menu-5.68.0.jar` (SHA-256 `2d8bdcf8…c37d1`, 756 entradas)
- merge a `main` en `65738c0`, CI en verde, `dist/` actualizado
- instalación verificada:
  `bash <(gh api repos/Santi-PdR/Siege/contents/scripts/install-latest.sh --jq .content | base64 -d)`

Siete mejoras numeradas en [`MEJORAS-5.68.0.md`](MEJORAS-5.68.0.md).
