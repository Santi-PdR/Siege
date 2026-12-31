# SIEGE 5.76.0 — versión anterior

> Resumen de la iteración local anterior, no publicada. Sus verificaciones no describen el estado actual de 5.77.10.

## Cambios

- **Movimiento reducido ahora desactiva realmente el fundido de fondos.** Antes solo detenía el paneo; el crossfade seguía animándose al cambiar de escena, contradiciendo el texto de accesibilidad. La preferencia elegida se conserva y vuelve a aplicarse al desactivar el override.
- Se centraliza el cálculo seguro de duración del fundido: cero ante movimiento reducido o tiempos no válidos, y nunca mayor que la mitad de una escena. El control de Ajustes explica la relación con el override.
- Se mantiene la verificación de catálogo de sonido: eventos, recursos OGG, streaming y metadatos de duración deben coincidir; Third Justice conserva exactamente sus dos fotografías.

## Validación de aquella iteración

- Pasaron los 28 scripts `tests/test_*.py`.
- Tree-sitter validó sintaxis en 114 fuentes de producción y 2 pruebas Java.
- Los 8 OGG existentes se decodificaron localmente con libsndfile: las cuatro pistas de música son estéreo a 44,1 kHz; los cuatro efectos UI son mono a 44,1 kHz. Catálogo, archivos y duraciones coinciden.
- La preparación comprobó las dos fotografías de Third Justice a color y sus dimensiones originales.
- No se pudo compilar Forge: faltan Gradle y `javac`. No se creó ni auditó un JAR y no se ejecutó Minecraft.
- No se lanzó Actions ni se hizo push/publicación.
