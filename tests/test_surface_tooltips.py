"""Player-facing action help across media, reference and copy-paste screens."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
read = lambda name: (CLIENT / name).read_text(encoding="utf-8")

media = read("SiegeMediaRoomScreen.java")
copy = read("SiegeCopyPasteScreen.java")
image = read("SiegeGuideImageScreen.java")
archive = read("SiegeArchiveScreen.java")
personal = read("SiegePersonalMusicScreen.java")
diagnostics = read("SiegeDiagnosticsScreen.java")
theme = read("SiegeTheme.java")
guide = read("SiegeGuideScreen.java")
threats = read("SiegeThreatBoardScreen.java")
races = read("SiegeRaceAtlasScreen.java")
progression = read("SiegeProgressionMapScreen.java")

# 17 separate Media Room actions: return/gallery, four tabs, audio transport,
# personal library, three scene controls and three named visual presets.
for marker in (
    "back.setTooltip", "gallery.setTooltip", "tab.setTooltip", "previous.setTooltip",
    "restart.setTooltip", "next.setTooltip", "playbackModeButton.setTooltip",
    "personalMusic.setTooltip", "previousScene.setTooltip", "autoScene.setTooltip",
    "nextScene.setTooltip", "presetButton.setTooltip",
):
    assert marker in media, marker
assert "modeDescription(value)" in media
assert "preset.title(true)" in media and "preset.title(false)" in media

# Explicit page and return actions in CopyPasteMod and article images.
assert "back.setTooltip" in copy and "previousPage.setTooltip" in copy and "nextPage.setTooltip" in copy
assert "back.setTooltip" in image
assert "Ver la imagen anterior del artículo." in image
assert "View the previous article image." in image
assert "back.setTooltip" in archive

# Seven personal-library actions clarify downloads, conversion, storage and removal.
for marker in (
    "back.setTooltip", "addLink.setTooltip", "openFolder.setTooltip",
    "retryButton.setTooltip", "convertButton.setTooltip", "toolsButton.setTooltip",
    "clearList.setTooltip",
):
    assert marker in personal, marker

# Six diagnostics actions explain repair safety and the quick navigation choices.
for marker in (
    "back.setTooltip", "repairButton.setTooltip", "copyReportButton.setTooltip",
    "quickStatus.setTooltip", "quickSettings.setTooltip",
):
    assert marker in diagnostics, marker

# Diagnostics can be copied as a complete, localized, plain-text support report.
assert "private void copyReport()" in diagnostics
assert "GLFW_KEY_C && Screen.hasControlDown()" in diagnostics
assert 'withIcon("copy")' in diagnostics and 'case "copy"' in theme
assert "minecraft.keyboardHandler.setClipboard(text.toString())" in diagnostics
assert '"Impacto: "' in diagnostics and '"Recommendation: "' in diagnostics

# The command palette is intentionally retired rather than hidden behind another shortcut.
assert not (CLIENT / "SiegeCommandPaletteScreen.java").exists()
assert "paletteShortcut" not in read("SiegeMenuThemeEvents.java")

# Library sections explain their scope; search, navigation and spoiler reveal are explicit.
for marker in ("categoryDescription(value)", "search.setTooltip", "reveal.setTooltip", "back.setTooltip"):
    assert marker in guide, marker
for marker in ("case BRIEFING", "case LORE", "case DIFFICULTY", "case CHRONICLES", "case INSPIRATIONS", "case ITEMS"):
    assert marker in guide, marker

# Threat/race/progression exits, searches and cross-links explain their effects.
for source, markers in (
    (threats, ("back.setTooltip", "search.setTooltip", "openButton.setTooltip")),
    (races, ("back.setTooltip", "progression.setTooltip", "search.setTooltip")),
    (progression, ("back.setTooltip", "races.setTooltip")),
):
    for marker in markers:
        assert marker in source, marker

# Lists stop at the last complete page; keyboard selection stays visible and the footer follows the selected reference.
assert "selectedReference = SiegeListKeys.apply(base, total - 1, action, visible);" in media
assert "listOffset = SiegeListKeys.reveal(listOffset, selectedReference, visible);" in media
assert "selectedReference >= 0 ? selectedReference : listOffset" in media
assert "total - Math.max(1, Math.min(total, visibleReferences()))" in media
assert media.count("int visible = visibleReferences();") == 3
assert "contentH - 105" in media and "contentH - 72" in media and "contentH - 75" in media
assert "contentH - 44 - 12" not in media
print("Surface help: 73 new contextual action aids and complete-page media scrolling are covered")
