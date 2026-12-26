# Vista previa sin Java

Dibuja las pantallas de SIEGE en PNG sin compilar el mod ni abrir Minecraft. Traduce
`src/main/java` a JavaScript y lo ejecuta sobre dobles de Minecraft escritos a mano.

Sirve para encontrar textos cortados, solapes, huecos y errores de recorrido. **No equivale
a compilar ni a probar en Forge**: no comprueba tipos, los dobles son aproximados y no hay
OpenAL, red ni recursos de otros mods.

```sh
pip install tree_sitter tree_sitter_java
npm i --prefix /tmp/nc @napi-rs/canvas
python3 scripts/preview/glyphs.py <regular-bitmap-export.txt> /tmp/glyphs.json   # ver su cabecera
python3 scripts/preview/transpile.py src/main/java /tmp/siege.js
CANVAS=/tmp/nc/node_modules/@napi-rs/canvas node scripts/preview/render.js \
  /tmp/siege.js /tmp/glyphs.json /tmp/salida "SiegeAtlasScreen@960x540" \
  "SiegeProgressionMapScreen@427x240@key:264,b:TRIALS"
```

Acciones: `click:x:y`, `move:x:y`, `key:n[:mods]`, `type:texto`, `scroll:x:y:delta`,
`b:TEXTO`, `wait:ms`, `pick:n`, `res:w:h`. Entorno: `SIEGE_LANG`, `SIEGE_CONFIG` y
`SIEGE_SETUP` (módulo que recibe el entorno y puede cambiar ajustes).

`native.js` imita las pantallas de Minecraft: Mundos y Editar mundo, Idioma, Teclas, Sonido, Vídeo,
Controles, Paquetes, Opciones y Confirmación. Sus medidas están escritas de memoria, tomadas del código de
1.20.1: orientan sobre la composición, no la demuestran.

Para capturas conviene apagar las animaciones: `SIEGE_SETUP` con `SiegeConfig.menuEffects = false`.
La entrada de folio tapa la pantalla 180 ms y una imagen fija no muestra el movimiento.

No forma parte del mod ni de su JAR.
