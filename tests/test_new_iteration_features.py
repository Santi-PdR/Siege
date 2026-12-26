"""New 5.77 iteration contracts: home access, library controls and actionable media references."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
MENU = (CLIENT / "SiegeMainMenu.java").read_text(encoding="utf-8")
TITLE = (CLIENT / "SiegeTitleScreen.java").read_text(encoding="utf-8")
LIBRARY = (CLIENT / "SiegePersonalLibrary.java").read_text(encoding="utf-8")
PERSONAL = (CLIENT / "SiegePersonalMusic.java").read_text(encoding="utf-8")
QUEUE = (CLIENT / "SiegeImportQueue.java").read_text(encoding="utf-8")
MUSIC_SCREEN = (CLIENT / "SiegePersonalMusicScreen.java").read_text(encoding="utf-8")
MEDIA_SCREEN = (CLIENT / "SiegeMediaRoomScreen.java").read_text(encoding="utf-8")
MEDIA_DATA = (CLIENT / "SiegeMediaReferenceData.java").read_text(encoding="utf-8")
NAV_TEST = (ROOT / "tests/NavigationIdentityTest.java").read_text(encoding="utf-8")
MUSIC_TEST = (ROOT / "tests/PersonalMusicTest.java").read_text(encoding="utf-8")
MEDIA_TEST = (ROOT / "tests/MediaReferenceRegressionTest.java").read_text(encoding="utf-8")
IMPORTER = (CLIENT / "SiegeAudioImporter.java").read_text(encoding="utf-8")
DIAGNOSTICS = (CLIENT / "SiegeDiagnosticReport.java").read_text(encoding="utf-8")
TOOLCHAIN = (CLIENT / "SiegeAudioToolchain.java").read_text(encoding="utf-8")

# Direct home entry to Media Room is paired with Library, preserving the six-row layout.
assert "MEDIA" in MENU and "Action.MEDIA" in MENU
assert "case MEDIA -> minecraft.setScreen(new SiegeMediaRoomScreen(this));" in TITLE
assert "Media Room should be reachable directly from home" in NAV_TEST
assert "rowCount() == 5 && SiegeMainMenu.rows().get(1).paired()" in NAV_TEST

# The personal list is now a usable projection over durable library entries:
# text search, readiness filter, four sort orders and persisted manual movement.
for marker in ("visibleTracks()", "librarySearch", "LibraryFilter.READY", "LibraryFilter.NEEDS_ATTENTION",
               "case TITLE ->", "case RECENT ->", "case STATUS ->", "GLFW_MOD_ALT",
               "SiegePersonalMusic.move(selected.id(), direction)"):
    assert marker in MUSIC_SCREEN, f"Missing personal-library control: {marker}"
assert "public synchronized boolean move(String id, int direction)" in LIBRARY
assert "return mutateLibrary(() -> LIBRARY.move(id, direction));" in PERSONAL
assert "private static boolean mutateLibrary" in PERSONAL
assert "SiegeMenuAudio.anchorSelection()" in PERSONAL and "onChange(anchor)" in PERSONAL
assert "if (!persist()) {" in PERSONAL and "LIBRARY.decode(before);" in PERSONAL
assert "public static boolean clearLibrary()" in PERSONAL
assert "track removed before download completed" in PERSONAL
assert "private static CommitResult commitImportedFile" in PERSONAL
assert "SiegePersonalMusic.clearLibrary()" in MUSIC_SCREEN
assert "could not be saved; check permissions" in MUSIC_SCREEN
assert "Files.deleteIfExists(temporary);" in PERSONAL
assert "manual playlist order survives persistence round-trip" in MUSIC_TEST
AUDIO_ENGINE = (CLIENT / "SiegeMenuAudio.java").read_text(encoding="utf-8")
assert "public record SelectionAnchor" in AUDIO_ENGINE
assert "public static synchronized SelectionAnchor anchorSelection()" in AUDIO_ENGINE
assert "public static synchronized void remapSelection(SelectionAnchor anchor)" in AUDIO_ENGINE
assert "track.id()));" in AUDIO_ENGINE
assert '"track:" + SiegeMusic.bundledIdentity(i)' in AUDIO_ENGINE
assert "public static String bundledIdentity(int index)" in (CLIENT / "SiegeMusic.java").read_text(encoding="utf-8")
assert "pinned personal track follows its identity after reorder" in (ROOT / "tests/MenuAudioEngineTest.java").read_text(encoding="utf-8")
confirm_clear = MUSIC_SCREEN.split("private void confirmClear()", 1)[1].split("private void removeEntry", 1)[0]
assert "SiegePersonalMusic.clearLibrary()" in confirm_clear
remove_action = MUSIC_SCREEN.split("private void removeEntry(", 1)[1].split("private void previewEntry", 1)[0]
assert "if (!SiegePersonalMusic.remove(track.id()))" in remove_action
assert "the track remains in the list" in remove_action
assert "SiegePersonalMusic.reload()" not in confirm_clear, "Reloading disk after clearing would restore the old playlist"
assert "QUEUE.clearWaiting();" in PERSONAL and "PENDING_CONVERSIONS.clear();" in PERSONAL
assert "public synchronized int clearWaiting()" in QUEUE
assert "entries.removeIf(entry -> entry.state() != State.RUNNING);" in QUEUE
assert "existing.state(SiegePersonalPaths.musicDir()) != SiegePersonalTrack.State.MISSING_FILE" in PERSONAL
worker = PERSONAL.split("private static synchronized void pumpQueue()", 1)[1].split("private enum CommitResult", 1)[0]
assert "commitImportedFile" in worker and "LIBRARY.addLink" not in worker
assert "track removed before download completed" in worker and "retireRetainedOutput" in worker

# Media references now have practical actions and useful scope filters, not just static descriptions.
for marker in ("useFilter == null || track.use() == useFilter", "visualScope == VisualScope.ROTATION",
               "isAudibleReference(track)", "playReference(matches.get(selectedReference))",
               "activateMood(matches.get(selectedReference))", "pinVisual(matches.get(selectedReference))",
               "activateSelectedReference();", "sceneIdForMood", "sceneIdForVisual"):
    assert marker in MEDIA_SCREEN, f"Missing actionable Media Room behavior: {marker}"
assert "public static String sceneIdForMood(String moodId)" in MEDIA_DATA
assert "public static String sceneIdForVisual(Visual visual)" in MEDIA_DATA
assert "Mood activation maps only known tactical scenes" in MEDIA_TEST
assert "Uninstalled concepts cannot accidentally pin a scene" in MEDIA_TEST

# A failed UI log callback must not stop draining the child process pipe; interrupted
# imports must kill and reap the downloader before their temporary directory is removed.
assert "catch (RuntimeException callbackFailure) { SiegeFaults.record(\"MUS\", callbackFailure); }" in IMPORTER
assert "destroyAndWait(process);" in IMPORTER and "while (process.isAlive())" in IMPORTER
assert "process.descendants().toList()" in IMPORTER and "child.destroyForcibly()" in IMPORTER
assert "siege-audio-tool-probe" in PERSONAL and "toolsChecking" in PERSONAL
assert "SiegeAudioImporter.detect()" in PERSONAL[PERSONAL.index("Thread probe = new Thread"):PERSONAL.index("}, \"siege-audio-tool-probe\")")]
assert "COMPROBANDO" in MUSIC_SCREEN and "CHECKING" in MUSIC_SCREEN
assert "SiegePersonalMusic.toolsChecking()" in DIAGNOSTICS and "CHECKING TOOLS" in DIAGNOSTICS
assert '+ "/" + toolState' in DIAGNOSTICS
assert "could not start installer" in TOOLCHAIN and "could not initialize downloader" in TOOLCHAIN
assert "catch (RuntimeException callbackFailure) { SiegeFaults.record(\"MUS\", callbackFailure); }" in TOOLCHAIN
assert "Files.deleteIfExists(rawTemp);" in TOOLCHAIN and "Files.deleteIfExists(installTemp);" in TOOLCHAIN

# Existing session constraints remain untouched.
assert "SiegeCommandPalette" not in MENU + TITLE
assert len(list((ROOT / "src/main/resources/assets/siege/textures/gui/guide").glob("third_justice*.png"))) == 2
print("SIEGE 5.77 new iteration: direct Media Room access, sorted/searchable library, persistent reorder and actionable media references passed")
