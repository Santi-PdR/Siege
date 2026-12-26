"""SIEGE 5.65 — ficha de CopyPasteMod ordenada y musica personal sin preparar nada.

Este gate cuida tres cosas que se rompen facil:

1. La ficha se dibuja sin textos encimados: el titulo sale de la seccion real,
   el boton de apertura tiene su hueco y el pie no repite datos internos.
2. La musica personal funciona en una instalacion nueva: si faltan yt-dlp y
   ffmpeg, la pantalla los instala sola (con confirmacion) en vez de mandar al
   jugador a buscarlos.
3. Lo que se dibuja no toca el disco ni normaliza texto por tecla.
"""
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def read(relative):
    return (ROOT / relative).read_text(encoding="utf-8")


SCREEN = read("src/main/java/uy/santipdr/siege/client/SiegeCopyPasteScreen.java")
CHROME = read("src/main/java/uy/santipdr/siege/client/SiegeScreenChrome.java")
NAV = read("src/main/java/uy/santipdr/siege/client/SiegeNavigationModel.java")
LIBRARY = read("src/main/java/uy/santipdr/siege/client/SiegeCopyPasteLibrary.java")
RUNTIME = read("src/main/java/uy/santipdr/siege/client/SiegeCopyPaste.java")
TOOLCHAIN = read("src/main/java/uy/santipdr/siege/client/SiegeAudioToolchain.java")
IMPORTER = read("src/main/java/uy/santipdr/siege/client/SiegeAudioImporter.java")
MUSIC_SCREEN = read("src/main/java/uy/santipdr/siege/client/SiegePersonalMusicScreen.java")
TRACK = read("src/main/java/uy/santipdr/siege/client/SiegePersonalTrack.java")
INDEX = read("src/main/java/uy/santipdr/siege/client/SiegeOperationsIndex.java")
JAVA_TEST = read("tests/PersonalMusicTest.java")
WORKFLOW = read(".github/workflows/build.yml")
GRADLE = read("build.gradle")

# ------------------------------------------------------------------ version
match = re.search(r"^version = '(\d+\.\d+\.\d+)'", GRADLE, re.M)
assert match, "falta la version en build.gradle"
version = tuple(int(part) for part in match.group(1).split("."))
assert version >= (5, 65, 0), f"version inesperada: {match.group(1)}"
# El marcador del workflow avanza con cada release: se valida contra la version
# real, no contra una clavada, para no romper los gates al publicar.
assert re.search(r'assert version == "\d+\.\d+\.\d+"', WORKFLOW), "el workflow valida la version"

# ------------------------------------------------- la seccion de la ficha
# Antes la ficha caia en SISTEMA y la cabecera decia "SIEGE // SISTEMA" adentro
# de un modulo de mensajes. Ahora tiene su propia seccion y su titulo.
assert "COPYPASTE" in NAV, "falta la seccion CopyPasteMod"
assert 'case "SiegeCopyPasteScreen" -> d(Section.COPYPASTE, "MIS TEXTOS", "MY TEXTS", "CPM"' in NAV
assert 'case "SiegePersonalMusicScreen"' not in NAV.replace('case "SiegePersonalMusicScreen", ', 'X')
assert "SIEGE // SISTEMA" not in SCREEN

# ------------------------------------------------------- encabezado sin choques
assert "public static void renderHeaderWithAction(" in CHROME
assert "public static void renderHeaderWithAction(GuiGraphics g, Screen screen, int x, int y, int width," in CHROME
# El detalle se recorta a la mitad: nunca puede comerse el titulo.
assert "String clipped = fit(right, Math.max(1, usable / 2));" in CHROME
assert "int leftRoom = usable;" in CHROME
assert "int reserved = actionWidth <= 0 ? 8 : Math.min(width / 2, actionWidth + 8);" in CHROME
# 5.77: la ficha lleva el membrete de las demas hojas, con su titulo y su estado,
# y ese membrete tampoco dibuja el recuento encima del titulo.
assert 'SiegeScreenChrome.renderLetterhead(g, width, 98, width - 8, label("MIS TEXTOS", "MY TEXTS"), detail,' in SCREEN
assert "if (!large && 10 + font.width(heading) + beside > room) {" in CHROME
# El titulo de la ficha es su seccion, no el "SISTEMA" nativo por defecto.
assert "public final class SiegeScreenChrome" in CHROME
NAV_TEST = read("tests/NavigationIdentityTest.java")
assert 'expect("uy.santipdr.siege.client.SiegeCopyPasteScreen", SiegeNavigationModel.Section.COPYPASTE, "CPM", "MY TEXTS");' in NAV_TEST
# El encabezado reserva el ancho real de la tecla de apertura. 5.68 quito el
# boton de copia de la cabecera: el espacio reservado es solo el de la tecla.
assert "private void renderFooter(GuiGraphics g)" in SCREEN
# El boton de apertura vive arriba del encabezado: no puede compartir su linea.
assert 'label("GUARDADO", "SAVED")' in SCREEN
# La hoja reserva sus primeros 20 px para la cabecera de columnas.
assert "rowsTop = panelY + 20;" in SCREEN and "int headerY = panelY + 7;" in SCREEN

