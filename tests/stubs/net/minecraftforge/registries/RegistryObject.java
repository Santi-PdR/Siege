package net.minecraftforge.registries;
import net.minecraft.resources.ResourceLocation;
import java.util.function.Supplier;
public final class RegistryObject<T> implements Supplier<T> {
    private final ResourceLocation id;
    private final Supplier<T> supplier;
    private RegistryObject(ResourceLocation id, Supplier<T> supplier) { this.id = id; this.supplier = supplier; }
    public static <T> RegistryObject<T> create(ResourceLocation id, Supplier<T> supplier) {
        return new RegistryObject<>(id, supplier);
    }
    @Override public T get() { return supplier.get(); }
    public ResourceLocation getId() { return id; }
    public boolean isPresent() { return supplier != null; }
}
