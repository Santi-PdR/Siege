#!/usr/bin/env python3
"""Durable SIEGE 5.30 visual-quality, DVN and Third Justice contracts."""
import base64
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
read = lambda p: (ROOT / p).read_text(encoding="utf-8")

BUILD = read("build.gradle")
SCENES = read("src/main/java/uy/santipdr/siege/client/SiegeSceneCatalog.java")
BACKGROUNDS = read("src/main/java/uy/santipdr/siege/client/SiegeBackgrounds.java")
MEDIA = read("src/main/java/uy/santipdr/siege/client/SiegeMediaReferenceData.java")
FETCH = read("scripts/fetch-dvn-media-510.sh")
PREP_BG = read("scripts/prepare-backgrounds-hd.py")
AUDIT_BG = read("scripts/audit-backgrounds-530.py")
PREP_TJ = read("scripts/prepare-third-justice-images.py")
GUIDE = read("src/main/java/uy/santipdr/siege/client/SiegeGuideSupplemental.java")
GUIDE_SCREEN = read("src/main/java/uy/santipdr/siege/client/SiegeGuideScreen.java")
STATIC_SOURCE = ROOT / "assets-source/third-justice/static-correct"
GUIDE_TEXTURES = ROOT / "src/main/resources/assets/siege/textures/gui/guide"

match = re.search(r"version\s*=\s*'([0-9]+)\.([0-9]+)\.([0-9]+)'", BUILD)
assert match
major, minor, patch = map(int, match.groups())
assert (major, minor) >= (5, 30), "5.30 contracts require SIEGE 5.30+"

# Original DVN sources stay checked in and hash-pinned; the CI entry point
# verifies them without depending on a mutable upstream gallery or network.
for scene in ("dvn_official_01", "dvn_official_02", "dvn_official_03"):
    assert f'"{scene}"' in SCENES, scene
AUDIT_DVN = read("scripts/audit-dvn-source-media.py")
assert "OFFICIAL_SHA256" in AUDIT_DVN and "hashlib.sha256" in AUDIT_DVN
assert "768, 432" in AUDIT_DVN
assert "audit-dvn-source-media.py" in FETCH
assert "thumbnails.roblox.com" not in FETCH
for visual in ("official-gallery-01", "official-gallery-02", "official-gallery-03"):
    assert f'"{visual}"' in MEDIA, visual

# 5.30 removed the old fake-Full-HD background contract.
assert "LEGACY_W = 960" in SCENES and "LEGACY_H = 540" in SCENES
assert "COMPACT_W = 720" in SCENES and "COMPACT_H = 405" in SCENES
assert "ROOFTOP_W = 896" in SCENES and "ROOFTOP_H = 504" in SCENES
assert "TARGET = (1920, 1080)" not in PREP_BG
assert "Refusing to upscale" in PREP_BG
assert "kept native" in PREP_BG
assert "background below quality floor" in PREP_BG
assert "SHADOW_GAMMA" in PREP_BG
assert '"night_operation": 0.78' in PREP_BG
assert '"urban_rendezvous": 0.68' in PREP_BG
assert "EXPECTED =" in AUDIT_BG and '"dvn_official_03": (768, 432)' in AUDIT_BG
assert "suspiciously blurred/blank" in AUDIT_BG
assert "suspiciously posterized" in AUDIT_BG

# Full-screen backgrounds use cover scaling: fill the viewport, keep aspect ratio,
# crop excess on non-16:9 displays, never geometrically stretch the source.
assert "renderInternal(graphics, width, height, now, true);" in BACKGROUNDS
assert "scale = cover ? Math.max" in BACKGROUNDS and "Math.min" in BACKGROUNDS
assert "no bars, no stretching" in BACKGROUNDS

# The reference entry and build prepare exactly the two original photographs.
assert "restore" in PREP_TJ and "static-correct" in PREP_TJ
assert "third_justice_tooltip.webp.b64.part" in PREP_TJ
assert "third_justice_field.webp.b64.part" in PREP_TJ
assert "third-justice" in GUIDE and "third_justice_tooltip.png" in GUIDE and "third_justice_field.png" in GUIDE
assert "openImage(0)" in GUIDE_SCREEN
for still in ("third_justice_tooltip.png", "third_justice_field.png"):
    data = (GUIDE_TEXTURES / still).read_bytes()
    assert data.startswith(b"\x89PNG\r\n\x1a\n"), still
    assert data[24] == 8 and data[25] in (2, 6), still
print("Durable SIEGE 5.30 DVN and two-photo Third Justice contracts passed")
