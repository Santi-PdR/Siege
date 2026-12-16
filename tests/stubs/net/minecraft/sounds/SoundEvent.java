package net.minecraft.sounds;
import net.minecraft.resources.ResourceLocation;
public class SoundEvent {
    private final ResourceLocation location;
    protected SoundEvent(ResourceLocation location) { this.location = location; }
    public static SoundEvent createVariableRangeEvent(ResourceLocation location) { return new SoundEvent(location); }
    public ResourceLocation getLocation() { return location; }
}
