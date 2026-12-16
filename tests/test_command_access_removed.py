"""Guard the removal of the global command surface and its keyboard entry point."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
removed = (
    "SiegeCommand" + "Palette.java",
    "SiegeCommand" + "PaletteScreen.java",
    "Siege" + "PaletteLayout.java",
)
for name in removed:
    assert not (CLIENT / name).exists(), f"obsolete screen class remains: {name}"

runtime_files = list(CLIENT.glob("*.java"))
texts = {p: p.read_text(encoding="utf-8") for p in runtime_files}
for token in ("SiegeCommand" + "Palette", "Siege" + "PaletteLayout", "quick" + "Palette"):
    assert all(token not in text for text in texts.values()), f"runtime still references removed surface: {token}"

diagnostics = texts[CLIENT / "SiegeDiagnosticsScreen.java"]
assert '"ESTADO DEL CLIENTE"' in diagnostics
assert '"AJUSTES"' in diagnostics
assert "quickPalette" not in diagnostics

theme_events = texts[CLIENT / "SiegeMenuThemeEvents.java"]
assert "paletteShortcut" not in theme_events

# Release notes are historical records. Keep the current README free of the
# retired command surface without rewriting published changelogs.
retired_chord = "".join(("C", "trl", "+", "K"))
assert retired_chord not in (ROOT / "README.md").read_text(encoding="utf-8")

workflow = (ROOT / ".github/workflows/build.yml").read_text(encoding="utf-8")
assert "CommandPaletteTest" not in workflow
assert "test_palette_visibility.py" not in workflow
print("Removed global command surface has no runtime shortcut or diagnostics entry point")
