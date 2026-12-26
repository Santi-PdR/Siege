# SIEGE 5.75.0 — versión anterior

> Resumen de la iteración local anterior. No publicada; no es el estado vigente ni una validación Forge/JAR/juego.

## Cambios

- Alto contraste ahora aplica texto de entrada legible también a las pantallas SIEGE que dibujan su propio chrome, además de las cubiertas por el tema global. Se conserva el tratamiento de diálogos vanilla y el estado de juego.
- Las transiciones de entrada respetan movimiento reducido y efectos del menú también en superficies SIEGE con chrome propio; el evento compartido evita dibujar dos veces sus cabeceras y estados.
- Las ayudas emergentes de las pantallas SIEGE con chrome propio usan la misma superficie oscura y acento de interfaz, sin afectar tooltips durante el juego.
- Se conserva la ficha de Third Justice como dos fotografías originales; no se reintroduce el reproductor ni la paleta global.

## Validación de aquella iteración

- Pasaron los 28 scripts `tests/test_*.py`.
- El parser Java validó sintaxis en 114 fuentes principales y 2 pruebas Java.
- La preparación y lectura de las fotografías de Third Justice confirmó las dimensiones originales, modo RGB y color completo.
- No se ejecutó compilación Forge: el entorno no tiene Gradle ni `javac`. No se generó ni auditó un JAR; tampoco se probó dentro de Minecraft.
- No se ejecutó Actions, ni se hizo push o publicación, conforme a las restricciones del trabajo.
