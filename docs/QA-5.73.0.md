# QA de SIEGE 5.73.0 — estado del checkout

Esta nota separa comprobaciones de recursos/scripts de una compilación Forge.
No se compiló Forge, no se ejecutaron tests Java y no se inició Minecraft. En la
inspección final no se encontró `java`, `javac`, `gradle`, `gradlew`, `JAVA_HOME`
ni una distribución local de JDK 17/Gradle 8.8. El workflow declara Temurin 17 y
Gradle 8.8, pero no se ejecutó GitHub Actions. La consulta anterior al endpoint
de releases de Temurin indicó que el JDK Linux x64 redirige a
`objects.githubusercontent.com`, cuyo TLS está bloqueado en este sandbox; no se
descargó toolchain alguna. No se publicó ni desplegó nada.

El workflow quedó como validación de solo lectura: `permissions: contents: read`,
checkout con `persist-credentials: false`, sin input ni pasos de release, commit o
push. El artifact del JAR está después de `clean build` y de la auditoría; el
artifact de logs en fallos fue retirado. El workflow aún responde a push de
`main`/tags, PR y dispatch manual, pero esas ejecuciones solo compilan, auditan y
suben artifacts exitosos; no mutan ramas. El push previsto a la rama de trabajo
no coincide con el filtro `push` y no hay PR abierto de esa rama, por lo que no
debería iniciar Actions automáticamente. Esta configuración se revisó
estáticamente; no se ejecutó.

## Pruebas Python y gates históricos

En esta revisión se volvieron a ejecutar y pasaron `test_release_560.py`,
`test_release_562.py` (que encadena `test_release_563.py`), `test_release_563.py`,
`test_release_565.py`, `test_release_568.py`, `test_release_569.py`,
`test_release_571.py`, `test_release_572.py`, `test_release_573.py`,
`test_ui_simplification.py`, `test_command_access_removed.py` y
`test_settings_help.py`; `git diff --check` también pasó en esa ejecución. Se
integró 5.62 en el workflow y se actualizó 5.62/5.63 para comprobar destinos
vigentes, sin volver a introducir Operations; el gate 5.63 ya no encadena pruebas
históricas posteriores que no describen la UI activa. No se afirma que todo
`tests/test_*.py` se haya pasado. `test_release_567.py` se ejecutó individualmente
y falla primero porque exige su propia inclusión en el workflow; al incluirla
provisionalmente para profundizar, llegó a una expectativa de CommandStrip
retirada, y sus secciones posteriores de Hub/perfiles también son antiguas. Las otras fallas históricas
se detallan debajo.

| Prueba | Primer fallo observado | Diagnóstico y disposición |
|---|---|---|
| `test_release_014.py` | Lectura inicial de `SiegeOperationsHubScreen.java` (no existe) | Contrato acumulativo de SIEGE 3.00: numeración de changelogs, datos/clasificación de Inteligencia, accesos OPERATIONS/ENC y una larga batería del Hub/índices/rutas. Esos contratos UI ya no corresponden a la arquitectura 5.73; los datos con valor se cubren parcialmente por pruebas actuales de conocimiento/navegación, pero no se ejecuta el resto por su lectura inicial obligatoria. |
| `test_release_040.py` | Lectura inicial del mismo Hub | La prueba 4.0 incluye fuentes/citas del conocimiento, catálogo de razas/progresión y música, pero exige además ruta OPERATIONS y `new SiegeOperationsHubScreen`. Mantener solo esas invariantes de datos en tests actuales; el test no llega a validarlas individualmente en esta ejecución. |
| `test_release_050.py` | Lectura inicial del mismo Hub | Espera arquitectura `SiegeCommandNetwork` de tres carriles y el Hub como `SIEGE // OPERATIONS`, además de contenido de conocimiento, pipeline multimedia y perfiles. El Hub/perfiles fueron retirados; no es prueba vigente y queda fuera de CI. |
| `test_release_562.py` | Antes leía la pantalla Hub retirada; ahora pasa | Se cambiaron solo esas expectativas por la ausencia de la puerta retirada y rutas actuales a Briefing/Biblioteca; se conserva la cobertura de equidad de rotación, escenas y huevo de pascua. Pasa y está en el workflow. |
| `test_release_563.py` | Antes exigía `Action.OPERATIONS` y nombres viejos de ajustes; ahora pasa | Se actualizó a acciones/etiquetas vigentes y no se reintrodujo el Hub. Se retiró el encadenamiento automático de tests históricos posteriores; 5.62 lo ejecuta y exige su presencia en CI. |
| `test_release_564.py` | Intenta leer `SiegeCopyPasteKeys.java`, inexistente | La función de KeyMapping global para abrir CopyPaste fue retirada; su pantalla sigue en menú y la librería/teclas por mensaje siguen cubiertas por `CopyPasteModTest` y `test_release_565.py`. El test 5.64 conserva chequeos acoplados al antiguo key registry / open key, por lo que no se añadió al workflow. |
| `test_release_565.py` | Antes esperaba `renderHeaderWithAction(...)`, botón/atajo de apertura y la antigua forma del instalador | Se actualizó, no se descartó: comprueba el encabezado compartido actual sin acción, que CopyPaste sigue disponible desde el menú, el envío por ranura, la URL de yt-dlp fijada a versión y la instalación atómica/verificada. Pasa y ahora es gate de CI. |
| `test_release_566.py` | Intenta leer `SiegeCopyPasteKeys.java` | Comparte el acoplamiento interno ya obsoleto de 5.64 y además fija la forma de integración de la prueba. La lógica de importación/audio tiene tests Java específicos y una cobertura Python más reciente; actualizar referencias antes de usarla como gate. |
| `test_release_567.py` | Falla primero al exigir su propio comando en el workflow; al incluirlo provisionalmente, espera un guard de CommandStrip retirado | Se portaron algunas aserciones comprobables (estado vacío bilingüe, accesibilidad actual, rutas de Biblioteca y ausencia de perfiles), pero el script aún requiere CommandStrip/Hub/perfiles/atajos que ya no existen. Se conserva, no está en CI; no contarla como test aprobado. |
| `test_release_568.py` | Antes esperaba el literal truncado `"  ·  ←→"` y el README raíz con enlace directo a 5.68 | Se actualizó para verificar la indicación vigente `←→ · Inicio/Fin` y que el changelog histórico siga enlazado en `docs/README.md`. El comportamiento de flechas y salto a extremos permanece comprobado. Pasa y ahora es gate de CI. |
| `test_release_569.py` | Antes esperaba `OPEN_BUTTON_W + 10` en el encabezado | Se actualizó: el atajo global ya no existe por decisión de simplificación y CopyPaste sigue navegable desde el menú; la prueba conserva controles de respaldo, geometría y lectura de listas. Pasa y ahora es gate de CI. |
| `test_release_570.py` | Intenta leer `SiegeKeyHints.java`, inexistente | La clase de ayuda contextual esperada por esa prueba no existe en el diseño actual. Los avisos/ayuda visibles se cubren parcialmente con `test_settings_help.py` y `test_surface_tooltips.py`; las expectativas de F1/ayuda deben retirarse o migrarse solo con una decisión explícita de producto. |

