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

public final class SiegeConfig {
    // Keep the historical migration revision stable. Raising 801 would rerun an
    // obsolete migration. Newer options load independent defaults instead.
    private static final int SETTINGS_REVISION = 801;
    // Five required + two optional approved tracks, plus the player's own library.
    private static final int MAX_TRACK_INDEX = 64 + 6;

    public enum Graphics { PERFORMANCE, BALANCED, CINEMATIC;
        public Graphics next() { return values()[(ordinal() + 1) % values().length]; }
    }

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
    public static int selectedTrack = -1;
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
    public static boolean titleInterference = true;
    public static boolean trackAnnouncements = true;
    public static boolean pauseIntelOnHover = true;
    public static boolean showIntelProgress = true;
    public static boolean showIntelState = true;
    public static boolean showBuildLabel = true;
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
    public static Graphics graphics = Graphics.CINEMATIC;
    public static MusicSource musicSource = MusicSource.MIX;
    /** CopyPasteMod: las teclas de los mensajes guardados solo disparan si esto esta encendido. */
    public static boolean copyPasteEnabled = true;
    /** 5.70: escribir en una lista sin apuntar al buscador toma el campo solo. */
    public static boolean typeToSearch = true;
    /** 5.70: la linea de ayuda de teclas al pie de cada ficha. */
    public static boolean keyHints = true;

    private static Properties lastSaved;
    private static boolean loadedSuccessfully = true;
    public static boolean lastSaveSucceeded = true;

    private SiegeConfig() {}

    public static synchronized void load() {
        Properties p = new Properties();
        loadedSuccessfully = true;
        if (Files.isRegularFile(FILE)) {
            try (InputStream in = Files.newInputStream(FILE)) { p.load(in); }
            catch (IOException | IllegalArgumentException error) {
                loadedSuccessfully = false;
                LogUtils.getLogger().warn("Could not load SIEGE settings; original file preserved", error);
                return;
            }
        }

        intelReadingMode = bool(p, "intelReadingMode", false);
        comfortableReading = bool(p, "comfortableReading", false);
        darkIntelPaper = bool(p, "darkIntelPaper", false);
        inspectorMap = bool(p, "inspectorMap", true);
        inspectorBackground = integer(p, "inspectorBackground", 0, 0, 2);
        selectedTrack = integer(p, "selectedTrack", -1, -1, MAX_TRACK_INDEX);
        selectedScene = integer(p, "selectedScene", -1, -1, SiegeSceneSchedule.COUNT - 1);
        uiVolume = integer(p, "uiVolume", 100, 0, 100);
        hoverSounds = bool(p, "hoverSounds", true);
        int loadedRevision = integer(p, "settingsRevision", 0, 0, SETTINGS_REVISION);
        autoRotateIntel = bool(p, "autoRotateIntel", true);
        music = bool(p, "music", true);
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
        showBuildLabel = bool(p, "showBuildLabel", true);
        confirmQuit = bool(p, "confirmQuit", true);
        autoContrast = bool(p, "autoContrast", true);
        copyPasteEnabled = bool(p, "copyPasteEnabled", true);
        typeToSearch = bool(p, "typeToSearch", true);
        keyHints = bool(p, "keyHints", true);
        scanlineIntensity = integer(p, "scanlineIntensity", 55, 0, 100);
        interferenceIntensity = integer(p, "interferenceIntensity", 55, 0, 100);
        backgroundDarkness = integer(p, "backgroundDarkness", 23, 0, 70);
        panelDarkness = integer(p, "panelDarkness", 63, 20, 90);
        trackNoticeSeconds = integer(p, "trackNoticeSeconds", 8, 3, 15);
        backgroundMotionIntensity = integer(p, "backgroundMotionIntensity", 55, 0, 100);
        backgroundSceneSeconds = integer(p, "backgroundSceneSeconds", 24, 12, 60);
        backgroundCrossfadeSeconds = integer(p, "backgroundCrossfadeSeconds", 5, 0, 10);
        try { graphics = Graphics.valueOf(p.getProperty("graphics", Graphics.CINEMATIC.name()).trim().toUpperCase(java.util.Locale.ROOT)); }
        catch (IllegalArgumentException ignored) { graphics = Graphics.CINEMATIC; }
        try { musicSource = MusicSource.valueOf(p.getProperty("musicSource", MusicSource.MIX.name()).trim().toUpperCase(java.util.Locale.ROOT)); }
        catch (IllegalArgumentException ignored) { musicSource = MusicSource.MIX; }

        normalize();
        if (loadedRevision < SETTINGS_REVISION) save();
    }

