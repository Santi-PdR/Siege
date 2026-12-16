#!/usr/bin/env python3
"""Audit the packaged SIEGE resources, including every prepared Third Justice frame.

Run after the Forge Gradle build so this checks what ships in the JAR, not only
what is present in the source tree. It is intentionally a structural/resource
check; it does not claim that Minecraft has been launched or drawn on screen.
"""
from __future__ import annotations

import json
import re
import shutil
import subprocess
import sys
from io import BytesIO
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import BadZipFile, ZipFile

from PIL import Image

EXPECTED_VERSION = "5.73.0"
MANIFEST_PATH = "assets/siege/third_justice_video.properties"
ARC_LICENSE_PATH = "assets/siege/licenses/arc_enemy.txt"
GUIDE_PREFIX = "assets/siege/textures/gui/guide/"
FRAME_PATTERN = re.compile(r"frame_(\d{5})\.png$")


def require(condition: bool, message: str) -> None:
    if not condition:
        raise SystemExit(f"JAR audit failed: {message}")


def read_image(archive: ZipFile, name: str) -> tuple[int, int, bytes]:
    try:
        data = archive.read(name)
        with Image.open(BytesIO(data)) as image:
            image.verify()
        with Image.open(BytesIO(data)) as image:
            image.load()
            width, height = image.size
    except Exception as exc:
        raise SystemExit(f"JAR audit failed: unreadable image {name}: {exc}") from exc
    return width, height, data


def decode_ogg(archive: ZipFile, names: list[str]) -> None:
    ffmpeg = shutil.which("ffmpeg")
    require(ffmpeg is not None, "ffmpeg is required for full audio decode verification")
    with TemporaryDirectory(prefix="siege-jar-audio-") as directory:
        for index, name in enumerate(names):
            source = Path(directory) / f"track-{index:03d}.ogg"
            source.write_bytes(archive.read(name))
            result = subprocess.run(
                [ffmpeg, "-v", "error", "-i", str(source), "-f", "null", "-"],
                capture_output=True,
                text=True,
            )
            require(result.returncode == 0, f"audio decode failed for {name}: {result.stderr[-400:]}")


