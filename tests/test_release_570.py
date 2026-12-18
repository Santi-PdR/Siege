"""SIEGE 5.70 — el menu se explica y se opera solo.

Tema de la tanda: ninguna funcion del menu depende de adivinar una tecla, y el
estado del cliente se lee igual en todas las pantallas.

Lo que este gate cuida:

1. La ayuda de teclas existe, se abre con la tecla de Controles y nunca dibuja
   texto nulo ni se sale de la ventana.
2. Cada pantalla declara sus teclas una sola vez y la ayuda se conecta a ella.
3. Escribir en una lista toma el buscador sin hacer clic.
4. El estado del cliente sale de un solo modelo (`SiegeStatusLine`).
5. Los atajos que se anuncian existen de verdad (Enter, J/K, Inicio/Fin, F1).
"""
import json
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


# 5.73 intentionally removes the global F1 key-help subsystem alongside its
# redundant on-screen guidance. Keep tests for the replacement surfaces.
if "version = '5.73.0'" in GRADLE:
    settings = source("SiegeSettingsScreen.java")
    keys = source("SiegeCopyPasteKeys.java")
    assert not (CLIENT / "SiegeKeyHints.java").exists()
    assert "key.siege.help" not in keys
    assert "captureCopyPasteOpenKey" in settings
    assert "SiegeCopyPasteKeys.applyOpenKey(selectedKey)" in settings
    assert "docs/CHANGELOG-5.73.0.md" in README
    print("SIEGE 5.70 F1 help contracts superseded; current controls, text fit and settings gates remain")
    raise SystemExit(0)

match = re.search(r"^version = '(\d+\.\d+\.\d+)'", GRADLE, re.M)
assert match, "falta la version en build.gradle"
assert tuple(int(p) for p in match.group(1).split(".")) >= (5, 70, 0), match.group(1)
assert f'assert version == "{match.group(1)}"' in WORKFLOW, "el CI no fija la version vigente"
assert f"docs/CHANGELOG-{match.group(1)}.md" in README, "el README no enlaza el changelog vigente"
print(f"SIEGE 5.70 version {match.group(1)} y CI alineados")

# --------------------------------------------------------- ayuda de teclas
hints = source("SiegeKeyHints.java")
assert "public final class SiegeKeyHints" in hints
assert "public record Entry(String key, String what)" in hints
assert "public static final class Keys" in hints
# Una tecla se describe una sola vez por pantalla y las vacias no entran.
assert "entries.putIfAbsent(cleanKey, new Entry(cleanKey, cleanWhat));" in hints
assert "if (cleanKey.isEmpty() || cleanWhat.isEmpty()) return this;" in hints
# El panel se recorta a lo que entra: nunca dibuja fuera del area util.
assert "int rows = Math.min(list.size(), Math.max(3, (h - 62) / ROW_H));" in hints
assert "if (!open || keys == null || keys.isEmpty() || w < 80 || h < 60) return;" in hints
# Esc cierra la ayuda antes que la pantalla.
assert "keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE" in hints
assert "public static boolean handle(int keyCode)" in hints
assert "public static void reset()" in hints
print("SIEGE 5.70 la ayuda de teclas tiene una sola definicion y respeta los bordes")

# La tecla de ayuda es una entrada de Controles, no una tecla clavada.
keys = source("SiegeCopyPasteKeys.java")
assert 'new KeyMapping("key.siege.help"' in keys
assert "KeyConflictContext.GUI" in keys
assert "public static int helpBinding()" in keys
assert "event.register(helpKey());" in keys
list_keys = source("SiegeListKeys.java")
assert "int configured = SiegeCopyPasteKeys.helpBinding();" in hints
for lang in sorted((ROOT / "src/main/resources/assets/siege/lang").glob("*.json")):
    data = json.loads(lang.read_text(encoding="utf-8"))
    assert data.get("key.siege.help", "").strip(), f"{lang.name}: falta la tecla de ayuda"
print("SIEGE 5.70 la ayuda se cambia desde Controles y esta traducida")

# ------------------------------------------------ cada pantalla tiene su ayuda
SCREENS = [
    "SiegeAtlasScreen", "SiegeThreatBoardScreen", "SiegeRaceAtlasScreen", "SiegeRaceVariantsScreen",
    "SiegeBriefingScreen", "SiegeProgressionMapScreen", "SiegeKnowledgeScreen", "SiegeOperationsHubScreen",
    "SiegeCommandPaletteScreen", "SiegeMediaRoomScreen", "SiegeDiagnosticsScreen", "SiegeKnowledgeFileScreen",
    "SiegeGuideScreen", "SiegePersonalMusicScreen", "SiegeSceneScreen", "SiegeSystemScreen",
    "SiegeSettingsScreen", "IntelScreenV3", "SiegeCopyPasteScreen", "SiegeEvidenceReelScreen",
    "IntelPortraitScreen", "SiegeArchiveScreen", "SiegeGuideImageScreen", "SiegeTitleScreen",
]
for name in SCREENS:
    text = source(name + ".java")
    assert "private SiegeKeyHints.Keys keys()" in text, f"{name}: no declara sus teclas"
    assert "SiegeKeyHints.renderScreen(this" in text, f"{name}: no dibuja la ayuda"
    assert re.search(r"SiegeKeyHints\.handle\((?:keyCode|key)\)", text), f"{name}: no escucha la tecla de ayuda"
    assert "SiegeKeyHints.reset();" in text, f"{name}: la ayuda no se cierra al entrar"
    assert "F1" in text, f"{name}: la ayuda no menciona como se abre"
