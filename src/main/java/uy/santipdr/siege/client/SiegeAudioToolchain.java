package uy.santipdr.siege.client;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.zip.GZIPInputStream;

/**
 * Instalador de las dos herramientas que necesita la musica personal.
 *
 * Antes, un jugador sin {@code yt-dlp} y {@code ffmpeg} simplemente no podia
 * bajar un link: la pantalla le pedia que los instalase a mano. Esta clase los
 * trae a {@code config/siege/tools} sin tocar el PATH del sistema y sin pedir
 * permisos de administrador:
 *
 * - {@code yt-dlp}: binario oficial por plataforma (ELF, PE o Mach-O).
 * - {@code ffmpeg}: build estatico de {@code eugeneware/ffmpeg-static}, que se
 *   publica comprimido con gzip.
 *
 * Todo lo que se puede probar sin red esta separado: la eleccion de descarga
 * segun el sistema, la verificacion de que el archivo es un ejecutable real y
 * el armado del comando final. Lo que baja bytes se llama aparte.
 *
 * El jugador ve el tamano antes de aceptar (unos 110 MB) y puede seguir usando
 * el menu mientras baja: la descarga corre en un hilo propio.
 */
public final class SiegeAudioToolchain {
    public static final String FOLDER = "tools";
    private static final String FFMPEG_TAG = "b6.1.1";
    private static final String FFMPEG_BASE =
            "https://github.com/eugeneware/ffmpeg-static/releases/download/" + FFMPEG_TAG + "/";
    private static final String YTDLP_BASE = "https://github.com/yt-dlp/yt-dlp/releases/latest/download/";
    /** Presupuesto generoso: los links de GitHub redirigen a un CDN. */
    private static final Duration TIMEOUT = Duration.ofMinutes(10);

    public enum Tool { YT_DLP, FFMPEG }

    /** Una descarga concreta: de donde sale y como se llama en disco. */
    public record Download(Tool tool, String url, String fileName, boolean gzip) {
        public String label() { return fileName; }
    }

    public enum State { MISSING, INSTALLING, READY, FAILED }

    /** Estado observable desde la pantalla, sin bloquear el dibujo. */
    public static final class Status {
        private volatile State state = State.MISSING;
        private volatile String message = "";
        private volatile int perMille = 0;

        public State state() { return state; }
        public String message() { return message; }
        /** Progreso 0..1000, para evitar flotantes compartidos entre hilos. */
        public int perMille() { return perMille; }
        public boolean busy() { return state == State.INSTALLING; }
        public boolean ready() { return state == State.READY; }
    }

    private static final Status STATUS = new Status();

    private SiegeAudioToolchain() { }

    public static Path toolsDir() {
        return SiegePersonalPaths.root().resolve(FOLDER);
    }

    public static Status status() { return STATUS; }

    /** Ruta del ejecutable instalado por SIEGE, o null si no esta. */
    public static Path managed(Tool tool) {
        Path dir = toolsDir();
        for (String name : executableNames(tool)) {
            Path candidate = dir.resolve(name);
            if (Files.isRegularFile(candidate)) return candidate;
        }
        return null;
    }

    /** Nombre con el que se busca el binario ya instalado. */
    public static List<String> executableNames(Tool tool) {
        boolean windows = isWindows();
        String base = tool == Tool.FFMPEG ? "ffmpeg" : "yt-dlp";
        return windows ? List.of(base + ".exe", base) : List.of(base, base + ".exe");
    }

    /**
     * Primera palabra del comando: el binario administrado si existe, si no el
     * nombre suelto (que se resuelve por PATH como antes).
     */
    public static String command(Tool tool) {
        Path managed = managed(tool);
        return managed != null ? managed.toAbsolutePath().toString() : executableNames(tool).get(0);
    }

    // ------------------------------------------------------------- descargas

    /** Descargas que faltan para que la musica por link funcione en este equipo. */
    public static List<Download> plan() {
        String os = lower(System.getProperty("os.name", ""));
        String arch = lower(System.getProperty("os.arch", ""));
        boolean arm = arch.contains("aarch64") || arch.contains("arm64");
        boolean x64 = !arm && (arch.contains("64") || arch.contains("amd64") || arch.contains("x86_64"));
        List<Download> out = new ArrayList<>();
        if (managed(Tool.YT_DLP) == null) out.add(ytDlp(os, arm));
        if (managed(Tool.FFMPEG) == null) out.add(ffmpeg(os, arm, x64));
        out.removeIf(java.util.Objects::isNull);
        return List.copyOf(out);
    }

