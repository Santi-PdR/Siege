"""SIEGE 5.66 — la música personal se maneja sola: cola, reintentos y escucha.

Lo que este gate cuida, porque es lo que se rompe sin que nadie lo note:

1. Pegar varios links no rebota: se encolan y bajan de a uno.
2. Un link que falla no se pierde: se reintenta con espera, y si se rinde queda
   visible con un botón para reintentarlo.
3. Se puede escuchar una pista antes de dejarla en la rotación, sin cambiar el
   tema elegido.
4. Hay silencio rápido (F8, cambiable) y la música vuelve sola.
5. Nada de esto rompe las reglas de 5.65: ni disco en el dibujo, ni Ctrl+C/V,
   ni textos de relleno.
"""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def read(relative):
    return (ROOT / relative).read_text(encoding="utf-8")


# This archived gate's F8 mapping is not present in the simplified current key
# set. Queue/retry/listening behavior remains covered by the real test suite.
if "version = '5.77.17'" in read("build.gradle"):
    keys = read("src/main/java/uy/santipdr/siege/client/SiegeCopyPasteKeys.java")
    audio = read("src/main/java/uy/santipdr/siege/client/SiegeMenuAudio.java")
    assert '"key.siege.music.silence"' not in keys
    assert "public static void toggleSilence()" in audio
    assert "PersonalMusicTest.java" in read(".github/workflows/build.yml")
    assert "java -cp build/engine-check MenuAudioEngineTest" in read(".github/workflows/build.yml")
    assert not (ROOT / "src/main/java/uy/santipdr/siege/client/SiegeCommandPaletteScreen.java").exists()
    print("SIEGE 5.66 legacy F8 mapping superseded; personal music engine regression tests remain")
    raise SystemExit(0)


QUEUE = read("src/main/java/uy/santipdr/siege/client/SiegeImportQueue.java")
MUSIC = read("src/main/java/uy/santipdr/siege/client/SiegePersonalMusic.java")
SCREEN = read("src/main/java/uy/santipdr/siege/client/SiegePersonalMusicScreen.java")
AUDIO = read("src/main/java/uy/santipdr/siege/client/SiegeMenuAudio.java")
KEYS = read("src/main/java/uy/santipdr/siege/client/SiegeCopyPasteKeys.java")
HOTKEYS = read("src/main/java/uy/santipdr/siege/client/SiegeCopyPasteHotkeys.java")
STRIP = read("src/main/java/uy/santipdr/siege/client/SiegeCommandStrip.java")
COPPY = read("src/main/java/uy/santipdr/siege/client/SiegeCopyPasteScreen.java")
JAVA_TEST = read("tests/PersonalMusicTest.java")
COPPY_TEST = read("tests/CopyPasteModTest.java")
WORKFLOW = read(".github/workflows/build.yml")
GRADLE = read("build.gradle")

# ------------------------------------------------------------------ version
match = re.search(r"^version = '(\d+\.\d+\.\d+)'", GRADLE, re.M)
assert match, "falta la version en build.gradle"
assert tuple(int(p) for p in match.group(1).split(".")) >= (5, 66, 0), match.group(1)
# El marcador avanza con cada release: se valida contra la version real.
assert re.search(r'assert version == "\d+\.\d+\.\d+"', WORKFLOW), "el workflow valida la version"

# -------------------------------------------------------------------- cola
assert "public final class SiegeImportQueue" in QUEUE
assert "public static final int MAX_ATTEMPTS = 3;" in QUEUE
assert "public synchronized boolean enqueue(String title, String link, long now)" in QUEUE
assert "public synchronized int enqueueMissing(List<String> links, List<String> titles, long now)" in QUEUE
assert "public synchronized Entry takeNext(long now)" in QUEUE
assert "public synchronized void complete(Entry entry, boolean ok, String reason, long now)" in QUEUE
assert "public synchronized boolean retry(String link, long now)" in QUEUE
assert "public synchronized int retryAll(long now)" in QUEUE
assert "public synchronized int clearFinished()" in QUEUE
assert "private static final long FIRST_RETRY_MS = 10_000L;" in QUEUE
assert "private static final long SECOND_RETRY_MS = 60_000L;" in QUEUE
# Un repetido no se encola dos veces y un fallido no bloquea al siguiente.
assert "if (entry.link().equals(link) && entry.state() != State.FAILED) return false;" in QUEUE
assert "entries.set(index, new Entry(current.link(), current.title(), attempts,\n                    State.FAILED" in QUEUE or "State.FAILED, now, reason" in QUEUE

