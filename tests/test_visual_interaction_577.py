"""Static regressions for existing screen rendering and interaction contracts."""
from pathlib import Path

CLIENT = Path(__file__).resolve().parents[1] / "src/main/java/uy/santipdr/siege/client"
def read(name):
    return (CLIENT / (name + ".java")).read_text(encoding="utf-8")

button = read("SiegeButton")
assert "badgeWidth == 0 && !selected" in button
assert "hx - 3 >= x + left + font.width(text) + pressOffset + 3" in button
assert "hx - 3 >= labelRight + 4" in button, "Main-menu shortcuts must not overlap the label"
assert "SiegeTheme.frame(g, x, y, w, h" in button and "0xF022343A" not in button
assert "0xF0172024" not in read("SiegeTheme"), "The cold blue panel must not return"
briefing = read("SiegeBriefingScreen")
assert 'button.setMessage(Component.literal(number + " · " + entry.title(spanish())))' in briefing
assert "focusedIndex = index;\n        SiegeUiSounds.confirm();" in briefing
assert "revealFocused(entries);\n        refresh();" in briefing
knowledge = read("SiegeKnowledgeScreen")
assert 'private String query = "";' in knowledge
assert "search.setValue(query);" in knowledge and "query = value;" in knowledge
assert "getFocused() instanceof SiegeButton) return super.keyPressed" in knowledge
guide = read("SiegeGuideScreen")
assert "SiegeSettingsScroll.apply(scroll, maxScroll, visibleRows, step, command)" in guide
assert "scroll = SiegeSettingsScroll.apply(scroll, maxScroll, visibleRows, step, command);\n                remember();" in guide
media = read("SiegeMediaRoomScreen")
init = media.split("protected void init()", 1)[1].split("private void initReferenceSearch()", 1)[0]
assert "selectedReference = -1" not in init
assert "SiegeListKeys.reveal(listOffset, selectedReference, visibleReferences())" in init
assert "useFilter.ordinal() == uses.length - 1 ? null : uses[useFilter.ordinal() + 1]" in media
assert "int listBottom = referenceListBottom();" in media
assert "getFocused() instanceof SiegeButton) return super.keyPressed" in media
for expr in ("mood.purpose(spanish())", "track.note(spanish())", "visual.note(spanish())"):
    assert f"SiegeTextFit.sentences({expr}, Math.max(0, w - 8)), x + 8" in media
assert 'fit("• " + audible.get(i).title(), w)' in media
print("Visual interaction: button spacing, readable panels, preserved context, keyboard and media bounds covered")
