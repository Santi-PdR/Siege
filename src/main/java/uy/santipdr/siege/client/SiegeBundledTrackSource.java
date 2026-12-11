package uy.santipdr.siege.client;

import net.minecraft.client.resources.sounds.SoundInstance;

/** Bundled SIEGE track: streamed by Minecraft, gain controlled per tick. */
public final class SiegeBundledTrackSource implements SiegeSoundTrackSource {
    private final int index;
    private final String title;
    private final long durationMs;

    SiegeBundledTrackSource(int index) {
        this.index = index;
        this.title = SiegeMusic.bundledName(index);
        this.durationMs = SiegeMusic.bundledDurationMs(index);
    }

    @Override public String title() { return title; }
    @Override public long durationMs() { return durationMs; }
    @Override public boolean bundled() { return true; }

    @Override
    public SoundInstance createInstance(float gain) {
        SiegeTrackSound sound = new SiegeTrackSound(SiegeMusic.bundledSound(index));
        sound.setGain(gain);
        return sound;
    }

    int index() { return index; }
}
