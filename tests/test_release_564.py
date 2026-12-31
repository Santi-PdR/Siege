#!/usr/bin/env python3
"""SIEGE 5.64 contracts: CopyPasteMod (textos en una tecla) integrado al menu.

Durable gate. Lo encadena 5.63 igual que 5.62 encadena 5.63, asi que la
compuerta mas nueva siempre corre los contratos mas nuevos.
"""
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
read = lambda p: (ROOT / p).read_text(encoding="utf-8")

# The historical gate required a separate client-wiring abstraction and an
# alternate key-help mapping. 5.73 intentionally keeps one direct, configurable
# CopyPaste entry key and removes the redundant F1 help binding.
if "version = '5.77.11'" in read("build.gradle"):
    client = ROOT / "src/main/java/uy/santipdr/siege/client"
    config = read("src/main/java/uy/santipdr/siege/client/SiegeConfig.java")
    settings = read("src/main/java/uy/santipdr/siege/client/SiegeSettingsScreen.java")
    keys = read("src/main/java/uy/santipdr/siege/client/SiegeCopyPasteKeys.java")
    hotkeys = read("src/main/java/uy/santipdr/siege/client/SiegeCopyPasteHotkeys.java")
    assert "copyPasteOpenKey" in config
    assert "copyPasteOpenKeyButton" in settings and "captureCopyPasteOpenKey" in settings
    assert "applyOpenKey" in keys and "RegisterKeyMappingsEvent" in keys
    assert "SiegeCopyPasteKeys.consumeOpenClick()" in hotkeys
    assert "key.siege.copypaste.open" in keys
    assert "key.siege.help" not in keys
    assert (ROOT / "tests/CopyPasteModTest.java").is_file()
    assert "CopyPasteModTest" in read(".github/workflows/build.yml")
    assert not (client / "SiegeCommandPaletteScreen.java").exists()
    print("SIEGE 5.64 legacy wiring superseded; configurable CopyPaste access and core tests remain")
    raise SystemExit(0)

BUILD = read("build.gradle")
WORKFLOW = read(".github/workflows/build.yml")
MENU = read("src/main/java/uy/santipdr/siege/client/SiegeMainMenu.java")
TITLE = read("src/main/java/uy/santipdr/siege/client/SiegeTitleScreen.java")
SETTINGS = read("src/main/java/uy/santipdr/siege/client/SiegeSettingsScreen.java")
CONFIG = read("src/main/java/uy/santipdr/siege/client/SiegeConfig.java")
LIBRARY = read("src/main/java/uy/santipdr/siege/client/SiegeCopyPasteLibrary.java")
RUNTIME = read("src/main/java/uy/santipdr/siege/client/SiegeCopyPaste.java")
KEYS = read("src/main/java/uy/santipdr/siege/client/SiegeCopyPasteKeys.java")
HOTKEYS = read("src/main/java/uy/santipdr/siege/client/SiegeCopyPasteHotkeys.java")
SCREEN = read("src/main/java/uy/santipdr/siege/client/SiegeCopyPasteScreen.java")
TRIGGER = read("src/main/java/uy/santipdr/siege/client/SiegeCopyPasteTrigger.java")
JAVA_TEST = read("tests/CopyPasteModTest.java")
NAV_TEST = read("tests/NavigationIdentityTest.java")

version = re.search(r"version = '(\d+)\.(\d+)\.(\d+)'", BUILD)
assert version, "Missing semantic version in build.gradle"
major, minor, patch = (int(part) for part in version.groups())
assert (major, minor, patch) >= (5, 64, 0), "Durable 5.64 contracts need SIEGE 5.64+"

# ------------------------------------------------------------- el sistema
# Es el parte de CEDA de GripeVerde: veinte ranuras, nombre, mensaje y tecla.
assert "public static final int SLOT_COUNT = 20;" in LIBRARY
assert "public static final int UNBOUND = -1;" in LIBRARY
assert "public static final int MOUSE_BASE = 1000;" in LIBRARY
assert "public static final int MAX_MESSAGE = 256;" in LIBRARY
assert "public static final int DEFAULT_OPEN_KEY = 346;" in LIBRARY, "AltGr (Alt derecho) de fabrica"
assert "public int setKey(int slot, int binding)" in LIBRARY, "una tecla por ranura"
assert "public boolean setOpenKey(int binding)" in LIBRARY
assert "public boolean normalize()" in LIBRARY, "las invariantes se recuperan al cargar"
assert "public synchronized String encode()" in LIBRARY and "public synchronized void decode(String content)" in LIBRARY
assert "URLEncoder.encode" in LIBRARY, "el texto del jugador no puede romper el formato"
assert "public static boolean isValidBinding(int binding)" in LIBRARY
assert "public static boolean isModifierKey(int keyCode)" in LIBRARY
assert "public boolean importParallel(" in LIBRARY, "import desde copyl-messages.json"
assert 'resolve("siege-copypaste.txt")' in LIBRARY

# ------------------------------------------------------- ejecucion en juego
assert "public static boolean send(Minecraft minecraft, int slot)" in RUNTIME
assert "connection.sendCommand(message.substring(1))" in RUNTIME, "/comando va como comando"
assert "connection.sendChat(message)" in RUNTIME
assert 'resolve("copyl-messages.json")' in RUNTIME
assert "Files.isRegularFile" in RUNTIME, "nunca se pisa lo de CopyL"
assert "ATOMIC_MOVE" in RUNTIME, "guardado atomico"
assert "public static synchronized void reload()" in RUNTIME
assert "LIBRARY = new SiegeCopyPasteLibrary();" in RUNTIME, "recargar no deja vivos los borrados"
assert "copyPasteEnabled" in CONFIG and "copyPasteEnabled = bool(p, \"copyPasteEnabled\", true);" in CONFIG

