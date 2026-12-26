package uy.santipdr.siege.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * CopyPasteMod — los atajos, que es el sistema de CopyL en su parte viva.
 *
 * Cada tecla asignada a una ranura envía su texto al chat durante la partida.
 *
 * POR QUE SE SONDEA EL TECLADO FISICO
 *
 * Un KeyMapping se consulta desde el tick del cliente, y ese tick no mira el
 * teclado mientras hay una pantalla abierta. Ademas, para veinte teclas
 * cambiables no tiene sentido ensuciar Controles. Se lee el estado del teclado
 * con {@link InputConstants} / GLFW, igual que hace CopyL, y se guarda el estado
 * anterior para que mantener la tecla apretada no dispare una tanda de mensajes.
 *
 * DONDE NO SE DISPARA
 *
 * Si hay una pantalla abierta y es de texto (chat, buscador, campo de la ficha),
 * las teclas pertenecen a quien escribe. Tampoco se envia desde el inventario ni
 * desde menus: ahi no hay a donde mandar el mensaje, y disparar seria ruido.
 */
@Mod.EventBusSubscriber(modid = SiegeCopyPasteLibrary.MOD_ID, value = Dist.CLIENT)
public final class SiegeCopyPasteHotkeys {
    private static final SiegeCopyPasteTrigger TRIGGER = new SiegeCopyPasteTrigger();
    private static int antiRepeatSlot = SiegeCopyPasteLibrary.UNBOUND;
    private static long lastSendMs;

    private SiegeCopyPasteHotkeys() { }

    // ------------------------------------------------------------------ tick

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getWindow() == null) return;
        SiegeCopyPasteKeys.syncConfiguredBinding();
        if (SiegeCopyPasteKeys.consumeOpenClick() && !SiegeKeyCapture.isCapturing()
                && !textEntryFocused(minecraft.screen)
                && !(minecraft.screen instanceof SiegeCopyPasteScreen)) {
            minecraft.setScreen(new SiegeCopyPasteScreen(minecraft.screen));
        }
        // El interruptor de Ajustes manda: apagado no dispara ninguna ranura.
        if (SiegeConfig.copyPasteEnabled) pollSlots(minecraft);
    }

    private static boolean textEntryFocused(Screen screen) {
        if (screen == null) return false;
        for (var child : screen.children()) {
            if (child instanceof EditBox field && field.isFocused()) return true;
        }
        return false;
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
        } catch (RuntimeException ignored) { SiegeFaults.record("CPS", ignored); }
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
        if (SiegeKeyCapture.dispatch(event.getKeyCode(), event.getModifiers())) event.setCanceled(true);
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

}
