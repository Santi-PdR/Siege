#!/usr/bin/env python3
"""Contrato de rutas de textura.

Minecraft guarda los PNG en `assets/<mod>/textures/...`, pero la
ResourceLocation que se usa para dibujar NO lleva `textures/` ni `.png`: el
motor agrega las dos cosas. El comprobador de existencia (ResourceManager) sí
pide la ruta completa con la extensión.

Mezclar las dos convenciones deja imágenes invisibles: el motor busca
`x.png.png`. Eso pasó en cinco clases y las vistas previas salían vacías
mientras el visor mostraba la misma imagen. Toda ruta pasa ahora por
`SiegeTextures`, y esta prueba evita que vuelva la forma larga a mano.
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"

helper = (CLIENT / "SiegeTextures").with_suffix(".java").read_text(encoding="utf-8")
assert 'static ResourceLocation texture(String raw)' in helper, "SiegeTextures perdió su entrada única"
assert '"textures/"' in helper and '".png"' in helper, "SiegeTextures debe componer y quitar la extensión"
assert "getResource" in helper, "la comprobación de existencia necesita la ruta con extensión"

offenders = []
for path in sorted(CLIENT.glob("*.java")):
    if path.stem == "SiegeTextures":
        continue
    for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        has_texture_call = "ResourceLocation" in line or "textures/" in line
        if has_texture_call and ("+ \".png\"" in line or ".png\"" in line):
            offenders.append(f"{path.name}:{number}: {line.strip()}")
assert not offenders, "rutas de textura armadas a mano:\n" + "\n".join(offenders)

print("SIEGE texturas: una sola convención de ruta para dibujar y para comprobar")
