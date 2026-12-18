#!/usr/bin/env python3
"""Audit the built Forge JAR and all packaged menu resources (not source-tree surrogates)."""
from __future__ import annotations

from io import BytesIO
from pathlib import Path
from zipfile import BadZipFile, ZipFile
import json
import re
import subprocess
import sys
import tempfile

from PIL import Image

VERSION = "5.73.0"
MANIFEST_PATH = "assets/siege/third_justice_video.properties"
LANG_PREFIX = "assets/siege/lang/"
TEXTURE_PREFIX = "assets/siege/textures/"
SOUND_PREFIX = "assets/siege/sounds/"
OPTIONAL = ("arc_enemy", "a_stranger_i_remain", "receive_you_the_hyperactive")
REQUIRED = ("tale_cruel_world", "darkest_of_days", "kaptain_music_box", "heavens_hell_sent_gift")
FRAME_RE = re.compile(r"^assets/siege/textures/gui/guide/third_justice_video/frame_(\d{5})\.png$")


def require(ok: bool, message: str) -> None:
    if not ok:
        raise SystemExit(f"JAR audit failed: {message}")


def read_image(archive: ZipFile, name: str) -> tuple[int, int, bytes]:
    require(name in archive.namelist(), f"missing image {name}")
    data = archive.read(name)
    try:
        with Image.open(BytesIO(data)) as image:
            image.verify()
        with Image.open(BytesIO(data)) as image:
            image.load()
            return image.width, image.height, data
    except Exception as exc:
        raise SystemExit(f"JAR audit failed: image cannot decode {name}: {exc}") from exc


def decode_audio(archive: ZipFile, names: list[str]) -> None:
    ffmpeg = "ffmpeg"
    with tempfile.TemporaryDirectory(prefix="siege-jar-audit-") as tmp:
        for index, name in enumerate(names):
            data = archive.read(name)
            require(data.startswith(b"OggS"), f"invalid OGG signature: {name}")
            source = Path(tmp) / f"track-{index:02d}.ogg"
            source.write_bytes(data)
            result = subprocess.run(
                [ffmpeg, "-nostdin", "-v", "error", "-xerror", "-i", str(source), "-f", "null", "-"],
                capture_output=True, text=True,
            )
            require(result.returncode == 0, f"OGG decode failed for {name}: {result.stderr[-500:]}")


def parse_scene_catalog() -> dict[str, tuple[int, int]]:
    source = Path("src/main/java/uy/santipdr/siege/client/SiegeSceneCatalog.java")
    require(source.is_file(), f"source scene catalog absent: {source}")
    catalog = source.read_text(encoding="utf-8")
    constants = {key: int(value) for key, value in re.findall(r"private static final int (\w+) = (\d+);", catalog)}
    sizes = {
        "legacy": ("LEGACY_W", "LEGACY_H"),
        "dvn": ("DVN_W", "DVN_H"),
        "generated": ("DVN_W", "DVN_H"),
        "compact": ("COMPACT_W", "COMPACT_H"),
    }
    scenes: dict[str, tuple[int, int]] = {}
    for kind, scene_id in re.findall(r"\b(legacy|dvn|generated|compact)\(\"([^\"]+)\"", catalog):
        width_key, height_key = sizes[kind]
        require(width_key in constants and height_key in constants, f"missing scene dimensions for {kind}")
        scenes[scene_id] = (constants[width_key], constants[height_key])
    for scene_id in re.findall(r"new Scene\(\"([^\"]+)\"", catalog):
        require("ROOFTOP_W" in constants and "ROOFTOP_H" in constants, "missing rooftop dimensions")
        scenes[scene_id] = (constants["ROOFTOP_W"], constants["ROOFTOP_H"])
    require(bool(scenes), "no menu scenes parsed from catalog")
    return scenes


def source_masters(key: str) -> list[Path]:
    return sorted(p for p in Path("assets-source/music-full").glob(f"{key}.*") if p.is_file())


