package net.minecraftforge.fml.event.lifecycle;

/** Doble de compilación del evento de arranque del cliente (ruta real de Forge). */
public class FMLClientSetupEvent {
    public static FMLClientSetupEvent getInstance() { return new FMLClientSetupEvent(); }
}
