#!/usr/bin/env python3
"""Validate the pinned DVN source images recovered from the SIEGE 5.73 branch.

This deliberately performs no network requests. The six official 768x432 source
PNGs are versioned in this repository; the three SIEGE treatments must be a
pixel-exact regeneration from those same sources before the build continues.
"""
from __future__ import annotations

import hashlib
import importlib.util
from pathlib import Path

from PIL import Image, ImageStat

ROOT = Path("src/main/resources/assets/siege/textures/gui/backgrounds")
OFFICIAL_SHA256 = {
    "dvn_official_01.png": "0e8e7b6db7b3d46cfe43a3c391a5a44a685dc22d7d8a1c6ae9bad5e91c0a0275",
    "dvn_official_02.png": "486a772293dbce540f693f33e1f02a4f961e3af5509f84bc30bd6a8b6616e3e8",
    "dvn_official_03.png": "2f7cf50d2fa423cef0661ca7e2a17c7dd91af33dace2d31c86cf47749b90c62a",
    "dvn_official_04.png": "1ee2ab70c34f4a845863cca598167d6e843fe106ff102a45afc08034a3763c5c",
    "dvn_official_05.png": "8090f85a920b54eee45b9f94b8fd267a1a5330c885bc8ebda526db1a6b6e981c",
    "dvn_official_06.png": "734fe10a06cdffdb98965b7f2251b95279d0736f8455aa3585d277538d1edd0f",
}
TREATMENTS = {
    "nucleus_interference.png": ("dvn_official_02", "nucleus_interference"),
    "tesla_breach.png": ("dvn_official_05", "tesla_breach"),
    "stronghold_red_alert.png": ("dvn_official_01", "stronghold_red_alert"),
}


def load_generator():
    spec = importlib.util.spec_from_file_location("siege_dvn_generator", "scripts/generate-siege-backgrounds-550.py")
    if spec is None or spec.loader is None:
        raise SystemExit("Cannot load deterministic DVN treatment generator")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def decoded_pixels(path: Path) -> tuple[tuple[int, int], bytes]:
    try:
        with Image.open(path) as image:
            image.verify()
        with Image.open(path) as image:
            image.load()
            return image.size, image.convert("RGB").tobytes()
    except Exception as error:
        raise SystemExit(f"Invalid DVN image {path}: {error}") from error


def main() -> None:
    for filename, expected_digest in OFFICIAL_SHA256.items():
        path = ROOT / filename
        if not path.is_file():
            raise SystemExit(f"Missing pinned official DVN source: {path}")
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        if digest != expected_digest:
            raise SystemExit(f"Pinned DVN source changed: {path}; SHA-256={digest}")
        size, _ = decoded_pixels(path)
        if size != (768, 432):
            raise SystemExit(f"Official DVN source {path} is {size}, expected native 768x432")
        with Image.open(path) as image:
            gray = image.convert("L")
            stat = ImageStat.Stat(gray)
            if stat.stddev[0] < 7.0 or stat.mean[0] < 10.0:
                raise SystemExit(f"Official DVN source looks corrupt/flat: {path}")
        print(f"✓ pinned original {filename}: sha256={digest}, 768x432")

    generator = load_generator()
    renderers = {
        "nucleus_interference": generator.nucleus_interference,
        "tesla_breach": generator.tesla_breach,
        "stronghold_red_alert": generator.stronghold_red_alert,
    }
    for filename, (source_id, treatment_id) in TREATMENTS.items():
        path = ROOT / filename
        if not path.is_file():
            raise SystemExit(f"Missing DVN treatment resource: {path}")
        size, actual_pixels = decoded_pixels(path)
        expected = renderers[treatment_id](generator.load(source_id)).convert("RGB").tobytes()
        if size != (768, 432) or actual_pixels != expected:
            raise SystemExit(f"DVN treatment does not match its pinned source: {path}")
        print(f"✓ deterministic treatment {filename}: source={source_id}, 768x432 pixel match")

    print("DVN source audit passed: six pinned originals, three deterministic treatments; no downloads.")


if __name__ == "__main__":
    main()