def main() -> None:
    require(len(sys.argv) == 2, "usage: python3 scripts/audit-built-jar.py <jar>")
    jar = Path(sys.argv[1])
    require(jar.is_file(), f"built JAR not found: {jar}")
    require(jar.name == f"siege-menu-{VERSION}.jar", f"unexpected artifact name: {jar.name}")
    try:
        archive = ZipFile(jar)
    except (BadZipFile, OSError) as exc:
        raise SystemExit(f"JAR audit failed: invalid archive: {exc}") from exc

    with archive:
        bad_member = archive.testzip()
        require(bad_member is None, f"ZIP CRC failure at {bad_member}")
        names = set(archive.namelist())
        for required_path in ("META-INF/mods.toml", "assets/siege/sounds.json", MANIFEST_PATH):
            require(required_path in names, f"missing {required_path}")
        mods = archive.read("META-INF/mods.toml").decode("utf-8", "replace")
        require(VERSION in mods, "mods.toml does not declare version 5.73.0")

        props = {}
        for line in archive.read(MANIFEST_PATH).decode("utf-8").splitlines():
            if "=" in line:
                key, value = line.split("=", 1)
                props[key.strip()] = value.strip()
        require(props.get("mode") == "full", f"Third Justice mode is not full: {props}")
        require(props.get("frames") == "313", f"Third Justice manifest frame count is not 313: {props}")
        require(props.get("fps") == "10", f"Third Justice frame rate is not 10: {props}")
        require(props.get("duration_ms") == "31333", f"Third Justice duration differs from 31.333s: {props}")
        require((props.get("width"), props.get("height")) == ("256", "144"), f"Third Justice output size differs from native: {props}")
        require((props.get("source_width"), props.get("source_height")) == ("256", "144"), f"Third Justice source was scaled: {props}")

        frames = sorted((int(m.group(1)), name) for name in names if (m := FRAME_RE.fullmatch(name)))
        require(len(frames) == 313, f"expected 313 packaged video frames, found {len(frames)}")
        require([idx for idx, _ in frames] == list(range(1, 314)), "Third Justice frame sequence has gaps/duplicates")
        for _, frame in frames:
            width, height, _ = read_image(archive, frame)
            require((width, height) == (256, 144), f"{frame} has unexpected dimensions {width}x{height}")

        preview_names = [f"assets/siege/textures/gui/guide/third_justice_reel_{i:02d}.png" for i in range(1, 4)]
        preview_idx = (round(312 * .10), round(312 * .50), round(312 * .90))
        for preview, index in zip(preview_names, preview_idx):
            pw, ph, pbytes = read_image(archive, preview)
            fw, fh, fbytes = read_image(archive, frames[index][1])
            require((pw, ph, fw, fh) == (256, 144, 256, 144), f"preview {preview} not native size")
            with Image.open(BytesIO(pbytes)) as pimage, Image.open(BytesIO(fbytes)) as fimage:
                require(pimage.convert("RGB").tobytes() == fimage.convert("RGB").tobytes(),
                        f"preview {preview} does not match its selected video frame")

        image_entries = sorted(name for name in names if name.startswith(TEXTURE_PREFIX)
                               and name.lower().endswith((".png", ".jpg", ".jpeg", ".webp")))
        require(bool(image_entries), "no GUI images in JAR")
        for name in image_entries:
            read_image(archive, name)

        scenes = parse_scene_catalog()
        for scene, (expected_width, expected_height) in scenes.items():
            image = f"assets/siege/textures/gui/backgrounds/{scene}.png"
            width, height, _ = read_image(archive, image)
            require((width, height) == (expected_width, expected_height),
                    f"menu scene {scene} has {width}x{height}, expected {expected_width}x{expected_height}")

        locales = sorted(name for name in names if name.startswith(LANG_PREFIX) and name.endswith(".json"))
        require(len(locales) >= 1, "no locale files in JAR")
        for name in locales:
            try:
                json.loads(archive.read(name).decode("utf-8"))
            except Exception as exc:
                raise SystemExit(f"JAR audit failed: invalid locale {name}: {exc}") from exc

        try:
            sounds = json.loads(archive.read("assets/siege/sounds.json").decode("utf-8"))
        except Exception as exc:
            raise SystemExit(f"JAR audit failed: malformed sounds.json: {exc}") from exc
        for key in REQUIRED:
            require(f"music.{key}" in sounds, f"required music event missing: {key}")
        for key in OPTIONAL:
            masters = source_masters(key)
            event = f"music.{key}" in sounds
            resource = f"{SOUND_PREFIX}music/{key}.ogg" in names
            master_ok = len(masters) == 1 and masters[0].stat().st_size > 0
            require(event == resource, f"event/resource mismatch for optional track {key}")
            require(event == master_ok, f"optional track {key} is not backed by exactly one local master")

        audio_refs: set[str] = set()
        for event, definition in sounds.items():
            for sound in definition.get("sounds", []):
                resource = sound.get("name", "")
                namespace, sep, path = resource.partition(":")
                if not sep:
                    namespace, path = "minecraft", resource
                if namespace == "siege":
                    audio_refs.add(f"{SOUND_PREFIX}{path}.ogg")
        for resource in sorted(audio_refs):
            require(resource in names, f"sounds.json references missing OGG: {resource}")
        audio_entries = sorted(name for name in names if name.startswith(SOUND_PREFIX) and name.endswith(".ogg"))
        require(bool(audio_entries), "no packaged SIEGE OGGs")
        require(set(audio_entries) == audio_refs,
                f"orphan or unreferenced packaged OGGs: {sorted(set(audio_entries) ^ audio_refs)}")
        decode_audio(archive, audio_entries)

    print(f"JAR audit passed: {jar.name}; {len(image_entries)} images decoded; {len(locales)} locales parsed; "
          f"{len(scenes)} menu scenes resolved; {len(audio_entries)} OGGs decoded; "
          "Third Justice 313x256x144, 10 fps, 31333 ms.")


if __name__ == "__main__":
    main()
