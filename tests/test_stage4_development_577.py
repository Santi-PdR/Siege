"""Stage 4 static integration guards; these do not run Java, Minecraft or OpenAL."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / 'src/main/java/uy/santipdr/siege/client'
def read(name): return (CLIENT / (name + '.java')).read_text(encoding='utf-8')

sink = read('SiegePcmSink')
assert 'owner.createHandle(Library.Pool.STREAMING)' in sink
assert 'handle.execute(channel ->' in sink and 'handle.execute(Channel::stop)' in sink
assert 'session.cancelled' in sink and 'session.observedAt' in sink
assert 'acquireChannel(' not in sink and 'releaseChannel(' not in sink
assert 'updateStream' in sink and 'target.destroy()' not in sink
assert '.join(' not in sink and '.get(' not in sink
setup = read('SiegeCopyPasteSetup')
assert '"f_120224_"' in setup and '"f_120219_"' in setup
engine = read('SiegeMenuAudio')
assert 'nextSector(size, generation)' in engine and 'generation != pcmGeneration' in engine
assert 'synchronized (PCM_LOCK)' in engine and '++pcmGeneration' in engine
assert 'private static volatile int pcmFixedGain' in engine
transition = engine.split('private static void enableAndTransition()', 1)[1].split('private static void requestNext', 1)[0]
assert 'restartSelection()' not in transition and 'startNext(true)' in transition
assert 'next = uniqueIndex(audible, requestedNextKey);' in engine
assert 'List<String> queue = new ArrayList<>()' in engine
assert 'previewPersonalById(String trackId)' in engine and 'currentPersonal(String id)' in engine
music = read('SiegePersonalMusic')
assert 'track removed before download completed; downloaded file retained' in music
assert 'LIBRARY.indexOfLink(track.link()) == -1' in music
assert 'Sin guardar: pulsa VOLVER otra vez para salir' in read('SiegeCopyPasteScreen')
assert 'boolean shuffleChosen = "".equals(SiegeConfig.selectedTrackKey)' in read('SiegeSettingsScreen')
queue = read('SiegeImportQueue')
assert 'String jobId' in queue and 'current.jobId()' in queue
assert 'removeSelected(Entry selected)' in queue and 'retrySelected(Entry selected' in queue
screen = read('SiegePersonalMusicScreen')
assert 'queueSelectedJobId.equals(queue.get(i).jobId())' in screen
assert 'queue().removeSelected(entry)' in screen and 'queue().retrySelected(entry' in screen
assert 'List<SiegeMenuAudio.Entry> audible = SiegeMenuAudio.audibleEntries();' in screen
assert 'entry.personal() && track.id().equals(entry.identity())' in screen
assert 'Preview requested:' in screen and 'boolean playingPreview' in screen
config = read('SiegeConfig')
assert 'persistedExists' in config and 'persistedBytes' in config
assert config.count('requireUnchanged();') >= 3
assert 'newer settings revision' in config and 'p.remove("selectedTrackKey")' in config
assert 'Files.createLink(FILE, temporary)' in config
for cls, target in [('SiegeCopyPaste', 'target'), ('SiegePersonalMusic', 'file')]:
    source = read(cls)
    assert f'Files.createLink({target}, temporary)' in source
    assert 'Recheck after' in source
scene = read('SiegeSceneScreen')
assert 'private void showNotice(Component value)' in scene
assert 'if (!SiegeConfig.lastSaveSucceeded)' in scene
assert 'SiegeCopyPasteKeys.applySavedBinding();' in read('SiegeSettingsScreen')
brief = read('SiegeBriefingScreen')
assert 'if (cards.contains(getFocused())) setFocused(null);' in brief
routes = read('Siege250MenuEvents')
assert 'case "SiegeGuideScreen" -> SiegeOperationsIndex.Route.ARMORY' in routes
assert 'case "SiegeAtlasScreen", "SiegeKnowledgeFileScreen"' not in routes
keys = read('SiegeListKeys')
assert 'GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_ALT | GLFW.GLFW_MOD_SUPER' in keys
for screen in ('SiegeBriefingScreen', 'SiegeGuideScreen', 'SiegeAtlasScreen', 'SiegePersonalMusicScreen', 'IntelScreenV3'):
    assert 'SiegeListKeys.action(keyCode, modifiers)' in read(screen)
print('Stage 4 static guards passed; no Java, Minecraft or OpenAL executed')
