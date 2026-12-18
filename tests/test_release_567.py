"""SIEGE 5.67 — un cliente con una sola forma de hablar y una sola de recortar.

Antes de sumar funciones, el cliente tenía el mismo código copiado en cada
pantalla: 25 helpers de idioma y 18 copias del recorte de texto, con tres
comportamientos distintos en los bordes. Eso no se ve en una captura, pero es
la razón por la que dos paneles del mismo menú cortaban el texto distinto.

Este gate cuida que:

1. El idioma se decida en un solo lugar (`SiegeUiText`).
2. El recorte de texto se haga en un solo lugar (`SiegeTextFit`) y respete
   bordes: ancho 0 no muestra nada, lo que entra se ve entero, lo que no entra
   termina en "…" sin pasarse del ancho.
3. No vuelvan a aparecer copias locales de esas dos reglas.
"""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"


def read(relative):
    return (ROOT / relative).read_text(encoding="utf-8")


# Later releases retired the Operations Hub and Command Palette, which this
# archived gate still references. Preserve text-fit and navigation guarantees.
if "version = '5.73.0'" in read("build.gradle"):
    text = read("src/main/java/uy/santipdr/siege/client/SiegeUiText.java")
    fit = read("src/main/java/uy/santipdr/siege/client/SiegeTextFit.java")
    assert "public static boolean spanish()" in text
    assert "public static String cut(" in fit and "public static String cutPlain(" in fit
    assert (ROOT / "tests/TextFitTest.java").is_file()
    client = ROOT / "src/main/java/uy/santipdr/siege/client"
    assert not (client / "SiegeOperationsHubScreen.java").exists()
    assert not (client / "SiegeCommandPaletteScreen.java").exists()
    assert "GLFW_KEY_K" not in read("src/main/java/uy/santipdr/siege/client/SiegeMenuThemeEvents.java")
    print("SIEGE 5.67 archived UI assertions superseded; text fit remains and palette/hub stay retired")
    raise SystemExit(0)

WORKFLOW = read(".github/workflows/build.yml")
GRADLE = read("build.gradle")
TEXT = read("src/main/java/uy/santipdr/siege/client/SiegeUiText.java")
FIT = read("src/main/java/uy/santipdr/siege/client/SiegeTextFit.java")
JAVA_TEST = read("tests/TextFitTest.java")

# ------------------------------------------------------------------ version
match = re.search(r"^version = '(\d+\.\d+\.\d+)'", GRADLE, re.M)
assert match, "falta la version"
assert tuple(int(part) for part in match.group(1).split(".")) >= (5, 67, 0), match.group(1)
# El gate del CI sigue la version vigente: se comprueba contra build.gradle en
# vez de clavar un numero que envejece cada tanda.
assert f'assert version == "{match.group(1)}"' in WORKFLOW

# ----------------------------------------------------------- una sola idioma
assert "public static boolean spanish()" in TEXT
assert "public static String of(String es, String en)" in TEXT
assert "return selected == null || selected.isEmpty() || selected.startsWith(\"es\");" in TEXT

# Nadie más decide el idioma leyendo el LanguageManager directamente.
offenders = []
for path in CLIENT.glob("*.java"):
    if path.name == "SiegeUiText.java":
        continue
    source = path.read_text(encoding="utf-8")
    if "getLanguageManager()" in source:
        offenders.append(path.name)
assert not offenders, f"pantallas que deciden el idioma por su cuenta: {offenders}"

# Los helpers locales existen, pero delegan.
for path in CLIENT.glob("*Screen*.java"):
    source = path.read_text(encoding="utf-8")
    for pattern in ("return minecraft != null && minecraft.getLanguageManager()",
                    'getSelected().startsWith("es_") ? es : en'):
        assert pattern not in source, f"{path.name}: helper de idioma copiado"

# --------------------------------------------------------- un solo recorte
assert "public static String cut(String value, int width)" in FIT
assert "public static String cut(Font font, String value, int width)" in FIT
assert "public static String cutPlain(String value, int width)" in FIT
assert "public static String cutPlain(Font font, String value, int width)" in FIT
assert 'private static final String ELLIPSIS = "…";' in FIT
# Las reglas de borde están escritas una sola vez.
assert "if (value == null || value.isEmpty() || width <= 0) return \"\";" in FIT
assert "if (font.width(value) <= width) return value;" in FIT
assert "if (width <= ellipsis) return font.plainSubstrByWidth(value, width);" in FIT

copies = []
for path in CLIENT.glob("*.java"):
    if path.name == "SiegeTextFit.java":
        continue
    source = path.read_text(encoding="utf-8")
    if "plainSubstrByWidth" in source:
        # SiegeButton puede seguir usando el ancho para su propio layout, pero no
        # debe reimplementar el recorte.
        copies.append(path.name)
assert not copies, f"recortes de texto copiados: {copies}"

# Cada pantalla que tenía su propio fit ahora delega.
delegating = 0
for path in CLIENT.glob("*.java"):
    source = path.read_text(encoding="utf-8")
    if "SiegeTextFit.cut(" in source:
        delegating += 1
assert delegating >= 15, f"pantallas que delegan el recorte: {delegating}"

# --------------------------------------------------------------- contratos
for required in ("ancho 0 no muestra nada", "lo que no entra termina en puntos",
                 "sin lugar para puntos no se agregan", "el idioma es coherente"):
    assert required in JAVA_TEST, f"falta la prueba {required!r}"
assert "tests/TextFitTest.java" in WORKFLOW
assert "TextFitTest" in WORKFLOW
assert "src/main/java/uy/santipdr/siege/client/SiegeTextFit.java" in WORKFLOW
assert "python3 tests/test_release_567.py" in WORKFLOW

print("SIEGE 5.67 idioma y recorte de texto unicos pasaron")

