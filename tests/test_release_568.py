"""SIEGE 5.68 — teclado completo y detalle legible.

Lo que este gate cuida:

1. Toda pantalla con lista o seleccion se maneja sin raton: flechas, paginas,
   Inicio/Fin y Enter, con la misma regla (`SiegeListKeys`).
2. Los visores de imagen cambian de captura con el teclado y lo anuncian.
3. Nada de lo anterior rompe los contratos de 5.67.
"""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
WORKFLOW = (ROOT / ".github/workflows/build.yml").read_text(encoding="utf-8")
GRADLE = (ROOT / "build.gradle").read_text(encoding="utf-8")


def read(relative):
    return (ROOT / relative).read_text(encoding="utf-8")


def source(name):
    return (CLIENT / name).read_text(encoding="utf-8")

print("SIEGE 5.68 base de la tanda lista")

# --------------------------------------------------- teclado en mapa y visor
progression = source("SiegeProgressionMapScreen.java")
assert "boolean keyPressed" in progression, "el mapa de progresion no escucha el teclado"
assert "SiegeListKeys.action(keyCode, modifiers)" in progression, "el mapa no usa la regla unica"
assert "SiegeListKeys.confirm(keyCode)" in progression, "Enter no abre la ficha del nodo"
assert "private static int indexOf(List<SiegeProgressionData.Node>" in progression
print("SIEGE 5.68 el mapa de progresion se recorre con el teclado")

viewer = source("SiegeGuideImageScreen.java")
assert "boolean keyPressed" in viewer and "private void step(int direction)" in viewer
assert "GLFW_KEY_LEFT" in viewer and "GLFW_KEY_RIGHT" in viewer, "las flechas no cambian de captura"
assert '←→' in viewer and 'Inicio/Fin' in viewer, "el visor no anuncia las flechas y extremos"
assert "b -> step(direction)" in viewer, "los botones y las teclas no comparten camino"
print("SIEGE 5.68 el visor de imagenes cambia con las flechas")

# ------------------------------------------------------------- version 5.68
match = re.search(r"^version = '(\d+\.\d+\.\d+)'", GRADLE, re.M)
assert match and tuple(int(p) for p in match.group(1).split(".")) >= (5, 68, 0), match.group(1) if match else "sin version"
# El gate del CI sigue la version vigente del proyecto, no una clavadada.
match = re.search(r"^version = '(\d+\.\d+\.\d+)'", GRADLE, re.M)
assert match, "falta la version"
assert f'assert version == "{match.group(1)}"' in WORKFLOW
assert "tests/test_release_577.py" in WORKFLOW, "el gate vigente no corre en CI"
print("SIEGE 5.68 la tanda esta declarada en el workflow")

# ------------------------------------------- detalle del mapa sin cajas vacias
assert 'label("Ningún paso seleccionado.", "No step selected.")' in progression
assert "Las flechas recorren la vía; Enter abre la ficha." in progression
assert "VER INFORMACIÓN · ENTER" in progression, "el boton no anuncia Enter"
print("SIEGE 5.68 el detalle del mapa explica como empezar")

# ------------------------------- la Enciclopedia marca donde coincide el texto
knowledge = source("SiegeKnowledgeScreen.java")
assert "private String matchBadge(SiegeKnowledgeData.Entry entry)" in knowledge
assert "button.withBadge(matchBadge(entry))" in knowledge, "las filas no muestran la marca"
assert 'label("T+T", "T+T")' in knowledge and 'label("TXT", "TXT")' in knowledge
print("SIEGE 5.68 la Enciclopedia marca donde coincide la busqueda")

# ------------------- marcas de coincidencia en razas y tablero de amenazas
races = source("SiegeRaceAtlasScreen.java")
assert "button.withBadge(matchBadge(race))" in races
assert 'label("NOMBRE", "NAME")' in races and 'label("ETIQ", "TAG")' in races
threats = source("SiegeThreatBoardScreen.java")
assert "button.withBadge(matchBadge(ref))" in threats
assert "boolean inTitle = SiegeOperationsIndex.normalize(ref.title()" in threats
print("SIEGE 5.68 razas y amenazas marcan donde coincide la busqueda")


# --------------------- la ficha de conocimiento abre con indice de parrafos
file_screen = source("SiegeKnowledgeFileScreen.java")
assert "private void indexParagraphs()" in file_screen, "la ficha no arma su indice"
assert "jumpToSection" in file_screen and "GLFW_KEY_1" in file_screen, "1-9 no saltan"
assert "private String indexLine()" in file_screen, "el indice no se dibuja"
assert "private String paragraphTitle(String paragraph)" in file_screen
assert "sectionNames.size() < 2" in file_screen, "una ficha de un parrafo no necesita indice"
print("SIEGE 5.68 la ficha de conocimiento abre con su indice")

# ------------------------------------------------------- documentacion de 5.68
changelog = (ROOT / "docs" / "CHANGELOG-5.68.0.md").read_text(encoding="utf-8")
assert "SIEGE 5.68.0" in changelog and "releases/tag/v5.68.0" in changelog
mejoras = (ROOT / "docs" / "MEJORAS-5.68.0.md").read_text(encoding="utf-8")
import re as _re
numeros = [int(m.group(1)) for m in _re.finditer(r"(?m)^(\d+)\. \*\*", mejoras)]
assert numeros == list(range(1, len(numeros) + 1)), f"mejoras sin numerar en orden: {numeros}"
assert "CHANGELOG-5.68.0.md" in (ROOT / "docs/README.md").read_text(encoding="utf-8")
print(f"SIEGE 5.68 {len(numeros)} mejoras documentadas y enlazadas")

# ---------------- crash de 5.68.0: divisor del indice sin texto
guide_screen = source("SiegeGuideScreen.java")
assert "if (block.line() == null)" in guide_screen, \
    "el divisor del indice vuelve a pasar una linea nula a drawString"
# El bloque lleva desde la 5.77.18 un ultimo campo con el texto del epigrafe; el
# divisor del indice lo deja nulo. Lo que esta prueba cuida es que exista el
# divisor sin texto y con su color, no la forma exacta de la firma.
assert "blocks.add(new Block(contentHeight, 1, null, 0xFF2A3035, null, null))" in guide_screen
print("SIEGE 5.68 el divisor del indice no dibuja texto nulo")
