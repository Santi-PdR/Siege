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

for task in ("prepareSIEGEMusic", "generateSIEGESoundsManifest", "prepareSIEGEThirdJusticeImages"):
    assert f"tasks.register('{task}'" in BUILD
assert "dependsOn tasks.named('generateSIEGESoundsManifest'), tasks.named('prepareSIEGEThirdJusticeImages')" in BUILD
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

# The 5.73 reel was retired in 5.77: Third Justice keeps exactly its two original
# photographs, checked by test_release_530 and test_release_577.
assert not (CLIENT / "SiegeThirdJusticeVideoScreen.java").exists()
assert not list((ASSETS / "textures/gui/guide").glob("third_justice_video*"))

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

print("SIEGE 5.73 sources, optional-track policy and UI-removal contracts passed")
