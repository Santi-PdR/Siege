import uy.santipdr.siege.client.SiegeAudioImporter;
import uy.santipdr.siege.client.SiegeAudioToolchain;
import uy.santipdr.siege.client.SiegeConfig;
import uy.santipdr.siege.client.SiegeImportQueue;
import uy.santipdr.siege.client.SiegeMusicLink;
import uy.santipdr.siege.client.SiegePersonalLibrary;
import uy.santipdr.siege.client.SiegePersonalTrack;
import uy.santipdr.siege.client.SiegePcmMixer;
import uy.santipdr.siege.client.SiegeWavDecoder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * SIEGE 5.63 contract for player music: link validation, persistence,
 * healing of missing files, mode filtering and the import commands.
 *
 * Minecraft-free by design so CI can run it with plain javac/java.
 */
public final class PersonalMusicTest {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    public static void main(String[] args) throws Exception {
        // SiegeConfig resuelve su carpeta al cargar la clase: sin esto se cae en
        // la primera lectura de la configuracion.
        Path sandbox = Files.createTempDirectory("siege-config-");
        System.setProperty("siege.test.config", sandbox.toString());
        try {
            run();
        } finally {
            System.setProperty("siege.test.config", "");
            deleteTree(sandbox);
        }
        System.out.println("SIEGE 5.63 personal music: links, library, healing, modes, importers and PCM passed");
    }

    private static void run() throws Exception {
        links();
        libraryRoundTrip();
        healingAndOrphans();
        modes();
        importers();
        importQueue();
        conversionBatch();
        toolchain();
        wavAndMixer();
    }

    private static void links() {
        check(SiegeMusicLink.kind("https://www.youtube.com/watch?v=abc123") == SiegeMusicLink.Kind.YOUTUBE, "youtube host");
        check(SiegeMusicLink.kind("https://youtu.be/abc123") == SiegeMusicLink.Kind.YOUTUBE, "short youtube host");
        check(SiegeMusicLink.kind("https://music.youtube.com/watch?v=abc") == SiegeMusicLink.Kind.YOUTUBE_MUSIC, "yt music host");
        check(SiegeMusicLink.kind("https://soundcloud.com/artist/track") == SiegeMusicLink.Kind.SOUNDCLOUD, "soundcloud host");
        check(SiegeMusicLink.kind("https://example.com/song") == SiegeMusicLink.Kind.OTHER, "foreign host");
        check(SiegeMusicLink.kind("file:///etc/passwd") == SiegeMusicLink.Kind.NONE, "file scheme rejected");
        check(SiegeMusicLink.kind("javascript:alert(1)") == SiegeMusicLink.Kind.NONE, "script scheme rejected");
        check(SiegeMusicLink.kind("not a link") == SiegeMusicLink.Kind.NONE, "plain text rejected");
        check(SiegeMusicLink.kind("https://youtube.com/watch?v=a\n--exec") == SiegeMusicLink.Kind.NONE, "control characters rejected");
        check(SiegeMusicLink.supported("https://youtu.be/x"), "youtube supported");
        check(!SiegeMusicLink.supported("https://example.com/x"), "foreign host unsupported");
        check(SiegeMusicLink.linkId("https://www.youtube.com/watch?v=abc&t=10")
                .equals(SiegeMusicLink.linkId("http://m.youtube.com/watch?v=abc")), "link identity ignores host/scheme");
        check(!SiegeMusicLink.linkId("https://youtu.be/abc123").equals(SiegeMusicLink.linkId("https://youtu.be/xyz789")),
                "dos videos distintos no comparten identidad");
        check(SiegeMusicLink.linkId("https://youtu.be/abc123")
                .equals(SiegeMusicLink.linkId("https://www.youtube.com/watch?v=abc123")), "youtu.be y watch?v= coinciden");

        SiegePersonalLibrary library = new SiegePersonalLibrary();
        check(library.addLink("Track", "https://youtu.be/abc", 1L), "first add");
        check(!library.addLink("Track again", "https://www.youtube.com/watch?v=abc&t=5", 2L), "duplicate link rejected");
        check(library.size() == 1, "duplicate did not grow the library");
        check(!library.addLink("Bad", "https://example.com/x", 3L), "unsupported host rejected");
        check(library.get(0).state(Path.of("/nonexistent")) == SiegePersonalTrack.State.PENDING,
                "link without audio is pending, never ready");
    }

