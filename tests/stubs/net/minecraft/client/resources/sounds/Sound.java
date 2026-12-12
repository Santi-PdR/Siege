package net.minecraft.client.resources.sounds;
public record Sound(String location, net.minecraft.util.SampledFloat volume,
                    net.minecraft.util.SampledFloat pitch, int weight, Type type,
                    boolean stream, boolean preload, int attenuationDistance) {
    public enum Type { FILE, SOUND_EVENT }
}
