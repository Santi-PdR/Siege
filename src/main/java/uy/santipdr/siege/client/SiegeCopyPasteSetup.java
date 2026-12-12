package uy.santipdr.siege.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Enchufa CopyPasteMod cuando arranca el cliente.
 *
 * Va en una clase aparte y no en el constructor del mod porque esto es código
 * de cliente: el entrypoint es común a cliente y servidor y no debe nombrar
 * pantallas. Esta clase sí puede, y es lo único que se registra en el bus MOD
 * del lado del cliente.
 */
@Mod.EventBusSubscriber(modid = SiegeCopyPasteLibrary.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class SiegeCopyPasteSetup {
    private SiegeCopyPasteSetup() { }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        SiegeClientWiring.install();
    }
}
