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
    # El recorte vertical vive en la hoja comun, no en cada pantalla.
    assert '.render(g, font,' in source and 'y + font.lineHeight <= bottom + 1' in read('SiegeSheet'), name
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
assert 'else retireRetainedOutput(result.fileName());' in read('SiegePersonalMusic')
assert 'library save uncertain; downloaded file retained' in read('SiegePersonalMusic')
assert 'library changed externally; reload required' in read('SiegePersonalMusic')
assert 'library disappeared externally; reload required' in read('SiegePersonalMusic')
assert 'Double.parseDouble(number)' in read('SiegeAudioImporter')
assert 'detailH < 90' in read('SiegeProgressionMapScreen')
assert read('SiegeProgressionMapScreen').count('button.setSelected(selected != null && selected.id().equals(node.id()));') == 2
# Los pasos bajan en columna: ni pasan a la ficha contigua ni se salen por abajo.
assert 'int w = mapW - 8;' in read('SiegeProgressionMapScreen')
assert 'Math.min(46, (detailH - 8) / count)' in read('SiegeProgressionMapScreen')
assert 'track == null || !track.id().equals(entry.identity())' in read('SiegeMenuAudio')
assert 'invalidatePersonalProjection();' in read('SiegeMenuAudio')
assert 'before.size() != after.size()' in read('SiegePersonalTrack')
assert 'Seeking exactly to EOF must not silently restart' in read('SiegePcmStream')
assert 'return sinkActive && pcmFixedGain > 0 && SiegePcmSink.playing();' in read('SiegeMenuAudio')
assert 'if (session.cancelled) { channel.stop(); return; }' in read('SiegePcmSink')
engine = read('SiegeMenuAudio')
assert 'if (!sinkActive || !clockAnchored) return 0L;' in engine
assert 'unable to open personal track' in engine
assert 'if (sectorOffset < sectorBytes.length) return;' in engine
assert 'now - lastPumpNanos' not in engine
assert 'int requested = Math.min(size, limit);' in engine
assert 'Minecraft schedules updateStream' in read('SiegePcmSink')
assert 'manager.tick(false)' not in read('SiegePcmSink')
assert 'SoundManager.class, manager, "f_120349_"' in read('SiegeCopyPasteSetup')
assert 'SoundEngine.class, engine, "f_120224_"' in read('SiegeCopyPasteSetup')
assert 'event.enqueueWork(SiegeCopyPasteSetup::ensureAudioAttached)' in read('SiegeCopyPasteSetup')
assert 'String retryKey = activeEntryKey;' in engine
assert 'int retry = uniqueIndex(candidates, retryKey);' in engine
assert 'int resume = uniqueIndex(audible, silencedEntryKey);' in engine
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
    assert 'detailOffset = sheet.set(font, ' in read(name) and 'clampScroll(offset, maxOffset(font, top, bottom))' in read('SiegeSheet'), name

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

# El remuestreo conserva la fase entre tramos y nace de nuevo con cada flujo.
engine = read('SiegeMenuAudio')
assert 'pcmResampler.process(stereo)' in engine and 'SiegePcmMixer.resample(stereo' not in engine
assert engine.index('pcmResampler = null;') < engine.index('activeSource.openStream(frameOffset)')
# Una conversion guardada a medias no deja su WAV listo para inscribirse solo.
assert 'LIBRARY.retireFile(result.fileName());' in read('SiegePersonalMusic')
# La indicacion de un campo cabe en el campo y no desaparece al enfocarlo.
assert 'SiegeTextFit.examples(font, guide.getString()' in read('SiegeField')
