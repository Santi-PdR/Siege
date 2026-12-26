import java.nio.file.Files;
import java.nio.file.Path;
import uy.santipdr.siege.client.SiegeConfig;
import uy.santipdr.siege.client.SiegeSceneCatalog;

public class ConfigRegressionTest {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
    public static void main(String[] args) throws Exception {
        Path folder = Files.createTempDirectory("siege-config-test-");
        System.setProperty("siege.test.config", folder.toString());
        try {
            SiegeConfig.load();
            SiegeConfig.autoRotateIntel = false;
            SiegeConfig.intelReadingMode = true;
            SiegeConfig.darkIntelPaper = true;
            SiegeConfig.comfortableReading = true;
            SiegeConfig.inspectorMap = false;
            SiegeConfig.inspectorBackground = 2;
            SiegeConfig.highContrast = true;
            SiegeConfig.reduceFlashes = true;
            SiegeConfig.titleInterference = true;
            SiegeConfig.autoContrast = false;
            SiegeConfig.scanlineIntensity = 37;
            SiegeConfig.interferenceIntensity = 91;
            SiegeConfig.backgroundMotionIntensity = 73;
            SiegeConfig.backgroundSceneSeconds = 41;
            SiegeConfig.backgroundCrossfadeSeconds = 7;
            check(SiegeConfig.toggleGuideBookmark("lore:fragments-2044"), "Bookmark should persist from library UI");
            check(SiegeConfig.toggleGuideBookmark("manual:missions:first-contact"), "A second bookmark should persist");
            check(SiegeConfig.toggleSceneFavorite(SiegeSceneCatalog.indexOfId("dvn_official_01")),
                    "Scene favorite should persist from gallery");
            SiegeConfig.save();
            SiegeConfig.load();
            check(!SiegeConfig.autoRotateIntel, "New settings must not rerun the legacy auto-rotate migration");
            check(SiegeConfig.intelReadingMode && SiegeConfig.darkIntelPaper && SiegeConfig.comfortableReading, "Reader settings round trip");
            check(!SiegeConfig.inspectorMap && SiegeConfig.inspectorBackground == 2, "Inspector settings round trip");
            check(SiegeConfig.highContrast && SiegeConfig.reduceFlashes, "Accessibility settings round trip");
            check(!SiegeConfig.titleInterference && SiegeConfig.interferenceIntensity == 0,
                    "Flash reduction must suppress title interference and its intensity");
            check(!SiegeConfig.autoContrast && SiegeConfig.scanlineIntensity == 37,
                    "Visual controls round trip independently");
            check(SiegeConfig.backgroundMotionIntensity == 73 && SiegeConfig.backgroundSceneSeconds == 41
                            && SiegeConfig.backgroundCrossfadeSeconds == 7,
                    "5.60 background motion and timing round trip");
            check(SiegeConfig.isGuideBookmarked("lore:fragments-2044")
                            && SiegeConfig.isGuideBookmarked("manual:missions:first-contact"),
                    "Guide bookmarks survive config save and reload");
            check(SiegeConfig.isSceneFavorite(SiegeSceneCatalog.indexOfId("dvn_official_01")),
                    "Scene favorites survive config save and reload");

            SiegeConfig.resetDefaults();
            SiegeConfig.load();
            check(SiegeConfig.autoContrast && SiegeConfig.scanlineIntensity == 55 && SiegeConfig.interferenceIntensity == 55,
                    "Visual defaults");
            check(SiegeConfig.backgroundMotionIntensity == 55 && SiegeConfig.backgroundSceneSeconds == 24
                            && SiegeConfig.backgroundCrossfadeSeconds == 5,
                    "5.60 adaptive-background defaults");
            check(SiegeConfig.isGuideBookmarked("lore:fragments-2044"),
                    "Resetting preferences must preserve personal guide bookmarks");
            check(SiegeConfig.isSceneFavorite(SiegeSceneCatalog.indexOfId("dvn_official_01")),
                    "Resetting preferences must preserve personal scene favorites");
            SiegeConfig.resetDefaults();
            for (int scene = 0; scene < SiegeSceneCatalog.count(); scene++) {
                SiegeConfig.selectedScene = scene; SiegeConfig.save();
                SiegeConfig.selectedScene = -1; SiegeConfig.load();
                check(SiegeConfig.selectedScene == scene, "Gallery scene survives save/reload: " + scene);
            }
            Files.writeString(folder.resolve("siege-client.properties"), "settingsRevision=801\nindexOrder=99\ninspectorBackground=-9\nautoRotateIntel=false\n");
            SiegeConfig.load();
            check(!SiegeConfig.autoRotateIntel, "Existing rotation preference retained");
            check(SiegeConfig.inspectorBackground == 0, "Invalid numeric value clamped");
            check(!SiegeConfig.highContrast && !SiegeConfig.reduceFlashes, "New options use independent defaults");
            check(SiegeConfig.autoContrast && SiegeConfig.scanlineIntensity == 55 && SiegeConfig.interferenceIntensity == 55,
                    "Visual options load independent defaults without a migration revision");
            check(SiegeConfig.backgroundMotionIntensity == 55 && SiegeConfig.backgroundSceneSeconds == 24
                            && SiegeConfig.backgroundCrossfadeSeconds == 5,
                    "Adaptive-background options load independent defaults without migration");
            check(SiegeConfig.guideBookmarks().isEmpty(), "Missing bookmark property means an empty saved list");

            Path config = folder.resolve("siege-client.properties");
            Files.writeString(config, "settingsRevision=801\nuiVolume= 44 \nmusic= false \ngraphics= balanced \nhighContrast= true \nreduceFlashes= true \ntitleInterference=true\nscanlineIntensity=250\ninterferenceIntensity=-9\nbackgroundMotionIntensity=250\nbackgroundSceneSeconds=4\nbackgroundCrossfadeSeconds=99\n");
            SiegeConfig.load();
            check(SiegeConfig.uiVolume == 44 && !SiegeConfig.music, "Trimmed settings");
            check(SiegeConfig.highContrast && SiegeConfig.reduceFlashes,
                    "Legacy graphics preference does not override individual accessibility options");
            SiegeConfig.save();
            check(!Files.readString(config).contains("graphics="),
                    "Removed graphics preset is not written back to current preferences");
            check(SiegeConfig.highContrast && SiegeConfig.reduceFlashes && !SiegeConfig.titleInterference,
                    "Accessibility normalization on load");
            check(SiegeConfig.scanlineIntensity == 100 && SiegeConfig.interferenceIntensity == 0,
                    "Intensity values clamp safely");
            check(SiegeConfig.backgroundMotionIntensity == 100 && SiegeConfig.backgroundSceneSeconds == 12
                            && SiegeConfig.backgroundCrossfadeSeconds == 6,
                    "Adaptive-background values clamp safely and crossfade never exceeds half the scene");
            SiegeConfig.save();
            var savedTime = Files.getLastModifiedTime(config);
            SiegeConfig.save();
            check(savedTime.equals(Files.getLastModifiedTime(config)), "Unchanged save must not write");
            SiegeConfig.uiVolume = 999; SiegeConfig.save();
            check(SiegeConfig.uiVolume == 100, "Save clamps public settings");

            // Synthetic legacy preference: a naked index cannot identify a
            // song safely after the playlist has changed while closed.
            Files.writeString(config, "settingsRevision=801\nselectedTrack=5\n");
            SiegeConfig.load();
            check(SiegeConfig.selectedTrack == -1 && SiegeConfig.selectedTrackKey == null
                    && SiegeConfig.legacySelectedTrack == 5, "legacy index remains unresolved");
            SiegeConfig.save();
            check(Files.readString(config).contains("selectedTrack=5"), "unresolved legacy index retained");
            SiegeConfig.selectedTrackKey = "PERSONAL:track-id";
            SiegeConfig.legacySelectedTrack = -1;
            SiegeConfig.save();
            SiegeConfig.selectedTrackKey = "";
            SiegeConfig.load();
            check("PERSONAL:track-id".equals(SiegeConfig.selectedTrackKey) && SiegeConfig.selectedTrack == -1,
                    "stable pin survives config reload without persisting the slot");

            Files.writeString(config, "music=\\uBROKEN");
            SiegeConfig.load(); SiegeConfig.save();
            check(!SiegeConfig.lastSaveSucceeded, "Corrupt file blocks implicit overwrite");
            check(Files.readString(config).equals("music=\\uBROKEN"), "Corrupt original retained");
            SiegeConfig.resetDefaults();
            check(SiegeConfig.lastSaveSucceeded, "Explicit reset can recover");
            try (var entries = Files.list(folder)) {
                check(entries.anyMatch(path -> path.getFileName().toString().startsWith("siege-client-corrupt-")), "Corrupt file backed up");
            }
        } finally {
            try (var files = Files.list(folder)) { for (Path file : files.toList()) Files.deleteIfExists(file); }
            Files.deleteIfExists(folder);
        }
    }
}
