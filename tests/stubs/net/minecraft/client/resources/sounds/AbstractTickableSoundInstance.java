package net.minecraft.client.resources.sounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
public abstract class AbstractTickableSoundInstance implements TickableSoundInstance {
    protected final SoundEvent event;
    protected final SoundSource source;
    protected final RandomSource random;
    protected SoundInstance.Attenuation attenuation = SoundInstance.Attenuation.NONE;
    protected boolean looping;
    protected int delay;
    protected net.minecraft.util.SampledFloat pitch =
            new net.minecraft.util.SampledFloat.Constant(1.0F);
    protected net.minecraft.util.SampledFloat volume =
            new net.minecraft.util.SampledFloat.Constant(1.0F);
    protected double x, y, z;
    protected boolean relative;
    protected AbstractTickableSoundInstance(SoundEvent event, SoundSource source, RandomSource random) {
        this.event = event; this.source = source; this.random = random;
    }
    @Override public net.minecraft.resources.ResourceLocation getLocation() { return event.getLocation(); }
    @Override public Sound getSound() { return new Sound(event.getLocation().toString(), 1.0F, 1.0F, 1, Sound.Type.FILE, false, false, 0); }
    @Override public SoundSource getSource() { return source; }
    @Override public boolean isLooping() { return looping; }
    @Override public boolean isRelative() { return relative; }
    @Override public int getDelay() { return delay; }
    @Override public net.minecraft.util.SampledFloat getVolume() { return volume; }
    @Override public net.minecraft.util.SampledFloat getPitch() { return pitch; }
    @Override public boolean isStopped() { return false; }
    @Override public double getX() { return x; }
    @Override public double getY() { return y; }
    @Override public double getZ() { return z; }
    @Override public SoundInstance.Attenuation getAttenuation() { return attenuation; }
    @Override public RandomSource getRandom() { return random; }
}
