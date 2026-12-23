package uy.santipdr.siege.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    // Keep yt-dlp pinned to a release published before the project's build date.
    // A mutable /latest URL would make the same client download different code over time.
    // Pinned SHA-256 values below come from the immutable release asset metadata.
    private static final String YTDLP_TAG = "2026.12.06";
    private static final String YTDLP_BASE =
            "https://github.com/yt-dlp/yt-dlp/releases/download/" + YTDLP_TAG + "/";
    private static final long MAX_DOWNLOAD_BYTES = 64L * 1024L * 1024L;
    private static final long MAX_INSTALLED_BYTES = 256L * 1024L * 1024L;
    /** Presupuesto generoso: los links de GitHub redirigen a un CDN. */
    private static final Duration TIMEOUT = Duration.ofMinutes(10);

    public enum Tool { YT_DLP, FFMPEG }

    /** Una descarga concreta: de donde sale y como se llama en disco. */
    public record Download(Tool tool, String url, String fileName, boolean gzip, String sha256, long sizeBytes) {
        public Download {
            if (tool == null || url == null || fileName == null
                    || !fileName.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")
                    || fileName.equals(".") || fileName.equals("..")
                    || sha256 == null || !sha256.matches("[0-9a-f]{64}")
                    || sizeBytes < 4_096L || sizeBytes > MAX_DOWNLOAD_BYTES) {
                throw new IllegalArgumentException("Invalid pinned tool download");
            }
            URI source;
            try { source = URI.create(url); }
            catch (IllegalArgumentException invalid) { throw new IllegalArgumentException("Invalid download URL", invalid); }
            if (!"https".equalsIgnoreCase(source.getScheme()) || source.getHost() == null
                    || !source.getHost().equalsIgnoreCase("github.com")) {
                throw new IllegalArgumentException("Tool downloads must use GitHub HTTPS releases");
            }
        }
        public String label() { return fileName; }
    }

    private record VerifiedFile(long size, FileTime modified) { }
    private static final Map<Path, VerifiedFile> VERIFIED = new HashMap<>();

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
            if (Files.isRegularFile(candidate) && verifiedManaged(tool, candidate)) return candidate;
        }
        return null;
    }

    /** Verify a managed executable once per file fingerprint; never trust name/signature alone. */
    private static synchronized boolean verifiedManaged(Tool tool, Path candidate) {
        try {
            String expected = expectedDownload(tool).sha256();
            long size = Files.size(candidate);
            FileTime modified = Files.getLastModifiedTime(candidate);
            if (size < 4_096L || size > MAX_INSTALLED_BYTES) return false;
            VerifiedFile cached = VERIFIED.get(candidate);
            if (cached != null && cached.size() == size && cached.modified().equals(modified)) return true;
            if (!sha256Matches(candidate, expected) || !looksExecutable(readHead(candidate), false)) {
                VERIFIED.remove(candidate);
                return false;
            }
            VERIFIED.put(candidate, new VerifiedFile(size, modified));
            return true;
        } catch (Exception ignored) {
            VERIFIED.remove(candidate);
            return false;
        }
    }

    private static Download expectedDownload(Tool tool) {
        String os = lower(System.getProperty("os.name", ""));
        String arch = lower(System.getProperty("os.arch", ""));
        boolean arm = arch.equals("aarch64") || arch.equals("arm64");
        boolean x64 = isX64(arch);
        return tool == Tool.YT_DLP ? ytDlp(os, arm, x64) : ffmpeg(os, arm, x64);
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
        boolean arm = arch.equals("aarch64") || arch.equals("arm64");
        boolean x64 = isX64(arch);
        List<Download> out = new ArrayList<>();
        if (managed(Tool.YT_DLP) == null) out.add(ytDlp(os, arm, x64));
        if (managed(Tool.FFMPEG) == null) out.add(ffmpeg(os, arm, x64));
        out.removeIf(java.util.Objects::isNull);
        return List.copyOf(out);
    }

    private static Download ytDlp(String os, boolean arm, boolean x64) {
        if (isWindows(os)) {
            if (arm) return new Download(Tool.YT_DLP, YTDLP_BASE + "yt-dlp_arm64.exe", "yt-dlp.exe", false,
                    "c573b573e0a12d6889ab9c39a96377026cfb31b50503499f9793cca69c0f6c82", 22_827_788L);
            if (x64) return new Download(Tool.YT_DLP, YTDLP_BASE + "yt-dlp.exe", "yt-dlp.exe", false,
                    "ac8abef21e2c2a6a341cff7969b05497aad40390b22beb5ab1bd1cdcf8792df5", 23_634_477L);
            return null;
        }
        if (isMac(os)) {
            if (!arm && !x64) return null;
            return new Download(Tool.YT_DLP, YTDLP_BASE + "yt-dlp_macos", "yt-dlp", false,
                    "4cc85940e10e5d7f8705d1461dba87fda6d9f703fc3ea3de978349c4492c1417", 37_491_008L);
        }
        if (os.contains("linux")) {
            if (!arm && !x64) return null;
            // The linux release is a standalone executable, unlike the Python zipapp.
            String name = arm ? "yt-dlp_linux_aarch64" : "yt-dlp_linux";
            String digest = arm
                    ? "08f4e51c5b8ed97db1a9ee4b0a30d4865472223f8ebb8684dc343f726e2cac31"
                    : "babeaad74de6d6457ea026b3934fff8de57e0d65a353d93895957af07c427046";
            long size = arm ? 40_762_104L : 41_146_552L;
            return new Download(Tool.YT_DLP, YTDLP_BASE + name, "yt-dlp", false, digest, size);
        }
        return null;
    }

    /**
     * ffmpeg-static publica siempre gzip. La variante de Windows es la unica
     * que se publica tambien sin comprimir; se usa la comprimida porque ocupa
     * casi la mitad y el unico costo es descomprimir en el mismo paso.
     */
    private static Download ffmpeg(String os, boolean arm, boolean x64) {
        String platform;
        String fileName;
        if (isWindows(os)) {
            if (!arm && !x64) return null;
            // x64 builds run under Windows on ARM's supported emulation layer.
            platform = "win32-x64";
            fileName = "ffmpeg.exe";
        } else if (isMac(os)) {
            if (!arm && !x64) return null;
            platform = arm ? "darwin-arm64" : "darwin-x64";
            fileName = "ffmpeg";
        } else if (os.contains("linux")) {
            if (!arm && !x64) return null;
            platform = arm ? "linux-arm64" : "linux-x64";
            fileName = "ffmpeg";
        } else {
            return null;
        }
        String digest = switch (platform) {
            case "darwin-arm64" -> "8923876afa8db5585022d7860ec7e589af192f441c56793971276d450ed3bbfa";
            case "darwin-x64" -> "929b375c1182d956c51f7ac25e0b2b0411fb01f6f407aa15c9758efeb4242106";
            case "linux-arm64" -> "754a678672298bc68156adff58aa7385a592c2b30b1d0ae8750c45c915c4bac0";
            case "linux-x64" -> "bfe8a8fc511530457b528c48d77b5737527b504a3797a9bc4866aeca69c2dffa";
            case "win32-x64" -> "8883a3dffbd0a16cf4ef95206ea05283f78908dbfb118f73c83f4951dcc06d77";
            default -> throw new IllegalArgumentException("Unsupported ffmpeg platform: " + platform);
        };
        long size = switch (platform) {
            case "darwin-arm64" -> 19_246_198L;
            case "darwin-x64" -> 25_296_431L;
            case "linux-arm64" -> 25_568_691L;
            case "linux-x64" -> 29_354_986L;
            case "win32-x64" -> 29_581_307L;
            default -> throw new IllegalArgumentException("Unsupported ffmpeg platform: " + platform);
        };
        return new Download(Tool.FFMPEG, FFMPEG_BASE + "ffmpeg-" + platform + ".gz", fileName, true, digest, size);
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
    public static synchronized boolean install(List<Download> downloads, Consumer<String> log) {
        if (STATUS.busy()) return false;
        if (downloads == null) {
            fail("invalid download plan");
            return false;
        }
        List<Download> immutable;
        try { immutable = List.copyOf(downloads); }
        catch (RuntimeException invalid) {
            fail("invalid download plan");
            return false;
        }
        if (immutable.isEmpty()) {
            STATUS.state = State.READY;
            STATUS.message = "";
            return true;
        }
        if (!isApprovedPlan(immutable)) {
            fail("download plan is not an approved platform release");
            return false;
        }
        STATUS.state = State.INSTALLING;
        STATUS.perMille = 0;
        STATUS.message = "";
        Thread thread = new Thread(() -> run(immutable, log), "siege-tools");
        thread.setDaemon(true);
        try { thread.start(); }
        catch (RuntimeException startFailure) {
            fail("could not start installer: " + safe(startFailure.getMessage()));
            return false;
        }
        return true;
    }

    private static boolean isApprovedPlan(List<Download> downloads) {
        java.util.HashSet<Tool> seen = new java.util.HashSet<>();
        for (Download download : downloads) {
            if (download == null || !seen.add(download.tool())) return false;
            Download expected = expectedDownload(download.tool());
            if (expected == null || !expected.equals(download)) return false;
        }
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
        HttpClient client;
        try {
            client = HttpClient.newBuilder()
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .connectTimeout(Duration.ofSeconds(30))
                    .build();
        } catch (RuntimeException unavailable) {
            fail("could not initialize downloader: " + safe(unavailable.getMessage()));
            return;
        }
        for (int i = 0; i < total; i++) {
            Download download = downloads.get(i);
            int base = i * 1000 / total;
            try {
                download(client, download, progress -> {
                    STATUS.perMille = Math.min(999, base + progress * (1000 / total) / 100);
                    STATUS.message = download.label();
                }, log);
            } catch (Exception error) {
                if (error instanceof InterruptedException) Thread.currentThread().interrupt();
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
        URI uri;
        try { uri = URI.create(download.url()); }
        catch (IllegalArgumentException invalid) { throw new IOException("invalid download URL", invalid); }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                || !uri.getHost().equalsIgnoreCase("github.com")) {
            throw new IOException("tool source must be a pinned GitHub HTTPS release");
        }
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(TIMEOUT)
                .header("User-Agent", "SIEGE-client")
                .GET().build();
        Path rawTemp = toolsDir().resolve(download.fileName() + ".download.part");
        Path installTemp = toolsDir().resolve(download.fileName() + ".install.part");
        Files.deleteIfExists(rawTemp);
        Files.deleteIfExists(installTemp);
        try {
            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream body = response.body()) {
                if (response.statusCode() / 100 != 2) throw new IOException("HTTP " + response.statusCode());
                URI finalUri = response.uri();
                String finalHost = finalUri.getHost() == null ? "" : finalUri.getHost().toLowerCase(Locale.ROOT);
                if (!"https".equalsIgnoreCase(finalUri.getScheme())
                        || !(finalHost.equals("github.com") || finalHost.endsWith(".githubusercontent.com"))) {
                    throw new IOException("release redirected to an untrusted host");
                }
                long headerSize = response.headers().firstValueAsLong("content-length").orElse(-1L);
                if (headerSize > 0L && headerSize != download.sizeBytes())
                    throw new IOException("release asset size does not match pinned metadata");
                long expectedSize = download.sizeBytes();
                var digest = sha256Digest();
                byte[] buffer = new byte[1 << 16];
                long written = 0L;
                int lastReported = -1;
                try (OutputStream out = Files.newOutputStream(rawTemp)) {
                    int read;
                    while ((read = body.read(buffer)) != -1) {
                        if (read == 0) continue;
                        written += read;
                        if (written > MAX_DOWNLOAD_BYTES) throw new IOException("download exceeds size limit");
                        out.write(buffer, 0, read);
                        digest.update(buffer, 0, read);
                        if (expectedSize > 0) {
                            int percent = (int) Math.min(100L, written * 100L / expectedSize);
                            if (percent != lastReported) {
                                lastReported = percent;
                                progress.accept(percent);
                            }
                        }
                    }
                }
                if (written != download.sizeBytes()) throw new IOException("release asset size verification failed");
                String actual = hex(digest.digest());
                if (!actual.equals(download.sha256())) throw new IOException("SHA-256 verification failed");
            }

            if (download.gzip()) {
                try (InputStream compressed = new GZIPInputStream(Files.newInputStream(rawTemp), 1 << 16);
                     OutputStream out = Files.newOutputStream(installTemp)) {
                    byte[] buffer = new byte[1 << 16];
                    long expanded = 0L;
                    int read;
                    while ((read = compressed.read(buffer)) != -1) {
                        if (read == 0) continue;
                        expanded += read;
                        if (expanded > MAX_INSTALLED_BYTES) throw new IOException("expanded executable exceeds size limit");
                        out.write(buffer, 0, read);
                    }
                }
            } else {
                Files.copy(rawTemp, installTemp, StandardCopyOption.REPLACE_EXISTING);
            }
            long installedSize = Files.size(installTemp);
            if (installedSize < 4_096L || installedSize > MAX_INSTALLED_BYTES)
                throw new IOException("installed executable size is invalid");
            if (!looksExecutable(readHead(installTemp), false)) throw new IOException("download is not a supported executable");

            Path target = toolsDir().resolve(download.fileName());
            try {
                Files.move(installTemp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                Files.move(installTemp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            synchronized (SiegeAudioToolchain.class) { VERIFIED.remove(target); }
            markExecutable(target);
            if (log != null) {
                try { log.accept("installed verified " + target.getFileName()); }
                catch (RuntimeException callbackFailure) { SiegeFaults.record("MUS", callbackFailure); }
            }
        } finally {
            Files.deleteIfExists(rawTemp);
            Files.deleteIfExists(installTemp);
        }
    }

    /** Constant-time comparison is unnecessary here; checksum strings are public, but format is strict. */
    public static boolean sha256Matches(Path file, String expected) {
        if (file == null || expected == null || !expected.matches("[0-9a-f]{64}")) return false;
        try {
            var digest = sha256Digest();
            try (InputStream in = Files.newInputStream(file)) {
                byte[] buffer = new byte[1 << 16];
                int read;
                while ((read = in.read(buffer)) != -1) if (read > 0) digest.update(buffer, 0, read);
            }
            return hex(digest.digest()).equals(expected);
        } catch (IOException ignored) {
            return false;
        }
    }

    private static MessageDigest sha256Digest() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException("SHA-256 unavailable", impossible); }
    }

    private static String hex(byte[] bytes) {
        StringBuilder out = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) out.append(String.format(Locale.ROOT, "%02x", value & 0xFF));
        return out.toString();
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
        return isWindows(lower(System.getProperty("os.name", "")));
    }

    private static boolean isWindows(String os) { return os.startsWith("windows"); }

    private static boolean isMac(String os) { return os.contains("mac") || os.startsWith("darwin"); }

    private static boolean isX64(String arch) {
        return arch.equals("amd64") || arch.equals("x86_64") || arch.equals("x86-64") || arch.equals("x64");
    }

    private static String lower(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }

    /** Solo para pruebas: deja el estado como al arrancar. */
    public static void resetForTests() {
        STATUS.state = State.MISSING;
        STATUS.message = "";
        STATUS.perMille = 0;
        synchronized (SiegeAudioToolchain.class) { VERIFIED.clear(); }
    }
}
