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
theme_events = read("SiegeMenuThemeEvents.java")
title = read("SiegeTitleScreen.java")
archive = read("SiegeArchiveScreen.java")
guide = read("SiegeGuideScreen.java")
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
for marker in ("SiegeMenuPolicy.entryShade", "openedAt", "SiegeConfig.reducedMotion", "SiegeConfig.menuEffects"):
    assert marker in theme_events, marker
assert "renderEntrance" not in chrome, "a second fade must not be layered over the shared transition"
assert "permissions:\n  contents: read" in workflow
assert "publish_release" not in workflow
assert "Publish GitHub Release" not in workflow
assert "Publish validated jar for installer" not in workflow
assert "git push" not in workflow and "git commit" not in workflow
print("Screen quality: search, counts, detail previews, accessible transitions and navigation aids are covered across reference, media and intel screens")
