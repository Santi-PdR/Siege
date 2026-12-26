"""Static regression guards from stage 3. These do not execute Java or OpenAL."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
client = root / 'src/main/java/uy/santipdr/siege/client'
def read(name): return (client / (name + '.java')).read_text(encoding='utf-8')
for name in ('SiegeAtlasScreen', 'SiegeKnowledgeScreen', 'SiegeRaceAtlasScreen', 'SiegeThreatBoardScreen'):
    assert 'int chosen = ' in read(name) and 'chosen < ' in read(name), name
variants = read('SiegeRaceVariantsScreen')
assert 'rowsVisible = Math.min(paths.size()' in variants
assert 'if (nextOffset != offset && focusedSlot() >= 0) setFocused(null);' in variants
assert 'if (slot >= 0 && offset + slot < paths.size())' in variants
assert 'SiegeListKeys.apply(current, paths.size() - 1, action, buttons.size())' in variants
scenes = read('SiegeSceneScreen')
assert 'if (tile.scene != nextScene && getFocused() == tile) setFocused(null);' in scenes
copy = read('SiegeCopyPasteScreen')
turn = copy.split('private void turnPage(int delta)', 1)[1].split('boolean captureKey', 1)[0]
assert 'stopCapture();' in turn
assert 'keyCode == GLFW.GLFW_KEY_TAB && !fields.isEmpty()' not in copy
keys = read('SiegeCopyPasteKeys')
assert 'if (!SiegeConfig.lastSaveSucceeded)' in keys and 'SiegeConfig.copyPasteOpenKey = previous;' in keys
settings = read('SiegeSettingsScreen')
assert 'next.setNotice(' in settings and 'System.currentTimeMillis() < noticeUntil' in settings
assert 'if (!widget.visible && getFocused() == widget) setFocused(null);' in settings
diagnostics = read('SiegeDiagnosticsScreen')
assert 'if (getFocused() != null) return super.keyPressed(keyCode, scanCode, modifiers);' in diagnostics
assert 'selectedIndex = SiegeListKeys.apply(selectedIndex, total - 1, action, visibleRows);' in diagnostics
personal = read('SiegePersonalMusicScreen')
assert 'selectedIndex < listOffset || selectedIndex >= listOffset + visibleRows' in personal
assert 'reconcileQueueSelection(queue);' in personal and 'queueSelectedJobId.equals(queue.get(i).jobId())' in personal
assert 'queueSelected >= 0 && queueSelected < queue.size()' in personal
importer = read('SiegeAudioImporter')
assert importer.count('requireSafeBase(base);') == 2
assert "base.indexOf('/') >= 0" in importer
sink = read('SiegePcmSink')
assert 'target.destroy()' not in sink and 'handle.execute(Channel::stop)' in sink
assert 'session.playing = channel.playing();' in sink
assert 'personal audio output unavailable' in read('SiegeMenuAudio')
print('Stage 3 static guards passed; no Java, OpenAL or Minecraft execution')