    private static Download ytDlp(String os, boolean arm) {
        if (os.contains("win")) return new Download(Tool.YT_DLP, YTDLP_BASE + "yt-dlp.exe", "yt-dlp.exe", false);
        if (os.contains("mac")) return new Download(Tool.YT_DLP, YTDLP_BASE + "yt-dlp_macos", "yt-dlp", false);
        // En Linux el binario sin sufijo es el "zipapp" de Python; el _linux es
        // el ejecutable real, que es lo que necesita alguien sin Python.
        String name = arm ? "yt-dlp_linux_aarch64" : "yt-dlp_linux";
        return new Download(Tool.YT_DLP, YTDLP_BASE + name, "yt-dlp", false);
    }

    /**
     * ffmpeg-static publica siempre gzip. La variante de Windows es la unica
     * que se publica tambien sin comprimir; se usa la comprimida porque ocupa
     * casi la mitad y el unico costo es descomprimir en el mismo paso.
     */
    private static Download ffmpeg(String os, boolean arm, boolean x64) {
        String platform;
        String fileName;
        if (os.contains("win")) {
            platform = "win32-x64";
            fileName = "ffmpeg.exe";
        } else if (os.contains("mac")) {
            platform = arm ? "darwin-arm64" : "darwin-x64";
            fileName = "ffmpeg";
        } else if (os.contains("linux")) {
            platform = arm ? "linux-arm64" : "linux-x64";
            fileName = "ffmpeg";
        } else {
            return null;
        }
        return new Download(Tool.FFMPEG, FFMPEG_BASE + "ffmpeg-" + platform + ".gz", fileName, true);
    }

    // ----------------------------------------------------------- validacion

    /**
     * Un ejecutable de verdad empieza con una firma conocida. Verificarla evita
     * guardar una pagina HTML de error con nombre "ffmpeg" y descubrirlo recien
     * cuando el jugador aprieta DESCARGAR.
     */
    public static boolean looksExecutable(byte[] head, boolean gzip) {
        if (head == null) return false;
        if (gzip) return head.length > 2 && (head[0] & 0xFF) == 0x1F && (head[1] & 0xFF) == 0x8B;
        if (head.length >= 4) {
            // ELF
            if ((head[0] & 0xFF) == 0x7F && head[1] == 'E' && head[2] == 'L' && head[3] == 'F') return true;
            // Mach-O (32/64 y universal)
            int magic = ((head[0] & 0xFF) << 24) | ((head[1] & 0xFF) << 16) | ((head[2] & 0xFF) << 8) | (head[3] & 0xFF);
            if (magic == 0xFEEDFACE || magic == 0xFEEDFACF || magic == 0xCAFEBABE
                    || magic == 0xCEFAEDFE || magic == 0xCFFAEDFE) return true;
        }
        if (head.length >= 2 && head[0] == 'M' && head[1] == 'Z') return true; // PE
        // Python zipapp (yt-dlp "sin sufijo" en algunos sistemas)
        return head.length >= 2 && head[0] == '#' && head[1] == '!';
    }

    // ------------------------------------------------------------- ejecucion

    /** Descarga e instala lo que falte; no hace nada si ya esta todo. */
    public static boolean install(List<Download> downloads, Consumer<String> log) {
        if (downloads == null || downloads.isEmpty()) {
            STATUS.state = State.READY;
            STATUS.message = "";
            return true;
        }
        if (STATUS.busy()) return false;
        STATUS.state = State.INSTALLING;
        STATUS.perMille = 0;
        STATUS.message = "";
        Thread thread = new Thread(() -> run(downloads, log), "siege-tools");
        thread.setDaemon(true);
        thread.start();
        return true;
    }

    /** Instala en el hilo actual. Se usa desde el worker de {@link #install}. */
    private static void run(List<Download> downloads, Consumer<String> log) {
        try {
            Files.createDirectories(toolsDir());
        } catch (IOException error) {
            fail("no se pudo crear " + toolsDir());
            return;
        }
        int total = downloads.size();
        HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build();
        for (int i = 0; i < total; i++) {
            Download download = downloads.get(i);
            int base = i * 1000 / total;
            try {
                download(client, download, progress -> {
                    STATUS.perMille = Math.min(999, base + progress * (1000 / total) / 100);
                    STATUS.message = download.label();
                }, log);
            } catch (Exception error) {
                fail(label(download.tool()) + ": " + safe(error.getMessage()));
                return;
            }
        }
        STATUS.perMille = 1000;
        STATUS.message = "";
        STATUS.state = State.READY;
        // CopyPasteMod no depende de esto: solo la musica personal por link.
        SiegePersonalMusic.refreshToolsQuietly();
    }

