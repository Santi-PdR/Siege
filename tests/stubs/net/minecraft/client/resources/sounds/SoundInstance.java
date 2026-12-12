package net.minecraft.client.resources.sounds;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import java.util.concurrent.CompletableFuture;
public interface SoundInstance {
    enum Attenuation { NONE, LINEAR }
    ResourceLocation getLocation();
    Sound getSound();
    SoundSource getSource();
    boolean isLooping();
    boolean isRelative();
    int getDelay();
    net.minecraft.util.SampledFloat getVolume();
    net.minecraft.util.SampledFloat getPitch();
    double getX();
    double getY();
    double getZ();
    Attenuation getAttenuation();
    RandomSource getRandom();
    default boolean canPlaySound() { return true; }
    default boolean canStartSilent() { return false; }
    default boolean isOnSilentBlock() { return false; }
    default CompletableFuture<AudioStream> getStream(SoundBufferLibrary library, ResourceLocation location, boolean looping) {
        return CompletableFuture.completedFuture(null);
    }
}
