package uy.santipdr.siege.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Bridge to the local toolchain that turns a link into PCM WAV.
 *
 * SIEGE no incluye ni redistribuye un descargador adentro del jar. Si el
 * jugador ya tiene {@code yt-dlp} y {@code ffmpeg}, se usan; si no, la pantalla
 * ofrece instalarlos en {@code config/siege/tools} con un clic
 * ({@link SiegeAudioToolchain}) y despues el link se resuelve igual. Cuando
 * ninguna de las dos cosas pasa, el trabajo falla con un mensaje concreto en
 * lugar de dejar una entrada muda en la lista.
 *
 * No Minecraft types are used here on purpose: command construction and WAV
 * inspection stay unit-testable.
 */
public final class SiegeAudioImporter {
    public static final long IMPORT_TIMEOUT_SECONDS = 300L;
    public static final int TARGET_RATE = 44_100;
    public static final int TARGET_CHANNELS = 2;

    public record Tools(boolean ytDlp, boolean ffmpeg, String ytDlpVersion, String ffmpegVersion) {
        public boolean canImportLinks() { return ytDlp && ffmpeg; }
        public boolean canConvertFiles() { return ffmpeg; }
        public String label(boolean spanish) {
            String yt = ytDlp ? "yt-dlp" : (spanish ? "sin yt-dlp" : "no yt-dlp");
            String ff = ffmpeg ? "ffmpeg" : (spanish ? "sin ffmpeg" : "no ffmpeg");
            return yt + " · " + ff;
        }
    }

    public enum State { IDLE, RUNNING, DONE, FAILED }

    public static final class Job {
        private volatile State state = State.IDLE;
        private volatile String message = "";
        private volatile String title = "";
        private volatile String fileName = "";
        private volatile String link = "";
        private volatile long durationMs;
        private volatile int percent = -1;
        private volatile long startedAt = System.currentTimeMillis();
        private volatile long finishedAt;

        public void markRunning() {
            state = State.RUNNING;
            message = "";
            percent = -1;
        }

        public State state() { return state; }
        public String message() { return message; }
        public String link() { return link; }
        public long startedAt() { return startedAt; }
        public long finishedAt() { return finishedAt; }

        /**
         * Marca el final una sola vez.
         *
         * La cola de import mira este dato para saber que el turno termino y
         * pasar al siguiente; escribirlo desde un solo lugar evita dos
         * terminaciones distintas del mismo trabajo.
         */
        public void markFinished(State next, String reason) {
            if (finishedAt == 0L) finishedAt = System.currentTimeMillis();
            message = reason == null ? "" : reason;
            state = next;
        }

        public String title() { return title; }
        public String fileName() { return fileName; }
        public long durationMs() { return durationMs; }
        public int percent() { return percent; }
        public boolean running() { return state == State.RUNNING; }
    }

    private SiegeAudioImporter() { }

    /**
     * Primero el binario instalado por SIEGE y despues el del sistema.
     *
     * La instalacion automatica deja las herramientas en config/siege/tools; si
     * el jugador ya las tenia en el PATH, se usa esa copia sin duplicar 110 MB.
     */
    public static Tools detect() {
        String yt = SiegeAudioToolchain.command(SiegeAudioToolchain.Tool.YT_DLP);
        String ff = SiegeAudioToolchain.command(SiegeAudioToolchain.Tool.FFMPEG);
        String ytVersion = probeVersion(List.of(yt, "--version"));
        String ffVersion = probeVersion(List.of(ff, "-version"));
        return new Tools(!ytVersion.isEmpty(), !ffVersion.isEmpty(), ytVersion, ffVersion);
    }

    /** Deterministic command used for a link import; exposed for contract tests. */
    public static List<String> linkCommand(Path outputBase, String link) {
        List<String> cmd = new ArrayList<>();
        cmd.add(SiegeAudioToolchain.command(SiegeAudioToolchain.Tool.YT_DLP));
        cmd.add("--no-playlist");
        cmd.add("--no-warnings");
        cmd.add("--newline");
        cmd.add("--extract-audio");
        cmd.add("--audio-format");
        cmd.add("wav");
        cmd.add("--postprocessor-args");
        cmd.add("ffmpeg:-ac " + TARGET_CHANNELS + " -ar " + TARGET_RATE);
        cmd.add("-o");
        cmd.add(outputBase.toString());
        cmd.add(link);
        return List.copyOf(cmd);
    }