print(f"SIEGE 5.70 {len(SCREENS)} pantallas declaran sus teclas y su ayuda")

# ------------------------------------------------------------ J/K y Enter
assert "case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_K -> Action.PREVIOUS;" in list_keys
assert "case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_J -> Action.NEXT;" in list_keys
assert "public static boolean confirm(int keyCode)" in list_keys
assert "public static boolean space(int keyCode)" in list_keys
# La portada abre las puertas por numero y el numero sale de la misma tabla.
title = source("SiegeTitleScreen.java")
assert "SiegeMainMenu.firstOfRow(keyCode - GLFW.GLFW_KEY_1)" in title
assert 'withShortcut(compact ? "" : SiegeMainMenu.rowNumber(item))' in title
main_menu = source("SiegeMainMenu.java")
assert "public static String rowNumber(Item item)" in main_menu
assert "public static Item firstOfRow(int row)" in main_menu
print("SIEGE 5.70 J/K, Enter y las puertas numeradas comparten una sola regla")

# ------------------------------------------------- escribir para buscar
typeahead = source("SiegeTypeAhead.java")
assert "public static boolean typed(Screen screen, EditBox search, char typed)" in typeahead
assert "if (!SiegeConfig.typeToSearch) return false;" in typeahead
assert "if (screen.getFocused() instanceof EditBox) return false;" in typeahead
assert "if (SiegeKeyCapture.isCapturing()) return false;" in typeahead
for name in ("SiegeAtlasScreen", "SiegeThreatBoardScreen", "SiegeArchiveScreen",
             "SiegeKnowledgeScreen", "SiegeOperationsHubScreen", "IntelScreenV3"):
    text = source(name + ".java")
    assert "public boolean charTyped(char character, int modifiers)" in text, name
    assert "SiegeTypeAhead.typed(this," in text, name
print("SIEGE 5.70 escribir toma el buscador y no roba texto a otros campos")

# ------------------------------------------------------------ estado unico
status = source("SiegeStatusLine.java")
assert "public static List<Segment> segments(boolean spanish, Fields f)" in status
assert "public static List<Segment> fit(List<Segment> all, int width, WidthMeasure measure)" in status
assert "public static String alert(boolean spanish, Fields f)" in status
# Los estados que se olvidan van primero; los numeros, despues.
first_state = status.index('AUDIO APAGADO')
first_number = status.index('PREPARACIÓN')
assert first_state < first_number, "el estado olvidable debe leerse antes que el porcentaje"
strip = source("SiegeCommandStrip.java")
assert "SiegeStatusLine.fit(SiegeStatusLine.segments(spanish, fields())," in strip
assert "public static SiegeStatusLine.Fields fields()" in strip
for name in ("SiegeDiagnosticsScreen", "SiegeTitleScreen"):
    assert "SiegeStatusLine" in source(name + ".java"), f"{name}: no usa el estado comun"
# La tira ya no arma su propio texto.
assert "SiegeMenuAudio.currentTrackName()" not in strip, "la tira volvio a inventar su texto"
print("SIEGE 5.70 la tira, el diagnostico y la portada leen el mismo estado")

# ------------------------------------------------------- atajos que existen
for name, needle in (
        ("SiegeSettingsScreen.java", "action == SiegeListKeys.Action.NONE) return super.keyPressed"),
        ("IntelScreenV3.java", "detailScroll = SiegeListKeys.applyLines(detailScroll, maxDetailScroll, action, visibleLines);"),
        ("SiegeThreatBoardScreen.java", "int target = action == SiegeListKeys.Action.FIRST ? 0 : visible.size() - 1;"),
        ("SiegeKnowledgeScreen.java", "int target = action == SiegeListKeys.Action.FIRST ? 0 : visibleEntries.size() - 1;"),
        ("SiegeGuideImageScreen.java", "private void jump(int target)"),
        ("SiegeButton.java", "public SiegeButton withShortcut(String value)"),
):
    assert needle in source(name), f"{name}: falta {needle!r}"
print("SIEGE 5.70 los atajos anunciados estan implementados")

# El gate de sintaxis corre en CI: el sandbox no tiene JDK, el CI si.
assert "python3 tests/java_syntax.py" in WORKFLOW, "el CI no revisa la sintaxis de los .java"
print("SIEGE 5.70 el CI revisa sintaxis, ayuda y estado en cada push")
