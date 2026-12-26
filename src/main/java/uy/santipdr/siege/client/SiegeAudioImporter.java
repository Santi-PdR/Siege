package uy.santipdr.siege.client;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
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
    /** Tiempo sin ningun aviso del proceso; una descarga larga que avanza no se corta. */
    public static final long IMPORT_TIMEOUT_SECONDS = 300L;
    /** Tope aunque siga avanzando: seis plazos, media hora. */
    private static final int IMPORT_MAX_WINDOWS = 6;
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
    public enum Operation { DOWNLOAD, CONVERSION }

    public static final class Job {
        private volatile State state = State.IDLE;
        private volatile Operation operation = Operation.DOWNLOAD;
        private volatile String message = "";
        private volatile String title = "";
        private volatile String fileName = "";
        private volatile String link = "";
        private volatile long durationMs;
        private volatile int percent = -1;
        private volatile long startedAt = System.currentTimeMillis();
        private volatile long finishedAt;
        private volatile java.nio.file.attribute.BasicFileAttributes outputStamp;

        private void captureOutput(Path path) throws IOException {
            outputStamp = Files.readAttributes(path, java.nio.file.attribute.BasicFileAttributes.class,
                    java.nio.file.LinkOption.NOFOLLOW_LINKS);
            if (!outputStamp.isRegularFile())
                throw new IOException("cannot verify generated file identity");
        }

        public boolean ownsOutput(Path path) {
            try {
                var before = outputStamp;
                var now = Files.readAttributes(path, java.nio.file.attribute.BasicFileAttributes.class,
                        java.nio.file.LinkOption.NOFOLLOW_LINKS);
                return before != null && now.isRegularFile() && sameIdentity(before, now);
            } catch (IOException | SecurityException unavailable) { return false; }
        }

        public void markRunning() {
            state = State.RUNNING;
            message = "";
            percent = -1;
        }

        public void markConverting() { markConverting(""); }
        public void markConverting(String sourceFile) {
            operation = Operation.CONVERSION;
            fileName = sourceFile == null ? "" : sourceFile;
        }
        public boolean converting() { return operation == Operation.CONVERSION; }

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
        // yt-dlp solo busca ffmpeg en el PATH: el que instala SIEGE hay que nombrarselo,
        // o la descarga termina y la extraccion falla con "ffmpeg not found".
        String ffmpeg = SiegeAudioToolchain.command(SiegeAudioToolchain.Tool.FFMPEG);
        if (Path.of(ffmpeg).isAbsolute()) {
            cmd.add("--ffmpeg-location");
            cmd.add(ffmpeg);
        }
        cmd.add("-o");
        // El destino es una plantilla: un % en el nombre de la carpeta se duplica.
        cmd.add(outputBase.toString().replace("%", "%%"));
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
        if (base.isEmpty()) {
            String safeFallback = fallback == null ? "" : fallback.toLowerCase(Locale.ROOT);
            safeFallback = java.text.Normalizer.normalize(safeFallback, java.text.Normalizer.Form.NFD)
                    .replaceAll("\\p{M}+", "")
                    .replaceAll("[^a-z0-9]+", "-")
                    .replaceAll("(^-+|-+$)", "");
            base = "personal-" + (safeFallback.isEmpty() ? "track" : safeFallback);
        }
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
        // The screen/queue already gates imports on the cached asynchronous
        // tool check. Reuse that result here instead of launching a second pair
        // of version processes for every queued link.
        Tools tools = SiegePersonalMusic.tools();
        if (!tools.canImportLinks()) {
            job.state = State.FAILED;
            job.message = tools.ytDlp ? "ffmpeg missing" : "yt-dlp + ffmpeg missing";
            return job;
        }
        job.state = State.RUNNING;
        Path tempDir = null;
        try {
            Files.createDirectories(musicRoot);
            sweepAbandoned(musicRoot);
            tempDir = Files.createTempDirectory(musicRoot, ".import-");
            String base = safeFileBase(title, "track");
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
                job.message = exit == 0 ? "no audio produced"
                        : exit == -1 ? "timed out after " + IMPORT_TIMEOUT_SECONDS + " seconds"
                        : "exit " + exit;
                return job;
            }
            SiegeWavDecoder.Info audio = SiegeWavDecoder.probe(produced);
            if (!audio.playable()) {
                job.state = State.FAILED;
                job.message = "unsupported or invalid WAV output";
                return job;
            }
            long duration = audio.durationMs();
            // Reservar el destino y mover en el mismo paso: antes se elegia un
            // nombre libre, otro import lo tomaba y REPLACE_EXISTING pisaba una
            // pista que ya estaba en la lista.
            Path target = publishOutput(produced, musicRoot, base);
            String fileName = target.getFileName().toString();
            job.fileName = fileName;
            job.captureOutput(target);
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
        job.markConverting(source == null || source.getFileName() == null
                ? "" : source.getFileName().toString());
        job.title = title == null ? "" : title;
        // Conversion is queued only after the cached tool check succeeds; do
        // not probe ffmpeg again for every file in a batch.
        if (!SiegePersonalMusic.tools().canConvertFiles()) {
            job.state = State.FAILED;
            job.message = "ffmpeg missing";
            return job;
        }
        job.state = State.RUNNING;
        Path tempDir = null;
        try {
            Files.createDirectories(musicRoot);
            sweepAbandoned(musicRoot);
            tempDir = Files.createTempDirectory(musicRoot, ".convert-");
            String base = safeFileBase(title, "track");
            Path output = tempDir.resolve(base + ".wav");
            int exit = run(fileCommand(source, output), tempDir, logger);
            // Un ffmpeg que ya tiene el audio en WAV no necesita nada: si no
            // produjo salida pero la fuente ya es PCM, se copia tal cual. Asi
            // "convertir" tambien funciona en un archivo que ya estaba listo.
            boolean copiedOriginal = false;
            if ((exit != 0 || !Files.isRegularFile(output) || Files.size(output) < 44L)
                    && SiegeWavDecoder.probe(source).playable()) {
                Files.copy(source, output, StandardCopyOption.REPLACE_EXISTING);
                copiedOriginal = true;
            }
            // A failed ffmpeg can leave a valid-looking but incomplete WAV.
            // It is only safe to continue on failure when the known playable
            // original itself was copied to the private work directory.
            if (exit != 0 && !copiedOriginal) {
                job.state = State.FAILED;
                job.message = exit == -1 ? "timed out after " + IMPORT_TIMEOUT_SECONDS + " seconds" : "exit " + exit;
                return job;
            }
            SiegeWavDecoder.Info audio = Files.isRegularFile(output)
                    ? SiegeWavDecoder.probe(output) : SiegeWavDecoder.Info.invalid("no output");
            if (!audio.playable()) {
                job.state = State.FAILED;
                job.message = exit == 0 ? "unsupported or invalid WAV output"
                        : exit == -1 ? "timed out after " + IMPORT_TIMEOUT_SECONDS + " seconds"
                        : "exit " + exit;
                return job;
            }
            Path target = publishOutput(output, musicRoot, base);
            String fileName = target.getFileName().toString();
            job.fileName = fileName;
            job.captureOutput(target);
            job.durationMs = audio.durationMs();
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
            return Math.max(0L, Math.min(SiegeAudioProbe.MAX_MS, millis));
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
        var heard = new java.util.concurrent.atomic.AtomicLong();
        Thread reader = new Thread(() -> {
            try (BufferedReader lines = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = lines.readLine()) != null) {
                    heard.incrementAndGet();
                    if (logger == null) continue;
                    try { logger.accept(line); }
                    catch (RuntimeException callbackFailure) { SiegeFaults.record("MUS", callbackFailure); }
                }
            } catch (IOException ignored) { SiegeFaults.record("MUS", ignored); }
        }, "siege-import-log");
        reader.setDaemon(true);
        reader.start();
        try {
            long seen = 0L;
            int windows = 0;
            while (!process.waitFor(IMPORT_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                long now = heard.get();
                if (now != seen && ++windows < IMPORT_MAX_WINDOWS) {
                    seen = now;
                    continue;
                }
                if (destroyAndWait(process)) {
                    Thread.currentThread().interrupt();
                    throw new InterruptedException("interrupted while stopping timed-out importer");
                }
                reader.join(1_000L);
                return -1;
            }
            reader.join(1_000L);
            return process.exitValue();
        } catch (InterruptedException interrupted) {
            destroyAndWait(process);
            Thread.currentThread().interrupt();
            throw interrupted;
        }
    }

    /** Stop a child process completely before its temporary working directory is removed. */
    private static boolean destroyAndWait(Process process) {
        boolean interrupted = false;
        List<ProcessHandle> descendants;
        try { descendants = process.descendants().toList(); }
        catch (RuntimeException unavailable) {
            SiegeFaults.record("MUS", unavailable);
            descendants = List.of();
        }
        for (ProcessHandle child : descendants) {
            try { child.destroyForcibly(); }
            catch (RuntimeException failure) { SiegeFaults.record("MUS", failure); }
        }
        process.destroyForcibly();
        for (ProcessHandle child : descendants) {
            while (child.isAlive()) {
                try { child.onExit().get(1L, TimeUnit.SECONDS); }
                catch (InterruptedException ignored) {
                    interrupted = true;
                    try { child.destroyForcibly(); }
                    catch (RuntimeException failure) { SiegeFaults.record("MUS", failure); }
                } catch (java.util.concurrent.TimeoutException timeout) {
                    try { child.destroyForcibly(); }
                    catch (RuntimeException failure) { SiegeFaults.record("MUS", failure); }
                } catch (java.util.concurrent.ExecutionException ignored) { break; }
            }
        }
        while (process.isAlive()) {
            try { process.waitFor(); }
            catch (InterruptedException ignored) { interrupted = true; }
        }
        return interrupted;
    }

    private static String probeVersion(List<String> command) {
        Process process = null;
        Thread reader = null;
        ByteArrayOutputStream captured = new ByteArrayOutputStream(256);
        try {
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.redirectErrorStream(true);
            process = builder.start();
            InputStream stream = process.getInputStream();
            reader = new Thread(() -> {
                try (stream) {
                    byte[] buffer = new byte[512];
                    int count;
                    while ((count = stream.read(buffer)) >= 0) {
                        synchronized (captured) {
                            int remaining = 256 - captured.size();
                            if (remaining > 0) captured.write(buffer, 0, Math.min(count, remaining));
                        }
                    }
                } catch (IOException ignored) { SiegeFaults.record("MUS", ignored); }
            }, "siege-tool-version");
            reader.setDaemon(true);
            reader.start();
            if (!process.waitFor(5, TimeUnit.SECONDS)) {
                boolean interrupted = destroyAndWait(process);
                try { reader.join(1_000L); } catch (InterruptedException ignored) { interrupted = true; }
                if (interrupted) Thread.currentThread().interrupt();
                return "";
            }
            reader.join(1_000L);
            if (reader.isAlive()) {
                boolean interrupted = destroyAndWait(process);
                try { reader.join(1_000L); } catch (InterruptedException ignored) { interrupted = true; }
                if (interrupted) Thread.currentThread().interrupt();
                return "";
            }
            if (process.exitValue() != 0) return "";
            String output;
            synchronized (captured) { output = captured.toString(StandardCharsets.UTF_8).trim(); }
            int newline = output.indexOf('\n');
            if (newline > 0) output = output.substring(0, newline);
            return output.length() > 48 ? output.substring(0, 48).trim() : output;
        } catch (InterruptedException interrupted) {
            if (process != null) destroyAndWait(process);
            Thread.currentThread().interrupt();
            return "";
        } catch (Exception missing) {
            if (process != null && process.isAlive() && destroyAndWait(process))
                Thread.currentThread().interrupt();
            return "";
        }
    }

    private static int parsePercent(String line) {
        if (line == null) return -1;
        int percent = line.indexOf('%');
        if (percent <= 0) return -1;
        int start = percent - 1;
        while (start >= 0 && (Character.isDigit(line.charAt(start)) || line.charAt(start) == '.')) start--;
        String number = line.substring(start + 1, percent).trim();
        if (number.isEmpty()) return -1;
        try {
            double value = Double.parseDouble(number);
            if (!Double.isFinite(value)) return -1;
            return (int)Math.round(Math.max(0.0D, Math.min(100.0D, value)));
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
     * Same file, unchanged. Windows never reports a file key, so requiring one
     * rejected every finished download and conversion there; without it the
     * creation time takes its place next to size and modification time.
     */
    static boolean sameIdentity(java.nio.file.attribute.BasicFileAttributes first,
                                java.nio.file.attribute.BasicFileAttributes second) {
        if (first == null || second == null) return false;
        boolean sameFile = first.fileKey() == null && second.fileKey() == null
                ? first.creationTime().equals(second.creationTime())
                : java.util.Objects.equals(first.fileKey(), second.fileKey());
        return sameFile && first.size() == second.size()
                && first.lastModifiedTime().equals(second.lastModifiedTime());
    }

    /** Publish a validated WAV without ever replacing an existing path. */
    private static Path publishOutput(Path output, Path root, String base) throws IOException {
        requireSafeBase(base);
        var stamp = Files.readAttributes(output, java.nio.file.attribute.BasicFileAttributes.class,
                java.nio.file.LinkOption.NOFOLLOW_LINKS);
        if (!stamp.isRegularFile())
            throw new IOException("cannot verify output identity on this filesystem");
        for (int counter = 1; counter <= 999; counter++) {
            String candidate = (counter == 1 ? base : base + "-" + counter) + ".wav";
            Path target = root.resolve(candidate);
            try {
                // A hard link publishes the completed inode atomically where supported.
                Files.createLink(target, output);
                return target;
            } catch (java.nio.file.FileAlreadyExistsException taken) {
                continue;
            } catch (UnsupportedOperationException | IOException linkUnavailable) {
                try {
                    // Copy without REPLACE_EXISTING; CREATE_NEW semantics prevent
                    // a race from overwriting an unrelated file. A crash can leave
                    // an unreferenced partial file on filesystems lacking links.
                    Files.copy(output, target);
                    return target;
                } catch (java.nio.file.FileAlreadyExistsException taken) {
                    continue;
                }
            }
        }
        throw new IOException("no free name for " + base);
    }

    /** A filename stem, never an absolute path or a cross-platform separator. */
    private static void requireSafeBase(String base) throws IOException {
        if (base == null || base.isBlank() || base.equals(".") || base.equals("..")
                || base.indexOf('/') >= 0 || base.indexOf('\\') >= 0
                || base.indexOf(':') >= 0 || base.indexOf('\0') >= 0) {
            throw new IOException("invalid output filename");
        }
    }

    /**
     * Reserve an empty path atomically. The returned path is not a secure
     * handle: another process could replace it, so the importer publishes a
     * completed file with create-new semantics instead of writing over it.
     */
    public static Path reserveTarget(Path musicRoot, String base) throws IOException {
        requireSafeBase(base);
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

    /**
     * Carpetas de trabajo que dejo una sesion cerrada a mitad de una descarga: guardan un
     * WAV entero que nadie va a usar. Un dia de margen respeta a otra ventana del juego.
     */
    public static void sweepAbandoned(Path musicRoot) {
        long limit = System.currentTimeMillis() - 86_400_000L;
        try (var entries = Files.list(musicRoot)) {
            for (Path entry : entries.toList()) {
                if (!entry.getFileName().toString().matches("\\.(import|convert)-\\d+")
                        || !Files.isDirectory(entry, java.nio.file.LinkOption.NOFOLLOW_LINKS)
                        || Files.getLastModifiedTime(entry).toMillis() > limit) continue;
                deleteTree(entry);
            }
        } catch (IOException | SecurityException unavailable) { SiegeFaults.record("MUS", unavailable); }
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
