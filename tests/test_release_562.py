#!/usr/bin/env python3
"""SIEGE 5.62 rotation-fairness and current navigation continuity contracts."""
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
read = lambda p: (ROOT / p).read_text(encoding="utf-8")

BUILD = read("build.gradle")
SCHEDULE = read("src/main/java/uy/santipdr/siege/client/SiegeSceneSchedule.java")
SCENE_TEST = read("tests/SceneScheduleTest.java")
CATALOG = read("src/main/java/uy/santipdr/siege/client/SiegeSceneCatalog.java")
BACKGROUNDS = read("src/main/java/uy/santipdr/siege/client/SiegeBackgrounds.java")
MENU = read("src/main/java/uy/santipdr/siege/client/SiegeMainMenu.java")
TITLE = read("src/main/java/uy/santipdr/siege/client/SiegeTitleScreen.java")
EASTER = read("src/main/java/uy/santipdr/siege/client/SiegeEasterEggVault.java")

import re
_version = re.search(r"version = '(\d+)\.(\d+)\.(\d+)'", BUILD)
assert _version, "Missing semantic version in build.gradle"
major, minor, patch = (int(x) for x in _version.groups())
assert (major, minor, patch) >= (5, 62, 0), "Durable 5.62 contracts need SIEGE 5.62+"

# Six featured slots stay deterministic, but they are inserts rather than replacements.
assert "FEATURED_PHASES = {8, 26, 44, 62, 80, 98}" in SCHEDULE
assert "standardSlotOrdinal(slot)" in SCHEDULE
assert "featuredBefore" in SCHEDULE
assert "return slot - featuredBefore" in SCHEDULE
assert "isFeaturedSlot(long slot)" in SCHEDULE
assert "featured inserts are interleaved" in SCENE_TEST.lower()
assert "30" in SCENE_TEST and "compressed standard bag" in SCENE_TEST

# 5.61 provenance/rotation intelligence is preserved while the schedule is corrected.
assert "enum Source { SIEGE_ARCHIVE, DVN_OFFICIAL, SIEGE_TREATMENT }" in CATALOG
for symbol in ("nextIndex(long now)", "rotationProgress(long now)", "rotationDetail(boolean spanish, long now)", "sourceTag(int index, boolean spanish)"):
    assert symbol in BACKGROUNDS, symbol

# The old Operations workspace was retired; its user-facing destinations remain
# reachable through the current menu and briefing/library routes.
assert "Action.OPERATIONS" not in MENU
assert "SiegeOperationsHubScreen" not in TITLE
assert 'case BRIEFING -> minecraft.setScreen(new SiegeGuideScreen(this, SiegeGuideData.Category.BRIEFING));' in TITLE
assert 'case LIBRARY -> minecraft.setScreen(new SiegeGuideScreen(this));' in TITLE

# Normal rotation still cannot leak the isolated Tempest easter egg.
assert '"tempest_jutcherson"' in EASTER
assert '"tempest_jutcherson"' not in CATALOG
assert "SiegeSceneCatalog.featuredIndex()" in SCHEDULE

print("SIEGE 5.62 rotation fairness, current menu routes and 5.61 continuity passed")

if (major, minor, patch) >= (5, 63, 0):
    subprocess.run([sys.executable, str(ROOT / "tests/test_release_563.py")], check=True)
