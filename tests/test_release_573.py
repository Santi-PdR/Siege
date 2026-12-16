"""SIEGE 5.73 — remove retired presets and keep evidence source-true."""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
read = lambda path: (ROOT / path).read_text(encoding="utf-8")
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
BUILD = read("build.gradle")
WORKFLOW = read(".github/workflows/build.yml")
CONFIG = read("src/main/java/uy/santipdr/siege/client/SiegeConfig.java")
SETTINGS = read("src/main/java/uy/santipdr/siege/client/SiegeSettingsScreen.java")
LAYOUT = read("src/main/java/uy/santipdr/siege/client/SiegeSettingsLayout.java")
DIAGNOSTICS = read("src/main/java/uy/santipdr/siege/client/SiegeDiagnosticsScreen.java")
REPORT = read("src/main/java/uy/santipdr/siege/client/SiegeDiagnosticReport.java")
BACKGROUNDS = read("src/main/java/uy/santipdr/siege/client/SiegeBackgrounds.java")
RUNTIME = read("src/main/java/uy/santipdr/siege/client/SiegeRuntimeStatus.java")
MANIFEST = read("src/main/resources/assets/siege/third_justice_video.properties")
PREP = read("scripts/prepare-third-justice-media.py")
BG_PREP = read("scripts/prepare-backgrounds-hd.py")
AUDIT_JAR = read("scripts/audit-built-jar.py")
SOUNDS_GENERATOR = read("scripts/write-sounds-json.py")
CATALOG = read("src/main/java/uy/santipdr/siege/client/SiegeSceneCatalog.java")

version = re.search(r"^version = '(\d+\.\d+\.\d+)'", BUILD, re.M).group(1)
assert version == "5.73.0", version
assert f'assert version == "{version}"' in WORKFLOW
assert "tests/test_release_573.py" in WORKFLOW
assert "scripts/audit-built-jar.py" in WORKFLOW
assert "permissions:\n  contents: read" in WORKFLOW
assert "persist-credentials: false" in WORKFLOW
assert "Publish GitHub Release" not in WORKFLOW
assert "Publish validated jar for installer" not in WORKFLOW
assert "git push" not in WORKFLOW and "git commit" not in WORKFLOW
assert "actions/upload-artifact" in WORKFLOW
assert "if: failure()" not in WORKFLOW
assert (ROOT / "scripts/audit-built-jar.py").is_file()
assert "SiegeSceneCatalog.java" in AUDIT_JAR and "sounds.json" in AUDIT_JAR
assert "require(name in names" in AUDIT_JAR
assert "CC BY-NC-SA" in AUDIT_JAR and "ARC_LICENSE_PATH" in AUDIT_JAR
assert WORKFLOW.count("python3 scripts/write-sounds-json.py") == 1
assert WORKFLOW.index("bash scripts/prepare-music.sh") < WORKFLOW.index("python3 scripts/write-sounds-json.py")
assert WORKFLOW.index("python3 scripts/write-sounds-json.py") < WORKFLOW.index("Verify every SIEGE audio file decodes cleanly")
assert "missing_ui = [key for key in UI_SOUNDS" in SOUNDS_GENERATOR
assert "prepare-third-justice-media.py" not in BG_PREP
assert WORKFLOW.count("python3 scripts/prepare-third-justice-media.py") == 1
assert "test -f assets-source/third-justice/third_justice_full.b64" in WORKFLOW
assert "test -f assets-source/third-justice/third_justice_full.mp4" not in WORKFLOW
assert WORKFLOW.index("reportBuildTools clean build") < WORKFLOW.index("scripts/audit-built-jar.py") < WORKFLOW.index("actions/upload-artifact")
sounds = json.loads(read("src/main/resources/assets/siege/sounds.json"))
assert not {"music.a_stranger_i_remain", "music.receive_you_the_hyperactive"} & set(sounds)
assert len(sounds) == 9
scene_ids = [
    match.group(2)
    for match in re.finditer(r"\b(legacy|dvn|generated|compact)\(\"([^\"]+)\"", CATALOG)
]
scene_ids += re.findall(r"new Scene\(\"([^\"]+)\"", CATALOG)
assert len(scene_ids) == 21 and len(set(scene_ids)) == 21
for scene_id in scene_ids:
    assert (ROOT / f"src/main/resources/assets/siege/textures/gui/backgrounds/{scene_id}.png").is_file(), scene_id
