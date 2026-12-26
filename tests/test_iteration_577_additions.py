"""Source-level contracts for integrated SIEGE 5.77 iteration additions."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
SCENE = (CLIENT / "SiegeSceneScreen.java").read_text(encoding="utf-8")
CONFIG = (CLIENT / "SiegeConfig.java").read_text(encoding="utf-8")
QUEUE = (CLIENT / "SiegeImportQueue.java").read_text(encoding="utf-8")
MUSIC = (CLIENT / "SiegePersonalMusicScreen.java").read_text(encoding="utf-8")
MEDIA = (CLIENT / "SiegeMediaRoomScreen.java").read_text(encoding="utf-8")
TITLE = (CLIENT / "SiegeTitleScreen.java").read_text(encoding="utf-8")

# Resume only dispatches to a genuine route already recorded during this session.
assert "SiegeRouteHistory.latest()" in TITLE
assert "case RESUME -> resumeRecentRoute()" in TITLE

# Scene favorites are stored by catalog identity, persisted, and reversible on save failure.
for marker in ("sceneFavorites", 'p.getProperty("sceneFavorites", "")',
               'p.setProperty("sceneFavorites"', "toggleSceneFavorite", "lastSaveSucceeded"):
    assert marker in CONFIG, marker
assert "favoritesOnly" in SCENE and "toggleFavoritesFilter()" in SCENE
assert "renderContrastScene(g, rightX" in SCENE and "selectRandomScene()" in SCENE

# Queue operations preserve the active-worker invariant and expose per-item controls.
assert "public synchronized boolean remove(String link)" in QUEUE
assert "entries.get(index).state() == State.RUNNING" in QUEUE
assert "queueOpen" in MUSIC and "queueOffset" in MUSIC
assert "queue().removeSelected(entry)" in MUSIC
assert "queue().retrySelected(entry" in MUSIC
assert "GLFW_KEY_PAGE_DOWN" in MUSIC and "queue.get(queueSelected).link()" in MUSIC

# Media reference copying uses catalog-owned text and never constructs external data.
assert "copySelectedReference()" in MEDIA
assert "currentReferenceDetails()" in MEDIA
assert "setClipboard(clipboard)" in MEDIA
