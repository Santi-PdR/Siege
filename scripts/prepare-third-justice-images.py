#!/usr/bin/env python3
"""Restore the two original full-colour Third Justice photographs for the library."""
from __future__ import annotations

import base64
from io import BytesIO
from pathlib import Path
from PIL import Image

GUIDE = Path("src/main/resources/assets/siege/textures/gui/guide")
SOURCE_DIR = Path("assets-source/third-justice/static-correct")
PHOTOGRAPHS = {
    "third_justice_tooltip.png": ("third_justice_tooltip.webp.b64.part", (762, 207)),
    "third_justice_field.png": ("third_justice_field.webp.b64.part", (1024, 579)),
}


def restore() -> None:
    GUIDE.mkdir(parents=True, exist_ok=True)
    for name, (prefix, dimensions) in PHOTOGRAPHS.items():
        parts = sorted(SOURCE_DIR.glob(prefix + "*"))
        if not parts:
            raise SystemExit(f"Missing original photograph source: {prefix}*")
        try:
            payload = base64.b64decode(
                "".join(part.read_text(encoding="ascii").strip() for part in parts),
                validate=True,
            )
            with Image.open(BytesIO(payload)) as source:
                source.load()
                image = source.convert("RGB")
        except (OSError, ValueError) as exc:
            raise SystemExit(f"Cannot restore {name}: {exc}") from exc
        if image.size != dimensions:
            raise SystemExit(f"{name} has {image.size}, expected original dimensions {dimensions}")
        sampled_colours = len(image.resize((96, 96)).getcolors(96 * 96) or ())
        if sampled_colours < 64:
            raise SystemExit(f"{name} appears posterised ({sampled_colours} sampled colours)")
        image.save(GUIDE / name, "PNG", optimize=True, compress_level=9)
        print(f"✓ {name}: {image.width}×{image.height}, {sampled_colours} sampled colours")


if __name__ == "__main__":
    restore()
