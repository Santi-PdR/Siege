import java.nio.file.Files;
import uy.santipdr.siege.client.SiegeAudioToolchain;

/** Prepared platform-plan checks; never downloads or runs an installer. */
public final class Stage5PlatformTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    public static void main(String[] args) throws Exception {
        System.setProperty("siege.test.config", Files.createTempDirectory("siege-platform-test-").toString());
        String os = System.getProperty("os.name"), arch = System.getProperty("os.arch");
        try {
            System.setProperty("os.name", "Darwin");
            System.setProperty("os.arch", "x86_64");
            var mac = SiegeAudioToolchain.plan();
            check(mac.size() == 2 && mac.stream().anyMatch(d -> d.url().contains("darwin-x64")), "Darwin uses macOS assets");
            check(SiegeAudioToolchain.executableNames(SiegeAudioToolchain.Tool.FFMPEG).get(0).equals("ffmpeg"), "Darwin executable name");
            for (String unsupported : new String[]{"riscv64", "ppc64le", "s390x", "mips64", "aarch64_be"}) {
                System.setProperty("os.name", "Linux");
                System.setProperty("os.arch", unsupported);
                check(SiegeAudioToolchain.plan().isEmpty(), "unsupported architecture: " + unsupported);
            }
        } finally {
            if (os == null) System.clearProperty("os.name"); else System.setProperty("os.name", os);
            if (arch == null) System.clearProperty("os.arch"); else System.setProperty("os.arch", arch);
        }
    }
}
