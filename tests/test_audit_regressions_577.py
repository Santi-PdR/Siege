"""Static guards for cumulative regressions; these do not run Java or the game."""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
def read(name):
    return (CLIENT / (name + ".java")).read_text(encoding="utf-8")

link = read("SiegeMusicLink")
assert 'if (seen) return "";' in link
assert 'video.matches("[A-Za-z0-9_-]+")' in link
assert 'extra.append(pair)' in link and 'uri.getRawFragment()' in link
assert '"t".equals(key)' in link and '"si".equals(key)' in link
assert 'hashCode()' not in link
music = read("SiegePersonalMusic")
assert 'LIBRARY.heal(root)' not in music
assert 'if (removed) QUEUE.discardRunning(entry);' in music
assert 'sourceIds.equals(currentIds)' in music
assert 'sourceStamp.lastModifiedTime().equals(currentStamp.lastModifiedTime())' in music
assert 'sameFileStamp(source, sourceStamp)' in music and 'sameMusicFile(source, archived)' in music
assert 'archive.toRealPath().startsWith(root.toRealPath())' in music
assert 'library file is inaccessible' in music
assert 'folderRefreshFailed = true;' in music
assert 'SiegePersonalMusic.folderRefreshFailed()' in read('SiegePersonalMusicScreen')
config = read("SiegeConfig")
engine = read("SiegeMenuAudio")
track = read("SiegePersonalTrack")
library = read("SiegePersonalLibrary")
importer = read("SiegeAudioImporter")
assert 'p.setProperty("selectedTrackKey", selectedTrackKey)' in config
assert 'selectedTrackKey == null ? legacySelectedTrack : -1' in config
assert 'uniqueIndex(audible, SiegeConfig.selectedTrackKey)' in engine
assert 'Legacy selection has no identity' in engine and 'Duplicate music identity' in engine
assert 'boolean legacyFileName' in track and 'ambiguousLegacyFile' in track
assert 'Files.isSameFile(match, safe)' in track
assert 'track.legacyFileName() ? "legacy" : "exact"' in library
assert 'Files.createLink(target, output)' in importer and 'Files.copy(output, target)' in importer
assert 'Files.move(output, target, StandardCopyOption.REPLACE_EXISTING)' not in importer
assert 'loadGeneration != operationGeneration' in music
for source in (config, music, read("SiegeCopyPaste")):
    assert 'channel.force(true)' in source
    # Reemplazar un archivo existente exige movimiento atomico, sin segunda via.
    replacing = [move for move in re.findall(r'Files\.move\([^;]*;', source) if 'REPLACE_EXISTING' in move]
    assert replacing and all('ATOMIC_MOVE' in move for move in replacing)
queue = read("SiegeImportQueue")
assert 'entries.get(index) == entry && entry.state() == State.RUNNING' in queue
intel = read("IntelScreenV3")
assert intel.count('if (getFocused() == button) setFocused(null);') >= 2
progress = read("SiegeProgressionMapScreen")
assert 'mouseX >= actionX && mouseX < actionX + actionW' in progress
assert 'mouseY >= actionY && mouseY < actionY + 16' in progress
assert 'compactColumns = tight ? 2 : 1;' in progress
assert 'compactStep = tight ? 19 : 24;' in progress
# For the 5-node track at the 320×240 compact layout, the last action fits.
panel_y, panel_h, body_top = 31, 192, 102
rows = (5 + 2 - 1) // 2
detail_y = body_top + rows * 19 + 4
detail_h = max(55, panel_y + panel_h - detail_y - 10)
assert detail_y + detail_h <= panel_y + panel_h
assert detail_y + detail_h - 21 + 16 <= 240
workflow = (ROOT / '.github/workflows/build.yml').read_text(encoding='utf-8')
assert 'test ! -e src/main/java/uy/santipdr/siege/client/SiegeNavigationCleanupEvents.java' in workflow
assert 'grep -q \'class SiegeNavigationCleanupEvents\'' not in workflow
assert workflow.index('bash scripts/prepare-music.sh') < workflow.index('python3 scripts/write-sounds-json.py') < workflow.index('python3 tests/test_release_577.py')
assert '"aan".hashCode() == "ac0".hashCode()' in (ROOT / 'tests/PersonalMusicTest.java').read_text(encoding='utf-8')
print('Static cumulative audit contracts passed; Java/game execution still required')