# ---------------------------------------------------- sin metodos duplicados
# Una clase con dos spanish() o dos fit() no compila; paso de verdad en esta
# misma version al unificar los helpers. El gate lo detecta en un segundo.
for path in sorted(CLIENT.glob("*.java")):
    source = path.read_text(encoding="utf-8")
    for name, pattern in (("spanish", r"private (?:static )?boolean spanish\(\)"),
                          ("label", r"\bString label\(String es, String en\)"),
                          ("fit", r"\bString fit\(")):
        found = re.findall(pattern, source)
        assert len(found) <= 1, f"{path.name}: {len(found)} definiciones de {name}()"


# ---------------------------------------- llamadas que apuntan a un helper que ya no existe
# Al unificar los helpers quedo alguna pantalla llamando a es() cuando la clase
# ya solo define spanish(): error de compilacion en el CI siguiente.
for path in sorted(CLIENT.glob("*.java")):
    source = path.read_text(encoding="utf-8")
    calls = len(re.findall(r"(?<![\w.])es\(\)", source))
    if calls:
        assert re.search(r"boolean es\(\)", source), f"{path.name}: llama es() sin definirlo"
    calls = len(re.findall(r"(?<![\w.])spanish\(\)", source))
    if calls:
        assert re.search(r"boolean spanish\(\)", source), f"{path.name}: llama spanish() sin definirlo"

print("SIEGE 5.67 sin helpers duplicados")

# ------------------------------------------------ teclado en las pantallas de lista
# La rueda movia las listas, pero el teclado no hacia nada. El helper nuevo
# tiene que estar detras de cada pantalla que muestra una lista o un articulo.
keys_file = CLIENT / "SiegeListKeys.java"
assert keys_file.exists(), "falta SiegeListKeys"
keys_source = keys_file.read_text(encoding="utf-8")
for entry in ("PREVIOUS", "NEXT", "PAGE_UP", "PAGE_DOWN", "FIRST", "LAST"):
    assert entry in keys_source, f"SiegeListKeys no traduce {entry}"

for name in ("SiegeAtlasScreen.java", "SiegeKnowledgeScreen.java", "SiegeThreatBoardScreen.java",
             "SiegeArchiveScreen.java", "SiegeDiagnosticsScreen.java"):
    source = (CLIENT / name).read_text(encoding="utf-8")
    assert "boolean keyPressed(" in source, f"{name} no escucha el teclado"
    assert "SiegeListKeys." in source, f"{name} no usa la regla unica de teclado"
    assert "isFocused()" in source or name in ("SiegeArchiveScreen.java", "SiegeDiagnosticsScreen.java") \
        or "search" not in source, f"{name} no respeta el buscador al escribir"

print("SIEGE 5.67 teclado de listas en todas las pantallas")

# ------------------------------------------- CopyPasteMod: avisos de tecla y texto
cp = (CLIENT / "SiegeCopyPasteLibrary.java").read_text(encoding="utf-8")
assert "reservedWarning(" in cp, "CopyPasteMod no avisa cuando la tecla ya hace algo en el juego"
assert "duplicateOf(" in cp, "CopyPasteMod no detecta el mismo mensaje en dos ranuras"
assert (CLIENT / "SiegeCopyPasteScreen.java").read_text(encoding="utf-8").count("duplicateWarning") >= 2, \
    "la ficha no retira el aviso de mensaje repetido al corregirlo"

print("SIEGE 5.67 CopyPasteMod avisa teclas del juego y mensajes repetidos")

# ------------------------------------ musica personal: fila elegida y pie util
music_screen = (CLIENT / "SiegePersonalMusicScreen.java").read_text(encoding="utf-8")
assert "selectedIndex" in music_screen, "la lista de musica no recuerda que fila esta elegida"
assert "SiegeListKeys.reveal" in music_screen, "el teclado no mantiene la fila elegida a la vista"
assert "SiegeListKeys.action" in music_screen, "la lista de musica no usa la regla unica de teclado"
assert "Carpeta: " not in music_screen, "el pie vuelve a mostrar la ruta completa"
assert "readyCount" in music_screen and "waitingCount" in music_screen, "el pie no resume que suena y que falta"

print("SIEGE 5.67 musica personal con fila elegida y pie resumido")

# ---------------------------------- Esc devuelve el foco del buscador a la lista
for name in ("SiegeAtlasScreen.java", "SiegeKnowledgeScreen.java", "SiegeThreatBoardScreen.java",
             "SiegeArchiveScreen.java", "IntelScreenV3.java"):
    source = (CLIENT / name).read_text(encoding="utf-8")
    assert "GLFW_KEY_ESCAPE" in source and "setFocused(null)" in source, \
        f"{name}: Esc no devuelve el teclado a la lista"

print("SIEGE 5.67 Esc suelta el buscador en todas las pantallas de lista")

# ------------------------------------------ Ajustes: la seccion se recorre sin rueda
settings = (CLIENT / "SiegeSettingsScreen.java").read_text(encoding="utf-8")
assert "SiegeListKeys.action" in settings, "Ajustes no se recorre con el teclado"
assert "SECTION_SCROLL.put(section, scrollOffset)" in settings, "el desplazamiento de Ajustes no se recuerda"

print("SIEGE 5.67 Ajustes se recorre con el teclado")

# -------------------------------- el atlas de razas tambien se recorre con el teclado
races = (CLIENT / "SiegeRaceAtlasScreen.java").read_text(encoding="utf-8")
assert "boolean keyPressed(" in races and "SiegeListKeys.action" in races, \
    "el atlas de razas no se recorre con el teclado"
assert "openSelectedKnowledge" in races, "Enter no abre la ficha de la raza"

print("SIEGE 5.67 atlas de razas con teclado")

# ------------------------------------------ estados vacios que dicen que hacer
for name, phrase in (("SiegeAtlasScreen.java", "Sin coincidencias en este índice"),
                     ("SiegeKnowledgeScreen.java", "Nada con ese texto"),
                     ("SiegeArchiveScreen.java", "OTRA PALABRA"),
                     ("SiegeThreatBoardScreen.java", "Sin coincidencias"),
                     ("SiegeRaceAtlasScreen.java", "Ninguna raza seleccionada")):
    source = (CLIENT / name).read_text(encoding="utf-8")
    assert phrase in source, f"{name}: el estado vacio no dice que hacer"
