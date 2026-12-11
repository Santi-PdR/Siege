package net.minecraft.client.resources.sounds;
public record Sound(String location, float volume, float pitch, int weight, Type type,
                    boolean stream, boolean preload, int attenuationDistance) {
    public enum Type { FILE, SOUND_EVENT }
}
