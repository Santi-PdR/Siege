#!/usr/bin/env python3
"""SIEGE 5.63 contracts: uniform navigation, personal music and one audio engine.

Durable gate. SIEGE 5.62 invokes this current contract from its workflow gate;
retired historical release tests are not chained implicitly.
"""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
read = lambda p: (ROOT / p).read_text(encoding="utf-8")

BUILD = read("build.gradle")
WORKFLOW = read(".github/workflows/build.yml")
TITLE = read("src/main/java/uy/santipdr/siege/client/SiegeTitleScreen.java")
MENU = read("src/main/java/uy/santipdr/siege/client/SiegeMainMenu.java")
EVENTS = read("src/main/java/uy/santipdr/siege/client/Siege250MenuEvents.java")
THEME_EVENTS = read("src/main/java/uy/santipdr/siege/client/SiegeMenuThemeEvents.java")
CLEANUP = read("src/main/java/uy/santipdr/siege/client/SiegeNavigationCleanupEvents.java")
SETTINGS = read("src/main/java/uy/santipdr/siege/client/SiegeSettingsScreen.java")
MEDIA = read("src/main/java/uy/santipdr/siege/client/SiegeMediaRoomScreen.java")
CONFIG = read("src/main/java/uy/santipdr/siege/client/SiegeConfig.java")
MUSIC = read("src/main/java/uy/santipdr/siege/client/SiegeMusic.java")
ENGINE = read("src/main/java/uy/santipdr/siege/client/SiegeMenuAudio.java")
PERSONAL_SCREEN = read("src/main/java/uy/santipdr/siege/client/SiegePersonalMusicScreen.java")
PERSONAL_MUSIC = read("src/main/java/uy/santipdr/siege/client/SiegePersonalMusic.java")
LIBRARY = read("src/main/java/uy/santipdr/siege/client/SiegePersonalLibrary.java")
LINK = read("src/main/java/uy/santipdr/siege/client/SiegeMusicLink.java")
IMPORTER = read("src/main/java/uy/santipdr/siege/client/SiegeAudioImporter.java")
SINK = read("src/main/java/uy/santipdr/siege/client/SiegePcmSink.java")
MIXER = read("src/main/java/uy/santipdr/siege/client/SiegePcmMixer.java")
BACKGROUNDS = read("src/main/java/uy/santipdr/siege/client/SiegeBackgrounds.java")
BUILD_GRADLE = BUILD

version = re.search(r"version = '(\d+)\.(\d+)\.(\d+)'", BUILD)
assert version, "Missing semantic version in build.gradle"
major, minor, patch = (int(part) for part in version.groups())
assert (major, minor, patch) >= (5, 63, 0), "Durable 5.63 contracts need SIEGE 5.63+"

# ---------------------------------------------------------------- navigation
# One table, five aligned rows, one entry point per destination.
assert "private static final List<Row> ROWS = List.of(" in MENU
assert "Action.COPYPE" in MENU, "CopyPasteMod keeps its own door"
assert "public static boolean hasNoDuplicateActions()" in MENU
assert "public static Layout layout(int width, int height, int margin, boolean compact)" in MENU
# 5.67: ARCHIVE y ARMORY se fusionan en LIBRARY (una sola biblioteca).
for action in ("BRIEFING", "DEPLOYMENT", "MINECRAFT_SETTINGS", "INTEL", "LIBRARY", "COPYPE", "SETTINGS", "QUIT"):
    assert f"Action.{action}" in MENU, action
assert "Action.OPERATIONS" not in MENU, "retired Operations hub must not return"
assert "Action.ARCHIVE" not in MENU and "Action.ARMORY" not in MENU, "las tres puertas viejas siguen"
assert "SiegeMainMenu.layout(width, height, margin, compact)" in TITLE
assert "openMenuAction(item.action())" in TITLE
# The old listener surgery that re-cut rows after the fact must stay gone.
assert "splitDeploymentRow" not in EVENTS and "splitSettingsRow" not in EVENTS
assert "splitDeploymentRow" not in TITLE and "splitSettingsRow" not in TITLE
assert "rebuildTitleKnowledgeRow" not in THEME_EVENTS
assert "replaceIntelGuideShortcut" not in THEME_EVENTS
assert "replaceSettingsLoreShortcut" not in THEME_EVENTS
# Settings is the single command entry: no second Command Center door.
assert 'label("CENTRO DE COMANDO", "COMMAND CENTER")' not in SETTINGS
# One destination, one switch: no setting may have two toggles in two tabs.
assert SETTINGS.count('label("CONTRASTE AUTOMÁTICO", "AUTO CONTRAST")') == 1
for duplicated in ('label("MÚSICA", "MUSIC")', 'label("AMBIENTACIÓN TÁCTICA", "TACTICAL ATMOSPHERE")',
                   'label("SEÑALES DE SIEGE", "SIEGE CUES")', 'label("LÍNEAS DE BARRIDO", "SCAN LINES")'):
    assert SETTINGS.count(duplicated) == 1, duplicated
assert 'label("INFORME DE ESTADO", "STATUS REPORT")' in SETTINGS
assert "SiegePersonalMusicScreen" in SETTINGS
assert "SiegeMenuAudio.cycleMode()" in SETTINGS
assert "SiegePersonalMusicScreen" in MEDIA
# The cleanup listener may only guard retired shortcuts, never delete new ones.
assert 'removeByLabel(event, "GUÍA", "GUIDE")' in CLEANUP
assert "removeContaining" not in CLEANUP

