"""Stage 5 source-level checks only; no Java, Forge or audio execution."""
from pathlib import Path

CLIENT = Path(__file__).resolve().parents[1] / 'src/main/java/uy/santipdr/siege/client'
def read(name): return (CLIENT / (name + '.java')).read_text(encoding='utf-8')

config = read('SiegeConfig')
assert 'new java.math.BigInteger(revision.trim())' in config
assert 'unrecognised settings revision' in config and 'futureRevision = true;' in config
assert 'recoverableCorrupt = rawRead && !futureRevision;' in config
keys = read('SiegeCopyPasteKeys')
assert 'pendingNativeBindingSave = !SiegeConfig.lastSaveSucceeded;' in keys
assert 'now + 5_000_000_000L' in keys
assert 'nextNativeSaveAttemptNanos = 0L;' in keys
copy = read('SiegeCopyPaste')
export = copy.split('public static synchronized Path exportBackup()', 1)[1].split('private static String lastBackup', 1)[0]
assert 'UUID.randomUUID()' in export and 'StandardOpenOption.CREATE_NEW' in export
track = read('SiegePersonalTrack')
assert 'cached != null && before.fileKey() != null' in track
assert 'if (after.fileKey() != null)' in track and 'else WAV_PROBES.remove(key);' in track
sink = read('SiegePcmSink')
assert 'readinessErrorReported.compareAndSet(false, true)' in sink
assert 'ready == null ? () -> false : ready' in sink
toolchain = read('SiegeAudioToolchain')
assert 'os.startsWith("windows")' in toolchain and 'os.startsWith("darwin")' in toolchain
assert 'arch.contains("64")' not in toolchain
assert 'arch.equals("x86_64")' in toolchain
settings = read('SiegeSettingsScreen')
assert 'Rendimiento las desactiva' not in settings
assert '0% intensity turns them off.' in settings
screen = read('SiegePersonalMusicScreen')
assert 'Folder opening requested.' in screen
print('Stage 5 static checks passed; Java, Forge, OpenAL and the UI were not executed')