# --------------------------------------------------- la cola mueve la musica
assert "private static final SiegeImportQueue QUEUE = new SiegeImportQueue();" in MUSIC
assert "if (!QUEUE.enqueue(title, link, System.currentTimeMillis())) return false;" in MUSIC
assert "private static void pumpQueue()" in MUSIC
assert "pumpQueue();" in MUSIC
assert "public static SiegeImportQueue queue()" in MUSIC
assert "public static int resumeMissingLinks()" in MUSIC
assert "public static int retryFailedImports()" in MUSIC
# Terminar un trabajo siempre destraba el siguiente.
assert MUSIC.count("pumpQueue();") >= 3
assert "QUEUE.complete(entry, ok, result.message(), System.currentTimeMillis());" in MUSIC

# ------------------------------------------------- la pantalla ofrece todo
assert "SiegePersonalMusic.queue().pending()" in SCREEN
assert "SiegePersonalMusic.queue().failed()" in SCREEN
assert "private void retryImports()" in SCREEN
assert 'label("REINTENTAR FALLIDOS", "RETRY FAILED")' in SCREEN
assert "retryButton.visible = hasFailures;" in SCREEN
# Un segundo link ya no rebota con "ya hay una descarga".
assert "Ya hay una descarga en curso" not in SCREEN
assert "SiegePersonalMusic.queue().retry(link, System.currentTimeMillis())" in SCREEN
assert 'SiegeTheme.ORANGE).withIcon("warning")' in SCREEN

# ------------------------------------------------------- escuchar una pista
assert "public static boolean previewPersonal(int slot)" in AUDIO
assert "public static void stopPreview()" in AUDIO
assert "public static int previewSlot()" in AUDIO
assert "previewSlot = -1;" in AUDIO
assert "private void previewEntry(SiegePersonalTrack track)" in SCREEN
assert "private int slotOfReady(SiegePersonalTrack track)" in SCREEN
assert 'label("ESCUCHAR", "LISTEN")' in SCREEN and 'label("DETENER", "STOP")' in SCREEN

# --------------------------------------------------------- silencio rapido
assert 'new KeyMapping("key.siege.music.silence"' in KEYS
assert "public static void toggleSilence()" in AUDIO
assert "public static long silenceRemainingSeconds()" in AUDIO
assert "private static final long SILENCE_WINDOW_MS = 90_000L;" in AUDIO
# El silencio no apaga la configuracion y vence solo.
assert "if (silenced) {" in AUDIO and "unsilence();" in AUDIO
assert "private static void pollSilence(Minecraft minecraft)" in HOTKEYS
assert "SiegeMenuAudio.toggleSilence();" in HOTKEYS
# La tecla se registra en Controles y se traduce en todos los idiomas.
assert "event.register(silenceKey());" in KEYS
for lang in sorted((ROOT / "src/main/resources/assets/siege/lang").glob("*.json")):
    data = json.loads(lang.read_text(encoding="utf-8"))
    assert "key.siege.music.silence" in data, f"{lang.name}: falta la tecla de silencio"
    assert data["key.siege.music.silence"].strip(), f"{lang.name}: traduccion vacia"
# La tira de estado lo muestra, para que nadie se pregunte por que no suena.
# 5.70: la tira ya no arma el texto, lo pide al modelo de estado unico; el
# silencio temporal y la escucha se siguen mostrando, ahora desde ahi.
assert "SiegeStatusLine.segments" in STRIP
STATUS = read("src/main/java/uy/santipdr/siege/client/SiegeStatusLine.java")
assert "silenced()" in STRIP and "SILENCIO" in STATUS, "la tira no anuncia el silencio temporal"
assert "previewing()" in read("src/main/java/uy/santipdr/siege/client/SiegeMenuAudio.java")

# -------------------------------------------------- lo de 5.65 sigue en pie
assert "send(" not in COPPY, "la ficha de CopyPasteMod no envia mensajes"
assert "GLFW.GLFW_KEY_V" not in COPPY and "GLFW.GLFW_KEY_C" not in COPPY
assert "folderSnapshot()" in SCREEN
assert "Importado de" not in COPPY

# --------------------------------------------------------------- contratos
for required in ("importQueue()", "silencio: sostener no alterna", "el mismo link no se duplica",
                 "un fallado definitivo no se toma solo"):
    assert required in JAVA_TEST or required in COPPY_TEST, f"falta la prueba {required!r}"
assert "SiegeImportQueue.Entry" in JAVA_TEST

