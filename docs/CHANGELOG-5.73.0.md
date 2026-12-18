# SIEGE 5.73.0 — trabajo en curso

> Esta versión está en desarrollo en una rama de trabajo. No se ha publicado una release ni se debe interpretar este documento como certificación de compilación, auditoría de JAR o prueba visual en Minecraft.

## Cambios preparados

- Reorganiza la preparación de música y recursos de Third Justice como tareas explícitas del build. Los OGG opcionales solo se registran si existe exactamente un master local no vacío; Arc - Enemy conserva su ficha de catálogo, pero no se anuncia ni empaqueta sin el master original.
- Añade regeneración del reel de Third Justice desde el transporte original embebido: 313 PNG de 256×144, 10 FPS y 31,333 ms. La fuente contiene 94 imágenes únicas; la secuencia repite muestras y no inventa contenido intermedio.
- Añade un auditor para el JAR que valida integridad ZIP, manifiesto, secuencia de frames, imágenes, escenas, idiomas, referencias de audio y decodificación de OGG.
- Retira la paleta de comandos y su atajo Ctrl+K. Mantiene ajustes directos y la navegación contextual existente.
- Retira los presets de calidad gráfica/rendimiento redundantes; conserva controles individuales de presentación y accesibilidad.
- Mantiene los recursos multimedia de origen y genera los recursos derivados localmente durante la preparación.

## Validación pendiente

No se ha ejecutado un build Forge ni se ha producido/auditado el JAR. Tampoco se inició Minecraft. La batería contiene contratos históricos que aún deben actualizarse o clasificarse frente a las superficies retiradas. La compilación real de Forge y la validación visual siguen pendientes.