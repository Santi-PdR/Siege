package uy.santipdr.siege.client;

import net.minecraft.client.Minecraft;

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
    private static volatile boolean libraryReadFailed;
    private static volatile boolean duplicateLibraryIds;
    private static volatile boolean folderRefreshFailed;
    private static volatile boolean conversionRecoveryNeeded;
    private static final SiegePersonalLibrary LIBRARY = new SiegePersonalLibrary();
    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "siege-personal-music");
        thread.setDaemon(true);
        return thread;
    });
    private static final SiegeImportQueue QUEUE = new SiegeImportQueue();
    private static volatile SiegeAudioImporter.Job activeJob;
    /** Cuantos trabajos de la cola se completaron en esta sesion. */
    private static volatile int completedThisSession;
    private static volatile SiegeAudioImporter.Tools tools;
    private static volatile long toolsCheckedAt;
    private static volatile boolean toolsChecking;
    private static final SiegeAudioImporter.Tools UNKNOWN_TOOLS =
            new SiegeAudioImporter.Tools(false, false, "", "");
    private static long loadGeneration;
    // Last disk representation we actually loaded or published. A later
    // external edit must not be silently overwritten by an in-memory change.
    private static String persistedContent = "";
    private static boolean persistedFileExists;
    private static Path resolvedRoot;
    private static long resolvedRevision = -1L;
    private static List<SiegePersonalTrack> resolvedReady = List.of();

    private SiegePersonalMusic() { }

    public static synchronized void ensureLoaded() {
        if (!LOADED.compareAndSet(false, true)) return;
        loadGeneration++;
        folderRefreshFailed = false;
        conversionRecoveryNeeded = false;
        Path file = SiegePersonalPaths.libraryFile();
        String content = "";
        boolean existed = false;
        try {
            if (Files.isRegularFile(file)) { content = Files.readString(file); existed = true; }
            else if (!Files.notExists(file)) throw new java.io.IOException("library file is inaccessible");
        } catch (Exception failure) {
            libraryReadFailed = true;
            SiegeFaults.record("MUS", failure);
            return; // Keep the last in-memory library and never overwrite an unreadable file.
        }
        SiegePersonalLibrary inspected = new SiegePersonalLibrary();
        inspected.decode(content);
        duplicateLibraryIds = inspected.hasDuplicateIds();
        if (duplicateLibraryIds || inspected.hasIncompleteDecode()) {
            libraryReadFailed = true;
            SiegeFaults.record("MUS", "ambiguous or malformed library; original preserved");
            return;
        }
        libraryReadFailed = false;
        LIBRARY.decode(content);
        persistedContent = content;
        persistedFileExists = existed;
        Path root = SiegePersonalPaths.musicDir();
        LIBRARY.bindRoot(root); // Removals must be remembered even if the folder cannot be opened now.
        try {
            Files.createDirectories(root);
            try (var ignored = Files.list(root)) { /* Verify the directory can be opened before healing. */ }
        } catch (Exception failure) {
            folderRefreshFailed = true;
            SiegeFaults.record("MUS", failure);
            return; // An inaccessible directory must not look like every file was deleted.
        }
        String before = LIBRARY.encode();
        boolean adopted = LIBRARY.adoptOrphans(root, System.currentTimeMillis()) > 0;
        conversionRecoveryNeeded = LIBRARY.hasRetainedArchivedSource();
        if (LIBRARY.archiveScanFailed()) folderRefreshFailed = true;
        // Missing media may be temporarily unavailable; keep its stored path
        // and metadata so it can recover when the original reappears.
        if (adopted && !persist()) {
            LIBRARY.decode(before);
            folderRefreshFailed = true;
        }
        // Las duraciones recien medidas de pistas ya inscritas tambien se guardan. Si no se
        // puede, valen para esta sesion y se vuelven a medir en la proxima.
        if (!adopted && !LIBRARY.encode().equals(before)) persist();
    }

    public static SiegePersonalLibrary library() {
        ensureLoaded();
        return LIBRARY;
    }

    public static long revision() {
        ensureLoaded();
        return LIBRARY.revision() ^ (loadGeneration << 32);
    }

    public static boolean libraryReadFailed() { return libraryReadFailed; }
    public static boolean duplicateLibraryIds() { return duplicateLibraryIds; }
    public static boolean folderRefreshFailed() { return folderRefreshFailed; }
    public static boolean conversionRecoveryNeeded() { return conversionRecoveryNeeded; }

    /** Tracks whose audio really exists, resolved at most once per change. */
    public static synchronized List<SiegePersonalTrack> readyTracks() {
        ensureLoaded();
        if (duplicateLibraryIds) return List.of();
        Path root = SiegePersonalPaths.musicDir();
        long revision = LIBRARY.revision();
        if (root.equals(resolvedRoot) && revision == resolvedRevision) return resolvedReady;
        resolvedRoot = root;
        resolvedRevision = revision;
        resolvedReady = List.copyOf(LIBRARY.ready(root));
        return resolvedReady;
    }

    /** A file can disappear between a cached list and playback. Recheck on next use. */
    public static synchronized void invalidateReadyTracks() {
        resolvedRevision = -1L;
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

    public static void onChange() { onChange(null); }

    private static void onChange(SiegeMenuAudio.SelectionAnchor anchor) {
        Minecraft minecraft = Minecraft.getInstance();
        Runnable update = () -> {
            SiegeMenuAudio.remapSelection(anchor);
            applyChangeOnClient();
        };
        if (minecraft != null && !minecraft.isSameThread()) {
            // Import/conversion workers must not stop OpenAL streams or notify
            // screen listeners off the client thread. The library is already
            // synchronized; only runtime/audio/UI reconciliation is dispatched.
            if (anchor == null) minecraft.execute(SiegePersonalMusic::applyChangeOnClient);
            else minecraft.execute(update);
            return;
        }
        update.run();
    }

    private static void applyChangeOnClient() {
        refreshRuntime();
        for (Runnable listener : LISTENERS) {
            try { listener.run(); } catch (RuntimeException ignored) { SiegeFaults.record("MUS", ignored); }
        }
    }

    public static boolean addLink(String title, String link) {
        return mutateLibrary(() -> LIBRARY.addLink(title, link, System.currentTimeMillis()));
    }

    public static boolean remove(String id) {
        ensureLoaded();
        SiegePersonalTrack track = LIBRARY.tracks().stream()
                .filter(item -> item.id().equals(id)).findFirst().orElse(null);
        if (!mutateLibrary(() -> LIBRARY.remove(id))) return false;
        if (track != null && track.hasLink()) {
            synchronized (SiegePersonalMusic.class) {
                // A listener or another caller may have re-added the link after
                // the persisted removal; do not cancel that newer work.
                if (LIBRARY.indexOfLink(track.link()) == -1) QUEUE.remove(track.link());
            }
        }
        return true;
    }

    /** Files the player withdrew that are still in the folder. */
    public static int retiredCount() { return library().retiredCount(); }

    /** Lists withdrawn files again. Returns how many came back, or -1 if it was not saved. */
    public static int restoreRetired() {
        ensureLoaded();
        int before = LIBRARY.size();
        if (LIBRARY.retiredCount() == 0) return 0;
        boolean saved = mutateLibrary(() -> {
            if (!LIBRARY.restoreRetired()) return false;
            LIBRARY.adoptOrphans(SiegePersonalPaths.musicDir(), System.currentTimeMillis());
            return true;
        });
        return saved ? Math.max(0, LIBRARY.size() - before) : -1;
    }

    public static boolean rename(String id, String title) {
        return mutateLibrary(() -> LIBRARY.rename(id, title));
    }

    public static boolean move(String id, int direction) {
        return mutateLibrary(() -> LIBRARY.move(id, direction));
    }

    public static boolean attachFile(String id, String fileName, long durationMs) {
        return mutateLibrary(() -> LIBRARY.attachFile(id, fileName, durationMs));
    }

    /** Clear the playlist only after the empty representation is safely persisted. */
    public static boolean clearLibrary() {
        ensureLoaded();
        if (libraryReadFailed) return false;
        SiegeMenuAudio.SelectionAnchor anchor = SiegeMenuAudio.anchorSelection();
        synchronized (SiegePersonalMusic.class) {
            String before = LIBRARY.encode();
            boolean changed = !LIBRARY.isEmpty();
            if (changed) {
                LIBRARY.clear();
                if (!persist()) {
                    LIBRARY.decode(before);
                    return false;
                }
            }
            QUEUE.clearWaiting();
            PENDING_CONVERSIONS.clear();
        }
        onChange(anchor);
        return true;
    }

    /** Apply one in-memory edit and roll it back if durable storage fails. */
    private static boolean mutateLibrary(java.util.function.BooleanSupplier mutation) {
        ensureLoaded();
        SiegeMenuAudio.SelectionAnchor anchor = SiegeMenuAudio.anchorSelection();
        synchronized (SiegePersonalMusic.class) {
            String before = LIBRARY.encode();
            if (mutation == null || !mutation.getAsBoolean()) return false;
            if (!persist()) {
                LIBRARY.decode(before);
                return false;
            }
        }
        onChange(anchor);
        return true;
    }

    public static void reload() {
        SiegeMenuAudio.SelectionAnchor anchor = SiegeMenuAudio.anchorSelection();
        synchronized (SiegePersonalMusic.class) {
            LOADED.set(false);
            resolvedRoot = null;
            resolvedRevision = -1L;
        }
        ensureLoaded();
        onChange(anchor);
    }

    /** Cached tool state; version probes run on a daemon worker, never on the GUI thread. */
    public static SiegeAudioImporter.Tools tools() {
        long now = System.currentTimeMillis();
        if (tools == null || now - toolsCheckedAt > 60_000L) scheduleToolCheck(false);
        return tools == null ? UNKNOWN_TOOLS : tools;
    }

    public static boolean toolsChecking() { return toolsChecking; }

    /** Force a non-blocking refresh after install or an explicit refresh request. */
    public static void refreshTools() { scheduleToolCheck(true); }

    private static void scheduleToolCheck(boolean force) {
        synchronized (SiegePersonalMusic.class) {
            long now = System.currentTimeMillis();
            if (toolsChecking || (!force && tools != null && now - toolsCheckedAt <= 60_000L)) return;
            toolsChecking = true;
            Thread probe = new Thread(() -> {
                SiegeAudioImporter.Tools detected;
                try { detected = SiegeAudioImporter.detect(); }
                catch (RuntimeException failure) {
                    SiegeFaults.record("MUS", failure);
                    detected = UNKNOWN_TOOLS;
                }
                synchronized (SiegePersonalMusic.class) {
                    tools = detected;
                    toolsCheckedAt = System.currentTimeMillis();
                    toolsChecking = false;
                }
            }, "siege-audio-tool-probe");
            probe.setDaemon(true);
            try { probe.start(); }
            catch (RuntimeException startFailure) {
                tools = UNKNOWN_TOOLS;
                toolsCheckedAt = now;
                toolsChecking = false;
                SiegeFaults.record("MUS", startFailure);
            }
        }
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
     * Encola la descarga de una entrada ya guardada. El enlace puede seguir
     * visible como pendiente; el archivo solo se asocia al completar y guardar.
     * La cola procesa un trabajo a la vez y reintenta los que fallan.
     */
    public static boolean importLink(String title, String link) {
        ensureLoaded();
        if (!SiegeMusicLink.supported(link)) return false;
        int existingIndex = LIBRARY.indexOfLink(link);
        if (existingIndex < 0) return false;
        if (existingIndex >= 0) {
            SiegePersonalTrack existing = LIBRARY.get(existingIndex);
            if (existing != null && existing.ambiguousLegacyFile(SiegePersonalPaths.musicDir(), null)) return false;
            if (existing != null && existing.hasFile()
                    && existing.state(SiegePersonalPaths.musicDir()) != SiegePersonalTrack.State.MISSING_FILE) {
                return false;
            }
        }
        if (!tools().canImportLinks()) return false;
        synchronized (SiegePersonalMusic.class) {
            // Recheck after tool discovery: removal or reload may have happened
            // since the first lookup, before this request reaches the queue.
            int currentIndex = LIBRARY.indexOfLink(link);
            SiegePersonalTrack current = currentIndex < 0 ? null : LIBRARY.get(currentIndex);
            if (libraryReadFailed || current == null || current.ambiguousLegacyFile(SiegePersonalPaths.musicDir(), null)
                    || (current.hasFile() && current.state(SiegePersonalPaths.musicDir())
                    != SiegePersonalTrack.State.MISSING_FILE)) return false;
            if (!QUEUE.enqueue(title, link, System.currentTimeMillis())) return false;
            pumpQueue();
        }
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
            if (!track.hasLink() || LIBRARY.indexOfLink(track.link()) < 0) continue;
            if (track.ambiguousLegacyFile(SiegePersonalPaths.musicDir(), null)) continue;
            if (track.hasFile() && track.state(SiegePersonalPaths.musicDir())
                    != SiegePersonalTrack.State.MISSING_FILE) continue;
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

    /** Advances due retries and queued file conversions on the client tick. */
    public static void tick() {
        pumpQueue();
    }

    /**
     * Arranca el proximo trabajo de la cola si no hay uno corriendo.
     *
     * Corre en el hilo de trabajo: la descarga es lenta y bloquearia el cuadro.
     * Al terminar vuelve a llamarse, asi la cola se vacia sola incluso cuando
     * un link falla y queda esperando el reintento.
     */
    private static synchronized void pumpQueue() {
        if (activeJob != null && activeJob.running()) return;
        long now = System.currentTimeMillis();
        if (!QUEUE.hasWork(now)) {
            pumpConversions();
            return;
        }
        SiegeImportQueue.Entry entry = QUEUE.takeNext(now);
        if (entry == null) return;
        int trackIndex = LIBRARY.indexOfLink(entry.link());
        if (trackIndex < 0) {
            QUEUE.discardRunning(entry);
            SiegeAudioImporter.Job rejected = new SiegeAudioImporter.Job();
            rejected.markFinished(SiegeAudioImporter.State.FAILED, trackIndex == -2
                    ? "ambiguous link matches multiple tracks" : "track removed before download started");
            activeJob = rejected;
            onChange();
            pumpQueue();
            return;
        }
        SiegePersonalTrack initialTrack = trackIndex < 0 ? null : LIBRARY.get(trackIndex);
        String trackId = initialTrack == null ? "" : initialTrack.id();
        SiegeAudioImporter.Job job = new SiegeAudioImporter.Job();
        job.markRunning();
        activeJob = job;
        WORKER.submit(() -> {
            SiegeAudioImporter.Job result = SiegeAudioImporter.importLink(
                    SiegePersonalPaths.musicDir(), entry.link(), entry.title(), line -> { });
            boolean ok = result.state() == SiegeAudioImporter.State.DONE;
            SiegeMenuAudio.SelectionAnchor anchor = ok ? SiegeMenuAudio.anchorSelection() : null;
            boolean removed = false;
            if (ok) {
                CommitResult commit = commitImportedFile(trackId, initialTrack, result);
                if (commit == CommitResult.SAVED) {
                    completedThisSession++;
                } else {
                    // A save can report failure after the replacement reached disk.
                    // Deleting its WAV then could leave a durable dangling reference.
                    // An external reload can already reference this output, so
                    // even a stale/removed request must not delete it blindly.
                    if (commit != CommitResult.REMOVED) folderRefreshFailed = true;
                    else retireRetainedOutput(result.fileName());
                    result.markFinished(SiegeAudioImporter.State.FAILED, commit == CommitResult.REMOVED
                            ? "track removed before download completed; downloaded file retained"
                            : "library save uncertain; downloaded file retained");
                    // Removed entries must not be resurrected. Save failures stay
                    // retryable, with the player's completed output preserved.
                    removed = commit == CommitResult.REMOVED;
                    ok = false;
                }
            }
            if (removed) QUEUE.discardRunning(entry);
            else QUEUE.complete(entry, ok, result.message(), System.currentTimeMillis());
            activeJob = result;
            onChange(anchor);
            pumpQueue();
        });
    }

    private enum CommitResult { SAVED, REMOVED, SAVE_FAILED }

    /** Atomically attach a finished download without recreating a removed playlist entry. */
    private static CommitResult commitImportedFile(String id, SiegePersonalTrack initialTrack,
                                                   SiegeAudioImporter.Job output) {
        ensureLoaded();
        synchronized (SiegePersonalMusic.class) {
            int index = LIBRARY.indexOf(id);
            // A folder refresh while the download runs is not a removal. The id and
            // the fields compared below already prove this is the same entry.
            if (index < 0 || initialTrack == null) return CommitResult.REMOVED;
            SiegePersonalTrack previous = LIBRARY.get(index);
            if (previous == null || !previous.link().equals(initialTrack.link())
                    || !previous.fileName().equals(initialTrack.fileName())
                    || previous.addedAt() != initialTrack.addedAt()) return CommitResult.REMOVED;
            Path root = SiegePersonalPaths.musicDir().toAbsolutePath().normalize();
            String fileName = output.fileName();
            Path path = root.resolve(fileName).normalize();
            if (!containedMusicFile(root, path) || !output.ownsOutput(path)) return CommitResult.SAVE_FAILED;
            String before = LIBRARY.encode();
            if (previous == null || !LIBRARY.attachFile(id, fileName, output.durationMs())) return CommitResult.REMOVED;
            if (!persist()) {
                // attachFile rejects an empty filename, so restore the complete
                // snapshot rather than trying to reattach a previously pending link.
                LIBRARY.decode(before);
                return CommitResult.SAVE_FAILED;
            }
        }
        return CommitResult.SAVED;
    }

    /**
     * A download that finished after its entry was removed keeps its file, but the
     * next folder scan must not turn it into the entry the player just removed.
     */
    private static void retireRetainedOutput(String fileName) {
        synchronized (SiegePersonalMusic.class) {
            String before = LIBRARY.encode();
            if (LIBRARY.retireFile(fileName) && !persist()) LIBRARY.decode(before);
        }
    }

    /** Converts a file already sitting in the personal folder. */
    public static synchronized boolean convertExisting(String fileName) {
        ensureLoaded();
        if (importRunning() || fileName == null || fileName.isBlank()) return false;
        if (!tools().canConvertFiles()) return false;
        Path root = SiegePersonalPaths.musicDir().toAbsolutePath().normalize();
        Path source = resolveMusicFile(root, fileName);
        if (source == null || !source.startsWith(root)) return false;
        java.util.Set<String> sourceIds = new java.util.HashSet<>();
        for (SiegePersonalTrack track : LIBRARY.tracks())
            if (sameMusicFile(track.resolve(root), source)) sourceIds.add(track.id());
        if (sourceIds.isEmpty()) return false;
        java.nio.file.attribute.BasicFileAttributes sourceStamp;
        try {
            sourceStamp = Files.readAttributes(source, java.nio.file.attribute.BasicFileAttributes.class);
        } catch (java.io.IOException | SecurityException unavailable) {
            SiegeFaults.record("MUS", unavailable);
            return false;
        }

        long operationGeneration = loadGeneration;
        SiegeAudioImporter.Job pending = new SiegeAudioImporter.Job();
        pending.markConverting(fileName);
        pending.markRunning();
        activeJob = pending;
        WORKER.submit(() -> {
            SiegeAudioImporter.Job result = SiegeAudioImporter.convertFile(root, source,
                    titleForFile(fileName), line -> { });
            SiegeMenuAudio.SelectionAnchor anchor = result.state() == SiegeAudioImporter.State.DONE
                    ? SiegeMenuAudio.anchorSelection() : null;
            if (result.state() == SiegeAudioImporter.State.DONE) {
                synchronized (SiegePersonalMusic.class) {
                    Path archived = null;
                    boolean saveAttempted = false;
                    String before = LIBRARY.encode();
                    try {
                        // Revalidate everything before creating an archive link or
                        // changing the in-memory library. The original path stays
                        // present until the new references have been persisted.
                        if (loadGeneration != operationGeneration) throw new java.io.IOException("library reloaded during conversion");
                        java.util.Set<String> currentIds = new java.util.HashSet<>();
                        for (SiegePersonalTrack track : LIBRARY.tracks())
                            if (sameMusicFile(track.resolve(root), source)) currentIds.add(track.id());
                        if (!sourceIds.equals(currentIds)) throw new java.io.IOException("track references changed during conversion");
                        var currentStamp = Files.readAttributes(source, java.nio.file.attribute.BasicFileAttributes.class);
                        if (sourceStamp.size() != currentStamp.size()
                                || !sourceStamp.lastModifiedTime().equals(currentStamp.lastModifiedTime())
                                || !java.util.Objects.equals(sourceStamp.fileKey(), currentStamp.fileKey()))
                            throw new java.io.IOException("original changed during conversion");
                        Path converted = root.resolve(result.fileName()).normalize();
                        if (!containedMusicFile(root, converted) || !result.ownsOutput(converted))
                            throw new java.io.IOException("converted file is missing or changed");
                        archived = archiveOriginal(source, root);
                        if (!sameFileStamp(source, sourceStamp) || !sameMusicFile(source, archived)
                                || !result.ownsOutput(converted))
                            throw new java.io.IOException("source or output changed before saving");
                        // The legacy filename API is safe when it denotes exactly
                        // the captured inode-backed identities. If aliases or
                        // hard links are involved, retain the identity-based path.
                        java.util.Set<String> namedIds = new java.util.HashSet<>();
                        for (SiegePersonalTrack track : LIBRARY.tracks())
                            if (track.fileName().equals(fileName)) namedIds.add(track.id());
                        int replaced = namedIds.equals(sourceIds)
                                ? LIBRARY.replaceFileReferences(fileName, result.fileName(), result.durationMs())
                                : LIBRARY.replaceFileReferencesForIds(sourceIds, result.fileName(), result.durationMs());
                        if (replaced != sourceIds.size()) throw new java.io.IOException("track references changed");
                        saveAttempted = true;
                        if (!persist()) throw new java.io.IOException("library save failed");
                    } catch (Exception error) {
                        LIBRARY.decode(before);
                        boolean sourceRestored = sameFileStamp(source, sourceStamp);
                        if (!saveAttempted && archived != null && sourceRestored && sameMusicFile(source, archived)) {
                            try { Files.deleteIfExists(archived); }
                            catch (Exception cleanup) { conversionRecoveryNeeded = true; SiegeFaults.record("MUS", cleanup); }
                        }
                        // Only discard the output if the original remains intact.
                        if (!saveAttempted && sourceRestored && result.ownsOutput(root.resolve(result.fileName()))) {
                            try { Files.deleteIfExists(root.resolve(result.fileName())); }
                            catch (Exception cleanup) { SiegeFaults.record("MUS", cleanup); }
                        }
                        if (saveAttempted) {
                            conversionRecoveryNeeded = true;
                            // El WAV se conserva por si el guardado llego al disco, pero la
                            // proxima revision de la carpeta no debe inscribirlo como otra pista.
                            LIBRARY.retireFile(result.fileName());
                        }
                        result.markFinished(SiegeAudioImporter.State.FAILED, saveAttempted
                                ? "save uncertain; original and converted file retained; inspect originals/"
                                : sourceRestored ? "conversion not saved; original retained: " + error.getClass().getSimpleName()
                                : "original or output changed; converted file retained; inspect originals/");
                    }
                    if (result.state() == SiegeAudioImporter.State.DONE && archived != null) {
                        try {
                            if (!sameFileStamp(source, sourceStamp) || !sameMusicFile(source, archived))
                                throw new java.io.IOException("original changed after save");
                            Files.delete(source);
                        } catch (Exception cleanup) {
                            conversionRecoveryNeeded = true;
                            SiegeFaults.record("MUS", cleanup);
                            result.markFinished(SiegeAudioImporter.State.FAILED,
                                    "conversion saved; original retained; inspect originals/");
                        }
                    }
                }
            }
            activeJob = result;
            onChange(anchor);
            // If more are queued, the next file starts after this worker has
            // finished. No conversion is launched concurrently with audio IO.
            pumpConversions();
        });
        return true;
    }

    private static Path resolveMusicFile(Path root, String fileName) {
        Path found = null;
        for (SiegePersonalTrack track : LIBRARY.tracks()) {
            if (!track.fileName().equals(fileName)) continue;
            Path resolved = track.resolve(root);
            if (resolved == null) return null;
            if (found != null && !sameMusicFile(found, resolved)) return null;
            found = resolved;
        }
        return found;
    }

    private static boolean sameMusicFile(Path first, Path second) {
        if (first == null || second == null) return false;
        try { return Files.isSameFile(first, second); }
        catch (java.io.IOException | SecurityException unavailable) { return false; }
    }

    private static boolean sameFileStamp(Path file, java.nio.file.attribute.BasicFileAttributes expected) {
        try {
            var actual = Files.readAttributes(file, java.nio.file.attribute.BasicFileAttributes.class);
            return actual.isRegularFile() && SiegeAudioImporter.sameIdentity(expected, actual);
        } catch (java.io.IOException | SecurityException unavailable) { return false; }
    }

    private static boolean containedMusicFile(Path root, Path file) {
        try {
            return Files.isRegularFile(file) && file.toRealPath().startsWith(root.toRealPath());
        } catch (java.io.IOException | SecurityException failure) {
            return false;
        }
    }

    private static String titleForFile(String fileName) {
        for (SiegePersonalTrack track : LIBRARY.tracks())
            if (track.fileName().equals(fileName)) return track.title();
        return fileName;
    }

    private static Path archiveOriginal(Path source, Path root) throws java.io.IOException {
        Path archive = root.resolve("originals");
        Files.createDirectories(archive);
        if (!containedMusicFile(root, source) || !archive.toRealPath().startsWith(root.toRealPath()))
            throw new java.io.IOException("source or archive is outside the music folder");
        String name = source.getFileName().toString();
        for (int suffix = 1; suffix <= 999; suffix++) {
            int dot = name.lastIndexOf('.');
            String stem = dot > 0 ? name.substring(0, dot) : name;
            String extension = dot > 0 ? name.substring(dot) : "";
            Path destination = archive.resolve(suffix == 1 ? name : stem + "-" + suffix + extension);
            try {
                // CREATE_NEW semantics prevent replacing another archive entry.
                Files.createLink(destination, source);
            } catch (java.nio.file.FileAlreadyExistsException taken) {
                continue;
            } catch (UnsupportedOperationException unsupported) {
                throw new java.io.IOException("cannot archive safely on this filesystem", unsupported);
            }
            if (!Files.isSameFile(source, destination))
                throw new java.io.IOException("original changed while archiving");
            return destination; // Unlink the original only after the library is saved.
        }
        throw new java.io.IOException("no free archive name");
    }

    /** Extensiones que el jugador puede poner en la carpeta para que se conviertan. */
    private static final java.util.Set<String> CONVERTIBLE_EXTENSIONS =
            java.util.Set.of("ogg", "mp3", "m4a", "flac", "opus", "aac", "wav");

    /**
     * Todo lo convertible que haya en la carpeta, en un solo pedido.
     *
     * La lista reproduce PCM WAV mono/estéreo de 8/16/24/32 bits y 8–192 kHz.
     * Otros formatos (incluidos WAV float, multicanal o con profundidad atípica)
     * aparecen como CONVERTIR. La lista se deduplica por archivo para no ejecutar
     * varias veces una conversión si varias fichas comparten el mismo master.
     */
    public static List<SiegePersonalTrack> pendingConversions() {
        ensureLoaded();
        List<SiegePersonalTrack> out = new java.util.ArrayList<>();
        java.util.Set<Path> seenFiles = new java.util.HashSet<>();
        Path root = SiegePersonalPaths.musicDir();
        for (SiegePersonalTrack track : LIBRARY.tracks()) {
            if (!track.hasFile()) continue;
            String name = track.fileName();
            String extension = name.contains(".")
                    ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(java.util.Locale.ROOT) : "";
            if (!CONVERTIBLE_EXTENSIONS.contains(extension)
                    || track.state(root) != SiegePersonalTrack.State.NEEDS_CONVERSION) continue;
            Path resolved = track.resolve(root);
            if (resolved != null && seenFiles.add(resolved)) out.add(track);
        }
        out.sort(java.util.Comparator.comparing(SiegePersonalTrack::title, String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(out);
    }

    /** Cola de archivos que esperan conversion, de a uno. */
    private static final java.util.Deque<String> PENDING_CONVERSIONS = new java.util.ArrayDeque<>();

    /**
     * Encola todos los archivos que necesitan normalización. Se procesan de a
     * uno para mantener el menú responsivo. El retorno cuenta todas las tareas
     * aceptadas (incluida la que empieza inmediatamente), no solo la cola que
     * queda después de arrancar la primera.
     */
    public static synchronized int convertAllPending() {
        if (!tools().canConvertFiles()) return 0;
        PENDING_CONVERSIONS.clear();
        SiegeAudioImporter.Job current = activeJob;
        String convertingFile = current != null && current.running() && current.converting()
                ? current.fileName() : "";
        for (SiegePersonalTrack track : pendingConversions()) {
            if (!convertingFile.isBlank() && sameMusicFile(track.resolve(SiegePersonalPaths.musicDir()),
                    resolveMusicFile(SiegePersonalPaths.musicDir().toAbsolutePath().normalize(), convertingFile))) continue;
            PENDING_CONVERSIONS.add(track.fileName());
        }
        int accepted = PENDING_CONVERSIONS.size();
        if (!importRunning()) pumpConversions();
        return accepted;
    }

    /** Cuantos archivos siguen esperando su turno de conversion. */
    public static synchronized int conversionsPending() {
        return PENDING_CONVERSIONS.size();
    }

    /**
     * Toma el siguiente archivo de la cola de conversion y lo lanza.
     *
     * Antes, convertir dependia de que el jugador hiciera clic en cada fila; con
     * una biblioteca real eso son veinte esperas encadenadas. Al terminar una
     * conversion se vuelve a llamar, asi la cola avanza sola.
     */
    private static synchronized void pumpConversions() {
        if (importRunning()) return;
        if (QUEUE.hasWork(System.currentTimeMillis())) {
            pumpQueue();
            return;
        }
        // Stale files may disappear between the scan and their turn. Drain them
        // iteratively so a long invalid queue cannot grow the call stack.
        while (!PENDING_CONVERSIONS.isEmpty()) {
            String next = PENDING_CONVERSIONS.peekFirst();
            if (convertExisting(next)) {
                PENDING_CONVERSIONS.pollFirst();
                return;
            }
            PENDING_CONVERSIONS.pollFirst();
        }
    }

    public static void clearFinishedJob() {
        if (activeJob != null && !activeJob.running()) activeJob = null;
    }

    /** Persists only when the encoded representation actually changed. */
    private static synchronized boolean persist() {
        if (libraryReadFailed) return false;
        Path temporary = null;
        try {
            Path file = SiegePersonalPaths.libraryFile();
            Path parent = file.getParent();
            if (parent == null) throw new java.io.IOException("library path has no parent");
            Files.createDirectories(parent);
            String content = LIBRARY.encode();
            if (Files.isRegularFile(file)) {
                String current = Files.readString(file);
                if (!persistedFileExists || !current.equals(persistedContent)) {
                    libraryReadFailed = true;
                    throw new java.io.IOException("library changed externally; reload required");
                }
                if (current.equals(content)) return true;
            } else if (!Files.notExists(file)) {
                throw new java.io.IOException("library file is inaccessible");
            } else if (persistedFileExists) {
                libraryReadFailed = true;
                throw new java.io.IOException("library disappeared externally; reload required");
            }
            temporary = Files.createTempFile(parent, "siege-personal-music-", ".tmp");
            Files.writeString(temporary, content);
            try (var channel = java.nio.channels.FileChannel.open(temporary, java.nio.file.StandardOpenOption.WRITE)) {
                channel.force(true);
            }
            // Recheck after writing the temporary file; this narrows but cannot
            // eliminate the race between a comparison and an atomic replace.
            if (Files.isRegularFile(file)) {
                if (!persistedFileExists || !Files.readString(file).equals(persistedContent)) {
                    libraryReadFailed = true;
                    throw new java.io.IOException("library changed externally; reload required");
                }
            } else if (!Files.notExists(file) || persistedFileExists) {
                libraryReadFailed = true;
                throw new java.io.IOException("library disappeared externally; reload required");
            }
            if (!persistedFileExists) {
                try { Files.createLink(file, temporary); }
                catch (UnsupportedOperationException | java.io.IOException unsupported) {
                    Files.move(temporary, file); // never replace a concurrent creator
                }
            } else {
                // Existing files require an atomic replacement; no non-atomic fallback.
                Files.move(temporary, file, java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            persistedContent = content;
            persistedFileExists = true;
            return true;
        } catch (Exception failure) {
            SiegeFaults.record("MUS", failure);
            return false;
        } finally {
            if (temporary != null) {
                try { Files.deleteIfExists(temporary); }
                catch (Exception cleanup) { SiegeFaults.record("MUS", cleanup); }
            }
        }
    }

    /** One notification path: the audio engine adapts its queue to the new library. */
    private static void refreshRuntime() {
        try { SiegeMenuAudio.refreshPersonal(); } catch (RuntimeException ignored) { SiegeFaults.record("MUS", ignored); }
    }
}