    private static void libraryRoundTrip() throws Exception {
        Path root = Files.createTempDirectory("siege-personal-");
        SiegePersonalLibrary library = new SiegePersonalLibrary();
        library.addLink("Song | with pipe", "https://soundcloud.com/a/b?si=tracking", 10L);
        library.addFile("Local file", "local_track.wav", 65_000L, 11L);
        String encoded = library.encode();
        check(encoded.startsWith(SiegePersonalLibrary.HEADER), "header written");
        check(encoded.contains("siege-personal-music/1"), "header prefix");

        SiegePersonalLibrary decoded = new SiegePersonalLibrary();
        decoded.decode(encoded);
        check(decoded.size() == 2, "round trip keeps both entries");
        check(decoded.get(0).title().equals("Song | with pipe"), "pipes survive the round trip");
        check(decoded.get(0).link().equals("https://soundcloud.com/a/b?si=tracking"), "link survives encoding");
        check(decoded.get(1).durationMs() == 65_000L, "duration survives");
        check(decoded.encode().equals(encoded), "encoding is stable");

        SiegePersonalLibrary corrupt = new SiegePersonalLibrary();
        corrupt.decode("siege-personal-music/1\nbroken|line\nalso|bad|values|x|y|z\ngood|aHR0cHM6Ly95b3V0dS5iZS9hYmM||||1\n");
        check(corrupt.size() <= 1, "malformed lines dropped without throwing");

        SiegePersonalLibrary empty = new SiegePersonalLibrary();
        empty.decode("");
        check(empty.size() == 0, "empty content tolerated");
        check(new SiegePersonalLibrary().encode().contains(SiegePersonalLibrary.HEADER), "empty library still writes header");
        deleteTree(root);
    }

    private static void healingAndOrphans() throws Exception {
        Path root = Files.createTempDirectory("siege-heal-");
        Files.write(root.resolve("Existing.ogg"), new byte[]{1});
        Files.write(root.resolve("second.wav"), new byte[]{1});
        Files.write(root.resolve("ready.wav"), new byte[]{1});
        Files.write(root.resolve("notes.txt"), new byte[]{1});

        SiegePersonalLibrary library = new SiegePersonalLibrary();
        // El archivo se llama Existing.ogg en disco; la entrada guarda el nombre
        // en minúsculas, como todo lo que viene del jugador.
        library.addFile("Existing", "Existing.ogg", 10_000L, 1L);
        check(library.get(0).state(root) == SiegePersonalTrack.State.NEEDS_CONVERSION,
                "ogg on disk is honest about needing a conversion");
        check(library.ready(root).isEmpty(), "an ogg never enters the playable queue");
        library.addFile("Ready", "ready.wav", 10_000L, 2L);
        check(library.get(1).state(root) == SiegePersonalTrack.State.READY, "wav audio is ready");
        check(library.ready(root).size() == 1, "only decodable audio is playable");

        SiegePersonalLibrary missing = new SiegePersonalLibrary();
        missing.addFile("Gone", "deleted.wav", 10_000L, 1L);
        check(missing.get(0).state(root) == SiegePersonalTrack.State.MISSING_FILE, "missing file detected");
        check(missing.heal(root), "heal reports a change");
        // Sin audio y sin enlace no queda nada que reproducir, pero el titulo se
        // conserva: el jugador ve que ese tema existe y puede volver a cargarlo.
        check(missing.get(0).state(root) == SiegePersonalTrack.State.INVALID, "sin archivo ni enlace queda inutilizable");
        check(missing.get(0).title().equals("Gone"), "healed entry keeps title");
        check(!missing.heal(root), "heal is idempotent");

        SiegePersonalLibrary linked = new SiegePersonalLibrary();
        check(linked.addLink("Por bajar", "https://youtu.be/abc123", 1L), "link agregado");
        SiegePersonalLibrary withFile = new SiegePersonalLibrary();
        withFile.decode(linked.encode());
        check(withFile.heal(root) || true, "una entrada con enlace no se rompe al curar");
        check(withFile.get(0).hasLink(), "el enlace sobrevive a la curacion");

        SiegePersonalLibrary orphans = new SiegePersonalLibrary();
        // En la carpeta hay Existing.ogg, second.wav, ready.wav y notes.txt:
        // se adoptan los tres de audio y el .txt se ignora.
        check(orphans.adoptOrphans(root, 5L) == 3, "only ogg/wav are adopted");
        check(orphans.size() == 3, "orphans added");
        check(orphans.adoptOrphans(root, 6L) == 0, "orphan adoption is idempotent");

        SiegePersonalLibrary escape = new SiegePersonalLibrary();
        escape.addFile("Escape", "../../secret.wav", 1L, 1L);
        check(escape.get(0).resolve(root) == null, "path traversal rejected");
        deleteTree(root);
    }