    public static synchronized void save() {
        if (!loadedSuccessfully) { lastSaveSucceeded = false; return; }
        normalize();

        Properties p = new Properties();
        p.setProperty("intelReadingMode", Boolean.toString(intelReadingMode));
        p.setProperty("comfortableReading", Boolean.toString(comfortableReading));
        p.setProperty("darkIntelPaper", Boolean.toString(darkIntelPaper));
        p.setProperty("inspectorMap", Boolean.toString(inspectorMap));
        p.setProperty("inspectorBackground", Integer.toString(inspectorBackground));
        p.setProperty("settingsRevision", Integer.toString(SETTINGS_REVISION));
        p.setProperty("selectedTrack", Integer.toString(selectedTrack));
        p.setProperty("selectedScene", Integer.toString(selectedScene));
        p.setProperty("uiVolume", Integer.toString(uiVolume));
        p.setProperty("hoverSounds", Boolean.toString(hoverSounds));
        p.setProperty("autoRotateIntel", Boolean.toString(autoRotateIntel));
        p.setProperty("music", Boolean.toString(music));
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
        p.setProperty("showBuildLabel", Boolean.toString(showBuildLabel));
        p.setProperty("confirmQuit", Boolean.toString(confirmQuit));
        p.setProperty("autoContrast", Boolean.toString(autoContrast));
        p.setProperty("copyPasteEnabled", Boolean.toString(copyPasteEnabled));
        p.setProperty("typeToSearch", Boolean.toString(typeToSearch));
        p.setProperty("keyHints", Boolean.toString(keyHints));
        p.setProperty("scanlineIntensity", Integer.toString(scanlineIntensity));
        p.setProperty("interferenceIntensity", Integer.toString(interferenceIntensity));
        p.setProperty("backgroundDarkness", Integer.toString(backgroundDarkness));
        p.setProperty("panelDarkness", Integer.toString(panelDarkness));
        p.setProperty("trackNoticeSeconds", Integer.toString(trackNoticeSeconds));
        p.setProperty("backgroundMotionIntensity", Integer.toString(backgroundMotionIntensity));
        p.setProperty("backgroundSceneSeconds", Integer.toString(backgroundSceneSeconds));
        p.setProperty("backgroundCrossfadeSeconds", Integer.toString(backgroundCrossfadeSeconds));
        p.setProperty("graphics", graphics.name());
        p.setProperty("musicSource", musicSource.name());

        if (p.equals(lastSaved) && Files.isRegularFile(FILE)) { lastSaveSucceeded = true; return; }
        Path temporary = null;
        try {
            Files.createDirectories(FILE.getParent());
            temporary = Files.createTempFile(FILE.getParent(), "siege-client-", ".tmp");
            try (OutputStream out = Files.newOutputStream(temporary)) {
                p.store(out, "Eternal Craft: SIEGE client settings");
            }
            try {
                Files.move(temporary, FILE, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING);
            }
            lastSaved = (Properties)p.clone();
            lastSaveSucceeded = true;
        } catch (IOException error) {
            lastSaveSucceeded = false;
            LogUtils.getLogger().warn("Could not save SIEGE settings; previous file retained", error);
        } finally {
            if (temporary != null) try { Files.deleteIfExists(temporary); }
            catch (IOException error) { LogUtils.getLogger().debug("Could not remove settings temporary file", error); }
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
        if (graphics == null) graphics = Graphics.CINEMATIC;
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
        if (!Files.isRegularFile(FILE)) return true;
        Path backup = FILE.resolveSibling(prefix + System.currentTimeMillis() + ".properties");
        try {
            Files.copy(FILE, backup, StandardCopyOption.REPLACE_EXISTING);
            lastBackup = backup.getFileName().toString();
            return true;
        } catch (IOException error) {
            lastSaveSucceeded = false;
            SiegeFaults.record("CFG", error);
            return false;
        }
    }

    public static void resetDefaults() {
        // Un archivo ilegible ya no es el unico caso que merece copia: cualquier
        // restablecimiento deja el anterior a mano. El nombre conserva el prefijo
        // historico 'corrupt-' cuando el motivo fue una lectura fallida, para que
        // quien busque el respaldo de un archivo roto lo encuentre igual que antes.
        if (!backupCurrent(loadedSuccessfully ? "siege-client-backup-" : "siege-client-corrupt-")) return;
        loadedSuccessfully = true;
        lastSaved = null;
        intelReadingMode = false;
        comfortableReading = false;
        darkIntelPaper = false;
        inspectorMap = true;
        inspectorBackground = 0;
        selectedTrack = -1;
        selectedScene = -1;
        uiVolume = 100;
        hoverSounds = true;
        autoRotateIntel = true;
        music = true;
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
        showBuildLabel = true;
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
        graphics = Graphics.CINEMATIC;
        musicSource = MusicSource.MIX;
        copyPasteEnabled = true;
        typeToSearch = true;
        keyHints = true;
        save();
    }

    /** Full calm profile kept local so config regression remains standalone. */
    public static void applyCalmPreset() {
        intelReadingMode = false;
        comfortableReading = false;
        darkIntelPaper = false;
        graphics = Graphics.BALANCED;
        reducedMotion = true;
        reduceFlashes = true;
        highContrast = true;
        menuEffects = false;
        animatedBackgrounds = false;
        animatedIntel = false;
        scanlines = false;
        titleInterference = false;
        hoverSounds = false;
        mainMenuIntel = true;
        autoRotateIntel = false;
        pauseIntelOnHover = true;
        showIntelProgress = false;
        showIntelState = true;
        trackAnnouncements = false;
        autoContrast = true;
        scanlineIntensity = 0;
        interferenceIntensity = 0;
        backgroundDarkness = 42;
        panelDarkness = 84;
        backgroundMotionIntensity = 0;
        backgroundSceneSeconds = 36;
        backgroundCrossfadeSeconds = 0;
        save();
    }

    /** Full reading profile kept local so config regression remains standalone. */
    public static void applyReadingPreset() {
        intelReadingMode = true;
        comfortableReading = true;
        darkIntelPaper = true;
        graphics = Graphics.BALANCED;
        reducedMotion = true;
        reduceFlashes = true;
        highContrast = true;
        menuEffects = false;
        animatedBackgrounds = false;
        animatedIntel = false;
        scanlines = false;
        titleInterference = false;
        hoverSounds = false;
        mainMenuIntel = false;
        autoRotateIntel = false;
        pauseIntelOnHover = true;
        showIntelProgress = false;
        showIntelState = true;
        trackAnnouncements = false;
        autoContrast = true;
        scanlineIntensity = 0;
        interferenceIntensity = 0;
        backgroundDarkness = 48;
        panelDarkness = 88;
        backgroundMotionIntensity = 0;
        backgroundSceneSeconds = 36;
        backgroundCrossfadeSeconds = 0;
        save();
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
}