Las causas de fallo son incompatibilidades de tests con clases, rutas, estructura
UI o integración de CI antiguas; no se ocultaron ni se corrigieron eliminando
pruebas. La tabla no equivale a afirmar que cada requisito histórico esté
cubierto funcionalmente. Las áreas señaladas como “portar” permanecen como
trabajo de cobertura, en particular después de poder correr los tests Java.

## Recursos y auditoría

- Recursos recuperados del paquete 5.71.0 señalado por `dist/manifest.json`,
  con SHA-256 del JAR verificado: los seis `dvn_official_01.png`–
  `dvn_official_06.png`, `nucleus_interference.png`, `tesla_breach.png` y
  `stronghold_red_alert.png` en
  `src/main/resources/assets/siege/textures/gui/backgrounds/`, más
  `src/main/resources/assets/siege/textures/gui/intel/atlas.png`. No se
  generaron imágenes por IA ni se escalaron las escenas DVN.
  Las 9 escenas se preparan desde el pipeline y fuentes del repo en un directorio
  temporal: las seis oficiales están en 768×432 y las tres variantes tácticas
  recuperadas coinciden píxel a píxel con la salida del generador determinista. El atlas
  tiene generador y material fuente en `assets-source/intel-raw`, pero no se pudo
  regenerar en este entorno porque falta NumPy. Se identifica como recuperación
  del paquete de referencia, no como salida recompilada localmente. El
  preparador de fondos produjo las dimensiones del catálogo en las 21 escenas.
  Se ejecutó en un scratch limpio y pasó el auditor 21/21. Corregí un error de
  workflow: `prepare-backgrounds-hd.py` invocaba otra vez la preparación de
  Third Justice aunque el workflow ya la ejecuta justo después; ahora se genera
  una sola vez. También se corrigió el condicional de instalación de ffmpeg para
  revisar la fuente auténtica versionada `.b64`, no el MP4 truncado de 10 KB.
  Orden final: fuentes DVN → fondos y auditoría → Third Justice → gates de UI →
  Intel → preparación de música → `sounds.json` → decodificación/verificación
  de audio → compilación Forge → auditoría de JAR. Las seis escenas DVN se
  resuelven desde el API oficial de thumbnails, pero la documentación del repo
  reconoce que Roblox no publica una licencia general de reutilización; la
  procedencia está identificada, no equivale a autorización legal verificada.
- El auditor `scripts/audit-built-jar.py` pasó sobre un **fixture temporal de
  recursos**, construido con los recursos actuales, escenas preparadas y
  recursos empaquetados de referencia: 437 texturas decodificadas, 14 locales,
  9 OGG, 21 escenas resueltas y Third Justice con 313 cuadros de 256×144 a 10
  FPS. **No es un JAR compilado de 5.73**.