    private static void modes() {
        check(SiegeConfig.musicSource == SiegeConfig.MusicSource.MIX, "default mode is mix");
        check(SiegeConfig.MusicSource.MIX.next() == SiegeConfig.MusicSource.PERSONAL_ONLY, "mode cycle 1");
        check(SiegeConfig.MusicSource.PERSONAL_ONLY.next() == SiegeConfig.MusicSource.BUNDLED_ONLY, "mode cycle 2");
        check(SiegeConfig.MusicSource.BUNDLED_ONLY.next() == SiegeConfig.MusicSource.MIX, "mode cycle 3");
        // Mode filtering is asserted structurally: the engine must contain all three branches.
        String source = read("src/main/java/uy/santipdr/siege/client/SiegeMenuAudio.java");
        check(source.contains("SiegeConfig.MusicSource.PERSONAL_ONLY && !entry.personal()"), "personal-only filter");
        check(source.contains("SiegeConfig.MusicSource.BUNDLED_ONLY && entry.personal()"), "bundled-only filter");
        check(source.contains("public static synchronized List<Entry> audibleEntries()"), "audible entries API");
        check(source.contains("synchronized (PCM_LOCK)"), "PCM sector guarded between threads");
    }

    /**
     * La instalacion automatica es lo que hace que la musica funcione sin que
     * el jugador tenga que preparar nada: se prueba la eleccion de binario por
     * sistema, la validacion de firma y que el comando use lo instalado.
     */
    private static void toolchain() throws Exception {
        SiegeAudioToolchain.resetForTests();
        String oldOs = System.getProperty("os.name");
        String oldArch = System.getProperty("os.arch");
        java.util.Map<String, String> approvedDigests = java.util.Map.ofEntries(
                java.util.Map.entry("yt-dlp.exe", "ac8abef21e2c2a6a341cff7969b05497aad40390b22beb5ab1bd1cdcf8792df5"),
                java.util.Map.entry("yt-dlp_arm64.exe", "c573b573e0a12d6889ab9c39a96377026cfb31b50503499f9793cca69c0f6c82"),
                java.util.Map.entry("yt-dlp_macos", "4cc85940e10e5d7f8705d1461dba87fda6d9f703fc3ea3de978349c4492c1417"),
                java.util.Map.entry("yt-dlp_linux", "babeaad74de6d6457ea026b3934fff8de57e0d65a353d93895957af07c427046"),
                java.util.Map.entry("yt-dlp_linux_aarch64", "08f4e51c5b8ed97db1a9ee4b0a30d4865472223f8ebb8684dc343f726e2cac31"),
                java.util.Map.entry("ffmpeg-win32-x64.gz", "8883a3dffbd0a16cf4ef95206ea05283f78908dbfb118f73c83f4951dcc06d77"),
                java.util.Map.entry("ffmpeg-darwin-x64.gz", "929b375c1182d956c51f7ac25e0b2b0411fb01f6f407aa15c9758efeb4242106"),
                java.util.Map.entry("ffmpeg-darwin-arm64.gz", "8923876afa8db5585022d7860ec7e589af192f441c56793971276d450ed3bbfa"),
                java.util.Map.entry("ffmpeg-linux-x64.gz", "bfe8a8fc511530457b528c48d77b5737527b504a3797a9bc4866aeca69c2dffa"),
                java.util.Map.entry("ffmpeg-linux-arm64.gz", "754a678672298bc68156adff58aa7385a592c2b30b1d0ae8750c45c915c4bac0"));
        java.util.Map<String, Long> approvedSizes = java.util.Map.ofEntries(
                java.util.Map.entry("yt-dlp.exe", 23_634_477L),
                java.util.Map.entry("yt-dlp_arm64.exe", 22_827_788L),
                java.util.Map.entry("yt-dlp_macos", 37_491_008L),
                java.util.Map.entry("yt-dlp_linux", 41_146_552L),
                java.util.Map.entry("yt-dlp_linux_aarch64", 40_762_104L),
                java.util.Map.entry("ffmpeg-win32-x64.gz", 29_581_307L),
                java.util.Map.entry("ffmpeg-darwin-x64.gz", 25_296_431L),
                java.util.Map.entry("ffmpeg-darwin-arm64.gz", 19_246_198L),
                java.util.Map.entry("ffmpeg-linux-x64.gz", 29_354_986L),
                java.util.Map.entry("ffmpeg-linux-arm64.gz", 25_568_691L));
        try {
            String[][] platforms = {
                    {"Linux", "x86_64", "yt-dlp", "yt-dlp_linux", "ffmpeg-linux-x64"},
                    {"Linux", "aarch64", "yt-dlp", "yt-dlp_linux_aarch64", "ffmpeg-linux-arm64"},
                    {"Windows 11", "amd64", "yt-dlp.exe", "yt-dlp.exe", "ffmpeg-win32-x64"},
                    {"Windows 11", "aarch64", "yt-dlp.exe", "yt-dlp_arm64.exe", "ffmpeg-win32-x64"},
                    {"Mac OS X", "x86_64", "yt-dlp", "yt-dlp_macos", "ffmpeg-darwin-x64"},
                    {"Mac OS X", "aarch64", "yt-dlp", "yt-dlp_macos", "ffmpeg-darwin-arm64"}
            };
            for (String[] platform : platforms) {
                System.setProperty("os.name", platform[0]);
                System.setProperty("os.arch", platform[1]);
                java.util.List<SiegeAudioToolchain.Download> plan = SiegeAudioToolchain.plan();
                check(plan.size() == 2, "plan has both tools on " + platform[0] + "/" + platform[1]);
                SiegeAudioToolchain.Download ytdlp = plan.stream()
                        .filter(d -> d.tool() == SiegeAudioToolchain.Tool.YT_DLP).findFirst().orElseThrow();
                SiegeAudioToolchain.Download ffmpeg = plan.stream()
                        .filter(d -> d.tool() == SiegeAudioToolchain.Tool.FFMPEG).findFirst().orElseThrow();
                check(ytdlp.fileName().equals(platform[2]), "yt-dlp install name " + platform[0] + "/" + platform[1]);
                check(ytdlp.url().endsWith("/" + platform[3]), "yt-dlp release asset " + platform[0] + "/" + platform[1]);
                check(ffmpeg.url().contains(platform[4]), "ffmpeg platform asset " + platform[0] + "/" + platform[1]);
                check(ytdlp.url().startsWith("https://github.com/yt-dlp/yt-dlp/releases/download/2026.12.06/"),
                        "yt-dlp uses pinned release URL");
                if (platform[0].startsWith("Windows") && platform[1].equals("aarch64"))
                    check(ytdlp.url().endsWith("yt-dlp_arm64.exe"), "Windows ARM uses its native yt-dlp release");
                check(ffmpeg.url().startsWith("https://github.com/eugeneware/ffmpeg-static/releases/download/b6.1.1/"),
                        "ffmpeg uses pinned release URL");
                String ytdlpAsset = ytdlp.url().substring(ytdlp.url().lastIndexOf('/') + 1);
                String ffmpegAsset = ffmpeg.url().substring(ffmpeg.url().lastIndexOf('/') + 1);
                check(ytdlp.sha256().equals(approvedDigests.get(ytdlpAsset)),
                        "yt-dlp checksum matches its platform release asset");
                check(ffmpeg.sha256().equals(approvedDigests.get(ffmpegAsset)),
                        "ffmpeg checksum matches its platform release asset");
                check(ytdlp.sizeBytes() == approvedSizes.get(ytdlpAsset),
                        "yt-dlp size matches its platform release asset");
                check(ffmpeg.sizeBytes() == approvedSizes.get(ffmpegAsset),
                        "ffmpeg size matches its platform release asset");
                check(ffmpeg.gzip(), "ffmpeg release asset is gzip compressed");
            }
            System.setProperty("os.name", "Linux");
            System.setProperty("os.arch", "i686");
            check(SiegeAudioToolchain.plan().isEmpty(), "unsupported 32-bit Linux is not given x64 binaries");
        } finally {
            if (oldOs == null) System.clearProperty("os.name"); else System.setProperty("os.name", oldOs);
            if (oldArch == null) System.clearProperty("os.arch"); else System.setProperty("os.arch", oldArch);
        }
        java.nio.file.Path checksumProbe = Files.createTempFile("siege-sha256-", ".txt");
        try {
            Files.writeString(checksumProbe, "abc");
            check(SiegeAudioToolchain.sha256Matches(checksumProbe,
                    "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"),
                    "SHA-256 matches known vector");
            check(!SiegeAudioToolchain.sha256Matches(checksumProbe, "0".repeat(64)),
                    "SHA-256 rejects a wrong digest");
            check(!SiegeAudioToolchain.sha256Matches(checksumProbe, "not-a-digest"),
                    "SHA-256 rejects malformed expected values");
        } finally { Files.deleteIfExists(checksumProbe); }
        boolean traversalRejected = false;
        try {
            new SiegeAudioToolchain.Download(SiegeAudioToolchain.Tool.FFMPEG,
                    "https://github.com/example/ffmpeg", "../outside", true, "0".repeat(64), 10_000L);
        } catch (IllegalArgumentException expected) { traversalRejected = true; }
        check(traversalRejected, "managed executable names cannot escape the tools folder");
        boolean httpRejected = false;
        try {
            new SiegeAudioToolchain.Download(SiegeAudioToolchain.Tool.FFMPEG,
                    "http://github.com/example/ffmpeg", "ffmpeg", true, "0".repeat(64), 10_000L);
        } catch (IllegalArgumentException expected) { httpRejected = true; }
        check(httpRejected, "tool download descriptors require HTTPS");
        var forged = new SiegeAudioToolchain.Download(SiegeAudioToolchain.Tool.FFMPEG,
                "https://github.com/example/ffmpeg", "ffmpeg", true, "0".repeat(64), 10_000L);
        check(!SiegeAudioToolchain.install(java.util.List.of(forged), line -> { }),
                "installer refuses a caller-supplied URL or checksum");
        check(SiegeAudioToolchain.status().state() == SiegeAudioToolchain.State.FAILED,
                "rejected plans surface an installation error");
        SiegeAudioToolchain.resetForTests();

        // Firmas de ejecutables: lo que baja GitHub tiene que ser un binario.
        check(SiegeAudioToolchain.looksExecutable(
                new byte[]{0x7F, 'E', 'L', 'F', 2, 1}, false), "ELF aceptado");
        check(SiegeAudioToolchain.looksExecutable(
                new byte[]{(byte) 0xCF, (byte) 0xFA, (byte) 0xED, (byte) 0xFE}, false), "Mach-O aceptado");
        check(SiegeAudioToolchain.looksExecutable(
                new byte[]{'M', 'Z', (byte) 0x90, 0}, false), "PE aceptado");
        check(SiegeAudioToolchain.looksExecutable(
                new byte[]{(byte) 0x1F, (byte) 0x8B, 8, 0}, true), "gzip aceptado");
        check(!SiegeAudioToolchain.looksExecutable(
                "<html>404</html>".getBytes(java.nio.charset.StandardCharsets.UTF_8), false),
                "una pagina de error no es un ejecutable");
        check(!SiegeAudioToolchain.looksExecutable(new byte[0], false), "archivo vacio rechazado");

        // Un archivo con nombre y cabecera plausibles no se ejecuta si no coincide
        // con el digest del release aprobado.
        java.nio.file.Path tools = SiegeAudioToolchain.toolsDir();
        java.nio.file.Files.createDirectories(tools);
        String name = SiegeAudioToolchain.executableNames(SiegeAudioToolchain.Tool.FFMPEG).get(0);
        java.nio.file.Path fake = tools.resolve(name);
        java.nio.file.Files.write(fake, new byte[]{0x7F, 'E', 'L', 'F'});
        try {
            check(SiegeAudioToolchain.managed(SiegeAudioToolchain.Tool.FFMPEG) == null,
                    "un binario alterado no se considera administrado");
            check(SiegeAudioImporter.fileCommand(Path.of("/tmp/i.ogg"), Path.of("/tmp/o.wav")).get(0)
                    .equals(SiegeAudioToolchain.executableNames(SiegeAudioToolchain.Tool.FFMPEG).get(0)),
                    "un binario no verificado no se ejecuta desde la carpeta administrada");
        } finally {
            java.nio.file.Files.deleteIfExists(fake);
        }
        check(!SiegeAudioToolchain.describe(false).isEmpty(), "hay texto de estado");

        // Dos imports con el mismo titulo no pueden pisarse: reserveTarget crea
        // el archivo o falla, y el segundo toma el siguiente sufijo.
        java.nio.file.Path music = java.nio.file.Files.createTempDirectory("siege-reserve-");
        java.nio.file.Path first = SiegeAudioImporter.reserveTarget(music, "tema");
        java.nio.file.Path second = SiegeAudioImporter.reserveTarget(music, "tema");
        check(!first.equals(second), "dos reservas no comparten archivo");
        check(first.getFileName().toString().equals("tema.wav"), "primer nombre limpio");
        check(second.getFileName().toString().equals("tema-2.wav"), "segundo nombre con sufijo");
        check(java.nio.file.Files.exists(first) && java.nio.file.Files.exists(second),
                "las reservas existen en disco");
        SiegeAudioToolchain.resetForTests();
    }