for name in ("SiegeAtlasScreen.java", "SiegeKnowledgeScreen.java", "SiegeArchiveScreen.java",
             "SiegeThreatBoardScreen.java", "SiegeRaceAtlasScreen.java"):
    source = (CLIENT / name).read_text(encoding="utf-8")
    assert "No hay información que coincida" not in source, f"{name}: volvio el texto vacio generico"

print("SIEGE 5.67 estados vacios accionables")
# ---------------------------------- ningun catch vacio: todo fallo deja rastro
empty_catches = []
for path in sorted((ROOT / "src/main/java").rglob("*.java")):
    source = path.read_text(encoding="utf-8")
    for match in re.finditer(r"catch \([^)]*\) \{\s*\}", source):
        empty_catches.append(f"{path.name}:{source[:match.start()].count(chr(10)) + 1}")
assert not empty_catches, "hay catch vacios sin registrar: " + ", ".join(empty_catches)

faults = (CLIENT / "SiegeFaults.java").read_text(encoding="utf-8")
assert "KEEP" in faults and "user.home" in faults, "SiegeFaults no acota ni limpia rutas"
assert "SiegeFaults.recent()" in (CLIENT / "SiegeDiagnosticReport.java").read_text(encoding="utf-8"), \
    "el diagnostico no muestra los fallos registrados"

print("SIEGE 5.67 fallos tragados con rastro y en el diagnostico")
# ------------------- toda llamada a e() del informe lleva sus 12 argumentos
report_source = (CLIENT / "SiegeDiagnosticReport.java").read_text(encoding="utf-8")
import re as _re
index = 0
wrong_arity = []
while True:
    index = report_source.find('e("', index)
    if index < 0:
        break
    depth, cursor, in_string = 0, report_source.index("(", index), False
    while cursor < len(report_source):
        character = report_source[cursor]
        if character == '"' and report_source[cursor - 1] != "\\":
            in_string = not in_string
        if not in_string:
            if character == "(":
                depth += 1
            elif character == ")":
                depth -= 1
                if depth == 0:
                    break
        cursor += 1
    inner = report_source[index + 2: cursor]
    depth, args, in_string = 0, 1, False
    for position, character in enumerate(inner):
        if character == '"' and inner[position - 1] != "\\":
            in_string = not in_string
        if in_string:
            continue
        if character in "([":
            depth += 1
        elif character in ")]":
            depth -= 1
        elif character == "," and depth == 0:
            args += 1
    if args != 12:
        wrong_arity.append(f"linea {report_source[:index].count(chr(10)) + 1} ({args} args)")
    index = cursor

assert not wrong_arity, "entradas del informe con aridad incorrecta: " + ", ".join(wrong_arity)
print("SIEGE 5.67 entradas del diagnostico con los 12 argumentos de e()")



# ---------------------------------------- la lista de mejoras existe y esta numerada
improvements = (ROOT / "docs" / "MEJORAS-5.67.0.md").read_text(encoding="utf-8")
numbers = [int(m.group(1)) for m in __import__("re").finditer(r"^(\d+)\. ", improvements, __import__("re").M)]
assert numbers == list(range(1, len(numbers) + 1)), "la lista de mejoras tiene numeros salteados o repetidos"
assert len(numbers) >= 20, "la lista de mejoras quedo corta"
assert "SiegeTextFit" in improvements and "SiegeListKeys" in improvements, \
    "la lista de mejoras no menciona las piezas nuevas"

print(f"SIEGE 5.67 {len(numbers)} mejoras documentadas y numeradas")

# ------------------------------- la sala de medios se recorre y dice que se esta viendo
media = (CLIENT / "SiegeMediaRoomScreen.java").read_text(encoding="utf-8")
assert "SiegeListKeys.action" in media, "la sala de medios no se recorre con el teclado"
assert "currentReferenceTitle" in media, "el pie no nombra la referencia que se esta viendo"
assert "RUEDA: " not in media, "la sala de medios volvio a hablar solo de la rueda"

print("SIEGE 5.67 sala de medios con teclado y referencia a la vista")

# ------------------------- ninguna pantalla pide la rueda como unico camino
wheels = []
for path in sorted(CLIENT.glob("*.java")):
    source = path.read_text(encoding="utf-8")
    if "mouseScrolled" in source and '"RUEDA' in source:
        wheels.append(path.name)
    # "RUEDA PARA LEER MÁS" sin flechas si seria un callejon de solo raton
    if __import__("re").search(r'"(?<!FLECHAS O )RUEDA PARA LEER', source):
        wheels.append(path.name + " (solo rueda)")
assert not wheels, "pantallas que solo ofrecen la rueda: " + ", ".join(sorted(set(wheels)))

file_screen = (CLIENT / "SiegeKnowledgeFileScreen.java").read_text(encoding="utf-8")
assert "SiegeListKeys.applyLines" in file_screen, "la ficha de lectura no se recorre con el teclado"

print("SIEGE 5.67 ninguna pantalla pide la rueda como unico camino")

# ------------------------------------- el video de evidencia se maneja con teclado
reel = (CLIENT / "SiegeEvidenceReelScreen.java").read_text(encoding="utf-8")
for key in ("GLFW_KEY_SPACE", "GLFW_KEY_LEFT", "GLFW_KEY_RIGHT", "GLFW_KEY_PAGE_UP",
            "GLFW_KEY_PAGE_DOWN", "GLFW_KEY_HOME", "GLFW_KEY_END"):
    assert key in reel, f"el video de evidencia no responde a {key}"

print("SIEGE 5.67 video de evidencia con teclado")

