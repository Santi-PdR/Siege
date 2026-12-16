"""Persistent, local bookmarks and the guide's saved-entry filter."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
config = (CLIENT / "SiegeConfig.java").read_text(encoding="utf-8")
guide = (CLIENT / "SiegeGuideScreen.java").read_text(encoding="utf-8")

# IDs round-trip through the existing atomic settings file, are validated, and
# survive preference resets because they are player data rather than a setting.
assert 'p.getProperty("guideBookmarks", "")' in config
assert 'p.setProperty("guideBookmarks"' in config
assert 'stored.split("\\\\|")' in config
assert "id.length() <= 160" in config and "guideBookmarks.size() >= 512" in config
assert "toggleGuideBookmark" in config and "if (lastSaveSucceeded) return true;" in config
assert "Set.copyOf(guideBookmarks)" in config
assert "guideBookmarks.clear()" not in config[config.index("public static void resetDefaults()"):]

# Players can star the selected article, toggle the saved-only view, and see
# which entries are saved directly in the index.
for marker in (
    "favoritesOnlyButton", "bookmarkEntryButton", "Component.literal(\"★\")",
    "toggleBookmark()", "SiegeConfig.toggleGuideBookmark(id)", "entryRowTitle(item)",
    "private List<SiegeGuideData.Entry> allGuideEntries()", "if (favoritesOnly) {",
    'item.id().startsWith("archive:")', "item.category().title(spanish())",
    "for (SiegeGuideData.Category value : categories())",
    "for (SiegeArchiveData.Category value : SiegeArchiveData.Category.values())",
    'new SiegeGuideData.Entry("archive:" + item.id()',
    "merged.removeIf(item -> !SiegeConfig.isGuideBookmarked(item.id()))",
    "GLFW_KEY_B", "No bookmarked entries match this search.",
):
    assert marker in guide, marker
print("Guide bookmarks: persisted favorites, saved-only filter, visual marker and B shortcut are covered")
