import uy.santipdr.siege.client.SiegeCopyPasteLibrary;
import uy.santipdr.siege.client.SiegePersonalLibrary;
import uy.santipdr.siege.client.SiegeImportQueue;
import uy.santipdr.siege.client.SiegeUiLayout;
import uy.santipdr.siege.client.SiegeAudioImporter;
import uy.santipdr.siege.client.SiegePcmStream;
import java.nio.file.Files;

/** Synthetic, Minecraft-independent scenarios; not a substitute for in-game validation. */
public final class SessionRegressionTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
    public static void main(String[] args) throws Exception {
        SiegeCopyPasteLibrary copy = new SiegeCopyPasteLibrary();
        copy.setName(0, "Aviso");
        copy.setMessage(0, "Reunirse en el núcleo | ahora");
        copy.setKey(0, 65);
        String valid = copy.encode();
        check(SiegeCopyPasteLibrary.safelyDecodable(valid), "normal file must remain writable");
        check(!SiegeCopyPasteLibrary.safelyDecodable("other/2\n0|n|m|65\n"), "foreign format");
        check(!SiegeCopyPasteLibrary.safelyDecodable(valid + "0|otro|texto|66\n"), "duplicate slot");
        check(!SiegeCopyPasteLibrary.safelyDecodable(valid + "broken\n"), "bad row");
        check(!SiegeCopyPasteLibrary.safelyDecodable(valid.replaceFirst("0\\|Aviso", "0|%ZZ")), "bad encoding");
        check(!SiegeCopyPasteLibrary.safelyDecodable(valid.replaceFirst("(?m)^1\\|([^|]*)\\|([^|]*)\\|-1$", "1|$1|$2|65")),
                "conflicting binding");

        SiegePersonalLibrary personal = new SiegePersonalLibrary();
        personal.decode("siege-personal-music/1\nTrack|%ZZ||0|1|id\n");
        check(personal.hasIncompleteDecode(), "malformed encoded URL must not be rewritten");
        personal.decode("siege-personal-music/1\nTrack|https%3A%2F%2Fyoutu.be%2Fabc||0|1|id\n");
        check(!personal.hasIncompleteDecode(), "valid historical v1 row remains readable");
        personal.decode("siege-personal-music/1\nTrack|https%3A%2F%2Fyoutu.be%2Fa+b||0|1|id\n");
        check(personal.hasIncompleteDecode(), "ambiguous plus in encoded URL is not rewritten");

        SiegeImportQueue queue = new SiegeImportQueue();
        long now = 1234;
        check(queue.enqueue("A", "https://youtu.be/abc", now), "enqueue old job");
        SiegeImportQueue.Entry old = queue.takeNext(now);
        queue.clear();
        check(queue.enqueue("A", "https://youtu.be/abc", now), "enqueue same job at same time");
        SiegeImportQueue.Entry current = queue.takeNext(now);
        queue.complete(old, true, "", now);
        check(queue.running() == 1 && queue.snapshot().get(0) == current, "stale callback rejected");
        queue.complete(current, true, "", now);
        check(queue.running() == 0 && queue.snapshot().get(0).state() == SiegeImportQueue.State.DONE, "current callback accepted");

        check(SiegeUiLayout.compactListRows(124, 213, 22, 7, 52, 3) == 1, "240px atlas fits");
        check(SiegeUiLayout.compactListRows(124, 273, 22, 7, 52, 3) == 3, "taller atlas uses three rows");
        check(SiegeUiLayout.compactListRows(117, 213, 24, 8, 46, 3) == 1, "240px encyclopedia fits");
        var parse = SiegeAudioImporter.class.getDeclaredMethod("parsePercent", String.class);
        parse.setAccessible(true);
        check((int)parse.invoke(null, "[download] 12.3%") == 12, "decimal download progress");
        check((int)parse.invoke(null, "[download] 99.9%") == 100, "rounded download progress");
        check((int)parse.invoke(null, "no progress") == -1, "missing download progress");

        var wav = Files.createTempFile("siege-pcm-test-", ".wav");
        try {
            SiegeAudioImporter.writeSilentWav(wav, 1, 44100, 2);
            try (SiegePcmStream eof = SiegePcmStream.open(wav, 44100)) {
                check(eof.readFrames(1).length == 0, "seeking to EOF must not restart audio");
            }
            try (SiegePcmStream beginning = SiegePcmStream.open(wav, 0)) {
                check(beginning.readFrames(1).length == 2, "seeking to beginning reads stereo");
            }
        } finally { Files.deleteIfExists(wav); }
        System.out.println("SessionRegressionTest passed");
    }
}