# ------------------------------------------------------------ personal music
assert "enum MusicSource { MIX, PERSONAL_ONLY, BUNDLED_ONLY" in CONFIG
assert 'p.setProperty("musicSource", musicSource.name())' in CONFIG
assert 'p.getProperty("musicSource"' in CONFIG
assert "public static MusicSource musicSource = MusicSource.MIX;" in CONFIG
assert "MAX_TRACK_INDEX = 64 + 6" in CONFIG

assert "public static synchronized List<Entry> audibleEntries()" in ENGINE
assert "SiegeConfig.MusicSource.PERSONAL_ONLY && !entry.personal()" in ENGINE
assert "SiegeConfig.MusicSource.BUNDLED_ONLY && entry.personal()" in ENGINE
assert '"|" + SiegeConfig.reducedMotion + "|" + animationsOffCacheMarker()' in ENGINE
assert "audibleCacheKey = key;" in ENGINE
assert "public static synchronized List<SiegePersonalTrack> readyTracks()" in PERSONAL_MUSIC
assert "public static boolean importLink(String title, String link)" in PERSONAL_MUSIC
assert "public static void refreshPersonal()" in ENGINE

assert "public static final int MAX_TRACKS = 64;" in LIBRARY
assert "public static final String HEADER = \"siege-personal-music/1\";" in LIBRARY
assert "public boolean heal(Path musicRoot)" in LIBRARY
assert "public int adoptOrphans(Path musicRoot, long now)" in LIBRARY
assert "URLEncoder.encode" in LIBRARY
assert "if (candidate.startsWith(musicRoot.normalize()))" not in LIBRARY  # lives in the record
assert "playableName" in read("src/main/java/uy/santipdr/siege/client/SiegePersonalTrack.java")

for kind in ("YOUTUBE", "YOUTUBE_MUSIC", "SOUNDCLOUD"):
    assert kind in LINK
assert "new URI(value)" in LINK
assert "public static boolean supported(String raw)" in LINK
assert "public static String linkId(String raw)" in LINK

# 5.65: el binario se resuelve primero en config/siege/tools y despues por PATH.
assert 'cmd.add(SiegeAudioToolchain.command(SiegeAudioToolchain.Tool.YT_DLP));' in IMPORTER
assert '"--extract-audio"' in IMPORTER and '"wav"' in IMPORTER
assert '"ffmpeg:-ac " + TARGET_CHANNELS + " -ar " + TARGET_RATE' in IMPORTER
assert 'SiegeAudioToolchain.command(SiegeAudioToolchain.Tool.FFMPEG),' in IMPORTER
assert '"-y", "-hide_banner", "-loglevel", "error",' in IMPORTER
assert "public static long readWavDurationMs(Path file)" in IMPORTER
assert "IMPORT_TIMEOUT_SECONDS" in IMPORTER
assert "redirectErrorStream(true)" in IMPORTER
assert "waitFor(IMPORT_TIMEOUT_SECONDS, TimeUnit.SECONDS)" in IMPORTER
assert "static void writeSilentWav" in IMPORTER

# 5.64: el PCM propio va por un canal OpenAL del juego. En esta version el
# motor de sonido resuelve el stream por ruta de recurso, asi que una instancia
# propia habria quedado muda; el contrato es que exista un sink real.
assert "public final class SiegePcmSink" in SINK
assert "library.acquireChannel(Library.Pool.STREAMING)" in SINK
assert "target.attachBufferStream(source)" in SINK
assert "public static int fillPcm(byte[] out)" in ENGINE
assert "synchronized (PCM_LOCK)" in ENGINE
assert "public static final AudioFormat FORMAT" in SINK
assert "AudioFormat(SiegePcmMixer.SAMPLE_RATE, 16, SiegePcmMixer.CHANNELS, true, false)" in SINK
assert "public static final int SAMPLE_RATE = 44_100;" in MIXER
assert "public static byte[] toPcm16(float[] input)" in MIXER
assert "public static float[] resample(float[] input, int channels, int fromRate, int toRate)" in MIXER

# The link is stored even without tools, but audio only becomes playable on disk.
assert "SiegePersonalMusic.addLink(\"\", link);" in PERSONAL_SCREEN
assert "SiegePersonalMusic.tools().canImportLinks()" in PERSONAL_SCREEN
assert "OPEN FOLDER" in PERSONAL_SCREEN
assert "SiegePersonalPaths.musicDir()" in PERSONAL_SCREEN

# Performance guards kept from earlier releases.
assert "private static long sceneMs()" in BACKGROUNDS
assert "memoSlot" in BACKGROUNDS and "memoIndex" in BACKGROUNDS

# --------------------------------------------------------------- CI wiring
for required in ("PersonalMusicTest", "MenuAudioEngineTest", "NavigationIdentityTest", "OperationsIndexTest"):
    assert required in WORKFLOW, f"CI lost {required}"
assert "tests/stubs" in WORKFLOW, "The compile-check scaffolding must be built in CI"
# CI runs 5.62, which chains this gate; that chain must stay intact.
assert "python3 tests/test_release_562.py" in WORKFLOW
assert "tests/test_release_563.py" in read("tests/test_release_562.py")

print("SIEGE 5.63 uniform navigation, personal music and single audio engine contracts passed")

# Historical gates after 5.63 are run only when explicitly listed in CI.
# Several later releases retired their original feature surfaces; do not chain
# this current navigation/audio gate through those unrelated legacy contracts.
