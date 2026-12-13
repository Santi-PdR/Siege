package uy.santipdr.siege.client;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import uy.santipdr.siege.SiegeMod;

/**
 * Final navigation cleanup.
 *
 * Historically this listener deleted buttons that older hooks insisted on adding
 * back (an Archive/Armory shortcut inside Intel that only relabelled itself, and a
 * Diagnostics duplicate inside Settings). Since 5.63 the home menu, Settings and
 * Intel all own their destinations, so nothing needs to be deleted. The class is
 * kept as the single guarded chokepoint: if a retired shortcut ever returns, it is
 * removed here, and the toolbar buttons that replaced it are never touched.
 */
@Mod.EventBusSubscriber(modid = SiegeMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SiegeNavigationCleanupEvents {
    private SiegeNavigationCleanupEvents() { }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void initialized(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof IntelScreenV3) {
            // Intel keeps exactly one reference shortcut: the toolbar ARCHIVO button
            // is replaced by the reader-mode and inspect controls, never by a clone.
            removeByLabel(event, "GUÍA", "GUIDE");
        }
    }

    private static void removeByLabel(ScreenEvent.Init.Post event, String... labels) {
        for (var listener : List.copyOf(event.getListenersList())) {
            if (!(listener instanceof AbstractWidget widget)) continue;
            String text = normalize(widget.getMessage().getString());
            for (String label : labels) {
                if (text.equals(normalize(label))) {
                    event.removeListener(listener);
                    break;
                }
            }
        }
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }
}