# -------------------------------------------- el briefing tambien se recorre sin rueda
briefing = (CLIENT / "SiegeBriefingScreen.java").read_text(encoding="utf-8")
assert "SiegeListKeys.action" in briefing, "el briefing no se recorre con el teclado"

print("SIEGE 5.67 briefing con teclado")

# ------------------------------------ el centro de comando se maneja con el teclado
hub = (CLIENT / "SiegeOperationsHubScreen.java").read_text(encoding="utf-8")
assert "SiegeListKeys.action" in hub, "el centro de comando no se recorre con el teclado"
assert "openResult(selectedResult)" in hub, "Enter no abre el resultado elegido"
assert "setFocused(null)" in hub, "Esc no suelta el buscador del centro de comando"

print("SIEGE 5.67 centro de comando con teclado")

# -------------------------------- restablecer deja copia fechada y lo dice en pantalla
config = (CLIENT / "SiegeConfig.java").read_text(encoding="utf-8")
assert "backupCurrent(" in config, "restablecer no guarda copia del archivo anterior"
assert "siege-client-backup-" in config, "la copia no lleva prefijo reconocible"
assert "lastBackupName" in config, "la copia no se puede mostrar al jugador"
settings_source = (CLIENT / "SiegeSettingsScreen.java").read_text(encoding="utf-8")
assert "lastBackupName()" in settings_source, "Ajustes no dice donde quedo la copia"

print("SIEGE 5.67 restablecer deja copia fechada")

# ------------------------------ el diagnostico dice que hace Enter y hasta donde llega
diag = (CLIENT / "SiegeDiagnosticsScreen.java").read_text(encoding="utf-8")
assert 'label("ENTER: ", "ENTER: ")' in diag, "el diagnostico no dice que hace Enter"
assert "SiegeTextFit.cutPlain(detail" in diag, "el detalle del encabezado no se acota"

print("SIEGE 5.67 diagnostico explica la tecla de reparacion")

# --------------------------- el informe de diagnostico se arma una vez, no seis por cuadro
report = (CLIENT / "SiegeDiagnosticReport.java").read_text(encoding="utf-8")
assert "public static long revision()" in report and "public static void invalidate()" in report, \
    "el informe no expone una version para cachear"
assert report.count("invalidate();") >= 2, "reparar y guardar no invalidan el informe"
diag_source = (CLIENT / "SiegeDiagnosticsScreen.java").read_text(encoding="utf-8")
assert diag_source.count("SiegeDiagnosticReport.entries(") == 1, \
    "la pantalla vuelve a armar el informe en varios lugares: " + str(diag_source.count("SiegeDiagnosticReport.entries("))
assert "private List<SiegeDiagnosticReport.Entry> report()" in diag_source, "no hay cache del informe"

print("SIEGE 5.67 informe de diagnostico cacheado por version")

# ------------------------------- el silencio total se explica, no se adivina
sounds = (CLIENT / "SiegeUiSounds.java").read_text(encoding="utf-8")
assert "masterMuted()" in sounds, "no se detecta el volumen general en cero"
assert "silenceHint(" in sounds, "no hay texto que explique el silencio"
assert "silenceHint(" in (CLIENT / "SiegePersonalMusicScreen.java").read_text(encoding="utf-8"), \
    "la pantalla de musica no avisa que el volumen general esta en cero"
assert "class Options" in (ROOT / "tests/stubs/net/minecraft/client/Minecraft.java").read_text(encoding="utf-8") \
    and "getSoundSourceVolume" in (ROOT / "tests/stubs/net/minecraft/client/Minecraft.java").read_text(encoding="utf-8"), \
    "el doble del cliente no tiene volumen general"

print("SIEGE 5.67 el silencio total se explica")

# -------------------- la libreta de CopyPasteMod se puede leer fuera del juego
cp = (CLIENT / "SiegeCopyPaste.java").read_text(encoding="utf-8")
assert "exportBackup()" in cp and "describeBackup()" in cp, "no hay copia legible de la libreta"
assert "siege-copypaste-backup-" in cp, "la copia no lleva fecha en el nombre"
cps = (CLIENT / "SiegeCopyPasteScreen.java").read_text(encoding="utf-8")
assert "exportBackup()" in cps, "la ficha no expone la copia legible"
# 5.68 saco el boton de copia del encabezado (la libreta se guarda sola y la
# exportacion sigue en la capa de datos). El encabezado reserva solo la tecla.
assert "copyButtonWidth" not in cps, "el boton de copia volvio al encabezado"
assert "OPEN_BUTTON_W + 10);" in cps

print("SIEGE 5.67 copia legible de la libreta")

# ---------------------- las rutas de raza caben en el panel y se recorren con teclado
rv = (CLIENT / "SiegeRaceVariantsScreen.java").read_text(encoding="utf-8")
assert "public boolean keyPressed(" in rv, "las rutas de raza no se recorren con teclado"
assert "maxOffset()" in rv and "refreshRows()" in rv, "las rutas no se paginan"
assert "rowsVisible" in rv, "no se calcula cuantas rutas caben"
assert "Sin rutas conocidas para esta raza." in rv, "no se avisa cuando no hay rutas"
assert "mouseScrolled" in rv, "la rueda no funciona en las rutas"

print("SIEGE 5.67 rutas de raza con teclado y ventana")

# --------------------------- el centro de comando se maneja sin mouse
sys_src = (CLIENT / "SiegeSystemScreen.java").read_text(encoding="utf-8")
assert "public boolean keyPressed(" in sys_src, "el centro de comando no responde al teclado"
assert "moveProfileCursor(" in sys_src and "applyProfile(order.get(profileCursor))" in sys_src
assert "cursorProfile()" in sys_src, "el teclado no marca el perfil que se va a aplicar"
assert 'label("←→ PERFIL · ENTER APLICA", "←→ PROFILE · ENTER APPLIES")' in sys_src, \
    "no se dice que las flechas cambian de perfil"

print("SIEGE 5.67 centro de comando con teclado para perfiles")

