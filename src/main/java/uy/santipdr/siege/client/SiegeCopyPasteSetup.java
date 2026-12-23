package uy.santipdr.siege.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import net.minecraft.client.sounds.ChannelAccess;

/**
 * Enchufa CopyPasteMod y la salida de audio de SIEGE al arrancar el cliente.
 *
 * Va en una clase aparte y no en el constructor del mod porque esto es código
 * de cliente: el entrypoint es común a cliente y servidor y no debe nombrar
 * pantallas ni audio.
 */
@Mod.EventBusSubscriber(modid = SiegeCopyPasteLibrary.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class SiegeCopyPasteSetup {
    private static boolean audioAttached;
    private static boolean audioAttempted;
    private static long lastAttachAttempt;
    private SiegeCopyPasteSetup() { }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        SiegeCopyPasteKeys.register(event);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        // Forge dispatches setup in parallel; query the client on its work queue.
        event.enqueueWork(SiegeCopyPasteSetup::ensureAudioAttached);
    }

    /**
     * La música del jugador se reproduce por un canal del mismo dispositivo que
     * ya abrió el juego. Se obtiene el ChannelAccess del motor por nombres SRG;
     * sus handles participan en pausa, actualización y limpieza de Minecraft.
     * El estado loaded se consulta antes de solicitar cada canal.
     */
    static void ensureAudioAttached() {
        long now = System.nanoTime();
        if (audioAttached || (audioAttempted && now - lastAttachAttempt < 5_000_000_000L)) return;
        audioAttempted = true;
        lastAttachAttempt = now;
        attachAudioLibrary();
    }

    private static void attachAudioLibrary() {
        try {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft == null) return;
            SoundManager manager = minecraft.getSoundManager();
            if (manager == null) return;
            // ObfuscationReflectionHelper requires SRG names, not Mojmap
            // source names; Forge remaps these for the development environment.
            SoundEngine engine = ObfuscationReflectionHelper.getPrivateValue(
                    SoundManager.class, manager, "f_120349_");
            if (engine == null) return;
            ChannelAccess channels = ObfuscationReflectionHelper.getPrivateValue(
                    SoundEngine.class, engine, "f_120224_");
            if (channels == null) return;
            java.lang.reflect.Field loadedField = ObfuscationReflectionHelper.findField(SoundEngine.class, "f_120219_");
            SiegePcmSink.attach(channels, () -> {
                try { return loadedField.getBoolean(engine); }
                catch (IllegalAccessException failure) { throw new IllegalStateException(failure); }
            });
            audioAttached = true;
        } catch (RuntimeException error) {
            org.slf4j.LoggerFactory.getLogger("siege-audio")
                    .warn("SIEGE no pudo enganchar el dispositivo de audio: {}", error.toString());
        }
    }
}
