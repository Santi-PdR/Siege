#!/usr/bin/env python3
"""Prepara los glifos de la vista previa a partir de una fuente libre.

    curl -L https://codeload.github.com/IdreesInc/Minecraft-Font/tar.gz/refs/heads/main | tar xz -C /tmp
    python3 scripts/preview/glyphs.py /tmp/Minecraft-Font-main/backups/regular-bitmap-export.txt /tmp/glyphs.json

La fuente solo se usa para dibujar la vista previa; no forma parte del mod.
Cada glifo queda como [avance, [12 filas de bits, el menos significativo a la izquierda]].
"""
import json
import sys


def main(source: str, target: str) -> None:
    with open(source, encoding="utf-8") as file:
        raw = json.load(file)
    out = {}
    for code, rows in raw.items():
        if not code.isdigit() or not all(isinstance(row, int) for row in rows):
            continue
        shift = [row >> 2 for row in rows[3:15]]
        width = max((row.bit_length() for row in shift), default=0)
        out[chr(int(code))] = [width + 1 if width else 4, shift]
    out.setdefault(" ", [4, [0] * 12])
    with open(target, "w", encoding="utf-8") as file:
        json.dump(out, file, ensure_ascii=False)
    print(f"{len(out)} glifos")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
