#!/usr/bin/env python3
"""Generate sounds.json from local-master-backed, prepared OGG resources."""
from __future__ import annotations

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSET_ROOT = ROOT / "src/main/resources/assets/siege"
SOURCE_DIR = ROOT / "assets-source/music-full"
MUSIC_DIR = ASSET_ROOT / "sounds/music"
TARGET = ASSET_ROOT / "sounds.json"

REQUIRED_MUSIC = (
    "tale_cruel_world",
    "darkest_of_days",
    "kaptain_music_box",
    "heavens_hell_sent_gift",
)
OPTIONAL_MUSIC = (
    "arc_enemy",
    "a_stranger_i_remain",
    "receive_you_the_hyperactive",
)
UI_SOUNDS = ("hover", "click", "back", "track")


def music_entry(key: str) -> dict:
    return {"sounds": [{"name": f"siege:music/{key}", "stream": True}]}


def ui_entry(key: str) -> dict:
    return {"sounds": [{"name": f"siege:ui/{key}"}]}


def has_single_nonempty_master(key: str) -> bool:
    masters = sorted(path for path in SOURCE_DIR.glob(f"{key}.*") if path.is_file())
    if len(masters) > 1:
        raise SystemExit(f"Ambiguous local music masters for {key}: " + ", ".join(p.name for p in masters))
    return len(masters) == 1 and masters[0].stat().st_size > 0


def main() -> None:
    missing_required = [key for key in REQUIRED_MUSIC if not (MUSIC_DIR / f"{key}.ogg").is_file() or (MUSIC_DIR / f"{key}.ogg").stat().st_size == 0]
    if missing_required:
        raise SystemExit("Missing required prepared music: " + ", ".join(missing_required))

    payload: dict[str, dict] = {
        f"music.{key}": music_entry(key) for key in REQUIRED_MUSIC
    }
    installed_optional: list[str] = []
    for key in OPTIONAL_MUSIC:
        prepared = MUSIC_DIR / f"{key}.ogg"
        if has_single_nonempty_master(key) and prepared.is_file() and prepared.stat().st_size > 0:
            payload[f"music.{key}"] = music_entry(key)
            installed_optional.append(key)

    for key in UI_SOUNDS:
        payload[f"ui.{key}"] = ui_entry(key)

    TARGET.write_text(json.dumps(payload, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    optional_text = ", ".join(installed_optional) if installed_optional else "none"
    print(f"SIEGE sounds.json: {len(REQUIRED_MUSIC)} required music tracks; optional installed: {optional_text}")


if __name__ == "__main__":
    main()
