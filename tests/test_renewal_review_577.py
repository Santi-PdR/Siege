"""Source-level guards for this renewal pass; not a GUI or Java runtime test."""
from pathlib import Path

root = Path(__file__).resolve().parents[1] / 'src/main/java/uy/santipdr/siege/client'
def source(name): return (root / (name + '.java')).read_text(encoding='utf-8')

music = source('SiegePersonalMusic')
pump = music.split('private static synchronized void pumpConversions()', 1)[1].split('public static void clearFinishedJob()', 1)[0]
assert 'while (!PENDING_CONVERSIONS.isEmpty())' in pump
assert 'pumpConversions();' not in pump
assert 'QUEUE.hasWork' in pump and 'pumpQueue();' in pump
copy = source('SiegeCopyPasteScreen')
assert 'Math.min(page, pageCount - 1)' in copy
assert 'firstEmpty >= first && firstEmpty < last ? firstEmpty - first : 0' in copy
assert 'if (backup == null) SiegeUiSounds.warning();' in copy
chrome = source('SiegeScreenChrome')
assert 'int rightStart = x + usable - font.width(clipped);' in chrome
assert 'actionWidth + 8' in chrome
for screen in ('SiegeAtlasScreen', 'SiegeKnowledgeScreen', 'SiegeThreatBoardScreen'):
    text = source(screen)
    assert 'Math.max(0, detailW - 16)' in text
assert 'ÍNDICE DE CONSULTA' in source('SiegeAtlasScreen')
assert 'capacidades conocidas' in source('SiegeThreatBoardScreen')
print('Renewal source guards passed; no Java, Minecraft or visual tests executed')
