"""Static integration and resource checks; Java behavior is not executed here."""
from pathlib import Path
import json
import struct

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / 'src/main/java/uy/santipdr/siege/client'
def read(name):
    return (CLIENT / (name + '.java')).read_text(encoding='utf-8')

for name in ('SiegeAtlasScreen', 'SiegeThreatBoardScreen', 'SiegeRaceAtlasScreen', 'SiegeKnowledgeScreen'):
    source = read(name)
    assert 'SiegeUiLayout.compactListRows' in source, name
    assert 'detailY = bodyTop + compactRows *' in source, name
    assert 'if (yy >= maxY) return;' in source or 'if (yy < maxY)' in source, name
for name, rows in (('SiegeKnowledgeScreen', 'entryButtons'), ('SiegeThreatBoardScreen', 'rows')):
    source = read(name)
    assert f'SiegeListKeys.apply(current, ' in source and f'SiegeListKeys.reveal(listOffset, target, {rows}.size())' in source
assert 'case KNOWLEDGE -> minecraft.setScreen(new SiegeKnowledgeScreen(this))' in read('SiegeTitleScreen')
assert 'if (!SiegeCopyPasteLibrary.safelyDecodable(content))' in read('SiegeCopyPaste')
assert 'CopyPaste file changed externally; reload required' in read('SiegeCopyPaste')
assert 'CopyPaste file disappeared externally; reload required' in read('SiegeCopyPaste')
assert 'int next = SiegeListKeys.apply(current, entries.size() - 1, action, layout.capacity());' in read('SiegeGuideScreen')
assert 'page = next / layout.capacity();' in read('SiegeGuideScreen')
assert 'current != entry || current.state() != State.RUNNING' in read('SiegeImportQueue')
assert 'exit != 0 && !copiedOriginal' in read('SiegeAudioImporter')
assert 'if (commit == CommitResult.REMOVED) discardImportedFile(result);' in read('SiegePersonalMusic')
assert 'library save uncertain; downloaded file retained' in read('SiegePersonalMusic')
assert 'library changed externally; reload required' in read('SiegePersonalMusic')
assert 'library disappeared externally; reload required' in read('SiegePersonalMusic')
assert 'Double.parseDouble(number)' in read('SiegeAudioImporter')
assert 'detailH < 90' in read('SiegeProgressionMapScreen')
assert read('SiegeProgressionMapScreen').count('button.setSelected(selected != null && selected.id().equals(node.id()));') == 2
assert 'Math.max(1, Math.min(190, (mapW - gap * Math.max(0, count - 1)) / count))' in read('SiegeProgressionMapScreen')
assert 'track == null || !track.id().equals(entry.identity())' in read('SiegeMenuAudio')
assert 'invalidatePersonalProjection();' in read('SiegeMenuAudio')
assert 'before.size() != after.size()' in read('SiegePersonalTrack')
assert 'Seeking exactly to EOF must not silently restart' in read('SiegePcmStream')
assert 'return sinkActive && SiegePcmSink.playing() && producing' in read('SiegeMenuAudio')
assert 'if (!started) { stop(); return false; }' in read('SiegePcmSink')
engine = read('SiegeMenuAudio')
assert 'if (!sinkActive || !clockAnchored) return 0L;' in engine
assert 'unable to open personal track' in engine
assert 'if (sectorOffset < sectorBytes.length) return;' in engine
assert 'now - lastPumpNanos' not in engine
assert 'int requested = Math.min(size, limit);' in engine
assert 'dispatcher to Minecraft' in read('SiegePcmSink')
assert 'manager.tick(false)' not in read('SiegePcmSink')
assert 'SoundManager.class, manager, "f_120349_"' in read('SiegeCopyPasteSetup')
assert 'SoundEngine.class, engine, "f_120220_"' in read('SiegeCopyPasteSetup')
assert 'event.enqueueWork(SiegeCopyPasteSetup::attachAudioLibrary)' in read('SiegeCopyPasteSetup')
assert 'String retryKey = activeEntryKey;' in engine
assert 'int retry = uniqueIndex(candidates, retryKey);' in engine
assert 'int resume = uniqueIndex(audibleEntries(), silencedEntryKey);' in engine
assert 'int current = uniqueIndex(audibleEntries(), activeEntryKey);' in engine
assert 'No hay una pista actual para fijar.' in read('SiegeMediaRoomScreen')
assert 'PISTA SELECCIONADA · ' in read('SiegeMediaRoomScreen')
assert 'if (!recovering) health.begin(playStartedAt);' in engine
assert 'playEntry(candidates.get(retry), true, true)' in engine
settings = read('SiegeSettingsScreen')
assert 'SiegeConfig.musicSource == SiegeConfig.MusicSource.PERSONAL_ONLY' in settings
assert 'old row must never select a new song' in settings
assert 'SiegeConfig.uiVolume <= 0' in read('SiegeUiSounds')
for name in ('SiegeAtlasScreen', 'SiegeThreatBoardScreen', 'SiegeKnowledgeScreen', 'SiegeRaceAtlasScreen'):
    assert 'contains(getFocused())) setFocused(null)' in read(name), name
for name in ('SiegeThreatBoardScreen', 'SiegeRaceAtlasScreen'):
    assert 'clampScroll(detailOffset, lines.size() - visibleLines)' in read(name), name

assets = ROOT / 'src/main/resources/assets/siege'
for lang in (assets / 'lang').glob('*.json'):
    assert isinstance(json.loads(lang.read_text(encoding='utf-8')), dict), lang
sounds = json.loads((assets / 'sounds.json').read_text(encoding='utf-8'))
for name in ('hover', 'click', 'back', 'track'):
    path = assets / 'sounds/ui' / (name + '.ogg')
    assert sounds['ui.' + name]['sounds'][0]['name'] == 'siege:ui/' + name
    assert path.read_bytes().startswith(b'OggS'), path
for name in ('third_justice_field.png', 'third_justice_tooltip.png'):
    path = assets / 'textures/gui/guide' / name
    data = path.read_bytes()[:24]
    assert data.startswith(b'\x89PNG\r\n\x1a\n') and all(struct.unpack('>II', data[16:24])), path
print('Session static integration and resource checks passed; Java runtime not exercised')
