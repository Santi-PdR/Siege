"""SIEGE 5.77 release contracts: accessibility, audio and two-photo evidence."""
from __future__ import annotations
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
ASSETS = ROOT / "src/main/resources/assets/siege"
BUILD = (ROOT / "build.gradle").read_text(encoding="utf-8")
WORKFLOW = (ROOT / ".github/workflows/build.yml").read_text(encoding="utf-8")
JAR_AUDIT = (ROOT / "scripts/audit-built-jar.py").read_text(encoding="utf-8")
GUIDE = (CLIENT / "SiegeGuideSupplemental.java").read_text(encoding="utf-8")
GUIDE_SCREEN = (CLIENT / "SiegeGuideScreen.java").read_text(encoding="utf-8")
THEME_EVENTS = (CLIENT / "SiegeMenuThemeEvents.java").read_text(encoding="utf-8")
UI_SOUNDS = (CLIENT / "SiegeUiSounds.java").read_text(encoding="utf-8")
BACKGROUNDS = (CLIENT / "SiegeBackgrounds.java").read_text(encoding="utf-8")
SCENE_SCHEDULE = (CLIENT / "SiegeSceneSchedule.java").read_text(encoding="utf-8")
SETTINGS = (CLIENT / "SiegeSettingsScreen.java").read_text(encoding="utf-8")
SCENE_TEST = (ROOT / "tests/SceneScheduleTest.java").read_text(encoding="utf-8")
WAV_DECODER = (CLIENT / "SiegeWavDecoder.java").read_text(encoding="utf-8")
PCM_MIXER = (CLIENT / "SiegePcmMixer.java").read_text(encoding="utf-8")
PERSONAL = (CLIENT / "SiegePersonalMusic.java").read_text(encoding="utf-8")
PERSONAL_LIBRARY = (CLIENT / "SiegePersonalLibrary.java").read_text(encoding="utf-8")
PERSONAL_SCREEN = (CLIENT / "SiegePersonalMusicScreen.java").read_text(encoding="utf-8")
AUDIO_IMPORTER = (CLIENT / "SiegeAudioImporter.java").read_text(encoding="utf-8")

assert re.search(r"^version = '5\.77\.0'$", BUILD, re.M)
assert 'assert version == "5.77.0"' in WORKFLOW
assert '"META-INF/MANIFEST.MF"' in JAR_AUDIT
assert 'Manifest-Version:' in JAR_AUDIT
for feature_class in ("SiegeAudioImporter", "SiegeMenuAudio", "SiegeMusic", "SiegePcmMixer",
                      "SiegePersonalLibrary", "SiegePersonalMusic", "SiegePersonalMusicScreen",
                      "SiegePersonalTrack", "SiegeWavDecoder"):
    assert feature_class in JAR_AUDIT, f"JAR audit must require {feature_class}.class"
assert 're.search(r"(?m)^Manifest-Version:\\s*1\\.0\\s*$", manifest)' in JAR_AUDIT
assert "def require_event(event: str, resource: str, streaming: bool)" in JAR_AUDIT
assert 'require_event(f"music.{key}", f"music/{key}", True)' in JAR_AUDIT
assert 'require_event(f"ui.{key}", f"ui/{key}", False)' in JAR_AUDIT
assert 'f"{SOUND_PREFIX}music/{key}.ogg" in names' in JAR_AUDIT
assert 'f"{SOUND_PREFIX}ui/{key}.ogg" in names' in JAR_AUDIT
assert "decode_audio(archive, audio_entries)" in JAR_AUDIT
assert "prepareSIEGEThirdJusticeImages" in BUILD
assert "prepare-third-justice-images.py" in BUILD
assert WORKFLOW.index("bash scripts/prepare-music.sh") < WORKFLOW.index("python3 scripts/write-sounds-json.py") < WORKFLOW.index("python3 tests/test_release_577.py")
assert 'List.of(\n                            new SiegeGuideData.Art("third_justice_tooltip.png"' in GUIDE
assert 'new SiegeGuideData.Art("third_justice_field.png"' in GUIDE
third_record = GUIDE.split('"third-justice"', 1)[1].split('new SiegeGuideData.Entry', 1)[0]
assert third_record.count("new SiegeGuideData.Art(") == 2
assert "openImage(0)" in GUIDE_SCREEN
assert "private static boolean siegeClientScreen(Screen s)" in THEME_EVENTS
assert "private static boolean menuClientSurface(Screen s)" in THEME_EVENTS
assert "Minecraft.getInstance().level == null && siegeClientScreen(s)" in THEME_EVENTS
assert "boolean menuClientScreen = menuClientSurface(screen)" in THEME_EVENTS
assert "boolean clientMenuSurface = menuClientSurface(screen)" in THEME_EVENTS
assert "if (!eventThemed && !clientMenuSurface) return;" in THEME_EVENTS
assert "if (eventThemed) SiegeScreenChrome.renderOverlay(screen, g);" in THEME_EVENTS
assert "if (!themed(screen) && !menuClientSurface(screen)) return;" in THEME_EVENTS
assert "0xFFFFFFFF : SiegeTheme.INK" in THEME_EVENTS
assert "0xFFD5D7D8 : SiegeTheme.MUTED" in THEME_EVENTS
assert THEME_EVENTS.index("if (!themed(screen)) return;") > THEME_EVENTS.index("menuClientScreen =")

