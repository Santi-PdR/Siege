"""Static contracts for screen focus, session context and personal audio queue stability."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
def read(name):
    return (CLIENT / (name + ".java")).read_text(encoding="utf-8")

for name in ("SiegeAtlasScreen", "SiegeThreatBoardScreen", "SiegeRaceAtlasScreen", "SiegeKnowledgeScreen"):
    source = read(name)
    assert 'private String query = "";' in source, name
    assert "search.setValue(query);" in source, name
    assert "getFocused() instanceof SiegeButton) return super.keyPressed" in source, name
    assert "setFocused(null);\n        if (action == SiegeListKeys.Action.PREVIOUS" in source, name
progress = read("SiegeProgressionMapScreen")
assert "SiegeListKeys.confirm(keyCode) && getFocused() instanceof SiegeButton" in progress
media = read("SiegeMediaRoomScreen")
assert "setFocused(null);\n                    selectedReference = index;" in media
personal = read("SiegePersonalMusicScreen")
assert "librarySearch.setValue(libraryQuery);" in personal and "libraryQuery = value;" in personal
assert "linkField.setValue(pendingLink);" in personal and "pendingLink = value;" in personal
assert "selectedTrackId = tracks.get(selectedIndex).id();" in personal
assert "selectedTrackId.equals(out.get(i).id())" in personal
assert "selectedTrackId.equals(track.id())" in personal
assert "row >= visibleRows || (mouseY - listY) % ROW_HEIGHT >= ROW_HEIGHT - 2" in personal
assert "mouseY >= y + 34" in personal and "row < queueVisibleRows(entries.size())" in personal
assert "queueSelected = Math.max(0, Math.min(queueSelected, queue.size() - 1))" in personal
assert "getFocused() instanceof SiegeButton" in personal
assert "SiegePersonalMusic.importLink(track.title(), track.link())" in personal
assert "No tracks match the current search and filter." in personal
queue = read("SiegeImportQueue")
assert "if (entry.state() != State.DONE) return false;" in queue
assert "entries.remove(i);" in queue
runtime = read("SiegePersonalMusic")
assert "if (!mutateLibrary(() -> LIBRARY.remove(id))) return false;" in runtime
assert "if (track != null && track.hasLink()) QUEUE.remove(track.link());" in runtime
assert "libraryReadFailed = true;" in runtime
assert "Keep the last in-memory library and never overwrite an unreadable file" in runtime
assert "if (libraryReadFailed) return false;" in runtime
reload_code = runtime.split("public static void reload()", 1)[1].split("/** Cached tool state", 1)[0]
assert "SiegeMenuAudio.anchorSelection()" in reload_code and "onChange(anchor);" in reload_code
assert "Library read failed; check permissions and press REFRESH." in personal
music_test = (ROOT / "tests/PersonalMusicTest.java").read_text(encoding="utf-8")
assert "completed history does not block explicit reimport" in music_test
workflow = (ROOT / ".github/workflows/build.yml").read_text(encoding="utf-8")
assert workflow.index("bash scripts/prepare-music.sh") < workflow.index("python3 scripts/write-sounds-json.py") < workflow.index("python3 tests/test_release_577.py")
print("Interaction stability contracts: focus, preserved searches, identity, hit testing and queue retries covered")
