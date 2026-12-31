"""Cross-screen navigation and reading aids for the reference menu."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
read = lambda name: (CLIENT / name).read_text(encoding="utf-8")
workflow = (ROOT / ".github/workflows/build.yml").read_text(encoding="utf-8")

variants = read("SiegeRaceVariantsScreen.java")
knowledge_file = read("SiegeKnowledgeFileScreen.java")
atlas = read("SiegeAtlasScreen.java")
knowledge = read("SiegeKnowledgeScreen.java")
system = read("SiegeSystemScreen.java")
progression = read("SiegeProgressionMapScreen.java")
race_atlas = read("SiegeRaceAtlasScreen.java")
threat_board = read("SiegeThreatBoardScreen.java")
briefing = read("SiegeBriefingScreen.java")
chrome = read("SiegeScreenChrome.java")
title = read("SiegeTitleScreen.java")
main_menu = read("SiegeMainMenu.java")
archive = read("SiegeArchiveScreen.java")
nav_regression = (ROOT / "tests/NavigationIdentityTest.java").read_text(encoding="utf-8")
guide = read("SiegeGuideScreen.java")
intel = read("IntelScreenV3.java")
media_room = read("SiegeMediaRoomScreen.java")
portrait = read("IntelPortraitScreen.java")
guide_image = read("SiegeGuideImageScreen.java")
type_ahead = read("SiegeTypeAhead.java")
copy_paste = read("SiegeCopyPasteScreen.java")
personal_music = read("SiegePersonalMusicScreen.java")
multiplayer = read("SiegeMultiplayerScreen.java")

for marker in ("back.setTooltip", "entry.summary(spanish())"):
    assert marker in variants, marker
for marker in ("back.setTooltip", "nextStep.setTooltip", 'label("1–9 SALTAR: ", "1–9 JUMP: ")'):
    assert marker in knowledge_file, marker
for marker in (
    "back.setTooltip", "search.setTooltip", "clearSearchButton.setTooltip",
    "entry.domain().label(spanish())", "visible.size() + \"/\" + totalEntries",
    "openButton.setTooltip",
):
    assert marker in atlas, marker
for marker in ("back.setTooltip", "search.setTooltip", "clearSearchButton.setTooltip", "entry.summary(spanish())", "visibleEntries.size() + \"/\" + totalEntries"):
    assert marker in knowledge, marker
for marker in ("back.setTooltip", "diagnosticsButton.setTooltip", "settings.setTooltip", "minecraftOptions.setTooltip"):
    assert marker in system, marker
assert progression.count("node.summary(spanish())") == 2
assert "clearSearchButton.setTooltip" in race_atlas
assert "SiegeTypeAhead.typed(this, search, character)" in race_atlas
assert "search != null && search.isFocused()" in race_atlas
assert "SiegeTypeAhead.typed(this, search, character)" in guide
assert "search != null && search.isFocused()" in guide
assert "SiegeTypeAhead.typed(this, referenceSearch, character)" in media_room
assert "referenceSearch != null && referenceSearch.isFocused()" in media_room
for source in (race_atlas, guide, media_room):
    assert "setFocused(null);" in source
assert "if (search.isFocused()) return false;" in type_ahead
assert "search.setValue(search.getValue() + typed);" in type_ahead
assert "getFocused() instanceof EditBox" in copy_paste
capture_key = copy_paste.split("boolean captureKey(int keyCode, int modifiers)", 1)[1].split("private void stopCapture()", 1)[0]
assert "keyCode == GLFW.GLFW_KEY_ESCAPE" in capture_key
assert "setFocused(null);" in capture_key
assert "typing && keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE" in personal_music
assert "GLFW_KEY_F5" in multiplayer
assert "Shortcut: F5." in multiplayer
assert "key == 294" not in multiplayer
assert "visible.size() + \"/\" + totalRaces" in race_atlas
assert "clearSearchButton.setTooltip" in threat_board
assert "visible.size() + \"/\" + totalEntries" in threat_board
assert "button.setTooltip(Tooltip.create(Component.literal(ref.title()" in threat_board
assert "tooltipPreview(ref.body())" in threat_board
for marker in ("back.setTooltip", "atlas.setTooltip"):
    assert marker in briefing, marker
# Briefing scroll is confined to the card grid and ignores invalid/no-op wheel input.
assert "int rows = (cards.size() + columns - 1) / columns;" in briefing
assert "Double.isFinite(delta) && delta != 0.0D && max > 0" in briefing
assert "return Math.max(0, rows - visibleRows) * columns;" in briefing
assert "offset = Math.max(0, Math.min(max, (offset / columns) * columns));" in briefing
assert "revealFocused(entries);" in briefing
assert "slot < cards.size() && index < availableSteps().size()" in briefing, "Clicks below the visible grid must not select hidden cards"
assert "offset - (int)Math.signum(delta) * columns" in briefing
assert "@Override public void onClose() { SiegeUiSounds.back(); minecraft.setScreen(parent); }" in briefing
assert 'entry.title(spanish()) + "\\n\\n"' in briefing, "The full Briefing title must remain available when a card label is clipped"
assert "mouseX >= panelX + 10 && mouseX < panelX + panelW - 10" in briefing
assert "mouseY >= startY && mouseY < listBottom" in briefing
# Guide selection follows the clicked row, not a potentially duplicated/truncated label.
assert "for (SiegeButton row : entryButtons) row.setSelected(row == b);" in guide
# Encyclopedia's scroll hit-area and panel must match the real 24px row stride.
assert "private int listViewportHeight()" in knowledge
assert "(entryButtons.size() - 1) * ROW_STEP + ROW_H" in knowledge
assert "int maxOffset = Math.max(0, visibleEntries.size() - entryButtons.size());" in knowledge
assert "listOffset = Math.max(0, Math.min(maxOffset, i - 1));" in knowledge
assert "mouseY < listY + listViewportHeight()" in knowledge
assert "listW + 6, listViewportHeight() + 6" in knowledge
for source in (knowledge, atlas, race_atlas, threat_board, intel):
    assert "if (!Double.isFinite(delta) || delta == 0.0D) return false;" in source, "wheel input must be finite and nonzero"
intel_close = intel.split("public void onClose()", 1)[1].split("public boolean isPauseScreen()", 1)[0]
assert "rememberSelection();" in intel_close, "Intel must preserve the selected dossier/category when leaving"
intel_guide = intel.split("Component.literal(label(\"GUÍA\", \"GUIDE\"))", 1)[1].split("}, SiegeTheme.GOLD)", 1)[0]
assert "rememberSelection();" in intel_guide, "The Intel-to-Guide route must save its current dossier context"
assert not (CLIENT / "SiegeCommandPaletteScreen.java").exists()
assert "GLFW_KEY_K" not in read("SiegeMenuThemeEvents.java")
for marker in ("entries.size() + \"/\" + totalEntries", "Keep the query while switching categories",
               "Try another word or category", "GLFW_MOD_CONTROL", "Ctrl+"):
    assert marker in archive, marker
category_switch = archive.split("if (value == category) return;", 1)[1].split("SiegeUiSounds.click();", 1)[0]
assert "search.setValue" not in category_switch
assert "query =" not in category_switch
for marker in ("Arrow keys also pan", "GLFW_KEY_EQUAL", "GLFW_KEY_0", "Close the viewer and return to the dossier."):
    assert marker in portrait, marker
for marker in ("Inicio/Fin", "Home/End", "GLFW_KEY_HOME", "GLFW_KEY_END"):
    assert marker in guide_image, marker
for marker in ("musicButtonTooltip()", "SiegeMusic.currentTrackName()", "Now playing:", "refreshMusicTooltip()"):
    assert marker in title, marker
assert title.count("refreshMusicTooltip();") >= 3
title_scroll = title.split("public boolean mouseScrolled(", 1)[1].split("public boolean isPauseScreen", 1)[0]
assert "Double.isFinite(delta) && delta != 0.0D" in title_scroll
assert "previewX >= 0" in title_scroll
file_scroll = knowledge_file.split("public boolean mouseScrolled(", 1)[1].split("public void render(", 1)[0]
assert "Double.isFinite(delta) && delta != 0.0D" in file_scroll
assert "int maxOffset = Math.max(0, lineCount() - visibleLines);" in file_scroll
assert "offset = Math.max(0, Math.min(maxOffset, next));" in file_scroll
assert '.withShortcut(compact ? "" : SiegeMainMenu.shortcutFor(item))' in title
assert 'return items.get(0).equals(item) ? Integer.toString(row + 1) : "";' in main_menu
assert "Secondary action must not advertise a key that opens another destination" in nav_regression
for marker in ("ENTRANCE_NS", "System.nanoTime()", "SiegeConfig.reducedMotion", "SiegeConfig.menuEffects", "renderEntrance(screen, g)"):
    assert marker in chrome, marker
assert "workflow_dispatch:" in workflow
# Hasta 5.77.23 este contrato prohibía publicar desde el flujo. La versión estable
# pidió lo contrario, así que el contrato guarda la garantía que importa: la
# comprobación normal no publica nada (la opción nace en falso) y el permiso de
# escritura no se concede al flujo entero, solo al trabajo que publica.
assert "publish_release:" in workflow
assert "default: false" in workflow.split("publish_release:", 1)[1][:200]
assert "contents: write" not in workflow.split("jobs:", 1)[0]
assert "contents: read" in workflow.split("jobs:", 1)[0]
assert "if: ${{ inputs.publish_release }}" in workflow
assert "workflow_dispatch" in workflow.split("jobs:", 1)[0]
print("Screen quality: search, counts, detail previews, accessible transitions and navigation aids are covered across reference, media and intel screens")
