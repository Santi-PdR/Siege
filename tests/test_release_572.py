"""SIEGE 5.72 — visual revamp, retired global palette and native-scale evidence."""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
read = lambda p: (ROOT / p).read_text(encoding="utf-8")
BUILD = read("build.gradle")
WORKFLOW = read(".github/workflows/build.yml")
README = read("README.md")
CHANGELOG = read("docs/CHANGELOG-5.72.0.md")
THEME = read("src/main/java/uy/santipdr/siege/client/SiegeTheme.java")
BUTTON = read("src/main/java/uy/santipdr/siege/client/SiegeButton.java")
GUIDE = read("src/main/java/uy/santipdr/siege/client/SiegeGuideScreen.java")
SUPPLEMENTAL = read("src/main/java/uy/santipdr/siege/client/SiegeGuideSupplemental.java")
PREP = read("scripts/prepare-third-justice-media.py")
MANIFEST = read("src/main/resources/assets/siege/third_justice_video.properties")

version = re.search(r"^version = '(\d+\.\d+\.\d+)'", BUILD, re.M).group(1)
assert tuple(map(int, version.split("."))) >= (5, 72, 0), version
assert "python3 tests/test_release_572.py" in WORKFLOW
assert "tests/test_release_572.py" in WORKFLOW
assert "permissions:\n  contents: read" in WORKFLOW
assert "contents: write" not in WORKFLOW and "publish_release" not in WORKFLOW
assert "Publish GitHub Release" not in WORKFLOW
assert "Publish validated jar for installer" not in WORKFLOW
assert "git push" not in WORKFLOW and "git commit" not in WORKFLOW

# Dark tactical surfaces and controls share the updated blue-grey system.
assert "SURFACE = 0xF00D1317" in THEME
assert "0xFF11191D" in BUTTON and "0xFFE0E8E9" in BUTTON

# Ctrl+K and the command palette are removed from the current runtime surface.
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
for retired in ("SiegeCommandPalette.java", "SiegeCommandPaletteScreen.java", "SiegePaletteLayout.java"):
    assert not (CLIENT / retired).exists(), retired
assert "Ctrl+K" not in README

# The transport source, manifest and both image presentations avoid fake detail.
assert "MAX_OUTPUT_DIMENSION = 1024" in PREP
assert "source_width={source_width}" in PREP and "source_height={source_height}" in PREP
assert "fitNative" in GUIDE and 'startsWith("third_justice_reel_")' in GUIDE
assert 'videoDimension("width", 640)' in SUPPLEMENTAL
manifest = dict(line.split("=", 1) for line in MANIFEST.splitlines() if "=" in line)
assert int(manifest["width"]) <= int(manifest["source_width"])
assert int(manifest["height"]) <= int(manifest["source_height"])

# This is a local build version, not a release. Keep public release metadata intact.
assert "**SIEGE 5.71.0**" in README
assert "v5.72.0" not in README
assert "no publicado" in CHANGELOG and "publish_release" in CHANGELOG
print("SIEGE 5.72 tactical interface, removed palette and source-native evidence contracts passed")
