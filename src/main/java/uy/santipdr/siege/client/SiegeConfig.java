package uy.santipdr.siege.client;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.AtomicMoveNotSupportedException;
import com.mojang.logging.LogUtils;
import java.util.Properties;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.TreeSet;

public final class SiegeConfig {
    // Keep the historical migration revision stable. Raising 801 would rerun an
    // obsolete migration. Newer options load independent defaults instead.
    private static final int SETTINGS_REVISION = 801;
    // Five required + two optional approved tracks, plus the player's own library.
    private static final int MAX_TRACK_INDEX = 64 + 6;

    /** Which families of menu music the player wants to hear. */
    public enum MusicSource { MIX, PERSONAL_ONLY, BUNDLED_ONLY;
        public MusicSource next() { return values()[(ordinal() + 1) % values().length]; }
    }

    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("siege-client.properties");

    public static boolean intelReadingMode = false;
    public static boolean comfortableReading = false;
    public static boolean darkIntelPaper = false;
    public static boolean inspectorMap = true;
    public static int inspectorBackground = 0;
    /** Runtime-only slot; persistence is keyed by stable identity. */
    public static int selectedTrack = -1;
    /** Null means a legacy index with no trustworthy identity; empty means shuffle. */
    public static String selectedTrackKey = "";
    public static int legacySelectedTrack = -1;
    public static int selectedScene = -1;
    public static int uiVolume = 100;
    public static boolean hoverSounds = true;
    public static boolean autoRotateIntel = true;
    public static boolean music = true;
    public static int musicVolume = 75;
    public static boolean uiSounds = true;
    public static boolean menuEffects = true;
    public static boolean animatedBackgrounds = true;
    public static boolean animatedIntel = true;
    public static boolean mainMenuIntel = true;
    public static boolean scanlines = true;
    public static boolean reducedMotion = false;
    public static boolean reduceFlashes = false;
    public static boolean highContrast = false;
    /** Muestra el contenido marcado como spoiler sin pedirlo ficha por ficha. */
    public static boolean revealSpoilers = false;
    public static boolean titleInterference = true;
    public static boolean trackAnnouncements = true;
    public static boolean pauseIntelOnHover = true;
    public static boolean showIntelProgress = true;
    public static boolean showIntelState = true;
    public static boolean confirmQuit = true;
    public static boolean autoContrast = true;
    public static int scanlineIntensity = 55;
    public static int interferenceIntensity = 55;
    public static int backgroundDarkness = 23;
    public static int panelDarkness = 63;
    public static int trackNoticeSeconds = 8;
    public static int backgroundMotionIntensity = 55;
    public static int backgroundSceneSeconds = 24;
    public static int backgroundCrossfadeSeconds = 5;
    public static MusicSource musicSource = MusicSource.MIX;
    /** CopyPasteMod: las teclas de los mensajes guardados solo disparan si esto esta encendido. */
    public static boolean copyPasteEnabled = true;
    public static int copyPasteOpenKey = 346;
    /** Bookmarked entries and scene favorites are personal data, so preference resets preserve them. */
    private static final Set<String> guideBookmarks = new LinkedHashSet<>();
    /** Cuando se consulto por ultima vez cada servidor, por direccion. */
    private static final java.util.Map<String, Long> seenServers = new java.util.LinkedHashMap<>();
    private static final Set<String> sceneFavorites = new LinkedHashSet<>();

    private static Properties lastSaved;
    private static Properties loadedProperties = new Properties();
    private static boolean loadedSuccessfully = false;
    private static boolean persistedExists;
    private static boolean recoverableCorrupt;
    private static byte[] persistedBytes = new byte[0];
    public static boolean lastSaveSucceeded = true;

    private SiegeConfig() {}

