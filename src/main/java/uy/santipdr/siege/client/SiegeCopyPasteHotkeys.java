package uy.santipdr.siege.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import uy.santipdr.siege.SiegeMod;

/**
 * CopyPasteMod — los atajos, que es el sistema de CopyL en su parte viva.
 *
 * Dos trabajos:
 *
 *  1. En partida, una tecla de ranura manda su mensaje al chat.
 *  2. AltGr (o la tecla elegida en Controles) abre la ficha, tambien en partida,
 *     y desde el propio juego sin abrir nada.
 *
 * POR QUE SE SONDEA EL TECLADO FISICO
 *
 * Un KeyMapping se consulta desde el tick del cliente, y ese tick no mira el
 * teclado mientras hay una pantalla abierta. Ademas, para veinte teclas
 * cambiables no tiene sentido ensuciar Controles. Se lee el estado del teclado
 * con {@link InputConstants} / GLFW, igual que hace CopyL, y se guarda el estado
 * anterior para que mantener la tecla apretada no dispare una tanda de mensajes
 * ni abra la ficha treinta veces por segundo.
 *
 * DONDE NO SE DISPARA
 *
 * Si hay una pantalla abierta y es de texto (chat, buscador, campo de la ficha),
 * las teclas pertenecen a quien escribe. Tampoco se envia desde el inventario ni
 * desde menus: ahi no hay a donde mandar el mensaje, y disparar seria ruido.
 */
@Mod.EventBusSubscriber(modid = SiegeMod.MOD_ID, value = Dist.CLIENT)
public final class SiegeCopyPasteHotkeys {
    private static final SiegeCopyPasteTrigger TRIGGER = new SiegeCopyPasteTrigger();
    private static int antiRepeatSlot = SiegeCopyPasteLibrary.UNBOUND;
    private static long lastSendMs;

    private SiegeCopyPasteHotkeys() { }

    // --------------------------------------------------------------- registro

    @SubscribeEvent
    public static void registerKeys(net.minecraftforge.client.event.RegisterKeyMappingsEvent event) {
        SiegeCopyPasteKeys.register(event);
    }

    // ------------------------------------------------------------------ tick

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getWindow() == null) return;
        pollOpen(minecraft);
        // El interruptor de Ajustes manda: apagado no dispara ninguna ranura.
        if (SiegeConfig.copyPasteEnabled) pollSlots(minecraft);
    }

    private static void pollOpen(Minecraft minecraft) {
        int binding = SiegeCopyPasteKeys.openKeyBinding();
        if (TRIGGER.risingOpen(binding, isDown(minecraft, binding)) && canOpen(minecraft)) {
            open(minecraft);
        }
    }

    /** La ficha se abre en partida o desde el titulo, nunca encima de otra. */
    private static boolean canOpen(Minecraft minecraft) {
        Screen screen = minecraft.screen;
        return screen == null || screen instanceof net.minecraft.client.gui.screens.TitleScreen;
    }

    public static void open(Minecraft minecraft) {
        if (minecraft == null) return;
        SiegeUiSounds.confirm();
        minecraft.setScreen(new SiegeCopyPasteScreen(minecraft.screen));
    }

    private static void pollSlots(Minecraft minecraft) {
        boolean canSend = minecraft.player != null && minecraft.screen == null;
        SiegeCopyPasteLibrary library = SiegeCopyPaste.library();
        for (int slot = 0; slot < SiegeCopyPasteLibrary.SLOT_COUNT; slot++) {
            int binding = library.key(slot);
            boolean rising = TRIGGER.rising(slot, binding, isDown(minecraft, binding));
            if (!rising || !canSend) continue;
            // Una tecla sostiene un solo mensaje por pulsacion: si el jugador
            // cambio la asignacion en esta misma sesion, no se duplica el envio.
            if (antiRepeatSlot == slot && System.currentTimeMillis() - lastSendMs < 120L) continue;
            if (SiegeCopyPaste.send(minecraft, slot)) {
                antiRepeatSlot = slot;
                lastSendMs = System.currentTimeMillis();
                announce(minecraft, slot);
            }
        }
    }

    private static void announce(Minecraft minecraft, int slot) {
        if (minecraft.player == null) return;
        try {
            minecraft.player.displayClientMessage(
                    SiegeCopyPaste.sentLabel(slot, SiegeUiText.spanish()), true);
        } catch (RuntimeException ignored) {
        }
        SiegeUiSounds.click();
    }

    /** Estado fisico de la tecla: teclado o boton lateral del raton. */
    static boolean isDown(Minecraft minecraft, int binding) {
        if (binding == SiegeCopyPasteLibrary.UNBOUND) return false;
        long window = minecraft.getWindow().getWindow();
        if (SiegeCopyPasteLibrary.isKeyboard(binding)) {
            return InputConstants.isKeyDown(window, binding);
        }
        if (SiegeCopyPasteLibrary.isMouse(binding)) {
            return GLFW.glfwGetMouseButton(window, SiegeCopyPasteLibrary.mouseButton(binding)) == GLFW.GLFW_PRESS;
        }
        return false;
    }

    /**
     * La ficha toma la proxima tecla que se apriete. Estar aqui en lugar de en
     * la pantalla permite que la tecla se lea igual aunque el foco este en un
     * campo de texto.
     */
    @SubscribeEvent
    public static void onKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        Screen screen = event.getScreen();
        if (screen instanceof SiegeCopyPasteScreen ficha) {
            if (ficha.captureKey(event.getKeyCode(), event.getModifiers())) event.setCanceled(true);
            return;
        }
        if (screen instanceof SiegeSettingsScreen ajustes) {
            if (ajustes.captureOpenKey(event.getKeyCode(), event.getModifiers())) event.setCanceled(true);
        }
    }

    static void reset() {
        TRIGGER.reset();
        antiRepeatSlot = SiegeCopyPasteLibrary.UNBOUND;
    }

    /** Un cambio de mundo deja el teclado en un estado que ya no vale. */
    @SubscribeEvent
    public static void onLoggingOut(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    /** El chat abierto es texto: la tecla de una ranura no debe enviar nada. */
    public static boolean typing(Screen screen) {
        return screen instanceof ChatScreen || screen instanceof InventoryScreen;
    }
}
