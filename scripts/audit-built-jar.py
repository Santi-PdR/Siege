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

VERSION = "5.77.16"
LANG_PREFIX = "assets/siege/lang/"
TEXTURE_PREFIX = "assets/siege/textures/"
SOUND_PREFIX = "assets/siege/sounds/"
OPTIONAL = ("arc_enemy", "a_stranger_i_remain", "receive_you_the_hyperactive")
REQUIRED = ("tale_cruel_world", "darkest_of_days", "kaptain_music_box", "heavens_hell_sent_gift")
UI_SOUNDS = ("hover", "click", "back", "track")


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
        for required_path in ("META-INF/MANIFEST.MF", "META-INF/mods.toml", "assets/siege/sounds.json",
                              "pack.mcmeta"):
            require(required_path in names, f"missing {required_path}")
        # Sin pack.mcmeta en la raiz, Minecraft descarta el paquete de recursos del
        # mod: la pantalla se dibuja igual y todas las texturas propias salen con el
        # rosa de "falta". No es una advertencia, es el mod sin imagenes.
        try:
            metadata = json.loads(archive.read("pack.mcmeta").decode("utf-8"))
        except Exception as exc:
            raise SystemExit(f"JAR audit failed: pack.mcmeta is not valid JSON: {exc}") from exc
        pack = metadata.get("pack") if isinstance(metadata, dict) else None
        require(isinstance(pack, dict), "pack.mcmeta has no pack section")
        require(pack.get("pack_format") == 15, f"pack.mcmeta declares pack_format {pack.get('pack_format')}, expected 15")
        require(bool(str(pack.get("description", "")).strip()), "pack.mcmeta has no description")
        manifest = archive.read("META-INF/MANIFEST.MF").decode("utf-8", "replace")
        require(re.search(r"(?m)^Manifest-Version:\s*1\.0\s*$", manifest) is not None,
                "manifest is missing Manifest-Version: 1.0")
        mods = archive.read("META-INF/mods.toml").decode("utf-8", "replace")
        require(VERSION in mods, "mods.toml does not declare version 5.77.16")
        feature_classes = (
            "SiegeAudioImporter", "SiegeMenuAudio", "SiegeMusic", "SiegePcmMixer",
            "SiegePersonalLibrary", "SiegePersonalMusic", "SiegePersonalMusicScreen",
            "SiegePersonalTrack", "SiegeWavDecoder", "SiegeAudioProbe",
        )
        for class_name in feature_classes:
            entry = f"uy/santipdr/siege/client/{class_name}.class"
            require(entry in names, f"personal audio implementation class missing: {entry}")

        third_justice = {
            "assets/siege/textures/gui/guide/third_justice_tooltip.png": (762, 207),
            "assets/siege/textures/gui/guide/third_justice_field.png": (1024, 579),
        }
        for image, expected in third_justice.items():
            width, height, _ = read_image(archive, image)
            require((width, height) == expected,
                    f"Third Justice photograph {image} has {width}x{height}, expected {expected}")
        packaged_third_justice = {name for name in names
                                  if name.startswith("assets/siege/") and "third_justice" in name}
        require(packaged_third_justice == set(third_justice),
                f"unexpected Third Justice resources in JAR: {sorted(packaged_third_justice)}")
        image_entries = sorted(name for name in names if name.startswith(TEXTURE_PREFIX)
                               and name.lower().endswith((".png", ".jpg", ".jpeg", ".webp")))
        require(bool(image_entries), "no GUI images in JAR")
        for name in image_entries:
            read_image(archive, name)
        # Inventario por familia: un JAR con las escenas pero sin retratos ni laminas
        # se dibuja igual de roto que uno vacio, y eso no lo ve ninguna otra prueba.
        inventory = {
            "escenas": ("assets/siege/textures/gui/backgrounds/", 22),
            "retratos y fichas": ("assets/siege/textures/gui/intel/", 24),
            "laminas de la guia": ("assets/siege/textures/gui/guide/", 12),
            "marco de la portada": ("assets/siege/textures/gui/title/", 1),
        }
        for family, (prefix, minimum) in inventory.items():
            found = [name for name in image_entries if name.startswith(prefix)]
            require(len(found) >= minimum,
                    f"only {len(found)} {family} images in JAR, expected at least {minimum}")
        require(len(image_entries) >= 115, f"only {len(image_entries)} images in JAR, expected at least 115")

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
        require(isinstance(sounds, dict), "sounds.json root must be an object")

        def require_event(event: str, resource: str, streaming: bool) -> None:
            definition = sounds.get(event)
            require(isinstance(definition, dict), f"sound event missing or malformed: {event}")
            entries = definition.get("sounds")
            require(isinstance(entries, list) and len(entries) == 1,
                    f"sound event must have exactly one resource: {event}")
            sound = entries[0]
            require(isinstance(sound, dict), f"sound entry is malformed: {event}")
            require(sound.get("name") == f"siege:{resource}",
                    f"unexpected resource for sound event {event}: {sound.get('name')}")
            require(sound.get("stream", False) is streaming,
                    f"unexpected streaming flag for sound event {event}")

        for key in REQUIRED:
            require_event(f"music.{key}", f"music/{key}", True)
            require(f"{SOUND_PREFIX}music/{key}.ogg" in names,
                    f"required packaged music resource missing: {key}")
        for key in UI_SOUNDS:
            require_event(f"ui.{key}", f"ui/{key}", False)
            require(f"{SOUND_PREFIX}ui/{key}.ogg" in names,
                    f"required packaged UI sound missing: {key}")
        for key in OPTIONAL:
            masters = source_masters(key)
            event = f"music.{key}" in sounds
            resource = f"{SOUND_PREFIX}music/{key}.ogg" in names
            master_ok = len(masters) == 1 and masters[0].stat().st_size > 0
            require(event == resource, f"event/resource mismatch for optional track {key}")
            require(event == master_ok, f"optional track {key} is not backed by exactly one local master")
            if event:
                require_event(f"music.{key}", f"music/{key}", True)

        audio_refs: set[str] = set()
        for event, definition in sounds.items():
            require(isinstance(definition, dict), f"sound event is malformed: {event}")
            entries = definition.get("sounds")
            require(isinstance(entries, list) and entries,
                    f"sound event has no sound entries: {event}")
            for sound in entries:
                require(isinstance(sound, dict), f"sound entry is malformed: {event}")
                resource = sound.get("name", "")
                require(isinstance(resource, str) and bool(resource),
                        f"sound entry has no resource name: {event}")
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
          "two original Third Justice photographs verified.")


if __name__ == "__main__":
    main()
