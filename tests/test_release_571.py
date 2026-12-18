"""SIEGE 5.71 — controles compactos sin colisiones."""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
GRADLE = (ROOT / "build.gradle").read_text(encoding="utf-8")
WORKFLOW = (ROOT / ".github/workflows/build.yml").read_text(encoding="utf-8")
README = (ROOT / "README.md").read_text(encoding="utf-8")
SCREEN = (ROOT / "src/main/java/uy/santipdr/siege/client/SiegeSettingsScreen.java").read_text(encoding="utf-8")
LAYOUT = (ROOT / "src/main/java/uy/santipdr/siege/client/SiegeSettingsLayout.java").read_text(encoding="utf-8")
TEST = (ROOT / "tests/SettingsLayoutTest.java").read_text(encoding="utf-8")
CHANGELOG = ROOT / "docs/CHANGELOG-5.73.0.md"
RESEARCH = ROOT / "docs/CHANGELOG-5.71.0.md"

version = re.search(r"^version = '(\d+\.\d+\.\d+)'", GRADLE, re.M).group(1)
assert version == "5.73.0", version
assert f'assert version == "{version}"' in WORKFLOW
assert f"docs/CHANGELOG-{version}.md" in README
assert CHANGELOG.is_file() and RESEARCH.is_file()
current_notes = CHANGELOG.read_text(encoding="utf-8")
assert "no se ha publicado" in current_notes.lower()
assert "no se ha ejecutado un build forge" in current_notes.lower()
assert "tests/test_release_571.py" in WORKFLOW
assert "SiegeUiLayout.java src/main/java/uy/santipdr/siege/client/SiegeSettingsLayout.java tests/SettingsLayoutTest.java" in WORKFLOW

# La pantalla debe usar las mismas reglas que el test, no volver a introducir
# coordenadas compactas duplicadas en init() o en el render del encabezado.
assert "SiegeSettingsLayout.panelWidth(width, margin)" in SCREEN
assert "SiegeSettingsLayout.compactNavigationTop(panelY)" in SCREEN
assert "SiegeSettingsLayout.compactIntroTop(panelY, rows)" in SCREEN
assert "SiegeSettingsLayout.navigationColumns(navWidth)" in SCREEN
assert "SiegeSettingsLayout.intro(contentWidth, font.width(profile))" in SCREEN
assert "introduction geometry" not in SCREEN.lower()
assert "headerBottom" in LAYOUT and "compactNavigationBottom" in LAYOUT
assert "NARROW_INTRO_WIDTH" in LAYOUT and "420" in LAYOUT
assert "header overlaps tabs" in TEST
assert "intro labels overlap" in TEST
assert "profile overlaps the first control row" in TEST

# The research notes a Fabric-only reference and explicitly avoids a loader
# dependency; the reusable patterns are stated in the changelog.
notes = RESEARCH.read_text(encoding="utf-8")
assert "TerraformersMC/ModMenu" in notes
assert "No se añade una integración ni dependencia externa." in notes
assert "Mod Menu es de Fabric" in notes
assert "solap" in notes.lower() or "colision" in notes.lower()
print("SIEGE 5.71 version, documentación, investigación y regresiones de geometría alineadas")
