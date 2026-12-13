package net.minecraftforge.registries;
import net.minecraft.resources.ResourceLocation;
import java.util.function.Supplier;
public final class DeferredRegister<T> {
    private DeferredRegister() { }
    public static <T> DeferredRegister<T> create(Object registry, String modId) { return new DeferredRegister<>(); }
    public <I extends T> RegistryObject<I> register(String name, Supplier<I> supplier) {
        return RegistryObject.create(new ResourceLocation("siege", name), supplier);
    }
    public void register(Object bus) { }
}