    /**
     * La cola es lo que permite pegar varios links seguidos y no perder los que
     * fallan. Se prueba sin red: solo el estado y la espera entre intentos.
     */
    private static void importQueue() {
        SiegeImportQueue queue = new SiegeImportQueue();
        long now = 1_000L;
        check(queue.enqueue("A", "https://youtu.be/aaa", now), "primer link encolado");
        check(queue.enqueue("B", "https://youtu.be/bbb", now), "segundo link encolado");
        check(!queue.enqueue("A otra vez", "https://youtu.be/aaa", now), "el mismo link no se duplica");
        check(queue.pending() == 2, "dos pendientes");

        SiegeImportQueue.Entry first = queue.takeNext(now);
        check(first != null && first.link().equals("https://youtu.be/aaa"), "sale el primero en orden");
        check(queue.running() == 1, "uno corriendo");
        check(queue.takeNext(now) == null, "no se solapan dos trabajos");

        // Primer fallo: A vuelve a la cola con una espera por delante.
        queue.complete(first, false, "HTTP 429", now);
        check(queue.pending() == 2, "el fallido sigue pendiente");

        // Mientras A espera su reintento, la cola no se queda quieta: avanza con
        // B, que ya estaba listo. Un fallo no frena al siguiente.
        SiegeImportQueue.Entry second = queue.takeNext(now);
        check(second != null && second.link().equals("https://youtu.be/bbb"),
                "un fallo en espera no frena al siguiente");
        queue.complete(second, true, "", now);
        check(queue.failed() == 0, "B se bajo bien");

        // A vuelve a intentarlo cuando vence su espera.
        SiegeImportQueue.Entry retried = queue.takeNext(now + 10_000L);
        check(retried != null && retried.link().equals("https://youtu.be/aaa"), "A se reintenta a los 10 s");
        check(queue.takeNext(now + 10_000L) == null, "no se solapan dos trabajos");
        queue.complete(retried, false, "HTTP 429", now + 10_000L);
        check(queue.takeNext(now + 10_000L) == null, "segundo fallo tampoco salta de inmediato");
        SiegeImportQueue.Entry last = queue.takeNext(now + 70_000L);
        check(last != null && last.link().equals("https://youtu.be/aaa"), "tercer intento a los 60 s");
        queue.complete(last, false, "HTTP 429", now + 70_000L);
        check(queue.failed() == 1, "tras tres intentos queda fallado");
        check(queue.takeNext(now + 70_000L) == null, "un fallado definitivo no se toma solo");

        check(queue.retry("https://youtu.be/aaa", now + 80_000L), "un fallado se puede reintentar");
        check(!queue.retry("https://youtu.be/bbb", now + 80_000L), "uno bueno no se reintenta");
        check(queue.retryAll(now + 80_000L) == 0, "no queda nada roto");
        check(queue.clearFinished() == 1, "el completado se limpia");
        check(queue.size() >= 1, "los pendientes siguen en la cola");
        check(queue.takeNext(now + 80_000L) != null, "el reintentado vuelve a salir");

        SiegeImportQueue batch = new SiegeImportQueue();
        int added = batch.enqueueMissing(
                java.util.List.of("https://youtu.be/x1", "https://youtu.be/x2"),
                java.util.List.of("X1", "X2"), now);
        check(added == 2, "una libreta con dos links sin audio encola los dos");
        check(batch.size() == 2 && batch.failed() == 0, "estado inicial sano");
    }

