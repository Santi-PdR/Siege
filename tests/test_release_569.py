"""SIEGE 5.69 — respiro en las interfaces y libreta sin boton de copia.

Lo que este gate cuida:

1. El crash de la Biblioteca (NPE del divisor del indice) no puede volver: el
   indice de parrafos dibuja con `fill`, nunca texto nulo.
2. La ficha de Mis Textos ya no expone el boton de copia de seguridad en el
   encabezado; la exportacion sigue viviendo en la capa de datos.
3. Esa ficha tiene mas atajos de teclado y mas aire entre filas.
4. La ficha de Inteligencia cede ancho y alto al texto antes que al retrato.
5. El menu, los ajustes y la lista de la Biblioteca respiran mas.
"""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
WORKFLOW = (ROOT / ".github/workflows/build.yml").read_text(encoding="utf-8")
GRADLE = (ROOT / "build.gradle").read_text(encoding="utf-8")
README = (ROOT / "README.md").read_text(encoding="utf-8")


def read(relative):
    return (ROOT / relative).read_text(encoding="utf-8")


def source(name):
    return (CLIENT / name).read_text(encoding="utf-8")


match = re.search(r"^version = '(\d+\.\d+\.\d+)'", GRADLE, re.M)
assert match, "falta la version en build.gradle"
assert tuple(int(x) for x in match.group(1).split(".")) >= (5, 69, 0), match.group(1)
assert f'assert version == "{match.group(1)}"' in WORKFLOW, "el CI no fija la version vigente"
print("SIEGE 5.69 version y CI alineados")

# ------------------------------------------------------- crash de la biblioteca
guide = source("SiegeGuideScreen.java")
assert "if (block.line() == null)" in guide, "el divisor del indice puede volver a pasar texto nulo"
assert "g.fill(block.payloadX()" in guide or "g.fill(" in guide
# El dibujo del articulo vive en render(); ahi el divisor tiene que ir por fill.
article = guide.split("public void render(GuiGraphics g", 1)
assert len(article) == 2, "no existe el dibujo del articulo"
body = article[1]
# La unica rama que dibuja texto es la del bloque con linea, y esa linea solo
# se usa despues de comprobar que no es nula.
assert "if (block.line() == null) {" in body, "el articulo no separa el divisor del texto"
assert body.count("g.drawString(font, block.line()") == 1, \
    "hay mas de un dibujo de linea y alguno puede ser el divisor"
assert body.index("if (block.line() == null) {") < body.index("g.drawString(font, block.line()"), \
    "el dibujo de texto precede a la comprobacion del nulo"
print("SIEGE 5.69 el divisor del indice no dibuja texto nulo")

# ------------------------------------------------- libreta sin boton de copia
copy_paste = source("SiegeCopyPasteScreen.java")
assert 'label("COPIA", "BACKUP")' not in copy_paste, "el boton BACKUP sigue en el encabezado"
assert "copyButtonWidth" not in copy_paste, "queda el ancho reservado del boton de copia"
assert "OPEN_BUTTON_W" not in copy_paste, "la ficha reserva espacio para una tecla de apertura retirada"
title = source("SiegeTitleScreen.java")
assert "new SiegeCopyPasteScreen(this)" in title, "CopyPasteMod debe seguir accesible desde el menú"
assert "exportBackup()" in source("SiegeCopyPaste.java"), "la exportacion desaparecio de la capa de datos"
print("SIEGE 5.69 la ficha de Mis Textos ya no ofrece BACKUP")

# ------------------------------------------------------- mas atajos y mas aire
assert "GLFW_KEY_HOME" in copy_paste and "GLFW_KEY_END" in copy_paste, \
    "Ctrl+Inicio/Fin no saltan a la primera y ultima ranura"
assert "GLFW_KEY_ENTER" in copy_paste, "Enter no empieza a escuchar la tecla de la fila"
assert "GLFW.GLFW_MOD_SHIFT" in copy_paste and "GLFW.GLFW_KEY_DELETE" in copy_paste, \
    "Mayus+Supr no suelta la tecla de la fila"
assert "private static final int ROW_H = 21;" in copy_paste, "las filas volvieron a apretarse"
assert "private static final int ROW_GAP = 7;" in copy_paste
assert 'label("CON TEXTO", "WITH TEXT")' in copy_paste, "la cabecera no dice cuantas ranuras tienen texto"
assert 'label("asignar", "assign")' in copy_paste
print("SIEGE 5.69 libreta con mas atajos y filas mas altas")

# --------------------------------------------------------------- inteligencia
layout = source("SiegeIntelLayout.java")
assert "int share = inner >= 900 ? 34 : 38;" in layout, "el retrato volvio a comerse el texto"
assert "Math.min(292" in layout, "se perdio el tope del retrato en pantallas anchas"
intel = source("IntelScreenV3.java")
assert "bodyRight = portraitX - 18;" in intel, "el texto quedo pegado al retrato"
assert "SiegeConfig.comfortableReading ? 15 : 12" in intel, "la ficha de Intel volvio a 11 px de interlinea"
assert "detailBodyTop = y + 38;" in intel, "la cabecera y el cuerpo quedaron pegados"
print("SIEGE 5.69 la ficha de Inteligencia da aire al texto")

# ------------------------------------------------------ menu, ajustes y lista
assert "int gap = compact ? 5 : 6;" in source("SiegeMainMenu.java"), "el menu volvio a apretarse"
settings = source("SiegeSettingsScreen.java")
assert "private static final int GROUP_H = 18;" in settings, "las cabeceras de grupo no respiran"
assert "int gap = compact ? 6 : 7;" in settings
knowledge = source("SiegeKnowledgeScreen.java")
assert "private static final int ROW_STEP = 24;" in knowledge, "la lista de la Biblioteca se aprieta"
assert "private static final int ROW_H = 21;" in knowledge
print("SIEGE 5.69 menu, ajustes y lista con mas aire")

# ------------------------------------------------------------------ documental
# 5.70 continua la tanda; el enlace vigente del README es el de la version actual.
current = re.search(r"^version = '(\d+\.\d+\.\d+)'", GRADLE, re.M).group(1)
assert f"docs/CHANGELOG-{current}.md" in README, "el README no enlaza el changelog vigente"
changelog = read("docs/CHANGELOG-5.69.0.md")
assert "5.69.0" in changelog
assert "BACKUP" in changelog, "el changelog no documenta la retirada del boton"
# Registro sin voseo ni tuteo: la base de conocimiento y la interfaz tratan de usted.
# Se busca palabra completa: "nuevos" no es "vos".
for offender in (r"\btenés\b", r"\bpodés\b", r"\btus\b", r"\btu\b", r"\bvos\b"):
    assert not re.search(offender, changelog.lower()), f"la documentacion usa {offender!r}"
print("SIEGE 5.69 changelog de la tanda enlazado")

print("SIEGE 5.69 interfaz con aire y libreta sin boton de copia")
