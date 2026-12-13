package uy.santipdr.siege.client;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Runtime owner of the player's personal menu music.
 *
 * File I/O is only touched when the library actually changed, and the disk
 * representation of a track is resolved once per refresh instead of on every
 * render frame.
 */
public final class SiegePersonalMusic {
    private static final AtomicBoolean LOADED = new AtomicBoolean();
    private static final SiegePersonalLibrary LIBRARY = new SiegePersonalLibrary();
    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "siege-personal-music");
        thread.setDaemon(true);
        return thread;
    });
    private static final SiegeImportQueue QUEUE = new SiegeImportQueue();
    private static SiegeAudioImporter.Job activeJob;
    /** Cuantos trabajos de la cola se completaron en esta sesion. */
    private static int completedThisSession;
    private static SiegeAudioImporter.Tools tools;
    private static long toolsCheckedAt;
    private static Path resolvedRoot;
    private static long resolvedRevision = -1L;
    private static List<SiegePersonalTrack> resolvedReady = List.of();

    private SiegePersonalMusic() { }

    public static synchronized void ensureLoaded() {
        if (!LOADED.compareAndSet(false, true)) return;
        Path file = SiegePersonalPaths.libraryFile();
        String content = "";
        if (Files.isRegularFile(file)) {
            try { content = Files.readString(file); } catch (Exception ignored) { SiegeFaults.record("MUS", ignored); }
        }
        LIBRARY.decode(content);
        Path root = SiegePersonalPaths.musicDir();
        try { Files.createDirectories(root); } catch (Exception ignored) { SiegeFaults.record("MUS", ignored); }
        if (LIBRARY.adoptOrphans(root, System.currentTimeMillis()) > 0) persist();
        else if (LIBRARY.heal(root)) persist();
    }

    public static SiegePersonalLibrary library() {
        ensureLoaded();
        return LIBRARY;
    }

    public static long revision() {
        ensureLoaded();
        return LIBRARY.revision();
    }

    /** Tracks whose audio really exists, resolved at most once per change. */
    public static synchronized List<SiegePersonalTrack> readyTracks() {
        ensureLoaded();
        Path root = SiegePersonalPaths.musicDir();
        long revision = LIBRARY.revision();
        if (root.equals(resolvedRoot) && revision == resolvedRevision) return resolvedReady;
        resolvedRoot = root;
        resolvedRevision = revision;
        resolvedReady = List.copyOf(LIBRARY.ready(root));
        return resolvedReady;
    }

    public static SiegePersonalTrack readyAt(int index) {
        List<SiegePersonalTrack> ready = readyTracks();
        return index < 0 || index >= ready.size() ? null : ready.get(index);
    }

    public static int readyCount() {
        return readyTracks().size();
    }

    public static int totalCount() {
        return library().size();
    }

    public static void addListener(Runnable listener) {
        if (listener != null) LISTENERS.add(listener);
    }

    public static void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }

    public static void onChange() {
        refreshRuntime();
        for (Runnable listener : LISTENERS) {
            try { listener.run(); } catch (RuntimeException ignored) { SiegeFaults.record("MUS", ignored); }
        }
    }

    public static boolean addLink(String title, String link) {
        ensureLoaded();
        boolean added = LIBRARY.addLink(title, link, System.currentTimeMillis());
        if (added) { persist(); onChange(); }
        return added;
    }

    public static boolean remove(String id) {
        ensureLoaded();
        boolean removed = LIBRARY.remove(id);
        if (removed) { persist(); onChange(); }
        return removed;
    }

    public static boolean rename(String id, String title) {
        ensureLoaded();
        boolean renamed = LIBRARY.rename(id, title);
        if (renamed) { persist(); onChange(); }
        return renamed;
    }

    public static boolean attachFile(String id, String fileName, long durationMs) {
        ensureLoaded();
        boolean attached = LIBRARY.attachFile(id, fileName, durationMs);
        if (attached) { persist(); onChange(); }
        return attached;
    }

    public static void reload() {
        synchronized (SiegePersonalMusic.class) {
            LOADED.set(false);
            resolvedRoot = null;
            resolvedRevision = -1L;
        }
        ensureLoaded();
        onChange();
    }

    public static SiegeAudioImporter.Tools tools() {
        long now = System.currentTimeMillis();
        if (tools == null || now - toolsCheckedAt > 60_000L) {
            tools = SiegeAudioImporter.detect();
            toolsCheckedAt = now;
        }
        return tools;
    }

    public static void refreshTools() {
        tools = SiegeAudioImporter.detect();
        toolsCheckedAt = System.currentTimeMillis();
    }

    /**
     * Relee la toolchain sin tocar la lista ni avisar a las pantallas.
     *
     * La llama el instalador cuando termina: en ese momento las herramientas
     * ya existen, pero todavia no hay ningun tema nuevo. Relee y no dispara
     * onChange para no reconstruir el cuadro por un cambio que no cambia nada
     * de lo que el jugador ve en la lista.
     */
    public static void refreshToolsQuietly() {
        refreshTools();
    }

    public static boolean importRunning() {
        return activeJob != null && activeJob.running();
    }

    public static SiegeAudioImporter.Job importJob() { return activeJob; }

    /**
     * Encola un link para bajarlo. La lista no cambia hasta que el audio existe,
     * asi que el menu nunca muestra una entrada muda.
     *
     * Ahora acepta varios links seguidos: el segundo ya no rebota con "hay una
     * descarga en curso". La cola los baja de a uno y reintenta los que fallan.
     */
    public static boolean importLink(String title, String link) {
        ensureLoaded();
        if (!SiegeMusicLink.supported(link)) return false;
        if (!tools().canImportLinks()) return false;
        if (!QUEUE.enqueue(title, link, System.currentTimeMillis())) return false;
        pumpQueue();
        return true;
    }

    public static SiegeImportQueue queue() {
        ensureLoaded();
        return QUEUE;
    }

    /** Reencola lo que la libreta tiene como enlace sin audio (p. ej. tras cerrar). */
    public static int resumeMissingLinks() {
        ensureLoaded();
        if (!tools().canImportLinks()) return 0;
        List<String> links = new java.util.ArrayList<>();
        List<String> titles = new java.util.ArrayList<>();
        for (SiegePersonalTrack track : LIBRARY.tracks()) {
            if (track.hasLink() && track.hasFile()) continue;
            if (!track.hasLink()) continue;
            links.add(track.link());
            titles.add(track.title());
        }
        if (links.isEmpty()) return 0;
        int added = QUEUE.enqueueMissing(links, titles, System.currentTimeMillis());
        if (added > 0) pumpQueue();
        return added;
    }

    public static int retryFailedImports() {
        int retried = QUEUE.retryAll(System.currentTimeMillis());
        if (retried > 0) pumpQueue();
        return retried;
    }

    public static int completedImports() { return completedThisSession; }

    /**
     * Arranca el proximo trabajo de la cola si no hay uno corriendo.
     *
     * Corre en el hilo de trabajo: la descarga es lenta y bloquearia el cuadro.
     * Al terminar vuelve a llamarse, asi la cola se vacia sola incluso cuando
     * un link falla y queda esperando el reintento.
     */
    private static void pumpQueue() {
        if (activeJob != null && activeJob.running()) return;
        long now = System.currentTimeMillis();
        if (!QUEUE.hasWork(now)) return;
        SiegeImportQueue.Entry entry = QUEUE.takeNext(now);
        if (entry == null) return;
        SiegeAudioImporter.Job job = new SiegeAudioImporter.Job();
        job.markRunning();
        activeJob = job;
        WORKER.submit(() -> {
            SiegeAudioImporter.Job result = SiegeAudioImporter.importLink(
                    SiegePersonalPaths.musicDir(), entry.link(), entry.title(), line -> { });
            boolean ok = result.state() == SiegeAudioImporter.State.DONE;
            if (ok) {
                ensureLoaded();
                String id = SiegeMusicLink.linkId(entry.link());
                if (LIBRARY.indexOf(id) < 0) LIBRARY.addLink(entry.title(), entry.link(), System.currentTimeMillis());
                if (LIBRARY.indexOf(id) >= 0) LIBRARY.attachFile(id, result.fileName(), result.durationMs());
                persist();
                completedThisSession++;
            }
            QUEUE.complete(entry, ok, result.message(), System.currentTimeMillis());
            activeJob = result;
            onChange();
            pumpQueue();
        });
    }

    /** Converts a file already sitting in the personal folder. */
    public static boolean convertExisting(String fileName) {
        ensureLoaded();
        if (importRunning() || fileName == null || fileName.isBlank()) return false;
        if (!tools().canConvertFiles()) return false;
        Path source = SiegePersonalPaths.musicDir().resolve(fileName).normalize();
        if (!source.startsWith(SiegePersonalPaths.musicDir().normalize()) || !Files.isRegularFile(source)) return false;
        WORKER.submit(() -> {
            SiegeAudioImporter.Job result = SiegeAudioImporter.convertFile(
                    SiegePersonalPaths.musicDir(), source, fileName, line -> { });
            if (result.state() == SiegeAudioImporter.State.DONE) {
                ensureLoaded();
                LIBRARY.addFile(fileName, result.fileName(), result.durationMs(), System.currentTimeMillis());
                persist();
                activeJob = result;
                onChange();
            } else {
                activeJob = result;
                onChange();
            }
            // Si hay mas archivos esperando, arranca el siguiente.
            pumpConversions();
        });
        return true;
    }

    /** Extensiones que el jugador puede poner en la carpeta para que se conviertan. */
    private static final java.util.Set<String> CONVERTIBLE_EXTENSIONS =
            java.util.Set.of("ogg", "mp3", "m4a", "flac", "opus", "aac", "wav");

    /**
     * Todo lo convertible que haya en la carpeta, en un solo pedido.
     *
     * La lista de musica solo reproduce WAV: un `.ogg` aparece como CONVERTIR y
     * el jugador tenia que ir fila por fila. Con una biblioteca real (veinte
     * temas) eso son veinte clics y veinte esperas. Esta funcion devuelve las
     * filas que necesitan conversion, en orden alfabetico, para que la pantalla
     * las encolue de una vez.
     *
     * No toca el disco mas de una vez por llamada y no convierte WAV.
     */
    public static List<SiegePersonalTrack> pendingConversions() {
        ensureLoaded();
        List<SiegePersonalTrack> out = new java.util.ArrayList<>();
        for (SiegePersonalTrack track : LIBRARY.tracks()) {
            if (!track.hasFile()) continue;
            String name = track.fileName();
            String extension = name.contains(".")
                    ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(java.util.Locale.ROOT) : "";
            if (!CONVERTIBLE_EXTENSIONS.contains(extension)) continue;
            if (SiegePersonalTrack.mixableName(name)) continue;
            out.add(track);
        }
        out.sort(java.util.Comparator.comparing(SiegePersonalTrack::title, String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(out);
    }

    /** Cola de archivos que esperan conversion, de a uno. */
    private static final java.util.Deque<String> PENDING_CONVERSIONS = new java.util.ArrayDeque<>();

    /**
     * Encola la conversion de todos los archivos que no sean WAV.
     *
     * Se procesan de a uno: el hilo de trabajo es unico y ffmpeg sobre veinte
     * archivos a la vez deja el menu sin CPU. Devuelve cuantos quedaron en cola.
     */
    public static int convertAllPending() {
        if (!tools().canConvertFiles()) return 0;
        PENDING_CONVERSIONS.clear();
        for (SiegePersonalTrack track : pendingConversions()) PENDING_CONVERSIONS.add(track.fileName());
        if (!importRunning()) pumpConversions();
        return PENDING_CONVERSIONS.size();
    }

    /** Cuantos archivos siguen esperando su turno de conversion. */
    public static int conversionsPending() {
        return PENDING_CONVERSIONS.size();
    }

    /**
     * Toma el siguiente archivo de la cola de conversion y lo lanza.
     *
     * Antes, convertir dependia de que el jugador hiciera clic en cada fila; con
     * una biblioteca real eso son veinte esperas encadenadas. Al terminar una
     * conversion se vuelve a llamar, asi la cola avanza sola.
     */
    private static void pumpConversions() {
        if (importRunning()) return;
        String next = PENDING_CONVERSIONS.peekFirst();
        if (next == null) return;
        PENDING_CONVERSIONS.pollFirst();
        if (!convertExisting(next)) pumpConversions();
    }

    public static void clearFinishedJob() {
        if (activeJob != null && !activeJob.running()) activeJob = null;
    }

    /** Persists only when the encoded representation actually changed. */
    private static void persist() {
        try {
            Path file = SiegePersonalPaths.libraryFile();
            Path parent = file.getParent();
            if (parent != null) Files.createDirectories(parent);
            String content = LIBRARY.encode();
            if (Files.isRegularFile(file)) {
                String current = Files.readString(file);
                if (current.equals(content)) return;
            }
            Path temporary = Files.createTempFile(parent, "siege-personal-music-", ".tmp");
            Files.writeString(temporary, content);
            try {
                Files.move(temporary, file, java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception ignored) {
            // A read-only config folder must not crash the menu.
        }
    }

    /** One notification path: the audio engine adapts its queue to the new library. */
    private static void refreshRuntime() {
        try { SiegeMenuAudio.refreshPersonal(); } catch (RuntimeException ignored) { SiegeFaults.record("MUS", ignored); }
    }
}