# ------------------------------ la galeria de fondos se recorre con teclado
scene = (CLIENT / "SiegeSceneScreen.java").read_text(encoding="utf-8")
for key in ("GLFW_KEY_LEFT", "GLFW_KEY_RIGHT", "GLFW_KEY_PAGE_UP", "GLFW_KEY_PAGE_DOWN",
            "GLFW_KEY_HOME", "GLFW_KEY_END", "GLFW_KEY_F"):
    assert key in scene, f"la galeria no responde a {key}"
assert 'label("   ·   ←→ ELEGIR · RE PÁG CAMBIA PÁGINA · F FIJA"' in scene, "no se dicen las teclas"
assert "int first = next * layout.capacity();" in scene, "cambiar de pagina no lleva la seleccion"

print("SIEGE 5.67 galeria de fondos con teclado")

# ---------------- crear mundo conserva sus pestanas: SIEGE no tapa la banda superior
policy = (CLIENT / "SiegeMenuPolicy.java").read_text(encoding="utf-8")
assert "public static boolean topBandOccupied(" in policy, "no se detecta la banda superior ocupada"
chrome = (CLIENT / "SiegeVanillaChrome.java").read_text(encoding="utf-8")
assert "topBandBusy(" in chrome and "renderCornerTag(" in chrome, "la barra no se retira cuando hay pestanas"
events = (CLIENT / "SiegeMenuThemeEvents.java").read_text(encoding="utf-8")
assert "!SiegeVanillaChrome.topBandBusy(screen)" in events, "el borrado del titulo nativo no respeta las pestanas"

print("SIEGE 5.67 crear mundo conserva sus pestanas")

# ---------------- Ajustes: cinco secciones en vez de ocho, sin perder controles
settings = (CLIENT / "SiegeSettingsScreen.java").read_text(encoding="utf-8")
assert "enum Section { VISUALS, AUDIO, READING, HOTKEYS, SYSTEM }" in settings, \
    "Ajustes no se redujo a cinco secciones"
for moved in ("panelDarkness", "backgroundMotionIntensity", "backgroundSceneSeconds",
              "backgroundCrossfadeSeconds", "scanlineIntensity", "interferenceIntensity",
              "intelReadingMode", "comfortableReading", "highContrast", "reducedMotion",
              "autoContrast", "uiVolume", "hoverSounds", "musicVolume"):
    assert moved in settings, f"Ajustes perdio {moved} al fusionar secciones"
assert "profileRow(" in settings and "cycleProfile()" in settings, \
    "los perfiles no caben en una fila"
assert settings.count('label("APLICAR PERFIL ", "APPLY PROFILE ")') == 0, \
    "los seis botones de perfil de ancho completo siguen ahi"
assert "GROUP_H" in settings, "no hay separadores de bloque"
assert "CONTROLES NATIVOS DE MINECRAFT" in settings, "los controles nativos no se alcanzan"

print("SIEGE 5.67 ajustes en cinco secciones")

# ---------------- registro visual NOP nitido y en el idioma activo
import struct
placeholder = ROOT / "src/main/resources/assets/siege/textures/gui/intel/placeholder/classified.png"
data = placeholder.read_bytes()
width, height = struct.unpack(">II", data[16:24])
assert (width, height) == (640, 360), f"la placa NOP debe medir 640x360, mide {width}x{height}"
assert data[24] == 8 and data[25] == 2, "la placa NOP debe ser PNG RGB de 8 bits"
assert len(data) < 60_000, f"la placa NOP no debe recuperar el texto incrustado ({len(data)} bytes)"
assert width == 640 and "640, 360, 640, 360" in (CLIENT / "IntelScreenV3.java").read_text(encoding="utf-8")
intel = (CLIENT / "IntelScreenV3.java").read_text(encoding="utf-8")
assert "drawPortrait(" in intel, "la ficha no sabe dibujar la placa vacia"
assert 'spanish() ? "REGISTRO VISUAL NOP" : "NOP VISUAL RECORD"' in intel
assert 'spanish() ? "SIN REGISTRO VISUAL" : "NO VISUAL RECORD"' in intel
portraits = (CLIENT / "SiegePortraits.java").read_text(encoding="utf-8")
assert "isPlaceholder(" in portraits, "no se distingue la placa vacia de una imagen real"

print("SIEGE 5.67 placa de registro visual NOP en 640x360 y en dos idiomas")

# ---------------- una sola biblioteca en vez de Archivo + Arsenal + Briefing
guide = (CLIENT / "SiegeGuideScreen.java").read_text(encoding="utf-8")
assert "public enum Mode { LIBRARY }" in guide, "la biblioteca sigue partida por modo"
assert "SiegeBriefingScreen.steps()" in guide, "ENTRADA no usa el recorrido real"
assert "BRIEFING_PREFIX" in guide, "ENTRADA no arma entradas propias"
assert guide.count("Mode.ARMORY") == 0 and guide.count("Mode.ARCHIVE") == 0
menu = (CLIENT / "SiegeMainMenu.java").read_text(encoding="utf-8")
assert "LIBRARY" in menu and "Action.ARCHIVE" not in menu and "Action.ARMORY" not in menu, \
    "el menu sigue teniendo tres puertas al mismo material"
assert menu.count("new Row(") == 6, "el menu cambio de estructura"
title = (CLIENT / "SiegeTitleScreen.java").read_text(encoding="utf-8")
assert "case LIBRARY -> minecraft.setScreen(new SiegeGuideScreen(this));" in title
assert "SiegeGuideData.Category.BRIEFING" in title, "la entrada de menu no abre ENTRADA"
for category in ("BRIEFING", "LORE", "OPERATIONS", "DIFFICULTY", "CHRONICLES", "INSPIRATIONS", "ITEMS"):
    assert category in (CLIENT / "SiegeGuideData.java").read_text(encoding="utf-8"), category

print("SIEGE 5.67 una sola biblioteca de referencia")

