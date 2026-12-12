package uy.santipdr.siege.client;

import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import javax.sound.sampled.AudioFormat;
import java.util.concurrent.CompletableFuture;

/**
 * A {@link SoundInstance} that plays SIEGE-mixed PCM through Minecraft's own
 * audio device.
 *
 * This is what makes player music possible without bundling a downloader:
 * the sound engine asks for a stream, and every read is served by
 * {@link SiegeMenuAudio#fillPcm(byte[])}. Player volume, master volume, the
 * pause flag and device selection all keep working exactly as for any mod
 * sound, because it is the same backend.
 */
public final class SiegePersonalTrackSound implements TickableSoundInstance {
    private static final ResourceLocation STREAM_KEY =
            new ResourceLocation("siege", "personal_music_stream");
    public static final AudioFormat FORMAT =
            new AudioFormat(SiegePcmMixer.SAMPLE_RATE, 16, SiegePcmMixer.CHANNELS, true, false);

    private static final net.minecraft.util.SampledFloat VOLUME = new net.minecraft.util.SampledFloat.Constant(1.0F);
    private static final net.minecraft.util.SampledFloat PITCH = new net.minecraft.util.SampledFloat.Constant(1.0F);

    private static final Sound DUMMY = new Sound("siege:personal_music_stream",
            1.0F, 1.0F, 1, Sound.Type.FILE, true, false, 0);

    private final RandomSource random = RandomSource.create();
    private volatile boolean stopped;
    private volatile boolean done;

    public void stopInstance() { stopped = true; }

    @Override public ResourceLocation getLocation() { return STREAM_KEY; }
    @Override public Sound getSound() { return DUMMY; }
    @Override public SoundSource getSource() { return SoundSource.MASTER; }
    @Override public boolean isLooping() { return false; }
    @Override public boolean isRelative() { return true; }
    @Override public int getDelay() { return 0; }
    // En 1.20.1 el volumen y el tono son SampledFloat (constantes o curvas).
    @Override public net.minecraft.util.SampledFloat getVolume() { return VOLUME; }
    @Override public net.minecraft.util.SampledFloat getPitch() { return PITCH; }
    @Override public double getX() { return 0.0D; }
    @Override public double getY() { return 0.0D; }
    @Override public double getZ() { return 0.0D; }
    @Override public Attenuation getAttenuation() { return SoundInstance.Attenuation.NONE; }
    @Override public RandomSource getRandom() { return random; }

    /**
     * Lo que el motor de sonido consulta cada tick para descartar la instancia.
     * Sin esto la clase no compila y, peor, el stream nunca se daria de baja.
     */
    @Override
    public boolean isStopped() { return stopped || done; }

    @Override
    public boolean canPlaySound() { return !stopped; }

    @Override
    public boolean canStartSilent() { return true; }

    @Override
    public CompletableFuture<AudioStream> getStream(SoundBufferLibrary library, ResourceLocation location,
                                                    boolean looping) {
        return CompletableFuture.completedFuture(new PcmAudioStream());
    }

    /**
     * The instance is created and destroyed by {@link SiegeMenuAudio} for every
     * personal track, so it must never stop itself here: doing so would race the
     * engine's own stop() and could silence the next track.
     */
    @Override
    public void tick() { }

    /** Pull-model stream: the device asks, SIEGE fills. */
    static final class PcmAudioStream implements AudioStream {
        @Override
        public AudioFormat getFormat() { return FORMAT; }

        @Override
        public java.nio.ByteBuffer read(int size) {
            byte[] buffer = new byte[Math.max(2, size - (size % 4))];
            int written = SiegeMenuAudio.fillPcm(buffer);
            if (written <= 0) done = true;
            if (written < buffer.length) java.util.Arrays.fill(buffer, written, buffer.length, (byte) 0);
            java.nio.ByteBuffer out = java.nio.ByteBuffer.allocateDirect(buffer.length);
            out.put(buffer).flip();
            return out;
        }

        @Override
        public void close() { }
    }
}