    /** Deterministic command used to normalise a file the player already has. */
    public static List<String> fileCommand(Path input, Path output) {
        return List.of(SiegeAudioToolchain.command(SiegeAudioToolchain.Tool.FFMPEG),
                "-y", "-hide_banner", "-loglevel", "error",
                "-i", input.toString(),
                "-vn", "-ac", Integer.toString(TARGET_CHANNELS),
                "-ar", Integer.toString(TARGET_RATE),
                "-c:a", "pcm_s16le",
                output.toString());
    }

    public static String safeFileBase(String title, String fallback) {
        String base = title == null ? "" : title.toLowerCase(Locale.ROOT);
        base = java.text.Normalizer.normalize(base, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+|-+$)", "");
        if (base.isEmpty()) base = "personal-" + (fallback == null ? "track" : fallback);
        if (base.length() > 48) base = base.substring(0, 48).replaceAll("-+$", "");
        return base;
    }

    /**
     * Runs the whole import on the calling thread. Callers must use a worker
     * thread: this blocks for as long as the download takes.
     */
    public static Job importLink(Path musicRoot, String link, String title, Consumer<String> logger) {
        Job job = new Job();
        job.title = title == null ? "" : title;
        job.link = link == null ? "" : link;
        // Validate the link first: a bad link is the player's problem to fix,
        // whereas missing tools can be installed later.
        if (!SiegeMusicLink.supported(link)) {
            job.state = State.FAILED;
            job.message = "unsupported link";
            return job;
        }
        Tools tools = detect();
        if (!tools.canImportLinks()) {
            job.state = State.FAILED;
            job.message = tools.ytDlp ? "ffmpeg missing" : "yt-dlp + ffmpeg missing";
            return job;
        }
        job.state = State.RUNNING;
        Path tempDir = null;
        try {
            Files.createDirectories(musicRoot);
            tempDir = Files.createTempDirectory(musicRoot, ".import-");
            String base = safeFileBase(title, SiegeMusicLink.linkId(link));
            Path outputBase = tempDir.resolve(base);
            List<String> command = linkCommand(outputBase, link);
            int exit = run(command, tempDir, line -> {
                if (logger != null) logger.accept(line);
                int parsed = parsePercent(line);
                if (parsed >= 0) job.percent = parsed;
            });
            Path produced = findWav(tempDir);
            if (exit != 0 || produced == null) {
                job.state = State.FAILED;
                job.message = exit == 0 ? "no audio produced" : "exit " + exit;
                return job;
            }
            long duration = readWavDurationMs(produced);
            // Reservar el destino y mover en el mismo paso: antes se elegia un
            // nombre libre, otro import lo tomaba y REPLACE_EXISTING pisaba una
            // pista que ya estaba en la lista.
            Path target = reserveTarget(musicRoot, base);
            String fileName = target.getFileName().toString();
            Files.move(produced, target, StandardCopyOption.REPLACE_EXISTING);
            job.fileName = fileName;
            job.durationMs = duration;
            job.percent = 100;
            job.state = State.DONE;
            job.message = "ok";
            return job;
        } catch (Exception error) {
            job.state = State.FAILED;
            job.message = error.getClass().getSimpleName() + ": " + safeMessage(error.getMessage());
            return job;
        } finally {
            deleteTree(tempDir);
        }
    }

