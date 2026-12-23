import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.audio.Library;
import net.minecraft.client.sounds.ChannelAccess;
import uy.santipdr.siege.client.SiegePcmSink;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.Executor;

/** Prepared deterministic handle-order test; this is not an OpenAL test. */
public final class Stage4PcmLifecycleTest {
    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    private static final class Tasks implements Executor {
        final Queue<Runnable> tasks = new ArrayDeque<>();
        public void execute(Runnable task) { tasks.add(task); }
        void drain() { while (!tasks.isEmpty()) tasks.remove().run(); }
        void drop() { tasks.clear(); }
    }
    private static final class FakeLibrary extends Library {
        int acquired, released;
        Channel latest;
        @Override public Channel acquireChannel(Pool pool) { acquired++; return latest = new Channel(); }
        @Override public void releaseChannel(Channel channel) { released++; channel.destroy(); }
    }
    private static SiegePcmSink.AudioStreamSource source() { return size -> new byte[4]; }
    public static void main(String[] args) {
        Tasks tasks = new Tasks();
        FakeLibrary library = new FakeLibrary();
        ChannelAccess channels = new ChannelAccess(library, tasks);
        SiegePcmSink.attach(channels, () -> true);
        check(SiegePcmSink.start(source()), "request accepted");
        check(!SiegePcmSink.playing(), "not playing while acquisition pending");
        SiegePcmSink.stop();
        tasks.drain();
        check(!library.latest.playing(), "cancelled late handle never starts");
        channels.scheduleTick(); tasks.drain();
        check(library.released == 1, "cancelled channel released by access");
        check(SiegePcmSink.start(source()), "second request accepted");
        tasks.drain();
        check(SiegePcmSink.playing(), "started handle observed");
        SiegePcmSink.stop(); tasks.drain();
        check(!SiegePcmSink.playing(), "stop clears public state immediately");
        channels.scheduleTick(); tasks.drain();
        check(library.released == 2, "stopped channel released once");
        check(SiegePcmSink.start(source()), "third request accepted"); tasks.drain();
        channels.clear();
        check(!SiegePcmSink.playing(), "reload clear invalidates old handle");
        SiegePcmSink.stop(); tasks.drain();
        check(library.released == 3, "no second release after clear");
        SiegePcmSink.attach(channels, () -> false);
        check(!SiegePcmSink.start(source()), "unloaded engine refuses acquisition");
        SiegePcmSink.attach(channels, () -> true);
        check(SiegePcmSink.start(source()), "request accepted before simulated flush");
        tasks.drop(); // Minecraft's flush can discard createHandle before it completes.
        SiegePcmSink.stop();
        check(!SiegePcmSink.playing(), "dropped acquisition does not claim playback");
        check(SiegePcmSink.start(source()), "later request is accepted after flush");
        tasks.drain();
        check(SiegePcmSink.playing(), "new session starts after dropped acquisition");
        SiegePcmSink.stop(); tasks.drain(); channels.scheduleTick(); tasks.drain();
        check(library.released == 4, "new session released after recovery");
    }
}