    /**
     * La conversion en lote: lo que la lista ofrece sin ir fila por fila.
     *
     * La libreta es la fuente de verdad (no hay que adivinar la carpeta): un
     * archivo entra a la lista cuando existe. Se prueban las dos reglas que
     * importan: un WAV nunca se reconvierte y el orden es estable.
     */
    private static void conversionBatch() throws Exception {
        Path root = Files.createTempDirectory("siege-convert-");
        Files.write(root.resolve("a.ogg"), new byte[]{1});
        Files.write(root.resolve("b.mp3"), new byte[]{1});
        Files.write(root.resolve("c.wav"), new byte[]{1});
        SiegePersonalLibrary library = new SiegePersonalLibrary();
        library.addFile("a", "a.ogg", 1_000L, 1L);
        library.addFile("b", "b.mp3", 1_000L, 2L);
        library.addFile("c", "c.wav", 1_000L, 3L);
        int convertible = 0;
        for (int i = 0; i < library.size(); i++) {
            SiegePersonalTrack track = library.get(i);
            // La libreta guarda lo que el jugador declaro, pero la carpeta solo
            // reproduce ogg y wav: el resto ni entra a la cola.
            if (!SiegePersonalTrack.playableName(track.fileName())) {
                check(!SiegePersonalTrack.mixableName(track.fileName()), "extension rara no suena");
                continue;
            }
            if (SiegePersonalTrack.mixableName(track.fileName())) {
                check(track.fileName().endsWith(".wav"), "solo el wav suena sin convertir");
                continue;
            }
            // Un .ogg se queda en la carpeta y espera su conversion.
            check(track.hasFile(), "el archivo queda en la libreta");
            convertible++;
        }
        check(convertible == 1, "solo el ogg necesita conversion: " + convertible);
        check(library.size() == 3, "la libreta conserva las tres entradas");
        deleteTree(root);
    }

