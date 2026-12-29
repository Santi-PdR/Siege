"""Integration contracts for persistence, shared navigation, and reading bounds."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
def source(name):
    return (CLIENT / (name + ".java")).read_text(encoding="utf-8")

music = source("SiegePersonalMusic")
commit = music.split("private static CommitResult commitImportedFile", 1)[1].split("private static void retireRetainedOutput", 1)[0]
assert "String before = LIBRARY.encode();" in commit and "LIBRARY.decode(before);" in commit
assert "LIBRARY.attachFile(id, previous.fileName()" not in commit
conversion = music.split("public static synchronized boolean convertExisting", 1)[1].split("private static Path resolveMusicFile", 1)[0]
assert "String before = LIBRARY.encode();" in conversion and "LIBRARY.decode(before);" in conversion
assert "boolean sourceRestored = sameFileStamp(source, sourceStamp);" in conversion
assert "original and converted file retained; inspect originals/" in conversion
assert "if (!saveAttempted && sourceRestored && result.ownsOutput(root.resolve(result.fileName())))" in conversion and "Files.deleteIfExists(root.resolve(result.fileName()))" in conversion
assert "boolean adopted = LIBRARY.adoptOrphans" in music and "LIBRARY.heal(root)" not in music
assert "if (adopted && !persist()) {" in music and "folderRefreshFailed = true;" in music
assert "file.toRealPath().startsWith(root.toRealPath())" in music
assert "!= SiegePersonalTrack.State.MISSING_FILE) continue;" in music
library = source("SiegePersonalLibrary")
assert "!java.nio.file.Files.isRegularFile(file) || !file.toRealPath().startsWith(realRoot)" in library
assert "indexOfLink(String link)" in library and 'newId("link:")' in library
assert "LIBRARY.indexOfLink(entry.link())" in music and "commitImportedFile(trackId," in music
assert "LIBRARY.indexOf(id)" in commit
screen = source("SiegePersonalMusicScreen")
assert "failures != layoutHasFailures || conversions != layoutHasConversions" in screen
assert "setFocused(searchFocused ? librarySearch : linkFocused ? linkField : null);" in screen
assert "SiegePersonalMusic.library().indexOfLink(link) < 0" in screen
chrome = source("SiegeScreenChrome")
assert "if (progress >= 1.0F) return;" in chrome
assert "SiegeConfig.reduceFlashes" in chrome
knowledge = source("SiegeKnowledgeFileScreen")
read_sheet = source("SiegeSheet")
assert "private int visibleBodyLines()" in knowledge
assert "composeArticle()" in knowledge and "SiegeSheet.heading(" in knowledge
assert "Math.floorDiv(bottom - top - font.lineHeight, font.lineHeight + LEADING)" in read_sheet and "LEADING = 2;" in read_sheet
assert 'entry.body(spanish()).split("\\\\n\\\\n", -1)' in knowledge
assert "if (paragraph.isBlank())" in read_sheet and "next.add(new Line(blank, false));" in read_sheet
# Bounds must match the renderer's padded start, bottom, line height and stride.
for height in range(60, 501):
    line_height, step = 9, 11
    predicted = max(1, 1 + (height - 15 - line_height) // step)
    actual = sum(1 for y in range(7, height - 8, step) if y + line_height <= height - 8)
    assert predicted == max(1, actual), (height, predicted, actual)
copy = source("SiegeCopyPaste")
assert "if (loadFailed) { lastSaveSucceeded = false; return false; }" in copy
# Un archivo ilegible no se pisa ni se borra: se aparta con otro nombre y la
# libreta vuelve a poder guardar (antes quedaba bloqueada para siempre).
assert ".ilegible-" in copy and "Files.move(own, target)" in copy, "el archivo ilegible debe apartarse"
set_aside = copy.split("private static void setAside")[1].split("\n    }\n")[0]
assert "Files.delete" not in set_aside, "apartar no puede borrar la libreta del jugador"
assert "LIBRARY = previous;" in copy and "dirty = previousDirty;" in copy
copy_screen = source("SiegeCopyPasteScreen")
assert copy_screen.count("SiegeCopyPaste.markDirty();") >= 3
assert 'label("ERROR DE ARCHIVO", "FILE ERROR")' in copy_screen
config = source("SiegeConfig")
assert "lastSaved = null;" in config and "!Files.isRegularFile(FILE) && !Files.notExists(FILE)" in config
print("Integration quality: rollback, file containment, focus, shared navigation and reading bounds covered")
