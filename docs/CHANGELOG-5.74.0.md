# SIEGE 5.74.0 — en desarrollo

> Versión de trabajo en `arena/726d64a1-siege`. No publicada. La compilación, la auditoría del JAR y las pruebas de esta tanda se documentarán al finalizar; no implica validación dentro de Minecraft.

## Cambios

- La ficha de Third Justice queda limitada a las dos fotografías originales (762×207 y 1024×579); conserva sus proporciones y la navegación de imágenes existente.
- Se retiran la pantalla de reproducción, los metadatos y controles multimedia, el material derivado y la fuente de vídeo. Se limpian las rutas y contratos de preparación, pruebas y auditoría para que el JAR contenga solo las dos fotografías.
- El auditor del JAR valida las dos imágenes y rechaza recursos o clases residuales del reproductor.
- La preparación de las fotografías conserva su restauración desde las fuentes originales a color. No modifica los recursos de música.
- Se actualiza la versión del mod a 5.74.0 y se conservan los controles directos, navegación y accesibilidad existentes.

## Validación realizada

- Pasan los 28 scripts `tests/test_*.py`, incluidos contratos históricos reajustados a las superficies vigentes.
- El parser Java informa sintaxis correcta en 114 fuentes.
- La preparación desde las fuentes originales restauró las dos fotografías a color con sus dimensiones nativas.
- No se pudo compilar Forge ni ejecutar pruebas Java: el entorno no dispone del comando Gradle ni de `javac` (solo hay un runtime Java). No se generó ni auditó un JAR y no se probó dentro de Minecraft.
- No se ejecutó el workflow de Actions, conforme a la restricción de no lanzar Actions sin autorización.