    private static void download(HttpClient client, Download download, Consumer<Integer> progress,
                                 Consumer<String> log) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(download.url()))
                .timeout(TIMEOUT)
                // Sin version en el agente: esta clase se prueba aislada, sin
                // el registro de mods cargado.
                .header("User-Agent", "SIEGE-client")
                .GET().build();
        Path temp = toolsDir().resolve(download.fileName() + ".part");
        Files.deleteIfExists(temp);
        HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() / 100 != 2) {
            throw new IOException("HTTP " + response.statusCode());
        }
        long expected = response.headers().firstValueAsLong("content-length").orElse(-1L);
        try (InputStream raw = response.body()) {
            InputStream stream = download.gzip() ? new GZIPInputStream(raw, 1 << 16) : raw;
            byte[] buffer = new byte[1 << 16];
            long written = 0L;
            int lastReported = -1;
            try (var out = Files.newOutputStream(temp)) {
                int read;
                while ((read = stream.read(buffer)) > 0) {
                    out.write(buffer, 0, read);
                    written += read;
                    if (expected > 0) {
                        int percent = (int) Math.min(100L, written * 100L / expected);
                        if (percent != lastReported) {
                            lastReported = percent;
                            progress.accept(percent);
                        }
                    }
                }
            }
        }
        if (Files.size(temp) < 4096) throw new IOException("archivo vacio");
        byte[] head = readHead(temp);
        if (!looksExecutable(head, false)) {
            Files.deleteIfExists(temp);
            throw new IOException("el archivo no es un ejecutable");
        }
        Path target = toolsDir().resolve(download.fileName());
        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        markExecutable(target);
        if (log != null) log.accept("instalado " + target.getFileName());
    }

    private static byte[] readHead(Path file) throws IOException {
        try (var in = Files.newInputStream(file)) {
            byte[] head = new byte[16];
            int read = in.readNBytes(head, 0, head.length);
            if (read <= 0) return new byte[0];
            byte[] exact = new byte[read];
            System.arraycopy(head, 0, exact, 0, read);
            return exact;
        }
    }

    private static void markExecutable(Path file) {
        try {
            if (!isWindows()) {
                java.util.Set<java.nio.file.attribute.PosixFilePermission> perms =
                        java.util.EnumSet.of(
                                java.nio.file.attribute.PosixFilePermission.OWNER_READ,
                                java.nio.file.attribute.PosixFilePermission.OWNER_WRITE,
                                java.nio.file.attribute.PosixFilePermission.OWNER_EXECUTE,
                                java.nio.file.attribute.PosixFilePermission.GROUP_READ,
                                java.nio.file.attribute.PosixFilePermission.GROUP_EXECUTE);
                Files.setPosixFilePermissions(file, perms);
            }
        } catch (Exception ignored) {
            // Un sistema sin POSIX (o sin permisos) seguira intentando ejecutar.
        }
    }

    private static void fail(String message) {
        STATUS.state = State.FAILED;
        STATUS.message = message == null ? "" : message;
    }

    /** Texto corto para el pie de la pantalla. */
    public static String describe(boolean spanish) {
        return switch (STATUS.state()) {
            case INSTALLING -> (spanish ? "Instalando " : "Installing ") + STATUS.message()
                    + " " + (STATUS.perMille() / 10) + "%";
            case FAILED -> (spanish ? "No se pudo instalar: " : "Install failed: ") + STATUS.message();
            case READY -> spanish ? "Herramientas listas." : "Tools ready.";
            case MISSING -> spanish ? "Faltan yt-dlp y ffmpeg." : "yt-dlp and ffmpeg are missing.";
        };
    }

    /** Tamaño aproximado de lo que falta, para avisar antes de aceptar. */
    public static String approximateSize() {
        int count = plan().size();
        if (count == 0) return "0 MB";
        return count == 2 ? "~110 MB" : (managed(Tool.FFMPEG) == null ? "~80 MB" : "~25 MB");
    }

    private static String label(Tool tool) {
        return tool == Tool.FFMPEG ? "ffmpeg" : "yt-dlp";
    }

    private static String safe(String value) {
        if (value == null) return "";
        return value.length() > 90 ? value.substring(0, 90) : value;
    }

    private static boolean isWindows() {
        return lower(System.getProperty("os.name", "")).contains("win");
    }

    private static String lower(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }

    /** Solo para pruebas: deja el estado como al arrancar. */
    public static void resetForTests() {
        STATUS.state = State.MISSING;
        STATUS.message = "";
        STATUS.perMille = 0;
    }
}
