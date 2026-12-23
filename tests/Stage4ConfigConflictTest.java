import java.nio.file.Files;
import java.nio.file.Path;
import uy.santipdr.siege.client.SiegeConfig;

/** Prepared for the project's isolated Forge-path stubs; not a Minecraft test. */
public final class Stage4ConfigConflictTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("siege-config-conflict-");
        System.setProperty("siege.test.config", dir.toString());
        Path file = dir.resolve("siege-client.properties");
        Files.writeString(file, "settingsRevision=801\nuiVolume=20\notherModValue=keep\n");
        SiegeConfig.load();
        SiegeConfig.uiVolume = 30;
        SiegeConfig.save();
        check(SiegeConfig.lastSaveSucceeded && Files.readString(file).contains("otherModValue=keep"),
                "unrelated property survives");
        String external = "settingsRevision=801\nuiVolume=80\nexternal=do-not-overwrite\n";
        Files.writeString(file, external);
        SiegeConfig.uiVolume = 40;
        SiegeConfig.save();
        check(!SiegeConfig.lastSaveSucceeded && Files.readString(file).equals(external), "external edit retained");
        SiegeConfig.load();
        check(SiegeConfig.lastSaveSucceeded && SiegeConfig.uiVolume == 80, "explicit reload clears conflict");
        Files.delete(file);
        SiegeConfig.uiVolume = 10;
        SiegeConfig.save();
        check(!SiegeConfig.lastSaveSucceeded && Files.notExists(file), "external deletion retained");
        String newer = "settingsRevision=999999\nnewValue=do-not-overwrite\n";
        Files.writeString(file, newer);
        SiegeConfig.load();
        SiegeConfig.save();
        check(!SiegeConfig.lastSaveSucceeded && Files.readString(file).equals(newer), "newer format retained");
        SiegeConfig.resetDefaults();
        check(!SiegeConfig.lastSaveSucceeded && Files.readString(file).equals(newer), "reset cannot overwrite future format");
        String corrupt = "music=\\uBROKEN";
        Files.writeString(file, corrupt);
        SiegeConfig.load();
        SiegeConfig.save();
        check(!SiegeConfig.lastSaveSucceeded && Files.readString(file).equals(corrupt), "corruption blocks implicit save");
        SiegeConfig.resetDefaults();
        check(SiegeConfig.lastSaveSucceeded, "explicit reset can recover readable corrupt data");
        Path backup = dir.resolve(SiegeConfig.lastBackupName());
        check(Files.readString(backup).equals(corrupt), "corrupt original backed up exactly");
        String first = SiegeConfig.lastBackupName();
        SiegeConfig.resetDefaults();
        check(SiegeConfig.lastSaveSucceeded && !first.equals(SiegeConfig.lastBackupName())
                && Files.readString(backup).equals(corrupt), "reset does not replace earlier backup");
    }
}