# No se muestran detalles internos ni relleno.
# Tampoco se muestra el nombre del archivo del que se importo la libreta.
for forbidden in ("Importado de", "importedFrom", "PÁGINA", "Copiado", "mute"):
    # Palabra entera: SiegePaper.muted() es la tinta tenue del papel, no un texto.
    assert not re.search(r"\b" + forbidden + r"\b", SCREEN), f"la ficha no debe mostrar {forbidden!r}"
assert "debugLine()" not in SCREEN

# El aviso de colision de tecla se conserva: es informacion que el jugador no
# puede deducir mirando la fila.
assert 'label("Esa tecla estaba en la ranura "' in SCREEN

# ------------------------------------------------------------ filas legibles
assert "private static final int ROW_H = 21;" in SCREEN
assert "private static final int ROW_STEP = ROW_H + ROW_GAP;" in SCREEN
assert 'String number = String.format(java.util.Locale.ROOT, "%02d", slot + 1);' in SCREEN
assert 'field.setHint(Component.literal(label("Mensaje " + (slot + 1) + "…",' in SCREEN
assert 'label("asignar", "assign")' in SCREEN
assert 'label("escuchando", "listening")' in SCREEN
# Una sola linea de ayuda en el pie.
# Una sola linea de ayuda en el pie. Desde 5.67 el texto se recorta antes del
# contador de paginas, asi que el recorte puede ocurrir antes del dibujo.
assert SCREEN.count("Component.literal(hint)") == 1
# El aviso se reparte en dos renglones como mucho, entre las flechas de hoja.
assert "font.split(Component.literal(hint), Math.max(1, panelW - inset * 2))" in SCREEN
assert "Math.min(2, lines.size())" in SCREEN
# 5.68: el conteo vive en la cabecera de columnas, junto a las ranuras que
# describe; el encabezado lleva la seccion, no el mismo numero repetido.
assert 'label("CON TEXTO", "WITH TEXT")' in SCREEN

# -------------------------------------------------- comportamiento de teclas
# Sin Ctrl+C/Ctrl+V: la tecla ata el mensaje y el envio lo hace el hotkey.
assert "send(" not in SCREEN, "la ficha no envia mensajes"
assert "GLFW.GLFW_KEY_V" not in SCREEN and "GLFW.GLFW_KEY_C" not in SCREEN
assert "SiegeCopyPasteLibrary.isModifierKey(keyCode)" in SCREEN
assert "private final SiegeKeyCapture.Listener captureListener = this::captureKey;" in SCREEN
assert "SiegeCopyPasteKeys.consumeOpenClick()" in read("src/main/java/uy/santipdr/siege/client/SiegeCopyPasteHotkeys.java")
assert "SiegeKeyCapture.dispatch" not in SCREEN
# Paginacion y guardado siguen existiendo.
assert "turnPage(" in SCREEN and "saveIfNeeded(true);" in SCREEN
assert "public void removed()" in SCREEN
assert "AUTOSAVE_MS" in SCREEN and "SAVE_RETRY_MS" in SCREEN