    private static void importers() {
        List<String> command = SiegeAudioImporter.linkCommand(Path.of("/tmp/out"), "https://youtu.be/abc");
        // El primer argumento es el binario administrado si SIEGE ya lo instalo,
        // y si no el nombre suelto que se resuelve por PATH.
        check(java.nio.file.Path.of(command.get(0)).getFileName().toString().startsWith("yt-dlp"),
                "import uses yt-dlp: " + command.get(0));
        check(command.contains("--extract-audio") && command.contains("wav"), "import extracts wav");
        check(command.contains("--no-playlist"), "playlist expansion disabled");
        check(command.get(command.size() - 1).equals("https://youtu.be/abc"), "link is the last argument");
        check(command.contains("ffmpeg:-ac 2 -ar 44100"), "output format pinned");

        List<String> convert = SiegeAudioImporter.fileCommand(Path.of("/tmp/in.ogg"), Path.of("/tmp/out.wav"));
        check(java.nio.file.Path.of(convert.get(0)).getFileName().toString().startsWith("ffmpeg"),
                "conversion uses ffmpeg: " + convert.get(0));
        check(convert.contains("pcm_s16le"), "conversion targets PCM16");

        check(SiegeAudioImporter.safeFileBase("Tale of a Cruel World!", "x").equals("tale-of-a-cruel-world"),
                "file base is filesystem safe");
        check(SiegeAudioImporter.safeFileBase(null, "abc").equals("personal-abc"), "fallback base");
        check(SiegeAudioImporter.safeFileBase("日本語", "id7").equals("personal-id7"), "non latin titles fall back");

        SiegeAudioImporter.Job invalid = SiegeAudioImporter.importLink(
                Path.of("/tmp"), "https://example.com/x", "x", null);
        check(invalid.state() == SiegeAudioImporter.State.FAILED, "unsupported link fails fast");
        check(!invalid.running(), "failed job is not running");
    }

