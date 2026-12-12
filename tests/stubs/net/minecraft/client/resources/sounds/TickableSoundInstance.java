package net.minecraft.client.resources.sounds;
public interface TickableSoundInstance extends SoundInstance {
    void tick();
    boolean isStopped();
}