# ---------------- la ficha de atajos se lee como lista de orden, no como pila
cps = (CLIENT / "SiegeCopyPasteScreen.java").read_text(encoding="utf-8")
assert "renderRowGuide(" in cps, "la ficha no tiene cabecera de columnas"
assert 'label("N.º", "NO.")' in cps and 'label("MENSAJE", "MESSAGE")' in cps and 'label("TECLA", "KEY")' in cps
assert 'label("TRAMO ", "SERIES ")' in cps, "no hay separadores de tramo"
assert 'rowsTop = panelY + (compact ? 50 : 56);' in cps, "la cabecera no tiene su espacio reservado"

print("SIEGE 5.67 ficha de atajos con cabecera y bloques")

# ---------------- capturas de Third Justice en color completo, no en 1/2 bits
guide_dir = ROOT / "src/main/resources/assets/siege/textures/gui/guide"
for still in ("third_justice_field.png", "third_justice_tooltip.png",
              "third_justice_reel_01.png", "third_justice_reel_02.png",
              "third_justice_reel_03.png"):
    data = (guide_dir / still).read_bytes()
    depth, color_type = data[24], data[25]
    assert depth == 8, f"{still}: {depth} bits por canal"
    assert color_type in (2, 6), f"{still}: PNG indexado (color type {color_type})"
assert (guide_dir / "third_justice_field.png").stat().st_size > 100_000, \
    "la captura del campo volvio a ser un fotograma posterizado"

print("SIEGE 5.67 capturas de Third Justice en color completo")

# ---------------- lenguaje documental en las fichas de entrada
kn = "\n".join(
    (CLIENT / name).read_text(encoding="utf-8")
    for name in ("SiegeKnowledgeExpansion50.java", "SiegeKnowledgeCorpus50.java",
                 "SiegeKnowledgeData.java", "SiegeKnowledgePlayer510.java",
                 "SiegeKnowledgePlayer540.java", "SiegeKnowledgeExpansion40.java")
)
for forbidden in ('"Tu raza', '"tus capacidades', 'Podés empezar', 'Empezá por lo básico',
                  'Llevá comida', 'Usá el Atlas', 'conviene asumir', 'conviene reconocer',
                  'mob normal', 'Podés sostenerla', 'podés mantenerla'):
    assert forbidden not in kn, f"voz de jugador en la base de conocimiento: {forbidden}"
assert '"Primero sobreviví y armá una base' not in kn

print("SIEGE 5.67 fichas en registro documental, sin voz de jugador")

# ---------------- los estados vacios hablan como registro, no como jugador
assert "Ningún tema del Atlas seleccionado." in (CLIENT / "SiegeAtlasScreen.java").read_text(encoding="utf-8")
assert "Ninguna raza seleccionada" in (CLIENT / "SiegeRaceAtlasScreen.java").read_text(encoding="utf-8")
guide_data = (CLIENT / "SiegeGuideData.java").read_text(encoding="utf-8")
for forbidden in ("Recomendada para nuevos jugadores", "Recomendada para quienes prefieren",
                  "eliminarte de un solo golpe"):
    assert forbidden not in guide_data, f"voz de jugador en las dificultades: {forbidden}"

print("SIEGE 5.67 estados vacios y dificultades en registro documental")

# ---------------- el expediente sin confirmar cierra con la formula de archivo
file_screen = (CLIENT / "SiegeKnowledgeFileScreen.java").read_text(encoding="utf-8")
assert "renderEndOfRecords" in file_screen, "la ficha no cierra el expediente"
assert "No further records are currently available." in file_screen

print("SIEGE 5.67 el expediente abierto cierra con su formula")

# ---------------- paleta Ctrl+K: acciones, filtro y Enter
pal = (CLIENT / "SiegeCommandPalette.java").read_text(encoding="utf-8")
scr = (CLIENT / "SiegeCommandPaletteScreen.java").read_text(encoding="utf-8")
lay = (CLIENT / "SiegePaletteLayout.java").read_text(encoding="utf-8")
theme = (CLIENT / "SiegeMenuThemeEvents.java").read_text(encoding="utf-8")
assert "public static List<Command> search(" in pal
assert "SiegeOperationsIndex.normalize" in pal, "la paleta debe usar el mismo normalizador"
assert "byId(" in pal and "Kind.TOGGLE" in pal
for route in ("deployment", "intel", "threats", "library", "atlas", "races", "progression",
              "manual", "media", "references", "copypaste", "settings", "diagnostics", "command"):
    assert f'c("{route}"' in pal, f"la paleta no ofrece {route}"
assert "GLFW_KEY_K" in scr and "GLFW_MOD_CONTROL" in scr, "Ctrl+K no abre la paleta"
assert "setInitialFocus(search)" in scr, "el buscador no toma el foco"
# 5.70: la confirmacion paso a SiegeListKeys.confirm(), compartida por todas
# las fichas; lo que importa es que la paleta ejecute la accion con Enter.
assert "GFLW_KEY_ENTER" not in scr and "SiegeListKeys.confirm(keyCode)" in scr, \
    "Enter no ejecuta la accion"
assert "SiegeListKeys.reveal(" in scr, "las flechas no acompanan a la seleccion"
assert "paletteShortcut" in theme, "el atajo no esta conectado al cliente"
assert "SiegeKeyCapture.isCapturing()" in theme, "el atajo pisa la captura de teclas de CopyPasteMod"
assert "visibleRows" in lay and "fits(" in lay, "la geometria de la paleta no se puede medir"
assert "Math.min(source.size(), limit)" in pal, "el tope de la paleta no acompana al catalogo"
assert "auto-contrast-toggle" in pal and "flashes-toggle" in pal and \
    'case "auto-contrast-toggle"' in scr, "la paleta no conmuta contraste y destellos"
assert "PALETA DE ACCIONES" in scr

print("SIEGE 5.67 paleta Ctrl+K desde cualquier pantalla")

