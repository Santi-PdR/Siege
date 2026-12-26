"""Regression coverage for filtering the long Media Room reference lists."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCE = (ROOT / "src/main/java/uy/santipdr/siege/client/SiegeMediaRoomScreen.java").read_text(encoding="utf-8")

# A remembered query is independent for each catalogue tab.
for field in ("moodQuery", "audioQuery", "visualQuery"):
    assert field in SOURCE, field
for filtered in ("filteredMoods()", "filteredTracks()", "filteredVisuals()"):
    assert filtered in SOURCE, filtered

# Search spans each entry's useful metadata, not just the visible title.
assert "mood.purpose(spanish())" in SOURCE and "mood.bundledTrack()" in SOURCE
assert "track.use().label(spanish())" in SOURCE and "track.note(spanish())" in SOURCE
assert "visual.note(spanish())" in SOURCE and "visual.id()" in SOURCE
assert "SiegeOperationsIndex.normalize(haystack.toString()).contains(normalizedQuery)" in SOURCE

# The list, footer title and scroll limits all use filtered results; empty state is explained.
assert "case MOODS -> filteredMoods().size()" in SOURCE
assert "case DVN_AUDIO -> filteredTracks().size()" in SOURCE
assert "case VISUALS -> filteredVisuals().size()" in SOURCE
assert 'label("SIN COINCIDENCIAS", "NO MATCHES")' in SOURCE
assert 'Component.literal("×")' in SOURCE and "Borra el filtro de esta pestaña" in SOURCE
assert "resultCount(moods.size(), SiegeMediaReferenceData.moods().size())" in SOURCE
assert "resultCount(tracks.size(), SiegeMediaReferenceData.dvnTracks().size())" in SOURCE
assert "resultCount(visuals.size(), SiegeMediaReferenceData.visualReferences().size())" in SOURCE
assert "int total = referenceCount();" in SOURCE

# Focused text fields receive navigation keys; scrolling is limited to the results area.
assert "referenceSearch.isFocused()" in SOURCE
assert "mouseY < referenceListTop() || mouseY >= referenceListBottom()" in SOURCE
assert "mouseX < contentX + 9 || mouseX >= contentX + contentW - 9" in SOURCE
assert "private int referenceListTop()" in SOURCE and "private int referenceListBottom()" in SOURCE
assert "case MOODS -> 63;" in SOURCE and "case DVN_AUDIO -> 61;" in SOURCE and "case VISUALS -> 64;" in SOURCE
assert "if (maxOffset <= 0) return super.mouseScrolled(mouseX, mouseY, delta);" in SOURCE
print("Media Room search: per-tab filters, metadata matching, empty states and exact results scroll bounds are covered")
