import java.nio.file.Files;
import java.nio.file.Path;
import uy.santipdr.siege.client.SiegeConfig;

/** Prepared for the isolated config-path stubs; not executed in Minecraft. */
public final class Stage5ConfigVersionTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("siege-version-test-");
        System.setProperty("siege.test.config", dir.toString());
        Path file = dir.resolve("siege-client.properties");
        for (String version : new String[]{"2147483648", "999999999999999999999999", "not-a-version", "-1"}) {
            String original = "settingsRevision=" + version + "\nunknown=preserve\n";
            Files.writeString(file, original);
            SiegeConfig.load();
            SiegeConfig.save();
            check(!SiegeConfig.lastSaveSucceeded && Files.readString(file).equals(original), "save blocked: " + version);
            SiegeConfig.resetDefaults();
            check(!SiegeConfig.lastSaveSucceeded && Files.readString(file).equals(original), "reset blocked: " + version);
        }
        Files.writeString(file, "settingsRevision=801\nuiVolume=42\n");
        SiegeConfig.load();
        check(SiegeConfig.lastSaveSucceeded && SiegeConfig.uiVolume == 42, "current version still loads");
    }
}