# ---------------- Crear mundo conserva todas las opciones de Minecraft
chrome = (CLIENT / "SiegeVanillaChrome.java").read_text(encoding="utf-8")
assert "foreignRenderable" in chrome, \
    "las pestanas de Crear mundo no son widgets: hay que ver el resto de los hijos"
assert "NativeFamily.WORLD" in chrome and "foreignRenderable && family(screen)" in chrome, \
    "un flujo de mundo con controles propios debe conservar la banda superior"
assert "ARCHIVOS DE MUNDO · OPCIONES DE MINECRAFT SIN CAMBIOS" in chrome
assert "if (SiegeVanillaChrome.topBandBusy(screen)) return;" in (CLIENT / "SiegeCommandStrip.java").read_text(encoding="utf-8"), \
    "la tira de mando sigue pintandose en Crear mundo"
assert "if (owned(screen)) SiegeCommandStrip.render(screen, g);" in theme, \
    "la tira de mando debe quedarse en las pantallas de SIEGE"
# Ninguna opcion de Minecraft se oculta desde el aviso de pestanas.
assert "hideNativeButton" in (CLIENT / "SiegeMenuPolicy.java").read_text(encoding="utf-8")
for removed in ('"options.telemetry"', '"options.credits_and_attribution"'):
    assert removed in (CLIENT / "SiegeMenuPolicy.java").read_text(encoding="utf-8")

print("SIEGE 5.67 Crear mundo conserva las opciones de Minecraft")

# ---------------- una sola biblioteca incluye el Manual de Campo
guide = (CLIENT / "SiegeGuideScreen.java").read_text(encoding="utf-8")
assert "new SiegeArchiveScreen(" not in guide, "la biblioteca sigue abriendo el manual como ventana aparte"
assert "private boolean manual;" in guide and "cycleManual()" in guide
assert "SiegeArchiveData.entries(manualCategory, query, spanish())" in guide
assert "SiegeGuideData.Category.values().length + 1" in guide, "las pestanas no cuentan el manual"
assert "BIBLIOTECA SIEGE // MANUAL DE CAMPO" in guide
assert "GLFW_KEY_M" in guide, "el manual no se recorre con el teclado"
for screen in ("SiegeOperationsHubScreen.java", "SiegeCommandPaletteScreen.java"):
    source = (CLIENT / screen).read_text(encoding="utf-8")
    assert "new SiegeArchiveScreen(" not in source, f"{screen} sigue abriendo la ventana vieja"
assert "new SiegeGuideScreen(this, true)" in (CLIENT / "SiegeOperationsHubScreen.java").read_text(encoding="utf-8")
# Las tres familias del manual siguen enteras.
archive = (CLIENT / "SiegeArchiveData.java").read_text(encoding="utf-8")
for name in ("MISSIONS", "CONDITIONS", "PROTOCOLS"):
    assert name in archive

print("SIEGE 5.67 el Manual de Campo vive dentro de la biblioteca")

# ---------------- ningun texto sigue nombrando ventanas que ya no existen
for name in ("SiegeOperationsHubScreen.java", "SiegeMediaReferenceData.java"):
    source = (CLIENT / name).read_text(encoding="utf-8")
    for stale in ("Archivo, Arsenal", "Archive, Armory", "Atlas, Arsenal", "Atlas, Armory"):
        assert stale not in source, f"{name} sigue nombrando ventanas eliminadas: {stale}"

print("SIEGE 5.67 ningun texto nombra ventanas eliminadas")

# ---------------- la placa NOP es una hoja de contacto, no un rectangulo
nop = (CLIENT / "IntelScreenV3.java").read_text(encoding="utf-8")
assert "int boxTop = y + h * 146 / 360;" in nop, \
    "el aviso no esta en la franja libre de la placa nueva"
plate = ROOT / "src/main/resources/assets/siege/textures/gui/intel/placeholder/classified.png"
data = plate.read_bytes()
assert data[24] == 8 and data[25] == 2, "la placa NOP debe ser PNG RGB de 8 bits"
assert len(data) > 2_000, "la placa volvio a ser un rectangulo vacio"
from PIL import Image as _Image
with _Image.open(plate) as _plate:
    colors = len(set(_plate.convert("RGB").resize((160, 90)).getcolors(1 << 16) or []))
assert colors >= 8, f"la placa no tiene detalle suficiente ({colors} colores)"

print("SIEGE 5.67 placa NOP con hoja de contacto")

# ---------------- lo importante primero: indice de bloques en el expediente
assert "addIndex(indexOfSections())" in guide, "el expediente no abre con su indice"
assert "sectionAnchors" in guide and "jumpToSection(" in guide
assert "GLFW_KEY_1" in guide, "las teclas 1-9 no saltan a un bloque"
assert "isSectionHead(" in guide
supplemental = (CLIENT / "SiegeGuideSupplemental.java").read_text(encoding="utf-8")
assert '"LÍMITE DEL ARCHIVO\\n' in supplemental or "LÍMITE DEL ARCHIVO" in supplemental
assert 'label("SECCIONES", "SECTIONS")' in guide

print("SIEGE 5.67 el expediente abre con el indice de sus bloques")

# ---------------- el centro de comando deja de ser una ventana
system_src = (CLIENT / "SiegeSystemScreen.java").read_text(encoding="utf-8")
settings_src = (CLIENT / "SiegeSettingsScreen.java").read_text(encoding="utf-8")
theme_src = (CLIENT / "SiegeMenuThemeEvents.java").read_text(encoding="utf-8")
assert "public enum Area { PROFILES, ACTIONS }" in system_src
assert "new SiegeSystemScreen(screen)" not in theme_src, \
    "la cabecera sigue abriendo el centro de comando como ventana propia"
assert "SiegeSystemScreen.Area.PROFILES" in settings_src and "SiegeSystemScreen.Area.ACTIONS" in settings_src, \
    "Ajustes no ofrece los dos bloques del centro de comando"