assert (ROOT / "src/main/resources/assets/siege/textures/gui/intel/atlas.png").is_file()
prep_targets = re.findall(r"^\s+\"([a-z0-9_]+)\": \(\d+, \d+\),$", BG_PREP, re.M)
assert prep_targets and set(prep_targets) <= set(scene_ids)
assert "python3 scripts/prepare-backgrounds-hd.py" in WORKFLOW

# The presets and their stored field are gone; the preferences they replaced remain.
assert "enum Graphics" not in CONFIG and " SiegeConfig.Graphics" not in SETTINGS
assert 'p.getProperty("graphics"' not in CONFIG and 'p.setProperty("graphics"' not in CONFIG
assert "graphics=" not in SETTINGS
assert "public static boolean scanlines" not in CONFIG and 'p.setProperty("scanlines"' not in CONFIG
assert "PERFORMANCE_SAFE" not in DIAGNOSTICS + REPORT
assert "PERFORMANCE" not in SETTINGS and "RENDIMIENTO" not in SETTINGS
assert "SiegeConfig.Graphics" not in BACKGROUNDS + RUNTIME
for value in ("music", "uiSounds", "autoContrast", "highContrast", "reduceFlashes", "reducedMotion",
              "backgroundMotionIntensity", "scanlineIntensity", "interferenceIntensity",
              "intelReadingMode", "copyPasteEnabled"):
    assert value in CONFIG and value in SETTINGS, f"essential preference missing: {value}"
assert "ACCESSIBILITY" in SETTINGS and "Section { VISUALS, AUDIO, READING, ACCESSIBILITY, HOTKEYS, SYSTEM }" in SETTINGS
assert "compactControlTop" in SETTINGS and "COMPACT_CONTROL_GAP" in LAYOUT
assert "SiegeConfig.Graphics" not in DIAGNOSTICS + REPORT

# Legacy properties are accepted as input but serialization drops them at revision 802.
assert "SETTINGS_REVISION = 802" in CONFIG
assert 'loadedRevision < SETTINGS_REVISION && !bool(p, "scanlines", true)' in CONFIG
assert "settingsRevision=802" in (ROOT / "tests/ConfigRegressionTest.java").read_text(encoding="utf-8")
assert "Legacy scanlines-off preference migrates to zero intensity" in (ROOT / "tests/ConfigRegressionTest.java").read_text(encoding="utf-8")
assert '"graphics=' in (ROOT / "tests/ConfigRegressionTest.java").read_text(encoding="utf-8")

# Only the known bundled test source is used. Its MP4 headers and generated frames,
# not a fallback placeholder or an assumed HD size, define the shipped reel metadata.
manifest = dict(line.split("=", 1) for line in MANIFEST.splitlines() if "=" in line)
assert manifest["mode"] == "full", manifest
assert int(manifest["frames"]) == 313, manifest
assert int(manifest["fps"]) == 10, manifest
assert int(manifest["duration_ms"]) >= 30_000, manifest
assert (int(manifest["width"]), int(manifest["height"])) == (256, 144), manifest
assert (int(manifest["source_width"]), int(manifest["source_height"])) == (256, 144), manifest

# Read the embedded MP4's movie and track headers independently of the generated
# manifest. The 1 ms movie/track rounding difference is preserved rather than
# replaced with a guessed duration.
import base64
source_text = (ROOT / "assets-source/third-justice/third_justice_full.b64").read_text(encoding="ascii")
source = base64.b64decode("".join(source_text.split()), validate=True)