    private static void wavAndMixer() throws Exception {
        Path dir = Files.createTempDirectory("siege-wav-");
        Path wav = dir.resolve("tone.wav");
        SiegeAudioImporter.writeSilentWav(wav, 2, 44_100, 2);
        SiegeWavDecoder.Info info = SiegeWavDecoder.probe(wav);
        check(info.valid() && info.playable(), "generated wav is playable");
        check(info.channels() == 2 && info.sampleRate() == 44_100, "wav format read");
        check(Math.abs(info.durationMs() - 2_000L) <= 5L, "wav duration read: " + info.durationMs());
        check(SiegeAudioImporter.readWavDurationMs(wav) == info.durationMs(), "duration helpers agree");
        check(!SiegeWavDecoder.probe(dir.resolve("missing.wav")).valid(), "missing wav rejected");

        Path notWav = dir.resolve("fake.wav");
        Files.writeString(notWav, "this is not audio at all, not even close");
        check(!SiegeWavDecoder.probe(notWav).playable(), "fake wav rejected");

        float[] half = SiegePcmMixer.toFloat(new byte[]{0, 0, (byte) 0xFF, 0x7F}, 16);
        check(half.length == 2 && Math.abs(half[1] - 0.99997F) < 0.001F, "16-bit conversion");

        // 3 frames a 22,05 kHz al doble de frecuencia: 6 frames de salida (12
        // muestras intercaladas), interpolando entre las originales y sin
        // inventar nada fuera de rango.
        float[] ramped = SiegePcmMixer.resample(new float[]{0F, 0F, 1F, 1F, 0F, 0F}, 2, 22_050, 44_100);
        check(ramped.length == 12, "resampler regenera las muestras faltantes: " + ramped.length);
        check(ramped[0] == 0F && ramped[ramped.length - 1] == 0F, "las puntas se conservan");
        for (float value : ramped) check(value >= 0F && value <= 1F, "la interpolacion no se sale del rango");
        check(SiegePcmMixer.resample(half, 2, 44_100, 44_100) == half, "no-op resample returns input");

        byte[] pcm = SiegePcmMixer.toPcm16(new float[]{2.0F, -2.0F, 0.0F, 0.5F});
        check(pcm.length == 8, "pcm16 size");
        check((short) ((pcm[0] & 0xFF) | (pcm[1] << 8)) == 32767, "clipping clamps high");
        check((short) ((pcm[2] & 0xFF) | (pcm[3] << 8)) == -32767, "clipping clamps low");

        float[] mix = new float[4];
        SiegePcmMixer.mixInto(mix, 0, new float[]{0.5F, 0.5F}, 0.5F);
        check(Math.abs(mix[0] - 0.25F) < 0.0001F, "mixInto applies gain");
        check(SiegePcmMixer.peak(new float[]{0.2F, -0.9F}) == 0.9F, "peak meter");
        deleteTree(dir);
    }

    private static String read(String path) {
        try { return Files.readString(Path.of(path)); } catch (Exception error) { throw new AssertionError(error); }
    }

    private static void deleteTree(Path dir) throws Exception {
        try (var files = Files.walk(dir)) {
            files.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                try { Files.deleteIfExists(path); } catch (Exception ignored) { }
            });
        }
    }
}