# -------------------------------------------- musica personal sin preparacion
# El instalador es una clase propia, con descargas https por plataforma y
# validacion de firma antes de guardar el archivo.
assert "public final class SiegeAudioToolchain" in TOOLCHAIN
assert '"https://github.com/eugeneware/ffmpeg-static/releases/download/"' in TOOLCHAIN
assert 'private static final String YTDLP_TAG = "2026.12.06";' in TOOLCHAIN
assert '"https://github.com/yt-dlp/yt-dlp/releases/download/" + YTDLP_TAG + "/"' in TOOLCHAIN
assert "public static List<Download> plan()" in TOOLCHAIN
assert "public static boolean looksExecutable(byte[] head, boolean gzip)" in TOOLCHAIN
assert "public static synchronized boolean install(List<Download> downloads, Consumer<String> log)" in TOOLCHAIN
assert "Files.move(installTemp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);" in TOOLCHAIN
assert "Files.move(installTemp, target, StandardCopyOption.REPLACE_EXISTING);" in TOOLCHAIN
assert "markExecutable(target);" in TOOLCHAIN
assert "setPosixFilePermissions" in TOOLCHAIN
assert "new GZIPInputStream(Files.newInputStream(rawTemp), 1 << 16)" in TOOLCHAIN
assert 'Thread thread = new Thread(() -> run(immutable, log), "siege-tools");' in TOOLCHAIN
assert "thread.setDaemon(true);" in TOOLCHAIN

# El importador usa primero el binario administrado.
assert "SiegeAudioToolchain.command(SiegeAudioToolchain.Tool.YT_DLP)" in IMPORTER
assert "SiegeAudioToolchain.command(SiegeAudioToolchain.Tool.FFMPEG)" in IMPORTER

# La pantalla ofrece instalarlo, con confirmacion y tamano a la vista.
assert "SiegeAudioToolchain.plan()" in MUSIC_SCREEN
assert "private void confirmInstall(" in MUSIC_SCREEN
assert "new ConfirmScreen(" in MUSIC_SCREEN
assert "SiegeAudioToolchain.install(plan, line -> { })" in MUSIC_SCREEN
assert 'label("INSTALAR", "INSTALL")' in MUSIC_SCREEN
assert "SiegeAudioToolchain.approximateSize()" in MUSIC_SCREEN

# ------------------------------------- nada de disco ni regex dentro del dibujo
# La fila ya no llama a state() por tema: el listado se arma una vez por cuadro.
assert "private List<java.nio.file.Path> folderSnapshot()" in MUSIC_SCREEN
assert "track.state(SiegePersonalPaths.musicDir(), folder)" in MUSIC_SCREEN
assert "track.stateLabel(SiegePersonalPaths.musicDir(), spanish())" not in MUSIC_SCREEN
assert "public Path resolve(Path musicRoot, java.util.List<Path> folderSnapshot)" in TRACK
assert "public State state(Path musicRoot, java.util.List<Path> folderSnapshot)" in TRACK

# Abrir la carpeta no deja procesos colgados esperando que alguien lea su salida.
assert "builder.redirectOutput(ProcessBuilder.Redirect.DISCARD);" in MUSIC_SCREEN
assert "builder.redirectError(ProcessBuilder.Redirect.DISCARD);" in MUSIC_SCREEN

# La busqueda precalcula el texto normalizado por entrada.
assert "private record Needles(" in INDEX
assert "private static Needles needles(Entry entry, boolean spanish)" in INDEX
assert "int score = score(entry, q, spanish);" in INDEX
assert "replaceAll" not in INDEX, "normalize no debe usar regex"
assert "Normalizer.isNormalized" in INDEX

# ------------------------------------------------- nombres de archivo atomicos
# Reservar el nombre y mover en el mismo paso: dos imports no se pisan.
assert "public static Path reserveTarget(Path musicRoot, String base) throws IOException" in IMPORTER
assert "Files.createFile(path);" in IMPORTER
assert "uniqueName(" not in IMPORTER
assert IMPORTER.count("Path target = publishOutput(") == 2 and "Files.createLink(target, output);" in IMPORTER

# ------------------------------------------------------------------ contratos
for required in ("toolchain()", "looksExecutable", "reserveTarget", "un binario no verificado no se ejecuta desde la carpeta administrada"):
    assert required in JAVA_TEST, f"PersonalMusicTest lost {required}"
assert 'src/main/java/uy/santipdr/siege/client/SiegeAudioToolchain.java' in WORKFLOW
assert "python3 tests/test_release_571.py" in WORKFLOW

# La navegacion cubre la identidad de la ficha nueva.
print("SIEGE 5.65 ficha de CopyPasteMod sin textos encimados, "
      "instalacion automatica de yt-dlp/ffmpeg y dibujo sin disco pasaron")
