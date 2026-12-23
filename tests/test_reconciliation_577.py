"""Static checks for conservative ordering; not a substitute for runtime crash tests."""
from pathlib import Path

root = Path(__file__).resolve().parents[1] / 'src/main/java/uy/santipdr/siege/client'
music = (root / 'SiegePersonalMusic.java').read_text()
library = (root / 'SiegePersonalLibrary.java').read_text()
menu = (root / 'SiegeMenuAudio.java').read_text()
conversion = music.split('public static synchronized boolean convertExisting', 1)[1].split('private static Path resolveMusicFile', 1)[0]
assert conversion.index('archived = archiveOriginal(source, root)') < conversion.index('replaceFileReferencesForIds')
assert conversion.index('if (!persist())') < conversion.index('Files.delete(source)')
assert '!saveAttempted && sourceRestored && result.ownsOutput' in conversion
assert 'save uncertain; original and converted file retained' in conversion
assert 'Files.isSameFile(file, archived)' in library and 'retainedArchivedSource = true' in library
assert 'inspected.hasIncompleteDecode()' in music and 'incompleteDecode = true' in library
sanitize = menu.split('public static void sanitizeSelection()', 1)[1].split('private static int pinnedIndex', 1)[0]
assert 'SiegeConfig.selectedTrack >= audible.size()' in sanitize
assert 'uniqueIndex(audible, SiegeConfig.selectedTrackKey)' in sanitize
print('Reconciliation ordering and preservation contracts passed (static checks)')