    /** Normalises a local file (any ffmpeg-readable format) into a PCM WAV. */
    public static Job convertFile(Path musicRoot, Path source, String title, Consumer<String> logger) {
        Job job = new Job();
        job.title = title == null ? "" : title;
        if (!detect().canConvertFiles()) {
            job.state = State.FAILED;
            job.message = "ffmpeg missing";
            return job;
        }
        job.state = State.RUNNING;
        Path tempDir = null;
        try {
            Files.createDirectories(musicRoot);
            tempDir = Files.createTempDirectory(musicRoot, ".convert-");
            String base = safeFileBase(title, "track");
            Path output = tempDir.resolve(base + ".wav");
            int exit = run(fileCommand(source, output), tempDir, logger);
            // Un ffmpeg que ya tiene el audio en WAV no necesita nada: si no
            // produjo salida pero la fuente ya es PCM, se copia tal cual. Asi
            // "convertir" tambien funciona en un archivo que ya estaba listo.
            if ((exit != 0 || !Files.isRegularFile(output) || Files.size(output) < 44L)
                    && SiegeWavDecoder.probe(source).playable()) {
                Files.copy(source, output, StandardCopyOption.REPLACE_EXISTING);
            }
            if (!Files.isRegularFile(output) || Files.size(output) < 44L) {
                job.state = State.FAILED;
                job.message = "exit " + exit;
                return job;
            }
            Path target = reserveTarget(musicRoot, base);
            String fileName = target.getFileName().toString();
            Files.move(output, target, StandardCopyOption.REPLACE_EXISTING);
            job.fileName = fileName;
            job.durationMs = readWavDurationMs(target);
            job.percent = 100;
            job.state = State.DONE;
            job.message = "ok";
            return job;
        } catch (Exception error) {
            job.state = State.FAILED;
            job.message = error.getClass().getSimpleName();
            return job;
        } finally {
            deleteTree(tempDir);
        }
    }

    /**
     * Reads duration straight from the RIFF header. Returns 0 for anything that
     * is not a PCM WAV SIEGE can actually stream.
     */
    public static long readWavDurationMs(Path file) {
        if (file == null || !Files.isRegularFile(file)) return 0L;
        try (InputStream in = Files.newInputStream(file)) {
            byte[] header = in.readNBytes(12);
            if (header.length < 12) return 0L;
            if (!new String(header, 0, 4, StandardCharsets.US_ASCII).equals("RIFF")) return 0L;
            if (!new String(header, 8, 4, StandardCharsets.US_ASCII).equals("WAVE")) return 0L;
            long byteRate = 0L;
            long dataSize = 0L;
            while (true) {
                byte[] chunk = in.readNBytes(8);
                if (chunk.length < 8) break;
                String id = new String(chunk, 0, 4, StandardCharsets.US_ASCII);
                long size = readUInt32(chunk, 4);
                if (id.equals("fmt ")) {
                    byte[] fmt = in.readNBytes((int) Math.min(size, 64));
                    if (fmt.length >= 12) byteRate = readUInt32(fmt, 8);
                    long skip = size - fmt.length + (size % 2);
                    if (skip > 0) in.skipNBytes(skip);
                } else if (id.equals("data")) {
                    dataSize = size;
                    break;
                } else {
                    in.skipNBytes(size + (size % 2));
                }
            }
            if (byteRate <= 0L || dataSize <= 0L) return 0L;
            long millis = Math.round(dataSize * 1000.0D / byteRate);
            return Math.max(0L, Math.min(30L * 60L * 1000L, millis));
        } catch (Exception invalid) {
            return 0L;
        }
    }

    public static boolean isWav(Path file) {
        return readWavDurationMs(file) > 0L;
    }

