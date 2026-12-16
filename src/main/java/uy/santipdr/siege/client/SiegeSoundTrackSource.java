package uy.santipdr.siege.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;

/**
 * One playable menu source. Bundled tracks point at a registered sound event,
 * personal tracks point at a WAV inside the player's own folder.
 */
public interface SiegeSoundTrackSource {
    String title();

    long durationMs();

    boolean bundled();

    /** Builds the instance handed to the sound engine. */
    SoundInstance createInstance(float gain);

    /** True when SIEGE mixes this source itself instead of the game. */
    default boolean personalMix() { return pcmStreamable(); }

    /** Streams at rate/channels known ahead of playback (personal WAV only). */
    default int sourceRate() { return 44_100; }

    default int sourceChannels() { return 2; }

    default boolean pcmStreamable() { return false; }

    /** Opens a fresh decoder positioned at {@code frameOffset} (personal WAV only). */
    default SiegePcmStream openStream(long frameOffset) throws java.io.IOException { return null; }

    /** Absolute file for personal tracks; bundled tracks return null. */
    default java.nio.file.Path file() { return null; }

    default Minecraft client() { return Minecraft.getInstance(); }
}
