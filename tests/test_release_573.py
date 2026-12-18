"""SIEGE 5.73 acceptance gate: source-backed audio, media and removed UI extras."""
from __future__ import annotations

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
ASSETS = ROOT / "src/main/resources/assets/siege"
BUILD = (ROOT / "build.gradle").read_text(encoding="utf-8")
WORKFLOW = (ROOT / ".github/workflows/build.yml").read_text(encoding="utf-8")
CONFIG = (CLIENT / "SiegeConfig.java").read_text(encoding="utf-8")
SETTINGS = (CLIENT / "SiegeSettingsScreen.java").read_text(encoding="utf-8")
THEME_EVENTS = (CLIENT / "SiegeMenuThemeEvents.java").read_text(encoding="utf-8")

version = re.search(r"^version = '([^']+)'", BUILD, re.M)
assert version and version.group(1) == "5.73.0"
assert "assert version == \"5.73.0\"" in WORKFLOW
for task in ("prepareSIEGEMusic", "generateSIEGESoundsManifest", "prepareSIEGEThirdJustice"):
    assert f"tasks.register('{task}'" in BUILD
assert "dependsOn tasks.named('generateSIEGESoundsManifest'), tasks.named('prepareSIEGEThirdJustice')" in BUILD
assert "outputs.upToDateWhen { false }" in BUILD and "outputs.cacheIf { false }" in BUILD

# Arc stays in the selection catalog but must not leak into the manifest/audio
# without its original local master. The same source-backed contract applies to
# the other optional tracks.
sounds = json.loads((ASSETS / "sounds.json").read_text(encoding="utf-8"))
for key in ("arc_enemy", "a_stranger_i_remain", "receive_you_the_hyperactive"):
    masters = [p for p in (ROOT / "assets-source/music-full").glob(key + ".*") if p.is_file()]
    event = f"music.{key}" in sounds
    ogg = ASSETS / "sounds/music" / f"{key}.ogg"
    master_ok = len(masters) == 1 and masters[0].stat().st_size > 0
    assert event == ogg.is_file() == master_ok, (key, event, ogg.is_file(), master_ok)
assert "ARC_ENEMY" in (CLIENT / "SiegeMusic.java").read_text(encoding="utf-8")

# Check regenerated (gitignored) content directly: exact sequence, dimensions,
# ordering, no invented frame count, and manifest consistency.
props = {}
for line in (ASSETS / "third_justice_video.properties").read_text(encoding="utf-8").splitlines():
    if "=" in line:
        k, v = line.split("=", 1)
        props[k] = v
assert props == {
    "mode": "full", "frames": "313", "fps": "10", "duration_ms": "31333",
    "width": "256", "height": "144", "source_width": "256", "source_height": "144",
}
frame_dir = ASSETS / "textures/gui/guide/third_justice_video"
frames = sorted(frame_dir.glob("frame_*.png"))
assert len(frames) == 313
assert [p.name for p in frames] == [f"frame_{n:05d}.png" for n in range(1, 314)]
from PIL import Image
for path in (frames[0], frames[156], frames[-1]):
    with Image.open(path) as image:
        image.verify()
    with Image.open(path) as image:
        assert image.size == (256, 144)

# Removed quality profiles and command palette stay absent. Retain direct settings,
# including a user-rebindable CopyPaste entry key; no global help binding is restored.
assert "enum Graphics" not in CONFIG and "SiegeConfig.Graphics" not in SETTINGS
assert not {"SiegeCommandPaletteScreen.java", "SiegeCommandPalette.java", "SiegePaletteLayout.java"} & {
    p.name for p in CLIENT.glob("*.java")
}
assert "paletteShortcut" not in THEME_EVENTS and "GLFW_KEY_K" not in THEME_EVENTS
keys = (CLIENT / "SiegeCopyPasteKeys.java").read_text(encoding="utf-8")
assert "key.siege.copypaste.open" in keys and "key.siege.help" not in keys
assert "syncConfiguredBinding()" in keys
assert "discardPendingOpenClick" in keys and "consumeOpenClick()" in keys
assert "SiegeCopyPasteKeys.consumeOpenClick()" in (CLIENT / "SiegeCopyPasteHotkeys.java").read_text(encoding="utf-8")
assert "SiegeCopyPasteKeys.syncConfiguredBinding()" in (CLIENT / "SiegeCopyPasteHotkeys.java").read_text(encoding="utf-8")
assert "captureCopyPasteOpenKey" in SETTINGS
for locale in (ASSETS / "lang").glob("*.json"):
    data = json.loads(locale.read_text(encoding="utf-8"))
    assert data.get("key.categories.siege")
    assert data.get("key.siege.copypaste.open")

print("SIEGE 5.73 sources, optional-track policy, regenerated reel and UI-removal contracts passed")