for filename, dimensions in (("third_justice_tooltip.png", (762, 207)),
                             ("third_justice_field.png", (1024, 579))):
    image = ASSETS / "textures/gui/guide" / filename
    data = image.read_bytes()
    assert data.startswith(b"\x89PNG\r\n\x1a\n")
    assert (int.from_bytes(data[16:20], "big"), int.from_bytes(data[20:24], "big")) == dimensions

# Sound registry, local OGG resources, and duration map must agree; an event
# must never point at an absent/empty file, and menu music must stream.
sounds = json.loads((ASSETS / "sounds.json").read_text(encoding="utf-8"))
resources = set()
for event, definition in sounds.items():
    assert definition.get("sounds"), (event, definition)
    for sound in definition["sounds"]:
        name = sound["name"].removeprefix("siege:")
        resources.add(name)
        path = ASSETS / "sounds" / f"{name}.ogg"
        assert path.is_file() and path.stat().st_size > 100, (event, path)
        assert path.read_bytes().startswith(b"OggS"), (event, path)
        if event.startswith("music."):
            assert sound.get("stream") is True, event
assert resources == {str(path.relative_to(ASSETS / "sounds").with_suffix(""))
                      for path in (ASSETS / "sounds").rglob("*.ogg")}
durations = {}
for line in (ASSETS / "music_durations.properties").read_text(encoding="utf-8").splitlines():
    if "=" in line and not line.lstrip().startswith("#"):
        key, value = line.split("=", 1)
        durations[key.strip()] = int(value.strip())
assert set(durations) == {event.removeprefix("music.") for event in sounds if event.startswith("music.")}
assert all(value > 0 for value in durations.values())

# Optional tracks only enter the registry when backed by one non-empty master.
for key in ("arc_enemy", "a_stranger_i_remain", "receive_you_the_hyperactive"):
    masters = [p for p in (ROOT / "assets-source/music-full").glob(key + ".*") if p.is_file()]
    ogg = ASSETS / "sounds/music" / f"{key}.ogg"
    assert (f"music.{key}" in sounds) == ogg.is_file() == (len(masters) == 1 and masters[0].stat().st_size > 0)

assert "SiegeCommandPaletteScreen.java" not in [p.name for p in CLIENT.glob("*.java")]
assert "GLFW_KEY_K" not in THEME_EVENTS
assert "lastSemantic < 55L" in UI_SOUNDS
assert "lastHover > 90L" in UI_SOUNDS
assert "Math.max(0.0F, Math.min(1.0F, gain))" in UI_SOUNDS
assert "SiegeConfig.clampVolume(SiegeConfig.uiVolume) / 100.0F" in UI_SOUNDS

# Reduced Motion is a runtime override: it removes background dissolves while
# preserving the player's saved crossfade setting for when motion is re-enabled.
assert "SiegeSceneSchedule.crossfadeDuration(requested, sceneMs(), SiegeConfig.reducedMotion)" in BACKGROUNDS
assert "public static long crossfadeDuration(long requestedMs, long sceneDurationMs, boolean reducedMotion)" in SCENE_SCHEDULE
assert "if (reducedMotion || requestedMs <= 0L || sceneDurationMs <= 0L) return 0L;" in SCENE_SCHEDULE
assert "return Math.min(requestedMs, sceneDurationMs / 2L);" in SCENE_SCHEDULE
assert "crossfadeDuration(5_000, 24_000, true) == 0" in SCENE_TEST
assert "crossfadeDuration(5_000, 24_000, false) == 5_000" in SCENE_TEST
assert "Movimiento reducido la suspende temporalmente; tu valor se conserva." in SETTINGS
assert "Reduced Motion suspends it temporarily; your saved value is preserved." in SETTINGS