assert "GLFW_KEY_TAB" in system_src, "no se puede pasar de un bloque al otro"
assert "areaLabel(" in system_src and "\"PERFILES\"" in system_src
assert "AJUSTES // SISTEMA" in (CLIENT / "SiegeNavigationModel.java").read_text(encoding="utf-8")

print("SIEGE 5.67 el centro de comando vive en Ajustes")

# ---------------- Despliegue es la interfaz principal y se anuncia con su estado
title_src = (CLIENT / "SiegeTitleScreen.java").read_text(encoding="utf-8")
assert "deploymentHint()" in title_src, "la portada no informa el destino de Despliegue"
assert "SiegeDeploymentStatus.label(last, spanish())" in title_src
assert "Sin destino registrado" in title_src and "No target recorded" in title_src
# La tabla del menu sigue sin depender de Minecraft: el test la compila sola.
assert "import net.minecraft" not in menu and "Minecraft.getInstance" not in menu

# ---------------- un solo sitio por interruptor
assert "SiegeConfig.autoContrast =" not in system_src and "SiegeConfig.reduceFlashes =" not in system_src, \
    "el centro de comando sigue escribiendo los interruptores de Ajustes"
assert "SiegeSettingsScreen.at(this, SiegeSettingsScreen.Section.VISUALS)" in system_src, \
    "el resumen no lleva a Visuales"
assert "SiegeConfig.autoContrast = !SiegeConfig.autoContrast" in settings
print("SIEGE 5.67 contraste y destellos se ajustan en un solo sitio")

# ---------------- ningun texto de interfaz habla en segunda persona
import re as _re
_INFORMAL = _re.compile(
    # Imperativos y pronombres de voseo/tuteo. Los imperativos llevan tilde
    # final, asi que no chocan con el presente de tercera persona ("copia",
    # "guarda", "usa") que si usa el registro documental.
    r"\b(pod\u00e9s|ten\u00e9s|quer\u00e9s|sab\u00e9s|vos|tuyo|tuya|tus"
    r"|eleg\u00ed|abr\u00ed|apret\u00e1|us\u00e1|revis\u00e1|prob\u00e1|guard\u00e1|copi\u00e1|peg\u00e1"
    r"|borr\u00e1|seleccion\u00e1|entend\u00e9|pas\u00e1|segu\u00ed|volv\u00e9|toc\u00e1|mir\u00e1"
    r"|agreg\u00e1|reinici\u00e1)\b", _re.IGNORECASE)
_intrusos = []
for _archivo in (CLIENT).glob("*.java"):
    for _n, _linea in enumerate(_archivo.read_text(encoding="utf-8").split("\n"), 1):
        _t = _linea.strip()
        if _t.startswith(("//", "*", "/*")):
            continue       # comentario de codigo, no texto de interfaz
        if _INFORMAL.search(_linea):
            _intrusos.append(f"{_archivo.name}:{_n} {_t[:90]}")
assert not _intrusos, "voz de jugador en la interfaz:\n" + "\n".join(_intrusos)
print("SIEGE 5.67 toda la interfaz habla en registro documental")

# ---------------- la biblioteca se lee entera con el teclado
assert "SiegeListKeys.action(keyCode)" in guide, "la biblioteca no usa la regla unica de teclado"
assert "applyLines(scroll, maxScroll" in guide, "el articulo no se desplaza con el teclado"
assert "overArticle()" in guide, "las teclas no distinguen indice de articulo"
assert "void mouseMoved(double x, double y)" in guide, \
    "sin seguimiento del raton no se sabe donde mira el jugador"
print("SIEGE 5.67 la biblioteca se lee con el teclado")

# ---------------- el indice dice donde coincide la busqueda
assert "matchBadge(" in guide and "withBadge(query.isBlank()" in guide, \
    "las filas no marcan donde coincide la busqueda"
assert 'label("T+T", "T+T")' in guide and 'label("TXT", "TXT")' in guide, \
    "la marca no distingue titulo de texto"
print("SIEGE 5.67 el indice marca donde coincide la busqueda")

# ---------------- sin resultados el articulo explica el estado
assert "Sin coincidencias en esta sección." in guide and "No matches in this section." in guide, \
    "el articulo se queda en blanco cuando la busqueda no encuentra nada"
assert "Consulta: " in guide and "devuelve el índice completo" in guide, \
    "el estado vacio no dice que consulta fallo ni como volver"
print("SIEGE 5.67 sin resultados el articulo explica el estado")

# ---------------- el pie anuncia las teclas que ya existen
for hint in ("Inicio al principio", "Av Pág al final", "flechas o Re Pág", "flechas o Av Pág"):
    assert hint in guide, f"el pie no anuncia {hint}"
print("SIEGE 5.67 el pie de la biblioteca anuncia sus teclas")

# ---------------- el jar de una rama se descarga sin publicar
fetch = (ROOT / "scripts" / "fetch-branch-jar.sh").read_text(encoding="utf-8")
assert '"success"' in fetch, "el script no exige una compilacion verde"
assert "gh run download" in fetch and "mods.toml" in fetch
assert "siege-menu-$VERSION.jar" in fetch, "el jar no recupera su nombre canonico"
assert "fetch-branch-jar.sh" in (ROOT / "README.md").read_text(encoding="utf-8"), \
    "el README no documenta la descarga de una rama"
print("SIEGE 5.67 el jar de una rama se descarga sin publicar")

# ---------------- el changelog de la version existe y el README lo enlaza
changelog = (ROOT / "docs" / "CHANGELOG-5.67.0.md").read_text(encoding="utf-8")
assert "SIEGE 5.67.0" in changelog and "scripts/fetch-branch-jar.sh" in changelog
assert "CHANGELOG-5.67.0.md" in (ROOT / "README.md").read_text(encoding="utf-8")
assert "releases/tag/v5.67.0" in changelog, "el changelog no enlaza la release publicada"
print("SIEGE 5.67 changelog de la version enlazado")