    public static synchronized void load() {
        Properties p = new Properties();
        loadedSuccessfully = true;
        recoverableCorrupt = false;
        lastSaved = null;
        if (!Files.isRegularFile(FILE) && !Files.notExists(FILE)) {
            loadedSuccessfully = false;
            lastSaveSucceeded = false;
            LogUtils.getLogger().warn("Could not load SIEGE settings; original path is inaccessible");
            return;
        }
        boolean existed = false;
        boolean rawRead = false;
        boolean futureRevision = false;
        byte[] content = new byte[0];
        if (Files.isRegularFile(FILE)) {
            try {
                content = Files.readAllBytes(FILE);
                rawRead = true;
                try (InputStream in = new java.io.ByteArrayInputStream(content)) { p.load(in); }
                existed = true;
                String revision = p.getProperty("settingsRevision");
                if (revision != null) {
                    // Do not interpret an overflowing or unrecognised version as
                    // recoverable corruption: it may belong to newer software.
                    try {
                        java.math.BigInteger parsed = new java.math.BigInteger(revision.trim());
                        if (parsed.signum() < 0 || parsed.compareTo(java.math.BigInteger.valueOf(SETTINGS_REVISION)) > 0) {
                            futureRevision = true;
                            throw new IllegalArgumentException("newer settings revision");
                        }
                    } catch (NumberFormatException invalidRevision) {
                        futureRevision = true;
                        throw new IllegalArgumentException("unrecognised settings revision", invalidRevision);
                    }
                }
            }
            catch (IOException | IllegalArgumentException | SecurityException error) {
                loadedSuccessfully = false;
                recoverableCorrupt = rawRead && !futureRevision;
                if (recoverableCorrupt) {
                    persistedExists = true;
                    persistedBytes = content;
                }
                lastSaveSucceeded = false;
                LogUtils.getLogger().warn("Could not load SIEGE settings; original file preserved", error);
                return;
            }
        }

        persistedExists = existed;
        persistedBytes = content;
        loadedProperties = (Properties)p.clone();
        lastSaveSucceeded = true;
        intelReadingMode = bool(p, "intelReadingMode", false);
        comfortableReading = bool(p, "comfortableReading", false);
        darkIntelPaper = bool(p, "darkIntelPaper", false);
        inspectorMap = bool(p, "inspectorMap", true);
        inspectorBackground = integer(p, "inspectorBackground", 0, 0, 2);
        legacySelectedTrack = integer(p, "selectedTrack", -1, -1, MAX_TRACK_INDEX);
        selectedTrackKey = p.containsKey("selectedTrackKey") ? p.getProperty("selectedTrackKey", "")
                : legacySelectedTrack >= 0 ? null : "";
        selectedTrack = -1;
        selectedScene = integer(p, "selectedScene", -1, -1, SiegeSceneSchedule.COUNT - 1);
        uiVolume = integer(p, "uiVolume", 100, 0, 100);
        hoverSounds = bool(p, "hoverSounds", true);
        int loadedRevision = integer(p, "settingsRevision", 0, 0, SETTINGS_REVISION);
        autoRotateIntel = bool(p, "autoRotateIntel", true);
        music = bool(p, "music", true);
        revealSpoilers = bool(p, "revealSpoilers", false);
        musicVolume = integer(p, "musicVolume", 75, 0, 100);
        uiSounds = bool(p, "uiSounds", true);
        menuEffects = bool(p, "menuEffects", true);
        animatedBackgrounds = bool(p, "animatedBackgrounds", true);
        animatedIntel = bool(p, "animatedIntel", true);
        mainMenuIntel = bool(p, "mainMenuIntel", true);
        scanlines = bool(p, "scanlines", true);
        reducedMotion = bool(p, "reducedMotion", false);
        reduceFlashes = bool(p, "reduceFlashes", false);
        highContrast = bool(p, "highContrast", false);
        titleInterference = bool(p, "titleInterference", true);
        trackAnnouncements = bool(p, "trackAnnouncements", true);
        pauseIntelOnHover = bool(p, "pauseIntelOnHover", true);
        showIntelProgress = bool(p, "showIntelProgress", true);
        showIntelState = bool(p, "showIntelState", true);
        confirmQuit = bool(p, "confirmQuit", true);
        autoContrast = bool(p, "autoContrast", true);
        copyPasteEnabled = bool(p, "copyPasteEnabled", true);
        copyPasteOpenKey = integer(p, "copyPasteOpenKey", 346, 0, 348);
        loadGuideBookmarks(p.getProperty("guideBookmarks", ""));
        loadSeenServers(p.getProperty("seenServers", ""));
        loadSceneFavorites(p.getProperty("sceneFavorites", ""));
        scanlineIntensity = integer(p, "scanlineIntensity", 55, 0, 100);
        interferenceIntensity = integer(p, "interferenceIntensity", 55, 0, 100);
        backgroundDarkness = integer(p, "backgroundDarkness", 23, 0, 70);
        panelDarkness = integer(p, "panelDarkness", 63, 20, 90);
        trackNoticeSeconds = integer(p, "trackNoticeSeconds", 8, 3, 15);
        backgroundMotionIntensity = integer(p, "backgroundMotionIntensity", 55, 0, 100);
        backgroundSceneSeconds = integer(p, "backgroundSceneSeconds", 24, 12, 60);
        backgroundCrossfadeSeconds = integer(p, "backgroundCrossfadeSeconds", 5, 0, 10);
        try { musicSource = MusicSource.valueOf(p.getProperty("musicSource", MusicSource.MIX.name()).trim().toUpperCase(java.util.Locale.ROOT)); }
        catch (IllegalArgumentException ignored) { musicSource = MusicSource.MIX; }

        normalize();
        if (loadedRevision < SETTINGS_REVISION) save();
    }