def mp4_boxes(data, start, end):
    offset = start
    while offset + 8 <= end:
        size = int.from_bytes(data[offset:offset + 4], "big")
        kind = data[offset + 4:offset + 8]
        header = 8
        if size == 1:
            size = int.from_bytes(data[offset + 8:offset + 16], "big")
            header = 16
        elif size == 0:
            size = end - offset
        assert size >= header and offset + size <= end, "invalid MP4 atom bounds"
        yield kind, offset, offset + header, offset + size
        offset += size

movie = next(atom for atom in mp4_boxes(source, 0, len(source)) if atom[0] == b"moov")
children = list(mp4_boxes(source, movie[2], movie[3]))
mvhd = next(atom for atom in children if atom[0] == b"mvhd")
payload = mvhd[2]
version = source[payload]
scale_offset = payload + (20 if version == 1 else 12)
time_scale = int.from_bytes(source[scale_offset:scale_offset + 4], "big")
duration_units = int.from_bytes(source[scale_offset + 4:scale_offset + 8], "big")
movie_duration_ms = round(duration_units * 1000 / time_scale)
track = next(atom for atom in children if atom[0] == b"trak")
track_atoms = list(mp4_boxes(source, track[2], track[3]))
tkhd = next(atom for atom in track_atoms if atom[0] == b"tkhd")
mdia = next(atom for atom in track_atoms if atom[0] == b"mdia")
media_header = next(atom for atom in mp4_boxes(source, mdia[2], mdia[3]) if atom[0] == b"mdhd")
media_payload = media_header[2]
media_version = source[media_payload]
media_scale_offset = media_payload + (20 if media_version == 1 else 12)
media_time_scale = int.from_bytes(source[media_scale_offset:media_scale_offset + 4], "big")
media_duration_units = int.from_bytes(source[media_scale_offset + 4:media_scale_offset + 8], "big")
source_duration_ms = round(media_duration_units * 1000 / media_time_scale)
source_width = int.from_bytes(source[tkhd[3] - 8:tkhd[3] - 4], "big") >> 16
source_height = int.from_bytes(source[tkhd[3] - 4:tkhd[3]], "big") >> 16
assert (source_width, source_height) == (256, 144)
assert abs(movie_duration_ms - source_duration_ms) <= 1, (movie_duration_ms, source_duration_ms)
assert source_duration_ms == int(manifest["duration_ms"]), (source_duration_ms, manifest)
assert (int(manifest["width"]), int(manifest["height"])) == (source_width, source_height)
assert "MIN_FULL_DURATION_MS = 30_000" in PREP and "MAX_OUTPUT_DIMENSION = 1024" in PREP
assert "size <= MIN_EMBEDDED_BYTES" in PREP
assert "fitNative" in read("src/main/java/uy/santipdr/siege/client/SiegeGuideScreen.java")
frame_dir = ROOT / "src/main/resources/assets/siege/textures/gui/guide/third_justice_video"
frames = sorted(frame_dir.glob("frame_*.png"))
assert len(frames) == int(manifest["frames"]), (len(frames), manifest)
for path in (frames[0], frames[len(frames)//2], frames[-1]):
    png = path.read_bytes()
    assert png.startswith(b"\x89PNG\r\n\x1a\n"), path
    assert (int.from_bytes(png[16:20], "big"), int.from_bytes(png[20:24], "big")) == (256, 144), path
for locale in (ROOT / "src/main/resources/assets/siege/lang").glob("*.json"):
    data = json.loads(locale.read_text(encoding="utf-8"))
    assert not any(key.startswith("siege.settings.graphics") for key in data), locale

print("SIEGE 5.73 retired graphics presets, preserved preferences and verified the 313-frame native-size Third Justice reel")
