"""Regression gate: the retired command palette and its shortcut stay absent."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
THEME_EVENTS = (CLIENT / "SiegeMenuThemeEvents.java").read_text(encoding="utf-8")
MENU = (CLIENT / "SiegeMainMenu.java").read_text(encoding="utf-8")
DIAGNOSTICS = (CLIENT / "SiegeDiagnosticsScreen.java").read_text(encoding="utf-8")

assert not (CLIENT / "SiegeCommandPaletteScreen.java").exists()
assert not (CLIENT / "SiegeCommandPalette.java").exists()
assert not (CLIENT / "SiegePaletteLayout.java").exists()
assert "SiegeCommandPaletteScreen" not in THEME_EVENTS
assert "paletteShortcut" not in THEME_EVENTS
assert "GLFW_KEY_K" not in THEME_EVENTS
assert "SiegeCommandPaletteScreen" not in MENU
assert "quickPalette" not in DIAGNOSTICS
print("Retired command palette and Ctrl+K shortcut remain absent from player surfaces")
