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

assert re.search(r"^version = '5\.77\.16'$", BUILD, re.M)
assert 'assert version == "5.77.16"' in WORKFLOW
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
assert "Movimiento reducido la suspende temporalmente; el valor guardado se conserva." in SETTINGS
assert "Reduced Motion suspends it temporarily; the saved value is preserved." in SETTINGS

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
CLIENT_577 = ROOT / "src/main/java/uy/santipdr/siege/client"
IMPORTER_577 = (CLIENT_577 / "SiegeAudioImporter.java").read_text(encoding="utf-8")
assert 'cmd.add("--ffmpeg-location");' in IMPORTER_577  # yt-dlp no encuentra solo el ffmpeg administrado
assert "server.forgeData != null && !server.forgeData.isCompatible()" in (CLIENT_577 / "SiegeDeploymentStatus.java").read_text(encoding="utf-8")
assert "ownColors(message)" in (CLIENT_577 / "SiegeVanillaChrome.java").read_text(encoding="utf-8")
CHROME_577 = (CLIENT_577 / "SiegeScreenChrome.java").read_text(encoding="utf-8")
FILE_577 = (CLIENT_577 / "SiegeKnowledgeFileScreen.java").read_text(encoding="utf-8")
# Membrete de expediente: pestaña de sección y camino desde la carpeta, y el
# registro de referencias cruzadas que ya traía cada ficha.
assert "SiegeNavigationModel.parentOf(screen.getClass().getName())" in CHROME_577
assert "references = SiegeKnowledgeRegistry.relatedTo(entry, compact ? 2 : 3);" in FILE_577
assert "SiegeKnowledgeData.citedIds(entry, limit * 2)" in (CLIENT_577 / "SiegeKnowledgeRegistry.java").read_text(encoding="utf-8")
# La música baja mientras hay una pregunta del juego y vuelve con una rampa.
assert "SiegeMenuAudio.duck(" in (CLIENT_577 / "SiegeMenuThemeEvents.java").read_text(encoding="utf-8")
assert "private static void easeDuck()" in (CLIENT_577 / "SiegeMenuAudio.java").read_text(encoding="utf-8")
# Cada sección tiene su papel: trama, montaje y canto propios, con la misma hoja.
DOC_577 = (CLIENT_577 / "SiegeDocument.java").read_text(encoding="utf-8")
assert "case PROGRESSION -> new Style(\"HOJA DE RUTA\"" in DOC_577
assert "case MEDIA -> new Style(\"REGISTRO SONORO\"" in DOC_577
MEDIA_577 = (CLIENT_577 / "SiegeMediaRoomScreen.java").read_text(encoding="utf-8")
assert "SiegeDocument.cover(g, contentX + 9, contentY + 6" in MEDIA_577
# La ficha se abre como documento: franja, sello y hoja propia; ← y → hojean.
assert "SiegeDocument.banner(g, contentX + 8, contentY + 7" in FILE_577
assert "private boolean flipEntry(int step)" in FILE_577
assert "implements SiegeScreenChrome.Trail" in FILE_577
# El sello lee la confianza del registro completo, no de la copia sin fuentes.
assert "SiegeKnowledgeRegistry.confidenceOf" in FILE_577
assert "public static SiegeKnowledgeData.Confidence confidenceOf(String id)" in (
    CLIENT_577 / "SiegeKnowledgeRegistry.java").read_text(encoding="utf-8")
