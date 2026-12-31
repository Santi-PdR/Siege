# SIEGE 5.77.21 — quinta etapa

> Esta etapa es histórica; la última pasada de renovación y la batería posterior se describen en el avance y el documento de continuidad. La readopción y la validación PCM siguen pendientes. [Continuidad](CONTINUIDAD-5.77.21.md).

## Alcance y cambios

Se inspeccionaron configuración y versiones, captura de teclado CopyPaste, exportación manual, caché y resolución de WAV, salida PCM, detección de plataforma de herramientas, biblioteca musical y ayuda de Ajustes. Se revisaron los cambios acumulados de la etapa anterior sin revertirlos.

- `SiegeConfig.java`: una revisión de configuración numérica superior al rango de `int`, negativa o no reconocida ya no se clasifica como corrupción recuperable mediante restablecimiento. Se bloquean guardado y reset para conservar el archivo. La corrupción legible sin una revisión reconocible continúa siguiendo la ruta explícita anterior; ninguna comprobación es un CAS entre procesos.
- `SiegeCopyPasteKeys.java`: si un cambio de tecla en Controles nativos no puede guardarse, se conserva como pendiente y se reintenta como máximo cada cinco segundos. Otro guardado correcto incluye la tecla; un restablecimiento o captura confirmada actualiza el estado pendiente. Todavía debe probarse con eventos reales de Forge y conflictos externos.
- `SiegeCopyPaste.java`: la exportación **solicitada por el usuario** usa nombre único y creación sin reemplazo para no truncar otra exportación. No se ejecutó ninguna exportación en esta etapa; no se introdujo copia automática.
- `SiegePersonalTrack.java`: cuando el sistema de archivos no ofrece `fileKey`, no se reutiliza un diagnóstico WAV potencialmente perteneciente a otro archivo con igual tamaño y fecha. Esto puede requerir más lecturas en esos sistemas; la apertura y la reproducción no se han probado.
- `SiegePcmSink.java`: se limita el registro repetitivo de fallos al consultar el motor, sin cambiar la integración asíncrona ni atribuirle validación funcional. Un proveedor nulo de disponibilidad desactiva el sink de forma segura. Los riesgos de contexto, flush, cola, EOF, pausas y liberación descritos en la etapa 4 siguen abiertos.
- `SiegeAudioToolchain.java`: Darwin deja de confundirse con Windows y las arquitecturas de 64 bits no reconocidas dejan de seleccionarse como x86-64. `SiegePersonalMusicScreen.java` usa la misma distinción al solicitar abrir la carpeta y ya no asegura que el explorador se haya abierto solo porque se inició un proceso. No se ejecutó el instalador ni se probaron binarios de otras plataformas.
- `SiegeSettingsScreen.java`: la ayuda de líneas de escaneo dejó de referirse al perfil Rendimiento retirado y describe el control real de intensidad.
- `SiegePersonalMusicScreen.java`: se advierte que quitar o vaciar la lista no elimina archivos y que la actualización puede volver a adoptarlos. **Esto es una advertencia, no una solución definitiva de eliminación persistente.**

## Hallazgo pendiente importante

`SiegePersonalMusic.ensureLoaded()` llama a `adoptOrphans`: un archivo local que permanezca en la carpeta tras quitar su entrada puede incorporarse de nuevo al actualizar o recargar. Ocurre también tras vaciar la lista. Evitarlo de forma duradera sin borrar archivos ni desactivar la adopción requiere diseñar y validar una representación de exclusiones compatible y recuperable; no se introdujo una migración ni se cambiaron identificadores en esta etapa. También deben revisarse recarga durante conversiones, colisiones entre archivos y compatibilidad con versiones anteriores antes de implementar esa solución.

## Pruebas y límites

- `tests/test_stage5_review_577.py`: pasa; inspección textual, no prueba de comportamiento Java.
- Se prepararon `tests/Stage5ConfigVersionTest.java`, `tests/Stage5PcmAvailabilityTest.java` y `tests/Stage5PlatformTest.java`; **no se compilaron ni ejecutaron**. No descargan ni ejecutan un instalador.
- Batería de `tests/test_*.py`, excluyendo `test_installer.py`: **28 pasan y 11 fallan**. Los once fallos son los mismos documentados en la etapa 4: `test_audit_regressions_577.py`, `test_integration_quality_577.py`, `test_interaction_stability_577.py`, `test_iteration_577_additions.py`, `test_new_iteration_features.py`, `test_release_563.py`, `test_release_565.py`, `test_release_568.py`, `test_session_regressions_577.py`, `test_stage3_review_577.py` y `test_visual_interaction_577.py`. Exigen expresiones o comportamientos anteriores; su fallo no valida automáticamente las alternativas actuales.
- `test_release_577.py` y `test_settings_help.py` pasan. Los cuatro OGG necesarios se prepararon con el script existente desde los masters autorizados; sus SHA-256 no cambiaron. Los OGG generados están ignorados por Git y no se garantiza que sobrevivan a otro entorno.
- Tree-sitter analizó 114 fuentes Java y 103 archivos de pruebas/stubs. Sintaxis no equivale a compilación ni comprueba tipos.
- Se parsearon 16 JSON, se comprobaron cabeceras de 120 PNG y `git diff --check` pasó.
- No se ejecutaron Java, Forge, Minecraft, OpenAL, el instalador, Actions ni despliegues. No hay commit ni push.

## Segunda revisión necesaria

Probar en Forge 1.20.1 real ciclos repetidos de audio, stop/reload, cambio de dispositivo, interrupciones y foco en diferentes escalas. Verificar reintento de teclas nativas, planes de plataforma y exportación en sus sistemas operativos; comprobar conflictos de configuración entre procesos y cortes de energía. Resolver el problema de readopción sin migrar ni perder la biblioteca v1; continuar revisando teclado y geometría visual mediante el cliente real.
