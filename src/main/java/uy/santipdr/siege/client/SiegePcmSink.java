package uy.santipdr.siege.client;

import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.audio.Library;
import net.minecraft.client.sounds.ChannelAccess;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** PCM output registered with Minecraft's own ChannelAccess and sound executor. */
public final class SiegePcmSink {
    private static final Logger LOGGER = LoggerFactory.getLogger("siege-audio");
    public static final AudioFormat FORMAT =
            new AudioFormat(SiegePcmMixer.SAMPLE_RATE, 16, SiegePcmMixer.CHANNELS, true, false);
    private static final long OBSERVATION_TIMEOUT_NANOS = 1_500_000_000L;
    private static volatile ChannelAccess access;
    private static volatile java.util.function.BooleanSupplier engineReady = () -> false;
    private static volatile Session current;
    private static final java.util.concurrent.atomic.AtomicBoolean readinessErrorReported =
            new java.util.concurrent.atomic.AtomicBoolean();

    private static final class Session {
        volatile boolean cancelled;
        volatile boolean playing;
        volatile long observedAtNanos;
        volatile ChannelAccess.ChannelHandle handle;
        volatile boolean observationErrorReported;
    }

    private SiegePcmSink() { }

    public static synchronized void attach(ChannelAccess owner, java.util.function.BooleanSupplier ready) {
        access = owner;
        engineReady = ready == null ? () -> false : ready;
        readinessErrorReported.set(false);
    }
    public static boolean available() {
        try {
            boolean ready = access != null && engineReady.getAsBoolean();
            readinessErrorReported.set(false);
            return ready;
        } catch (RuntimeException failure) {
            // available() is queried every tick and from UI rendering. Report a
            // persistent reflection failure once instead of flooding the log.
            if (readinessErrorReported.compareAndSet(false, true)) {
                LOGGER.warn("SIEGE cannot inspect the sound engine", failure);
                SiegeFaults.record("PCM", failure);
            }
            return false;
        }
    }

    /** Starts asynchronously: true means accepted, not necessarily audible. */
    public static synchronized boolean start(final AudioStreamSource source) {
        stop();
        ChannelAccess owner = access;
        if (owner == null || source == null || !available()) return false;
        Session session = new Session();
        current = session;
        try {
            owner.createHandle(Library.Pool.STREAMING).whenComplete((handle, failure) -> {
                if (failure != null || handle == null) {
                    if (!session.cancelled) {
                        if (failure != null) {
                            LOGGER.warn("SIEGE audio channel acquisition failed", failure);
                            SiegeFaults.record("PCM", failure);
                        } else {
                            SiegeFaults.record("PCM", "no streaming channel available");
                        }
                    }
                    session.playing = false;
                    return;
                }
                session.handle = handle;
                // No waiting, including on cancellation: ordering belongs to ChannelAccess.
                handle.execute(channel -> {
                    if (session.cancelled) { channel.stop(); return; }
                    try {
                        channel.setLooping(false);
                        channel.setRelative(true);
                        channel.disableAttenuation();
                        channel.attachBufferStream(source);
                        channel.play();
                        observe(session, channel);
                    } catch (RuntimeException error) {
                        session.playing = false;
                        LOGGER.warn("SIEGE audio start failed", error);
                        SiegeFaults.record("PCM", error);
                        channel.stop();
                    }
                });
            });
            return true;
        } catch (RuntimeException error) {
            session.cancelled = true;
            current = null;
            LOGGER.warn("SIEGE audio request failed", error);
            SiegeFaults.record("PCM", error);
            return false;
        }
    }

    /** Minecraft schedules updateStream and releases stopped handles itself. */
    public static void pump() {
        Session session = current;
        if (session == null || session.cancelled) return;
        ChannelAccess.ChannelHandle handle = session.handle;
        if (handle != null) handle.execute(channel -> observe(session, channel));
    }

    private static void observe(Session session, Channel channel) {
        if (session.cancelled) return;
        try {
            session.playing = channel.playing();
            session.observedAtNanos = System.nanoTime();
        } catch (RuntimeException error) {
            session.playing = false;
            if (!session.observationErrorReported) {
                session.observationErrorReported = true;
                LOGGER.warn("SIEGE audio observation failed", error);
                SiegeFaults.record("PCM", error);
            }
        }
    }

    public static synchronized void stop() {
        Session session = current;
        current = null;
        if (session == null) return;
        session.cancelled = true;
        session.playing = false;
        ChannelAccess.ChannelHandle handle = session.handle;
        if (handle != null) handle.execute(Channel::stop);
        // A handle arriving later sees cancelled and stops on the audio executor.
        // ChannelAccess.scheduleTick (or clear on reload) owns its release.
    }

    public static boolean playing() {
        Session session = current;
        return session != null && !session.cancelled && session.playing
                && session.handle != null && !session.handle.isStopped()
                && available() && System.nanoTime() - session.observedAtNanos < OBSERVATION_TIMEOUT_NANOS;
    }

    public interface AudioStreamSource extends net.minecraft.client.sounds.AudioStream {
        @Override default AudioFormat getFormat() { return FORMAT; }
        @Override default ByteBuffer read(int size) throws IOException {
            int frameBytes = Math.max(4, size - (size % 4));
            byte[] buffer = readSector(frameBytes);
            if (buffer == null || buffer.length == 0) return null;
            ByteBuffer out = ByteBuffer.allocateDirect(buffer.length).order(ByteOrder.LITTLE_ENDIAN);
            out.put(buffer).flip();
            return out;
        }
        byte[] readSector(int size) throws IOException;
        @Override default void close() { }
    }
}
