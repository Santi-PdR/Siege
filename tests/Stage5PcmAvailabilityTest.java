import com.mojang.blaze3d.audio.Library;
import net.minecraft.client.sounds.ChannelAccess;
import uy.santipdr.siege.client.SiegeFaults;
import uy.santipdr.siege.client.SiegePcmSink;

/** Prepared deterministic diagnostic checks; this is not an OpenAL test. */
public final class Stage5PcmAvailabilityTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        ChannelAccess channels = new ChannelAccess(new Library(), Runnable::run);
        SiegeFaults.clear();
        SiegePcmSink.attach(channels, () -> { throw new IllegalStateException("unavailable"); });
        check(!SiegePcmSink.available() && !SiegePcmSink.available(), "failure stays unavailable");
        check(SiegeFaults.total() == 1, "one diagnostic for repeated failures");
        SiegePcmSink.attach(channels, () -> true);
        check(SiegePcmSink.available(), "successful inspection clears the failure state");
        SiegePcmSink.attach(channels, () -> { throw new IllegalStateException("unavailable again"); });
        check(!SiegePcmSink.available() && SiegeFaults.total() == 2, "new failure is reported");
        SiegePcmSink.attach(channels, null);
        check(!SiegePcmSink.available(), "missing readiness provider safely disables output");
    }
}
