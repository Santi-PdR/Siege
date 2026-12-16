# SIEGE 5.73.0 — ajustes claros y evidencia verificada

**Estado:** build de trabajo; no publicado · **Tipo:** mod cliente para Forge 1.20.1.

Esta tanda simplifica la presentación y los ajustes sin retirar preferencias
funcionales ni alterar el servidor, los mundos o el protocolo.

## Ajustes y textos

- Se retiraron el selector de perfiles gráficos, los modos heredados Rendimiento,
  Equilibrado y Cinemático, y su preferencia persistida. No queda una variante
  Personalizada o automática. La revisión
  802 migra archivos anteriores y elimina esos campos obsoletos al guardarlos.
  Si una versión anterior tenía las líneas de barrido apagadas, ese estado pasa a
  intensidad cero en lugar de reactivarse.
- Se mantienen música, sonidos, visuales individuales, idioma, accesibilidad,
  lectura de expedientes, controles y reproducción multimedia.
- Contraste, destellos y movimiento tienen una sección propia. Se compactaron
  navegación, descripciones, ayudas y etiquetas en español e inglés; el acceso a
  Opciones de Minecraft, diagnóstico, recuperación y reinicio sigue disponible.
- Ctrl+K y la paleta de comandos continúan retirados, sin sustituto.

## Third Justice

- La auditoría del JAR 5.71 encontró 313 fotogramas a 640×360, aunque la fuente
  de prueba conservada es 256×144. Se corrigió esa ampliación: la fuente MP4
  base64 decodifica a 13.077 bytes; el encabezado de película declara 31.334 s,
  mientras la pista dura 31.333333 s. FFprobe redondea esta última a 31.333 s,
  valor que conserva el manifiesto; FFmpeg confirma H.264, 256×144 y 16:9.
- La preparación reproduce 313 fotogramas a 10 fps, sin ampliar la fuente. El
  manifiesto refleja el resultado generado y las imágenes de vista previa se
  extraen de la misma secuencia. El MP4 directo truncado de 10.000 bytes falla
  la lectura (`moov atom not found`) y no se usa como fuente completa; se conserva
  entre las fuentes sin borrarlo.
- Los fotogramas del reel se generan durante la preparación y quedan fuera de
  Git. La vista inline conserva escala nativa.

## Validación y publicación

Se añadieron regresiones de migración y de la eliminación de perfiles, y se
actualizaron los contratos de distribución y ayudas. CI genera `sounds.json`
desde los OGG realmente preparados para no anunciar pistas opcionales ausentes.
El auditor del JAR exige que todas las referencias resuelvan y comprueba las 21
rutas de escenas, imágenes, locales, audio, secuencia y dimensiones nativas.
Como referencia, el JAR
5.71.0 identificado por `dist/manifest.json` pasa la decodificación completa de
437 texturas y nueve archivos OGG. Las fuentes actuales más las imágenes
recuperadas del JAR de referencia pasan la preparación de fondos en un
sandbox temporal; un fixture de auditoría construido con esos recursos pasa las
verificaciones de recursos y Third Justice. Esos resultados no validan una
compilación Forge ni un JAR 5.73. El entorno de trabajo no dispone de
Java/Gradle; la compilación Forge 1.20.1 con Java 17 y las pruebas Java de CI
quedan pendientes. No se ha iniciado Minecraft ni se afirma una
verificación visual en juego. No se publica release ni se despliega esta build.