def main() -> None:
    if len(sys.argv) != 2:
        raise SystemExit("Usage: python3 scripts/audit-built-jar.py build/libs/siege-menu-5.73.0.jar")
    jar = Path(sys.argv[1])
    require(jar.is_file(), f"built JAR not found: {jar}")
    require(f"siege-menu-{EXPECTED_VERSION}" in jar.name, f"unexpected JAR name: {jar.name}")

    try:
        archive = ZipFile(jar)
    except BadZipFile as exc:
        raise SystemExit(f"JAR audit failed: invalid ZIP/JAR: {exc}") from exc

    with archive:
        names = set(archive.namelist())
        require(MANIFEST_PATH in names, f"missing {MANIFEST_PATH}")
        manifest = {}
        for line in archive.read(MANIFEST_PATH).decode("utf-8").splitlines():
            if "=" in line:
                key, value = line.split("=", 1)
                manifest[key.strip()] = value.strip()

        require(manifest.get("mode") == "full", f"Third Justice reel is not full: {manifest}")
        frame_count = int(manifest.get("frames", "0"))
        fps = int(manifest.get("fps", "0"))
        duration_ms = int(manifest.get("duration_ms", "0"))
        width = int(manifest.get("width", "0"))
        height = int(manifest.get("height", "0"))
        source_width = int(manifest.get("source_width", "0"))
        source_height = int(manifest.get("source_height", "0"))
        require(frame_count >= 300, f"incomplete Third Justice reel: {frame_count} frames")
        require(fps == 10 and duration_ms >= 30_000, f"unexpected reel timing: {manifest}")
        require((width, height) == (source_width, source_height),
                f"Third Justice output was scaled from its source: {manifest}")

        frame_entries = []
        for name in names:
            if name.startswith(GUIDE_PREFIX + "third_justice_video/"):
                match = FRAME_PATTERN.search(name)
                if match:
                    frame_entries.append((int(match.group(1)), name))
        frame_entries.sort()
        require(len(frame_entries) == frame_count,
                f"manifest says {frame_count} frames but JAR contains {len(frame_entries)}")
        require([number for number, _ in frame_entries] == list(range(1, frame_count + 1)),
                "Third Justice frame sequence has gaps or duplicate indices")
        for _, name in frame_entries:
            actual_width, actual_height, _ = read_image(archive, name)
            require((actual_width, actual_height) == (width, height),
                    f"{name} is {actual_width}x{actual_height}, expected {width}x{height}")

        preview_names = [f"{GUIDE_PREFIX}third_justice_reel_{index:02d}.png" for index in range(1, 4)]
        preview_indices = (
            round((frame_count - 1) * 0.10),
            round((frame_count - 1) * 0.50),
            round((frame_count - 1) * 0.90),
        )
        for preview_name, frame_index in zip(preview_names, preview_indices):
            require(preview_name in names, f"missing reel preview {preview_name}")
            preview_width, preview_height, preview = read_image(archive, preview_name)
            require((preview_width, preview_height) == (width, height),
                    f"{preview_name} dimensions do not match the prepared footage")
            source_name = frame_entries[frame_index][1]
            _, _, frame = read_image(archive, source_name)
            with Image.open(BytesIO(preview)) as preview_image, Image.open(BytesIO(frame)) as frame_image:
                require(preview_image.convert("RGB").tobytes() == frame_image.convert("RGB").tobytes(),
                        f"{preview_name} is not a frame from {source_name}")

        image_entries = [
            name for name in names
            if name.startswith("assets/siege/textures/")
            and name.lower().endswith((".png", ".jpg", ".jpeg", ".webp"))
        ]
        require(bool(image_entries), "no packaged GUI textures found")
        for name in image_entries:
            read_image(archive, name)

        # Resolve each scene declared by SiegeSceneCatalog against the JAR, and
        # verify its actual texture dimensions match the catalog's source size.
        catalog_path = Path("src/main/java/uy/santipdr/siege/client/SiegeSceneCatalog.java")
        require(catalog_path.is_file(), f"scene catalog source not found: {catalog_path}")
        catalog = catalog_path.read_text(encoding="utf-8")
        constants = {
            key: int(value)
            for key, value in re.findall(r"private static final int (\w+) = (\d+);", catalog)
        }
        dimensions = {"legacy": ("LEGACY_W", "LEGACY_H"),
                      "dvn": ("DVN_W", "DVN_H"),
                      "generated": ("DVN_W", "DVN_H"),
                      "compact": ("COMPACT_W", "COMPACT_H")}
        scenes: dict[str, tuple[int, int]] = {}
        for match in re.finditer(r"\b(legacy|dvn|generated|compact)\(\"([^\"]+)\"", catalog):
            kind, scene_id = match.groups()
            width_key, height_key = dimensions[kind]
            scenes[scene_id] = (constants[width_key], constants[height_key])
        for scene_id in re.findall(r"new Scene\(\"([^\"]+)\"", catalog):
            scenes[scene_id] = (constants["ROOFTOP_W"], constants["ROOFTOP_H"])
        require(len(scenes) == 21, f"unexpected scene catalog entries: {len(scenes)}")
        for scene_id, expected_size in scenes.items():
            scene_path = f"assets/siege/textures/gui/backgrounds/{scene_id}.png"
            require(scene_path in names, f"catalog scene has no packaged texture: {scene_path}")
            scene_width, scene_height, _ = read_image(archive, scene_path)
            require((scene_width, scene_height) == expected_size,
                    f"{scene_path} is {scene_width}x{scene_height}, catalog expects {expected_size}")

        language_entries = [name for name in names if name.startswith("assets/siege/lang/") and name.endswith(".json")]
        require(bool(language_entries), "no packaged SIEGE locale files found")
        for name in language_entries:
            try:
                data = json.loads(archive.read(name).decode("utf-8"))
            except Exception as exc:
                raise SystemExit(f"JAR audit failed: invalid locale JSON {name}: {exc}") from exc
            require(not any(key.startswith("siege.settings.graphics") for key in data),
                    f"retired graphics preset strings remain in {name}")

        require(ARC_LICENSE_PATH in names, f"missing attribution for the CC-licensed Arc - Enemy track: {ARC_LICENSE_PATH}")
        arc_license = archive.read(ARC_LICENSE_PATH).decode("utf-8")
        require("Potoe" in arc_license and "CC BY-NC-SA" in arc_license
                and "soundcloud.com/potoe-50708490/arc-enemy" in arc_license,
                "Arc - Enemy attribution/license notice is incomplete")

        sounds_path = "assets/siege/sounds.json"
        require(sounds_path in names, f"missing {sounds_path}")
        try:
            sound_definitions = json.loads(archive.read(sounds_path).decode("utf-8"))
        except Exception as exc:
            raise SystemExit(f"JAR audit failed: invalid sound index {sounds_path}: {exc}") from exc
        referenced_audio: set[str] = set()
        for definition in sound_definitions.values():
            for sound in definition.get("sounds", []):
                resource = sound.get("name", "")
                if ":" in resource:
                    namespace, resource = resource.split(":", 1)
                else:
                    namespace = "minecraft"
                if namespace == "siege":
                    referenced_audio.add(f"assets/siege/sounds/{resource}.ogg")
        require(bool(referenced_audio), "sound index contains no SIEGE audio")
        for name in sorted(referenced_audio):
            require(name in names, f"sounds.json references missing audio resource: {name}")

        audio_entries = [name for name in names if name.startswith("assets/siege/sounds/") and name.endswith(".ogg")]
        require(bool(audio_entries), "no packaged SIEGE OGG audio found")
        for name in audio_entries:
            require(archive.read(name).startswith(b"OggS"), f"invalid OGG header: {name}")
        decode_ogg(archive, sorted(audio_entries))

    print(
        f"JAR audit passed: {jar.name}; {len(image_entries)} packaged textures decoded; "
        f"{len(language_entries)} locale files parsed; {len(audio_entries)} OGG tracks decoded; "
        f"{len(scenes)} scene paths resolved; Third Justice {frame_count}x{width}x{height} "
        f"frames, {fps} fps, {duration_ms} ms."
    )


if __name__ == "__main__":
    main()
