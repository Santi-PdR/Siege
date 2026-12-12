package net.minecraft.client.sounds;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import java.util.LinkedHashSet;
import java.util.Set;
/** Tracks which instances are "active" so health recovery is testable. */
public class SoundManager {
    private final Set<SoundInstance> playing = new LinkedHashSet<>();
    private int played, stopped;
    public void play(SoundInstance instance) { playing.add(instance); played++; }
    public void stop(SoundInstance instance) { if (playing.remove(instance)) stopped++; }
    public boolean isActive(SoundInstance instance) { return playing.contains(instance); }
    public Set<SoundInstance> playing() { return Set.copyOf(playing); }
    public int playCount() { return played; }
    public int stopCount() { return stopped; }
    public void play(SoundEvent event, float volume) { }
    public void stop() { playing.clear(); }
    public void tick(boolean paused) { }
}
