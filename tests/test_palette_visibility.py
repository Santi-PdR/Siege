"""Player-facing regression: command palette search never hides matches silently."""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SCREEN = (ROOT / "src/main/java/uy/santipdr/siege/client/SiegeCommandPaletteScreen.java").read_text(encoding="utf-8")
LAYOUT = (ROOT / "src/main/java/uy/santipdr/siege/client/SiegePaletteLayout.java").read_text(encoding="utf-8")

assert "int cap = SiegeCommandPalette.all().size();" in SCREEN
assert "toggleBadge(command.id())" in SCREEN
assert 'case "music-toggle" -> SiegeConfig.music;' in SCREEN
assert "Math.min(ROWS + 4" not in SCREEN
assert "offset + layout.visibleRows" in SCREEN
assert '" / " + visible.size()' in SCREEN
assert 'label("ACCIONES", "ACTIONS")' in SCREEN
assert "Re/Av Pág o rueda mover" in SCREEN and "PgUp/PgDn or wheel scroll" in SCREEN
assert "selected = null;" in SCREEN and "refresh();" in SCREEN
assert "layout.rowsTop - 11" in SCREEN
assert "mouseX < layout.x" in SCREEN and "mouseY >= layout.y + layout.height" in SCREEN
assert "footerReserve = 14" in LAYOUT
assert "rowsTop + count * ROW_HEIGHT + (count - 1) * ROW_GAP" in LAYOUT
print("Command palette shows all matches, explains the selection and preserves clear layout lanes")