    private static int run(List<String> command, Path workingDir, Consumer<String> logger) throws IOException, InterruptedException {
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.directory(workingDir.toFile());
        builder.redirectErrorStream(true);
        Process process = builder.start();
        Thread reader = new Thread(() -> {
            try (BufferedReader lines = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = lines.readLine()) != null) {
                    if (logger != null) logger.accept(line);
                }
            } catch (IOException ignored) { SiegeFaults.record("MUS", ignored); }
        }, "siege-import-log");
        reader.setDaemon(true);
        reader.start();
        if (!process.waitFor(IMPORT_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            return -1;
        }
        reader.join(1_000L);
        return process.exitValue();
    }

    private static String probeVersion(List<String> command) {
        try {
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.redirectErrorStream(true);
            Process process = builder.start();
            String output;
            try (var stream = process.getInputStream()) {
                output = new String(stream.readNBytes(256), StandardCharsets.UTF_8).trim();
            }
            if (!process.waitFor(5, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return "";
            }
            if (process.exitValue() != 0) return "";
            int newline = output.indexOf('\n');
            if (newline > 0) output = output.substring(0, newline);
            return output.length() > 48 ? output.substring(0, 48).trim() : output;
        } catch (Exception missing) {
            return "";
        }
    }

    private static int parsePercent(String line) {
        if (line == null) return -1;
        int percent = line.indexOf('%');
        if (percent <= 0) return -1;
        int start = percent - 1;
        while (start >= 0 && Character.isDigit(line.charAt(start))) start--;
        String number = line.substring(start + 1, percent).trim();
        if (number.isEmpty()) return -1;
        try {
            return Math.max(0, Math.min(100, Integer.parseInt(number)));
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private static Path findWav(Path dir) throws IOException {
        if (dir == null || !Files.isDirectory(dir)) return null;
        try (var files = Files.list(dir)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".wav"))
                    .findFirst().orElse(null);
        }
    }

    /**
     * Crea el archivo destino de forma atomica y devuelve su ruta.
     *
     * {@code Files.createFile} falla si el nombre ya existe, asi que dos
     * imports simultaneos no pueden quedarse con el mismo archivo: el segundo
     * prueba el siguiente sufijo. El llamador escribe encima del archivo vacio
     * que reservamos.
     */
    public static Path reserveTarget(Path musicRoot, String base) throws IOException {
        Files.createDirectories(musicRoot);
        for (int counter = 1; counter <= 999; counter++) {
            String candidate = (counter == 1 ? base : base + "-" + counter) + ".wav";
            Path path = musicRoot.resolve(candidate);
            try {
                Files.createFile(path);
                return path;
            } catch (java.nio.file.FileAlreadyExistsException taken) {
                // Nombre ocupado: siguiente.
            }
        }
        throw new IOException("no free name for " + base);
    }

    private static void deleteTree(Path dir) {
        if (dir == null) return;
        try (var files = Files.walk(dir)) {
            files.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                try { Files.deleteIfExists(path); } catch (IOException ignored) { SiegeFaults.record("MUS", ignored); }
            });
        } catch (IOException ignored) { SiegeFaults.record("MUS", ignored); }
    }

    private static String safeMessage(String value) {
        if (value == null) return "";
        return value.length() > 120 ? value.substring(0, 120) : value;
    }

    private static long readUInt32(byte[] bytes, int offset) {
        return (bytes[offset] & 0xFFL)
                | ((bytes[offset + 1] & 0xFFL) << 8)
                | ((bytes[offset + 2] & 0xFFL) << 16)
                | ((bytes[offset + 3] & 0xFFL) << 24);
    }

    /**
     * Escribe un WAV mudo. Es público para que las pruebas puedan generar audio
     * real sin depender de yt-dlp: mientras el importador no pueda mostrar su
     * trabajo con un archivo conocido, no hay forma de saber si decodifica bien.
     */
    public static void writeSilentWav(Path target, int seconds, int rate, int channels) throws IOException {
        int frames = Math.max(1, seconds * rate);
        int dataSize = frames * channels * 2;
        try (OutputStream out = Files.newOutputStream(target)) {
            out.write("RIFF".getBytes(StandardCharsets.US_ASCII));
            writeUInt32(out, 36L + dataSize);
            out.write("WAVE".getBytes(StandardCharsets.US_ASCII));
            out.write("fmt ".getBytes(StandardCharsets.US_ASCII));
            writeUInt32(out, 16L);
            writeUInt16(out, 1);
            writeUInt16(out, channels);
            writeUInt32(out, rate);
            writeUInt32(out, (long) rate * channels * 2);
            writeUInt16(out, channels * 2);
            writeUInt16(out, 16);
            out.write("data".getBytes(StandardCharsets.US_ASCII));
            writeUInt32(out, dataSize);
            out.write(new byte[dataSize]);
        }
    }

    private static void writeUInt32(OutputStream out, long value) throws IOException {
        out.write((int) (value & 0xFF));
        out.write((int) ((value >> 8) & 0xFF));
        out.write((int) ((value >> 16) & 0xFF));
        out.write((int) ((value >> 24) & 0xFF));
    }

    private static void writeUInt16(OutputStream out, int value) throws IOException {
        out.write(value & 0xFF);
        out.write((value >> 8) & 0xFF);
    }
}
