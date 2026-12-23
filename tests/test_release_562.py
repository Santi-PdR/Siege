#!/usr/bin/env python3
"""SIEGE 5.62 rotation-fairness, continuity and command-workspace contracts."""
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
EASTER = read("src/main/java/uy/santipdr/siege/client/SiegeEasterEggVault.java")

import re
_version = re.search(r"version = '(\d+)\.(\d+)\.(\d+)'", BUILD)
assert _version, "Missing semantic version in build.gradle"
major, minor, patch = (int(x) for x in _version.groups())
if (major, minor, patch) >= (5, 67, 0):
    assert not (ROOT / "src/main/java/uy/santipdr/siege/client/SiegeOperationsHubScreen.java").exists()
    assert "SceneScheduleTest.java" in read(".github/workflows/build.yml")
    print("SIEGE 5.62 Operations workspace superseded by the 5.67 reference library; rotation contracts retained")
    raise SystemExit(0)
OPERATIONS = read("src/main/java/uy/santipdr/siege/client/SiegeOperationsHubScreen.java")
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

# Operations behaves as one persistent in-session workspace. Changing a lane,
# resizing/rebuilding widgets or returning from a child screen must not blank the query.
assert 'private String searchQuery = "";' in OPERATIONS
assert "searchBox.setValue(searchQuery);" in OPERATIONS
assert "searchQuery = value;" in OPERATIONS
assert "rebuildWidgets();" in OPERATIONS
assert "new IntelScreenV3(this" in OPERATIONS
assert "new SiegeKnowledgeFileScreen(this" in OPERATIONS

# Normal rotation still cannot leak the isolated Tempest easter egg.
assert '"tempest_jutcherson"' in EASTER
assert '"tempest_jutcherson"' not in CATALOG
assert "SiegeSceneCatalog.featuredIndex()" in SCHEDULE

print("SIEGE 5.62 rotation fairness, Operations context persistence and 5.61 continuity passed")

if (major, minor, patch) >= (5, 63, 0):
    subprocess.run([sys.executable, str(ROOT / "tests/test_release_563.py")], check=True)