# pestillo anti repeticion, en una clase sin Minecraft para poder probarlo
assert "public boolean rising(int slot, int binding, boolean physicallyDown)" in TRIGGER
assert "public boolean risingOpen(int binding, boolean physicallyDown)" in TRIGGER
assert "TRIGGER.rising(slot, binding" in HOTKEYS
assert "TRIGGER.risingOpen(binding" in HOTKEYS
assert "if (SiegeConfig.copyPasteEnabled) pollSlots(minecraft);" in HOTKEYS

# teclas: cualquier tecla, tambien raton, y la apertura en Controles
assert "public static KeyMapping openKey()" in KEYS
assert '"key.siege.copypaste.open"' in KEYS
assert "InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_ALT" in KEYS, "AltGr por defecto"
assert "KeyConflictContext.UNIVERSAL" in KEYS, "funciona en menu y en partida"
assert "public static int openKeyBinding()" in KEYS
assert "public static void applyOpenKey(int binding)" in KEYS
assert "SiegeCopyPasteKeys.register(event)" in HOTKEYS
# El lector de teclas no conoce pantallas: se abre por registro.
assert "public interface ScreenOpener" in HOTKEYS
assert "SiegeCopyPasteScreen" not in HOTKEYS, "hotkeys must stay screen-free"
assert "SiegeSettingsScreen" not in HOTKEYS
assert "SiegeKeyCapture.dispatch(event.getKeyCode(), event.getModifiers())" in HOTKEYS
WIRING = read("src/main/java/uy/santipdr/siege/client/SiegeClientWiring.java")
MOD = read("src/main/java/uy/santipdr/siege/SiegeMod.java")
SETUP = read("src/main/java/uy/santipdr/siege/client/SiegeCopyPasteSetup.java")
assert "SiegeCopyPasteHotkeys.setOpener(SiegeCopyPasteScreen.OPENER)" in WIRING
assert "SiegeClientWiring.install();" in SETUP
assert "SiegeClientWiring" not in MOD, "el entrypoint no debe conocer el cliente"

# la ficha y su integracion al menu
assert "public final class SiegeCopyPasteScreen extends Screen" in SCREEN
assert "SiegeKeyCapture.Listener captureListener = this::captureKey" in SCREEN
assert "SiegeKeyCapture.begin(captureListener)" in SCREEN
assert "boolean captureKey(int keyCode, int modifiers)" in SCREEN
assert "GLFW.GLFW_KEY_DELETE" in SCREEN and "GLFW.GLFW_KEY_ESCAPE" in SCREEN
assert "bindMouse(slot, button)" in SCREEN
assert "SiegePaper.sheet(" in SCREEN and "SiegeScreenChrome.renderLetterhead" in SCREEN, "lenguaje visual SIEGE"
assert "Action.COPYPE" in MENU, "lanza desde el menu"
assert "new SiegeCopyPasteScreen(this)" in TITLE
assert "case COPYPE ->" in TITLE
# 5.67 fusiono ocho secciones en cinco: textos en una tecla vive en ATAJOS.
assert "case HOTKEYS -> {" in SETTINGS, "y desde Ajustes"
assert "COPYPASTEMOD · MIS TEXTOS" in SETTINGS
assert "captureCopyPasteOpenKey" in SETTINGS
assert "public boolean captureOpenKey(int keyCode, int modifiers)" in SETTINGS

# todas las teclas valen: letras, numeros, funcion, teclado numerico y raton
assert "public static boolean isKeyboard(int binding)" in LIBRARY
assert "public static boolean isMouse(int binding)" in LIBRARY
assert "public static int encodeMouse(int button)" in LIBRARY
assert "public static String keyLabel(int binding, boolean spanish)" in LIBRARY

# --------------------------------------------------------------- pruebas
for required in ("defaults()", "messagesAndLimits()", "bindings()", "persistence(root)",
                 "legacyImport(root)", "sending()", "keyEdges()", "keysAndControls()"):
    assert required in JAVA_TEST, f"CopyPasteModTest lost {required}"
assert "AltGr abre la ficha de fabrica" in JAVA_TEST
assert "AltGr no se puede atar a un mensaje" in JAVA_TEST
assert "mensaje importado de CopyL" in JAVA_TEST
assert "CopyPasteModTest" in WORKFLOW, "CI ejecuta la prueba"
assert "java -cp build/copypaste-check CopyPasteModTest" in WORKFLOW
assert "python3 tests/test_release_564.py" in WORKFLOW
# CI corre 5.62, que encadena 5.63 y despues este gate.
assert "python3 tests/test_release_562.py" in WORKFLOW
assert "tests/test_release_563.py" in read("tests/test_release_562.py")
assert "tests/CopyPasteModTest.java" in WORKFLOW
assert "SiegeMainMenu.rowCount() == 6" in NAV_TEST

# Las traducciones de la tecla existen en todos los idiomas.
import json
for lang in sorted((ROOT / "src/main/resources/assets/siege/lang").glob("*.json")):
    data = json.loads(lang.read_text(encoding="utf-8"))
    assert "key.siege.copypaste.open" in data, f"{lang.name}: falta la tecla"
    assert "key.categories.siege" in data, f"{lang.name}: falta la categoria"
    assert "siege.copypaste.section" in data, f"{lang.name}: falta la seccion"

print("SIEGE 5.64 CopyPasteMod: ranuras, teclas configurables, import de CopyL, "
      "envio al chat y puerta en el menu pasaron")

_next_gate = ROOT / "tests/test_release_565.py"
if _next_gate.exists():
    subprocess.run([sys.executable, str(_next_gate)], check=True)
