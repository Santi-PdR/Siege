# SIEGE 5.66.0 — la música personal se maneja sola

**Fecha:** 2026-12-11 · **Base:** 5.65.0 · **Tipo:** cliente

5.65 hizo que la música personal funcionara en una instalación nueva. 5.66
arregla lo que pasa después, cuando el jugador ya la usa: pegar varios links,
equivocarse, bajar algo lento o querer callar el menú un momento.

---

## 1. Varios links, una cola

Antes sólo se podía bajar **un link por vez**. El segundo rebotaba con *"ya hay
una descarga en curso"*, y si el primero fallaba el jugador tenía que acordarse
de volver a pegarlo.

Ahora los links se **encolan** y bajan de a uno:

| Situación | Antes | Ahora |
|---|---|---|
| Pegás dos links seguidos | el segundo se rechaza | los dos quedan en cola |
| Un link falla (red, 429, ffmpeg) | queda muerto | se reintenta a los 10 s y a los 60 s |
| Falló tres veces | silencio | queda **visible** con su motivo |
| Querés volver a intentarlo | pegar el link otra vez | botón **REINTENTAR FALLIDOS** |
| Cerrás el juego con links sin audio | quedan a medias | `resumeMissingLinks()` los reencola |

Un link repetido no se encola dos veces, y un fallo definitivo no bloquea a los
demás: la cola sigue con el siguiente.

## 2. Escuchar antes de elegir

La lista muestra temas con audio real, pero no había forma de oírlos sin
fijarlos como tema del menú y esperar el arranque.

- **ESCUCHAR** en la fila reproduce esa pista y la marca en verde.
- **DETENER** (o volver a tocar la fila) corta y vuelve al tema que estaba
  seleccionado; la selección guardada nunca cambia.
- Tecla **E** escucha la fila visible; **R** reintenta los fallidos. Ninguna de
  las dos escribe en el campo de enlace.

## 3. Silencio rápido

- **F8** (cambiable en `Controles → SIEGE`) silencia la música del menú por 90
  segundos, sin tocar el interruptor de Ajustes ni perder el tema.
- Apretarla de nuevo devuelve el audio; si el jugador se olvida, vuelve solo.
- La tira de estado muestra `SILENCIO 45s` o `ESCUCHA <tema>`, así nadie se
  pregunta por qué no suena nada.

## 4. Convertir de una vez

La lista sólo reproduce WAV, así que un `.ogg` aparece como CONVERTIR. Con una
biblioteca real eso era una tarde de clics: uno por fila, esperando cada
conversión.

- Botón **CONVERTIR TODO** (sólo aparece si hay algo que convertir).
- Los archivos se convierten **de a uno**, en orden alfabético, y el pie dice
  cuántos faltan (`CONVIRTIENDO · quedan 7`).
- Extensiones aceptadas: `ogg`, `mp3`, `m4a`, `flac`, `opus`, `aac` (y `wav`,
  que nunca se reconvierte).

## 5. El diagnóstico también sabe de música

`Diagnóstico` era el lugar donde uno mira cuando algo no anda, pero la música
personal no aparecía. Ahora hay una entrada `MÚSICA PERSONAL` con el estado real
y una reparación concreta:

| Estado | Qué dice | Reparación |
|---|---|---|
| Faltan `yt-dlp`/`ffmpeg` | no se pueden bajar links, el audio local sí suena | instala las herramientas |
| Instalación falló | sin herramientas no hay descargas | reintenta la instalación |
| Descargas fallidas | se intentaron tres veces | reencola esos links |
| Descargas en cola | la cola trabaja de a un link | avisa que cerrar el juego la corta |
| Todo bien | N pistas listas + estado de herramientas | ninguna |

## 6. Lo que también se limpió

- La pantalla de música perdió dos renglones fijos (el título de perfil y
  `Herramientas: …`): el estado de las herramientas vive en su botón
  (`INSTALAR` / `ACTUALIZAR`) y el de la cola en el pie.
- El campo de enlace subió 12 px al liberarse ese espacio.
- Un link guardado sin audio se puede reintentar tocándolo, sin buscarlo de
  nuevo.
- Si falta ffmpeg para convertir un `.ogg`, la fila lo dice y manda a INSTALAR
  en vez de no hacer nada.

## 7. Compatibilidad

- Versión anterior: **5.65.0**. No cambia el formato de la lista de música ni
  de `config/siege-copypaste.txt`.
- CopyPasteMod sigue igual: la tecla manda el texto, no hay Ctrl+C/Ctrl+V.
- La tecla de silencio es nueva, con texto en los 14 idiomas.