# Novena etapa: la ficha recuerda la lectura y el indice abre sus referencias.
TRAIL_577 = (CLIENT_577 / "SiegeReadingTrail.java").read_text(encoding="utf-8")
assert "static int offsetFor(String id)" in TRAIL_577 and "static void remember(String id, int offset)" in TRAIL_577
assert "SiegeReadingTrail.offsetFor(entry.id())" in FILE_577
assert "CONSULTAR TAMBIÉN" in (CLIENT_577 / "SiegeKnowledgeScreen.java").read_text(encoding="utf-8")
# La placa de Intel se monta como copia de archivo y el parte lleva su franja.
assert "mountedPortrait(g, entry, portraitX" in (CLIENT_577 / "IntelScreenV3.java").read_text(encoding="utf-8")
assert "PARTE DE AMENAZA" in DOC_577
# La entrada de pantalla sabe si se baja a un expediente o se vuelve.
assert "private static int direction(Screen screen, Screen previous)" in CHROME_577
# Decimoprimera etapa: la información táctica se presenta como registro de archivo.
INTEL_577 = (CLIENT_577 / "IntelScreenV3.java").read_text(encoding="utf-8")
# La ficha abre con cédula, renglones de guía, nota de registro y pie de foto.
assert "CÉDULA CONTROLADA" in INTEL_577
assert "private void appendLedger(List<DetailLine> target, String concept, String value" in INTEL_577
assert "String head, int headColor" in INTEL_577
assert "registerNote(entry, text)" in INTEL_577 and "NOTA DE REGISTRO" in INTEL_577
assert 'label("REGISTRO VISUAL", "VISUAL RECORD")' in INTEL_577
# Modo lectura: la columna se corta en una medida de documento.
assert "Math.min(bodyRight - bodyLeft - 8, 660)" in INTEL_577
# Una sola escala de amenaza para el expediente, el parte y el tablero.
SCALE_577 = (CLIENT_577 / "SiegeThreatScale.java").read_text(encoding="utf-8")
assert "record Level(int value, String spanish, String english, int accent)" in SCALE_577
assert "static Level of(IntelEntry entry)" in SCALE_577
assert "static String note(IntelEntry entry, boolean spanish)" in SCALE_577
BOARD_577 = (CLIENT_577 / "SiegeThreatBoardScreen.java").read_text(encoding="utf-8")
assert "SiegeThreatScale.Level level()" in BOARD_577
assert "selected.gradeNote(spanish())" in BOARD_577 and "gradedSubtitle()" in BOARD_577
assert "private int renderRecord(GuiGraphics g, int x, int y, int width)" in BOARD_577
assert "private void mountPlate(GuiGraphics g, IntelEntry entry" in BOARD_577
assert "List<String[]> rows(boolean useSpanish)" in BOARD_577
assert 'useSpanish ? "PERFIL OPERATIVO\\n" : "OPERATIONAL PROFILE\\n"' in BOARD_577
# Progresión: carril de estaciones, trazo según la certeza del hito y folio de la ficha.
PROG_577 = (CLIENT_577 / "SiegeProgressionMapScreen.java").read_text(encoding="utf-8")
assert "laneGutter" in PROG_577 and "private void renderConnectors(GuiGraphics g)" in PROG_577
assert "private void renderLaneLegend(GuiGraphics g)" in PROG_577
assert "private String fichaFolio()" in PROG_577
assert "SiegeDocument.folio(SiegeNavigationModel.Section.PROGRESSION" in PROG_577
assert 'label("HOJA ", "SHEET ")' in PROG_577
assert "case VARIABLE -> {" in PROG_577
# Briefing: la orden marca lecturas y su sello lleva al paso siguiente.
BRIEF_577 = (CLIENT_577 / "SiegeBriefingScreen.java").read_text(encoding="utf-8")
assert "private static final java.util.Set<String> READ_STEPS" in BRIEF_577
assert 'label("LECTURA REALIZADA", "READING DONE")' in BRIEF_577
assert "private int readCount(List<SiegeKnowledgeData.Entry> entries)" in BRIEF_577
assert "stampX = x; stampY = bottom - 18; stampW = w; stampH = 15;" in BRIEF_577
assert 'label("SIGUIENTE · ", "NEXT · ")' in BRIEF_577

print("SIEGE 5.77: accessibility, personal audio safeguards, release contracts and two original Third Justice photographs verified")
