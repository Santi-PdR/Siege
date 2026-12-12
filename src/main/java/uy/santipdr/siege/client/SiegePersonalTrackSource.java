package uy.santipdr.siege.client;

import net.minecraft.client.resources.sounds.SoundInstance;

import java.nio.file.Path;

/** Player track: decoded from the personal folder by the SIEGE mixer. */
public final class SiegePersonalTrackSource implements SiegeSoundTrackSource {
    private final SiegePersonalTrack track;
    private final Path file;

    SiegePersonalTrackSource(SiegePersonalTrack track) {
        this.track = track;
        this.file = track == null ? null : track.resolve(SiegePersonalPaths.musicDir());
    }

    @Override public String title() { return track == null ? "--" : track.title(); }
    @Override public long durationMs() { return track == null ? 0L : track.durationMs(); }
    @Override public boolean bundled() { return false; }
    @Override public boolean pcmStreamable() { return file != null; }
    @Override public Path file() { return file; }

    @Override
    public int sourceRate() {
        if (file == null) return SiegePcmMixer.SAMPLE_RATE;
        SiegeWavDecoder.Info info = SiegeWavDecoder.probe(file);
        return info.valid() && info.sampleRate() > 0 ? info.sampleRate() : SiegePcmMixer.SAMPLE_RATE;
    }

    @Override
    public int sourceChannels() {
        if (file == null) return SiegePcmMixer.CHANNELS;
        SiegeWavDecoder.Info info = SiegeWavDecoder.probe(file);
        return info.valid() && info.channels() > 0 ? info.channels() : SiegePcmMixer.CHANNELS;
    }

    @Override
    public SiegePcmStream openStream(long frameOffset) throws java.io.IOException {
        if (file == null) throw new java.io.IOException("missing personal audio");
        return SiegePcmStream.open(file, frameOffset);
    }

    /** Personal tracks are mixed by SIEGE, never handed to Minecraft's streamer. */
    @Override
    public SoundInstance createInstance(float gain) {
        throw new UnsupportedOperationException("personal tracks are mixed by SiegeMenuAudio");
    }
}