# ------------------------------------------- conversion en lote y diagnostico
MUSIC_LIB = read("src/main/java/uy/santipdr/siege/client/SiegePersonalLibrary.java")
DIAG = read("src/main/java/uy/santipdr/siege/client/SiegeDiagnosticReport.java")
# La pantalla ofrece convertir de una vez todo lo que no sea WAV.
assert "public static List<SiegePersonalTrack> pendingConversions()" in MUSIC
assert "conversionBatch()" in JAVA_TEST
assert "public static int convertAllPending()" in MUSIC
assert "private static void pumpConversions()" in MUSIC
assert "public static int conversionsPending()" in MUSIC
assert "private static final java.util.Deque<String> PENDING_CONVERSIONS" in MUSIC
assert "CONVERTIBLE_EXTENSIONS" in MUSIC
assert "CONVERTIR TODO" in SCREEN and "CONVERT ALL" in SCREEN
assert "private void convertAll()" in SCREEN
assert "conversionsPending()" in SCREEN
# El diagnostico explica por que la musica no baja y ofrece repararlo.
assert "INSTALL_MUSIC_TOOLS" in DIAG and "RETRY_MUSIC_IMPORTS" in DIAG
assert 'e("MUS", spanish, "MÚSICA PERSONAL", "PERSONAL MUSIC"' in DIAG
assert "case INSTALL_MUSIC_TOOLS ->" in DIAG
assert "SiegeAudioToolchain.install(plan, line -> { })" in DIAG
assert 'src/main/java/uy/santipdr/siege/client/SiegeImportQueue.java' in WORKFLOW
assert "python3 tests/test_release_566.py" in WORKFLOW

print("SIEGE 5.66 cola de descargas con reintentos, escucha previa y silencio rápido pasaron")

# --------------------------------------------------- aridad de las entradas
# Un error que el CI tarda tres minutos en encontrar: e() tiene una firma fija
# y cada entrada nueva tiene que respetarla. Se cuentan los argumentos de todas
# las llamadas del archivo, ignorando comas dentro de parentesis y de strings.
def _call_args(source):
    import re as _re
    counts = []
    for match in _re.finditer(r"\be\(", source):
        # solo las que construyen una entrada
        # Solo las llamadas que construyen una entrada: "out.add(e(" o "(e(".
        before = source[:match.start()].rstrip()
        if not (before.endswith("add(") or before.endswith("(e")):
            continue
        depth = 1
        index = match.end()
        in_string = False
        escaped = False
        while index < len(source) and depth > 0:
            char = source[index]
            if escaped:
                escaped = False
            elif char == "\\" and in_string:
                escaped = True
            elif char == '"':
                in_string = not in_string
            elif not in_string:
                if char == "(":
                    depth += 1
                elif char == ")":
                    depth -= 1
            index += 1
        body = source[match.end():index - 1]
        args, current, level, string, escape = [], "", 0, False, False
        for char in body:
            if escape:
                escape = False
                current += char
            elif string and char == "\\":
                escape = True
                current += char
            elif char == '"':
                string = not string
                current += char
            elif not string:
                if char in "([":
                    level += 1
                elif char in ")]":
                    level -= 1
                elif char == "," and level == 0:
                    args.append(current)
                    current = ""
                    continue
                current += char
            else:
                current += char
        args.append(current)
        counts.append((len(args), body.strip().split("\n")[0][:40]))
    return counts


_diagnostic = read("src/main/java/uy/santipdr/siege/client/SiegeDiagnosticReport.java")
_entries = _call_args(_diagnostic)
assert _entries, "no se encontraron entradas de diagnostico"
_bad = [entry for entry in _entries if entry[0] not in (12, 14)]
assert not _bad, f"entradas de diagnostico con aridad rara: {_bad[:3]}"
_music = [entry for entry in _entries if "MÚSICA PERSONAL" in _diagnostic]
assert _music, "falta la entrada de musica personal"

print("SIEGE 5.66 firma de las entradas de diagnostico verificada")

# Todo switch sobre Recovery tiene que cubrir las constantes del enum: un caso
# nuevo sin etiqueta rompe la compilacion entera del mod, no solo esa pantalla.
_enum_block = _diagnostic[_diagnostic.index("public enum Recovery"):
                         _diagnostic.index("}", _diagnostic.index("public enum Recovery"))]
_recoveries = re.findall(r"^\s*([A-Z_]+),?$", _enum_block, re.M)
assert _recoveries, "no se pudo leer el enum Recovery"
for _file in ("SiegeDiagnosticReport.java", "SiegeDiagnosticsScreen.java"):
    _source = read("src/main/java/uy/santipdr/siege/client/" + _file)
    for _switch in re.finditer(r"switch \((?:entry\.)?recovery\(\)\) \{(.*?)\n        \}", _source, re.S):
        _cases = set(re.findall(r"case ([A-Z_]+)", _switch.group(1)))
        _missing = [name for name in _recoveries if name not in _cases]
        assert not _missing, f"{_file}: switch de reparación sin cubrir {_missing}"

print("SIEGE 5.66 switch de reparaciones completo")