    public static synchronized void save() {
        if (!loadedSuccessfully) { lastSaveSucceeded = false; return; }
        normalize();

        // Preserve unrelated properties from the representation we loaded.
        // The obsolete graphics preset must not be reintroduced as an active setting.
        Properties p = (Properties)loadedProperties.clone();
        p.remove("graphics");
        p.setProperty("intelReadingMode", Boolean.toString(intelReadingMode));
        p.setProperty("comfortableReading", Boolean.toString(comfortableReading));
        p.setProperty("darkIntelPaper", Boolean.toString(darkIntelPaper));
        p.setProperty("inspectorMap", Boolean.toString(inspectorMap));
        p.setProperty("inspectorBackground", Integer.toString(inspectorBackground));
        p.setProperty("settingsRevision", Integer.toString(SETTINGS_REVISION));
        // Preserve an unresolved legacy index until the player explicitly picks
        // a track. Its old playlist may have changed while the game was closed.
        p.setProperty("selectedTrack", Integer.toString(selectedTrackKey == null ? legacySelectedTrack : -1));
        if (selectedTrackKey != null) p.setProperty("selectedTrackKey", selectedTrackKey);
        else p.remove("selectedTrackKey");
        p.setProperty("selectedScene", Integer.toString(selectedScene));
        p.setProperty("uiVolume", Integer.toString(uiVolume));
        p.setProperty("hoverSounds", Boolean.toString(hoverSounds));
        p.setProperty("autoRotateIntel", Boolean.toString(autoRotateIntel));
        p.setProperty("music", Boolean.toString(music));
        p.setProperty("revealSpoilers", Boolean.toString(revealSpoilers));
        p.setProperty("musicVolume", Integer.toString(musicVolume));
        p.setProperty("uiSounds", Boolean.toString(uiSounds));
        p.setProperty("menuEffects", Boolean.toString(menuEffects));
        p.setProperty("animatedBackgrounds", Boolean.toString(animatedBackgrounds));
        p.setProperty("animatedIntel", Boolean.toString(animatedIntel));
        p.setProperty("mainMenuIntel", Boolean.toString(mainMenuIntel));
        p.setProperty("scanlines", Boolean.toString(scanlines));
        p.setProperty("reducedMotion", Boolean.toString(reducedMotion));
        p.setProperty("reduceFlashes", Boolean.toString(reduceFlashes));
        p.setProperty("highContrast", Boolean.toString(highContrast));
        p.setProperty("titleInterference", Boolean.toString(titleInterference));
        p.setProperty("trackAnnouncements", Boolean.toString(trackAnnouncements));
        p.setProperty("pauseIntelOnHover", Boolean.toString(pauseIntelOnHover));
        p.setProperty("showIntelProgress", Boolean.toString(showIntelProgress));
        p.setProperty("showIntelState", Boolean.toString(showIntelState));
        p.setProperty("confirmQuit", Boolean.toString(confirmQuit));
        p.setProperty("autoContrast", Boolean.toString(autoContrast));
        p.setProperty("copyPasteEnabled", Boolean.toString(copyPasteEnabled));
        p.setProperty("copyPasteOpenKey", Integer.toString(copyPasteOpenKey));
        p.setProperty("guideBookmarks", String.join("|", new TreeSet<>(guideBookmarks)));
        p.setProperty("seenServers", seenServersText());
        p.setProperty("sceneFavorites", String.join("|", new TreeSet<>(sceneFavorites)));
        p.setProperty("scanlineIntensity", Integer.toString(scanlineIntensity));
        p.setProperty("interferenceIntensity", Integer.toString(interferenceIntensity));
        p.setProperty("backgroundDarkness", Integer.toString(backgroundDarkness));
        p.setProperty("panelDarkness", Integer.toString(panelDarkness));
        p.setProperty("trackNoticeSeconds", Integer.toString(trackNoticeSeconds));
        p.setProperty("backgroundMotionIntensity", Integer.toString(backgroundMotionIntensity));
        p.setProperty("backgroundSceneSeconds", Integer.toString(backgroundSceneSeconds));
        p.setProperty("backgroundCrossfadeSeconds", Integer.toString(backgroundCrossfadeSeconds));
        p.setProperty("musicSource", musicSource.name());

        Path temporary = null;
        try {
            Files.createDirectories(FILE.getParent());
            requireUnchanged();
            if (p.equals(lastSaved)) { lastSaveSucceeded = true; return; }
            temporary = Files.createTempFile(FILE.getParent(), "siege-client-", ".tmp");
            try (OutputStream out = Files.newOutputStream(temporary)) {
                p.store(out, "Eternal Craft: SIEGE client settings");
            }
            try (var channel = java.nio.channels.FileChannel.open(temporary, java.nio.file.StandardOpenOption.WRITE)) {
                channel.force(true);
            }
            byte[] writtenBytes = Files.readAllBytes(temporary);
            // Optimistic check, not an atomic compare-and-swap across processes.
            requireUnchanged();
            if (!persistedExists) {
                // An absent destination must be created without replacing a
                // file another process may have created after our check.
                try { Files.createLink(FILE, temporary); }
                catch (UnsupportedOperationException | IOException unsupported) {
                    Files.move(temporary, FILE); // no REPLACE_EXISTING
                }
            } else {
                try {
                    Files.move(temporary, FILE, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException unsupported) {
                    throw unsupported; // Do not replace an existing file non-atomically.
                }
            }
            persistedExists = true;
            persistedBytes = writtenBytes;
            lastSaved = (Properties)p.clone();
            loadedProperties = (Properties)p.clone();
            lastSaveSucceeded = true;
        } catch (IOException | SecurityException error) {
            lastSaveSucceeded = false;
            LogUtils.getLogger().warn("Could not save SIEGE settings; previous file retained", error);
        } finally {
            if (temporary != null) try { Files.deleteIfExists(temporary); }
            catch (IOException | SecurityException error) { LogUtils.getLogger().debug("Could not remove settings temporary file", error); }
        }
    }

    private static void requireUnchanged() throws IOException {
        if (Files.isRegularFile(FILE)) {
            if (!persistedExists || !java.util.Arrays.equals(persistedBytes, Files.readAllBytes(FILE)))
                throw new IOException("settings changed externally");
        } else if (!Files.notExists(FILE) || persistedExists) {
            throw new IOException("settings removed or inaccessible");
        }
    }

    private static void normalize() {
        inspectorBackground = Math.max(0, Math.min(2, inspectorBackground));
        selectedTrack = Math.max(-1, Math.min(MAX_TRACK_INDEX, selectedTrack));
        selectedScene = Math.max(-1, Math.min(SiegeSceneSchedule.COUNT - 1, selectedScene));
        uiVolume = clampVolume(uiVolume);
        musicVolume = clampVolume(musicVolume);
        scanlineIntensity = clampVolume(scanlineIntensity);
        interferenceIntensity = clampVolume(interferenceIntensity);
        backgroundDarkness = Math.max(0, Math.min(70, backgroundDarkness));
        panelDarkness = Math.max(20, Math.min(90, panelDarkness));
        trackNoticeSeconds = Math.max(3, Math.min(15, trackNoticeSeconds));
        backgroundMotionIntensity = clampVolume(backgroundMotionIntensity);
        backgroundSceneSeconds = Math.max(12, Math.min(60, backgroundSceneSeconds));
        backgroundCrossfadeSeconds = Math.max(0, Math.min(10, backgroundCrossfadeSeconds));
        backgroundCrossfadeSeconds = Math.min(backgroundCrossfadeSeconds, backgroundSceneSeconds / 2);
        if (musicSource == null) musicSource = MusicSource.MIX;

        // Flash reduction is a hard accessibility guarantee, not merely a label.
        if (reduceFlashes) {
            titleInterference = false;
            interferenceIntensity = 0;
        }
        if (!scanlines) scanlineIntensity = 0;
    }

    /** Nombre del respaldo mas reciente que dejo un restablecimiento. */
    private static String lastBackup = "";

    public static String lastBackupName() { return lastBackup; }

    /**
     * Copia fechada del archivo actual, antes de tocarlo.
     *
     * Restablecer borraba las preferencias sin vuelta atras, y solo se guardaba
     * copia cuando el archivo estaba corrupto. Ahora siempre queda una copia con
     * la fecha en el nombre, que es lo que se necesita para recuperar un ajuste
     * borrado por error.
     */
    private static boolean backupCurrent(String prefix) {
        lastBackup = "";
        if (!Files.isRegularFile(FILE)) return true;
        Path backup = FILE.resolveSibling(prefix + System.currentTimeMillis() + "-" + java.util.UUID.randomUUID() + ".properties");
        try {
            // Even two explicit resets in the same millisecond must not replace
            // an earlier recovery copy (nor follow a pre-existing target).
            Files.copy(FILE, backup);
            lastBackup = backup.getFileName().toString();
            return true;
        } catch (IOException | SecurityException error) {
            lastSaveSucceeded = false;
            SiegeFaults.record("CFG", error);
            return false;
        }
    }

    private static void loadGuideBookmarks(String stored) {
        guideBookmarks.clear();
        seenServers.clear();
        if (stored == null || stored.isBlank()) return;
        for (String rawId : stored.split("\\|")) {
            if (guideBookmarks.size() >= 512) break;
            String id = rawId.trim();
            if (!id.isEmpty() && id.length() <= 160 && id.indexOf('|') < 0) guideBookmarks.add(id);
        }
    }

    public static synchronized boolean isGuideBookmarked(String id) {
        return id != null && guideBookmarks.contains(id);
    }

    /** Toggles a personal reference and reports whether the change was saved. */
    public static synchronized boolean toggleGuideBookmark(String id) {
        if (id == null || id.isBlank() || id.length() > 160 || id.indexOf('|') >= 0) return false;
        boolean wasBookmarked = guideBookmarks.contains(id);
        if (!wasBookmarked && guideBookmarks.size() >= 512) return false;
        guideBookmarks.remove(id);
        if (!wasBookmarked) guideBookmarks.add(id);
        save();
        if (lastSaveSucceeded) return true;
        if (wasBookmarked) guideBookmarks.add(id); else guideBookmarks.remove(id);
        return false;
    }

    public static synchronized Set<String> guideBookmarks() { return Set.copyOf(guideBookmarks); }

    private static void loadSceneFavorites(String stored) {
        sceneFavorites.clear();
        if (stored == null || stored.isBlank()) return;
        for (String rawId : stored.split("\\|")) {
            if (sceneFavorites.size() >= SiegeSceneCatalog.count()) break;
            String id = rawId.trim();
            if (SiegeSceneCatalog.containsId(id)) sceneFavorites.add(id);
        }
    }

    public static synchronized boolean isSceneFavorite(int scene) {
        return scene >= 0 && scene < SiegeSceneCatalog.count()
                && sceneFavorites.contains(SiegeSceneCatalog.id(scene));
    }

    /** Persist a favorite toggle; if the config cannot be saved, keep the old state. */
    public static synchronized boolean toggleSceneFavorite(int scene) {
        if (scene < 0 || scene >= SiegeSceneCatalog.count()) return false;
        String id = SiegeSceneCatalog.id(scene);
        boolean wasFavorite = sceneFavorites.contains(id);
        if (wasFavorite) sceneFavorites.remove(id); else sceneFavorites.add(id);
        save();
        if (lastSaveSucceeded) return true;
        if (wasFavorite) sceneFavorites.add(id); else sceneFavorites.remove(id);
        return false;
    }

    public static synchronized Set<String> sceneFavorites() { return Set.copyOf(sceneFavorites); }

    public static void resetDefaults() {
        synchronized (SiegeConfig.class) {
        if (!loadedSuccessfully && !recoverableCorrupt) { lastSaveSucceeded = false; return; }
        try { requireUnchanged(); }
        catch (IOException | SecurityException error) {
            lastSaveSucceeded = false;
            LogUtils.getLogger().warn("Settings changed externally; reset cancelled", error);
            return;
        }
        // Un archivo ilegible ya no es el unico caso que merece copia: cualquier
        // restablecimiento deja el anterior a mano. El nombre conserva el prefijo
        // historico 'corrupt-' cuando el motivo fue una lectura fallida, para que
        // quien busque el respaldo de un archivo roto lo encuentre igual que antes.
        boolean wasRecoverableCorrupt = recoverableCorrupt;
        Properties previousProperties = loadedProperties;
        Properties previousSaved = lastSaved;
        if (!backupCurrent(loadedSuccessfully ? "siege-client-backup-" : "siege-client-corrupt-")) return;
        if (!loadedSuccessfully) loadedProperties = new Properties();
        loadedSuccessfully = true;
        recoverableCorrupt = false;
        lastSaved = null;
        intelReadingMode = false;
        comfortableReading = false;
        darkIntelPaper = false;
        inspectorMap = true;
        inspectorBackground = 0;
        selectedTrack = -1;
        selectedTrackKey = "";
        legacySelectedTrack = -1;
        selectedScene = -1;
        uiVolume = 100;
        hoverSounds = true;
        autoRotateIntel = true;
        music = true;
        revealSpoilers = false;
        musicVolume = 75;
        uiSounds = true;
        menuEffects = true;
        animatedBackgrounds = true;
        animatedIntel = true;
        mainMenuIntel = true;
        scanlines = true;
        reducedMotion = false;
        reduceFlashes = false;
        highContrast = false;
        titleInterference = true;
        trackAnnouncements = true;
        pauseIntelOnHover = true;
        showIntelProgress = true;
        showIntelState = true;
        confirmQuit = true;
        autoContrast = true;
        scanlineIntensity = 55;
        interferenceIntensity = 55;
        backgroundDarkness = 23;
        panelDarkness = 63;
        trackNoticeSeconds = 8;
        backgroundMotionIntensity = 55;
        backgroundSceneSeconds = 24;
        backgroundCrossfadeSeconds = 5;
        musicSource = MusicSource.MIX;
        copyPasteEnabled = true;
        copyPasteOpenKey = 346;
        save();
        if (!lastSaveSucceeded && wasRecoverableCorrupt) {
            // A failed publication must not turn a corrupt source into an
            // implicitly writable empty configuration on the next save.
            loadedSuccessfully = false;
            recoverableCorrupt = true;
            loadedProperties = previousProperties;
            lastSaved = previousSaved;
        }
        }
    }

    public static int clampVolume(int value) { return Math.max(0, Math.min(100, value)); }

    private static boolean bool(Properties p, String key, boolean fallback) {
        String value = p.getProperty(key);
        if (value != null) value = value.trim();
        if ("true".equalsIgnoreCase(value)) return true;
        if ("false".equalsIgnoreCase(value)) return false;
        return fallback;
    }

    private static int integer(Properties p, String key, int fallback, int min, int max) {
        try { return Math.max(min, Math.min(max, Integer.parseInt(p.getProperty(key, Integer.toString(fallback)).trim()))); }
        catch (NumberFormatException ignored) { return fallback; }
    }

    /** Anota que este servidor acaba de contestar. Guarda las doce ultimas direcciones. */
    public static synchronized void markServerSeen(String address) {
        if (address == null || address.isBlank()) return;
        long now = System.currentTimeMillis();
        Long previous = seenServers.remove(address);
        seenServers.put(address, now);
        // Se llama al dibujar la ficha: sin esta guarda se escribiria el archivo en
        // cada cuadro. Con menos de un minuto desde la ultima anotacion, no se toca.
        while (seenServers.size() > 12) {
            var first = seenServers.keySet().iterator();
            first.next();
            first.remove();
        }
        if (previous == null || now - previous > 60_000L) save();
    }

    /** Cuando se lo vio por ultima vez, en milisegundos. Cero si no hay dato. */
    public static synchronized long serverSeenAt(String address) {
        return address == null ? 0L : seenServers.getOrDefault(address, 0L);
    }

    private static String seenServersText() {
        StringBuilder out = new StringBuilder();
        for (var entry : seenServers.entrySet()) {
            if (out.length() > 0) out.append(';');
            out.append(entry.getKey()).append('=').append(entry.getValue());
        }
        return out.toString();
    }

    private static void loadSeenServers(String raw) {
        seenServers.clear();
        if (raw == null || raw.isBlank()) return;
        for (String part : raw.split(";")) {
            int split = part.lastIndexOf('=');
            if (split <= 0 || split == part.length() - 1) continue;
            try {
                seenServers.put(part.substring(0, split), Long.parseLong(part.substring(split + 1).trim()));
            } catch (NumberFormatException ignored) {
                SiegeFaults.record("CFG", "hora de servidor ilegible");
            }
        }
    }
}