- En un sandbox regeneré el reel directamente desde el transporte base64 del
  repo (13.077 bytes): ffprobe informó 31.33 s, 256×144 y la extracción dio 313
  cuadros a 10 fps. Los 313 PNG presentes en el checkout coinciden píxel a píxel
  con una extracción fresca; también coinciden los tres previews. El manifiesto
  refleja 313 frames, 10 fps, 31.333 s (31,333 ms) y 256×144 nativos.
  El MP4 truncado de 10.000 bytes (`moov atom not found`) se confirmó como
  inutilizable y no se usó como fuente.
- `night_operation.png` fuente mide 735×490; su preparador oficial la convierte
  a 720×405 como indica el catálogo. La auditoría en crudo falla correctamente
  antes de preparación; después de ejecutar el preparador en sandbox temporal,
  las 21 escenas pasan. No se cambió el original.
- La auditoría exige las 21 rutas de escena con sus dimensiones y que cada
  referencia de `sounds.json` resuelva a un OGG presente. Hallé un fallo real en
  el manifiesto fuente: anunciaba `a_stranger_i_remain` y
  `receive_you_the_hyperactive` aunque sus maestros opcionales no existen en
  `assets-source` ni sus OGG en el checkout. El generador
  `scripts/write-sounds-json.py` ya omite esas entradas cuando no hay OGG; antes
  no se invocaba desde el workflow. Añadí su ejecución tras la preparación de
  música, generé el manifiesto actual mediante ese script con las cinco pistas
  requeridas y cuatro sonidos UI, y endurecí el auditor para rechazar cualquier
  referencia rota. Las dos pistas comerciales quedan pendientes de fuente
  legítima, pero no se anuncian ni se consideran funcionales en este build.
- Pipeline de audio: las cuatro fuentes disponibles en
  `assets-source/music-full` existen y sus SHA-256 coinciden con `README.md`;
  ffmpeg pudo decodificarlas completas. Esto comprueba integridad/procedencia
  dentro del repo, no titularidad ni permiso de redistribución: los tres masters
  individuales no tienen licencia/permisos adjuntos aquí; la nota 4.0 califica
  el segmento Kaptain como autorizado, pero no incluye comprobante. Por tanto,
  la legitimidad de redistribución de las tres pistas individuales y del
  segmento Kaptain queda pendiente de confirmación del propietario/licenciante;
  no se puede afirmar que las cinco pistas requeridas tengan autorización
  documentada en este checkout. Son contenedores Ogg con audio Opus a 48 kHz
  estéreo; `prepare-music.sh` las re-encodea a Vorbis 44.1 kHz estéreo.
  Duraciones medidas: Tale of a Cruel World 261.54 s, Darkest of Days 281.94 s,
  DVN lobby 539.54 s y Heaven's Hell-Sent Gift 217.22 s. La fuente DVN contiene
  539.54 s y el script recorta solamente el intervalo documentado de Kaptain —
  179.599646 a 319.568250 s — sin recortar las otras tres. Arc - Enemy tiene
  página de autor/atribución/licencia CC BY-NC-SA documentadas y el workflow
  intenta descargarla desde SoundCloud con yt-dlp; no había `arc_enemy.*` local
  y ese host está fuera del allowlist de red de este sandbox, por lo que su
  disponibilidad/metadata actual no se pudo comprobar. Una ejecución limpia de
  `prepare-music.sh` con los cuatro maestros pero sin Arc falla explícitamente
  antes de codificar. No se inventó ni sustituyó la pista. Las dos pistas
  opcionales comerciales tampoco tienen master legítimo y quedan omitidas.
  Por tanto, no se demostró una generación completa de las cinco pistas ni se
  usó audio del JAR anterior como evidencia de generación local.
- El checkout no contiene los OGG generados de música. La auditoría previa del
  fixture usó OGG del JAR 5.71 y sigue siendo solo prueba de la auditoría, no de
  la generación 5.73. El manifiesto actual registra las cinco pistas requeridas
  más cuatro UI; las opcionales ausentes no se anuncian. `write-sounds-json.py`
  ahora valida también la presencia de los cuatro OGG UI antes de escribir y su
  fallo por un UI faltante se comprobó en un scratch temporal. `audit-built-jar.py`
  verifica además que el JAR conserve la atribución CC BY-NC-SA de Arc - Enemy;
  el fixture de referencia incluye esa nota y volvió a pasar tras añadir el
  requisito.

## Pendiente para cerrar 5.73

Obtener un JDK 17 completo y Gradle, correr el workflow/gates Java y `gradle
clean build`, auditar el JAR recién compilado y, si Minecraft puede arrancar,
inspeccionar visualmente la interfaz y los recursos. Confirmar en ejecución la
migración de ajustes y su persistencia, los ajustes sin perfiles gráficos, y la
ausencia completa de Ctrl+K/paleta. Presentar resultados y cambios para revisión;
no publicar sin autorización expresa.
