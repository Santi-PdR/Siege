package net.minecraft.client.resources.sounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
/** Non-positional UI sound used by the SIEGE click/hover layer. */
public final class SimpleSoundInstance implements SoundInstance {
    private final SoundEvent event;
    private final SoundSource source;
    private final float volume, pitch;
    private final RandomSource random = RandomSource.create();
    private SimpleSoundInstance(SoundEvent event, SoundSource source, float volume, float pitch) {
        this.event = event; this.source = source; this.volume = volume; this.pitch = pitch;
    }
    public static SimpleSoundInstance forUI(SoundEvent event, float pitch, float volume) {
        return new SimpleSoundInstance(event, SoundSource.UI, volume, pitch);
    }
    public static SimpleSoundInstance forUI(SoundEvent event, float pitch) {
        return forUI(event, pitch, 1.0F);
    }
    @Override public net.minecraft.resources.ResourceLocation getLocation() { return event.getLocation(); }
    @Override public Sound getSound() { return new Sound(event.getLocation().toString(), new net.minecraft.util.SampledFloat.Constant(1.0F), new net.minecraft.util.SampledFloat.Constant(1.0F), 1, Sound.Type.FILE, false, false, 0); }
    @Override public SoundSource getSource() { return source; }
    @Override public boolean isLooping() { return false; }
    @Override public boolean isRelative() { return true; }
    @Override public int getDelay() { return 0; }
    @Override public float getVolume() { return volume; }
    @Override public float getPitch() { return pitch; }
    @Override public double getX() { return 0; }
    @Override public double getY() { return 0; }
    @Override public double getZ() { return 0; }
    @Override public Attenuation getAttenuation() { return Attenuation.NONE; }
    @Override public RandomSource getRandom() { return random; }
}
