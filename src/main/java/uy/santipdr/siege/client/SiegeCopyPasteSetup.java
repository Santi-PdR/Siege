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

import com.mojang.blaze3d.audio.Library;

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
    private SiegeCopyPasteSetup() { }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        SiegeCopyPasteKeys.register(event);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        attachAudioLibrary();
    }

    /**
     * La música del jugador se reproduce por un canal del mismo dispositivo que
     * ya abrió el juego. Ese {@code Library} es privado del motor de sonido, así
     * que se toma una sola vez con reflexión; si falla (versión distinta), el
     * motor sigue andando y las canciones propias se informan como no
     * disponibles en lugar de romper el arranque.
     */
    private static void attachAudioLibrary() {
        try {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft == null) return;
            SoundManager manager = minecraft.getSoundManager();
            if (manager == null) return;
            SoundEngine engine = ObfuscationReflectionHelper.getPrivateValue(
                    SoundManager.class, manager, "soundEngine");
            if (engine == null) return;
            Library library = ObfuscationReflectionHelper.getPrivateValue(
                    SoundEngine.class, engine, "library");
            if (library == null) return;
            SiegePcmSink.attach(library);
        } catch (RuntimeException error) {
            org.slf4j.LoggerFactory.getLogger("siege-audio")
                    .warn("SIEGE no pudo enganchar el dispositivo de audio: {}", error.toString());
        }
    }
}
