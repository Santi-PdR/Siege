# Serie 5.77, de un vistazo

Recorrido de lo que cambió en el menú entre la 5.77.0 y la 5.77.24, en el orden en que salió.
Cada versión tiene su nota en `docs/NOTAS-PUBLICACION-<version>.md` y su entrada en
`docs/CHANGELOG-<version>.md`.

| Versión | Qué cambió |
|---|---|
| 5.77.0 | Cierre de la ronda de contratos: pie de cada hoja, ayuda de teclas, informe de diagnóstico con hora del último fallo. |
| 5.77.1 | Corrección de la ronda roja de pruebas. |
| 5.77.2 | Multijugador: estados en palabras (ABIERTO · CERRADO · SIN RESPUESTA) y sin el aviso de mods distintos. |
| 5.77.3 | Escala completa de quince rarezas en orden de puesto, con una prueba que fija el orden (ampliada a veintidós en la 5.77.24). |
| 5.77.4 | El puesto se lee en la lista de rarezas (`5 · ÉPICO`), no solo en la ficha. |
| 5.77.5 | La ficha del destino dice cuándo se lo vio por última vez; el registro sobrevive a cerrar el juego. |
| 5.77.6 | Estado «ABIERTO · 35 ms · OTRA VERSIÓN» cuando el servidor declara otro protocolo, sin bloquear. |
| 5.77.7 | El aviso de búsqueda aproximada dura lo que dura la búsqueda, no dos segundos. |
| 5.77.8 | Fuera dos métodos privados sin llamadas. |
| 5.77.9 | La guía se reabre en la sección donde quedó. |
| 5.77.10 | El manual también recuerda su sección. |
| 5.77.11 | El canto de color de cada hoja se desvanece en el papel. |
| 5.77.12 | La búsqueda avisa en qué sección sí está lo que no encuentra. |
| 5.77.13 | Nueve colores copiados a mano pasan a nombrar al tema. |
| 5.77.14 | El parte del diagnóstico lleva su hora de apertura. |
| 5.77.24 | La verificación detecta un campo declarado dos veces en el mismo tipo. |

## Lo que queda pendiente, y por qué

- **Rareza por ítem**: el código no guarda qué ítem pertenece a qué puesto. Sin esa lista, cualquier
  valor sería inventado.
- **Tipo de ítem en la ficha** (arma, consumible, material): mismo caso, el dato no existe en las
  fuentes de la guía.
- **Orden de la lista de servidores por «el último que respondió»**: el dato ya se guarda
  (`SiegeConfig.serverSeenAt`), pero la lista es el widget de Minecraft y reordenarla exige
  reemplazarlo entero.

## Comprobaciones que corren solas

- `tests/java_syntax.py`: sintaxis de los 126 archivos.
- `tests/java_symbols.py`: cada símbolo propio usado está declarado, y ningún campo se repite dentro
  de un tipo.
- `tests/test_duplicate_fields.py`: fija que lo anterior funciona, incluyendo el caso que falla.
- Batería `tests/test_*.py`: contratos de versiones anteriores.
| 5.77.22 | «VISTO —» mientras el ping está en curso. |
| 5.77.24 | La escala de rarezas pasa a veintidós puestos con los siete ocultos nuevos. |
| 5.77.24 | La ficha dice si la rareza es visible, oculta o emblema. |

## Documentación de conjunto

`docs/DOCUMENTACION-COMPLETA.md` reúne qué es el modmenu, el mapa de pantallas, la escala de
rarezas, la serie 5.77 completa, cómo se comprueba, cómo se publica y los pendientes con su motivo.
