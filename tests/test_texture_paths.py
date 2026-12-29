#!/usr/bin/env python3
"""La ruta de una textura tiene que ser la que el motor busca.

En la partida del 5.77 la portada, los retratos y las láminas salían con el
damero rosa de "textura faltante": `SiegeTextures.texture(...)` armaba
ResourceLocations SIN la extensión `.png`, mientras `exists()` comprobaba la ruta
con extensión y contestaba que sí. Minecraft no agrega el prefijo `textures/` ni
la extensión: pide exactamente la ruta que recibe.

Esta prueba vigila las tres mitades de ese contrato:
  1. `SiegeTextures.file(...)` termina siempre en `.png`.
  2. Ninguna otra clase arma ResourceLocations de textura por su cuenta.
  3. Toda ruta literal pedida con `SiegeTextures.texture(...)` existe en los
     recursos del mod.
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
ASSETS = ROOT / "src/main/resources/assets/siege"
failures: list[str] = []


def fail(message: str) -> None:
    failures.append(message)


def main() -> int:
    source = (CLIENT / "SiegeTextures.java").read_text(encoding="utf-8")
    file_method = re.search(r"static String file\(String raw\)\s*\{(.*?)\n    \}", source, re.S)
    if not file_method:
        fail("SiegeTextures.file(String) no existe")
    elif '".png"' not in file_method.group(1):
        fail("SiegeTextures.file(String) no agrega la extensión .png")

    for java in sorted(CLIENT.glob("*.java")):
        text = java.read_text(encoding="utf-8")
        for match in re.finditer(r"new ResourceLocation\(\s*SiegeMod\.MOD_ID\s*,", text):
            if java.name != "SiegeTextures.java":
                line = text[: match.start()].count("\n") + 1
                fail(f"{java.name}:{line} arma una ResourceLocation a mano en vez de usar SiegeTextures")

    checked = 0
    for java in sorted(CLIENT.glob("*.java")):
        text = java.read_text(encoding="utf-8")
        for match in re.finditer(r"SiegeTextures\.texture\(\s*\"([^\"]*)\"", text):
            literal = match.group(1)
            if not literal:
                continue
            line = text[: match.start()].count("\n") + 1
            wanted = literal if literal.startswith("textures/") else "textures/" + literal
            if literal.endswith("/"):
                # La ruta se completa con un nombre variable: se vigila la carpeta.
                checked += 1
                if not (ASSETS / wanted).is_dir():
                    fail(f"{java.name}:{line} pide texturas en una carpeta que no existe: assets/siege/{wanted}")
                continue
            checked += 1
            if not wanted.endswith(".png"):
                wanted += ".png"
            if not (ASSETS / wanted).is_file():
                fail(f"{java.name}:{line} pide una textura que no existe: assets/siege/{wanted}")

    if checked < 8:
        fail(f"sólo se revisaron {checked} rutas de textura; la prueba no está viendo el código")

    if failures:
        print("rutas de textura incorrectas:")
        for message in failures:
            print("  -", message)
        return 1
    print(f"rutas de textura correctas: {checked} literales resueltos y una sola puerta de construcción")
    return 0


if __name__ == "__main__":
    sys.exit(main())