# WAV files are not READY just because they have a .wav suffix: mono is
# expanded into the OpenAL stereo stream; unsupported layouts/depths route to
# the existing converter, with inexpensive revision-aware header caching.
assert "channels == 1 || channels == 2" in WAV_DECODER
assert "sampleRate >= 8_000 && sampleRate <= 192_000" in WAV_DECODER
assert "bitsPerSample == 8 || bitsPerSample == 16" in WAV_DECODER
assert "bitsPerSample == 24 || bitsPerSample == 32" in WAV_DECODER
assert "truncated RIFF container" in WAV_DECODER
assert "blockAlign != expectedAlign" in WAV_DECODER
assert "matchesPcmGuid" in WAV_DECODER
assert "public static float[] toStereo(float[] input, int channels)" in PCM_MIXER
assert "SiegePcmMixer.toStereo(decoded, channels)" in (CLIENT / "SiegeMenuAudio.java").read_text(encoding="utf-8")
TRACK = (CLIENT / "SiegePersonalTrack.java").read_text(encoding="utf-8")
assert "streamableWav(resolved) ? State.READY : State.NEEDS_CONVERSION" in TRACK
for extension in (".wav", ".ogg", ".mp3", ".m4a", ".flac", ".opus", ".aac"):
    assert extension in TRACK, f"Personal audio extension not accepted: {extension}"
assert "removeEldestEntry" in (CLIENT / "SiegePersonalTrack.java").read_text(encoding="utf-8")
assert "replaceFileReferences" in PERSONAL_LIBRARY
assert "LIBRARY.replaceFileReferences(fileName, result.fileName(), result.durationMs())" in PERSONAL
assert "archiveOriginal(source, root)" in PERSONAL
assert 'root.resolve("originals")' in PERSONAL
assert "resolveMusicFile(root, fileName)" in PERSONAL
assert "int accepted = PENDING_CONVERSIONS.size();" in PERSONAL
assert "if (convertExisting(next))" in PERSONAL
assert "public static void tick()" in PERSONAL and "SiegePersonalMusic.tick();" in (CLIENT / "SiegeMusic.java").read_text(encoding="utf-8")
assert "minecraft.execute(SiegePersonalMusic::applyChangeOnClient)" in PERSONAL
assert "public boolean converting()" in AUDIO_IMPORTER
assert "SiegeWavDecoder.Info audio = SiegeWavDecoder.probe(produced);" in AUDIO_IMPORTER
assert "if (!audio.playable())" in AUDIO_IMPORTER
assert "SiegeWavDecoder.probe(output)" in AUDIO_IMPORTER
assert "if (job.converting())" in PERSONAL_SCREEN
assert "NORMALIZANDO AUDIO" in PERSONAL_SCREEN and "PREPARING AUDIO" in PERSONAL_SCREEN
assert "Original sources are preserved in originals/ after conversion." in PERSONAL_SCREEN
assert "CONVERTING · " in PERSONAL_SCREEN
EN_US = json.loads((ASSETS / "lang/en_us.json").read_text(encoding="utf-8"))
for lang in (ASSETS / "lang").glob("*.json"):
    localized = json.loads(lang.read_text(encoding="utf-8"))
    assert set(EN_US).issubset(localized), f"Missing translated UI/key labels in {lang.name}: {set(EN_US) - set(localized)}"
assert "key.siege.help" in EN_US
assert "paletteShortcut" not in (CLIENT / "SiegeMenuThemeEvents.java").read_text(encoding="utf-8")
assert "enum Graphics" not in (CLIENT / "SiegeConfig.java").read_text(encoding="utf-8")

# Import queue rejects unsupported/duplicate references, ignores stale worker
# completions, handles absent metadata and saturates retry deadlines safely.
IMPORT_QUEUE = (CLIENT / "SiegeImportQueue.java").read_text(encoding="utf-8")
MUSIC_TEST = (ROOT / "tests/PersonalMusicTest.java").read_text(encoding="utf-8")
assert "if (!SiegeMusicLink.supported(cleanLink)) return false;" in IMPORT_QUEUE
assert "identity.equals(SiegeMusicLink.linkId(entry.link()))" in IMPORT_QUEUE
assert "current.state() != State.RUNNING" in IMPORT_QUEUE
assert "saturatingAdd(now, delay)" in IMPORT_QUEUE
assert "if (links == null || links.isEmpty()) return 0;" in IMPORT_QUEUE
assert "symlinked audio outside the library root is rejected" in MUSIC_TEST
assert "variantes de URL del mismo contenido no duplican la cola" in MUSIC_TEST
assert "stale callback cannot overwrite a scheduled retry" in MUSIC_TEST
assert "retry deadline saturates instead of wrapping into the past" in MUSIC_TEST
assert "containedRegularFile(root, entry)" in TRACK
print("SIEGE 5.77: accessibility, personal audio safeguards, release contracts and two original Third Justice photographs verified")
