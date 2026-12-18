package uy.santipdr.siege.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

/** User-rebindable keyboard access to the player's CopyPasteMod snippets. */
public final class SiegeCopyPasteKeys {
    private static final String CATEGORY = "key.categories.siege";
    private static boolean discardPendingOpenClick;
    private static final KeyMapping OPEN = new KeyMapping(
            "key.siege.copypaste.open", KeyConflictContext.UNIVERSAL,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_ALT, CATEGORY);
    private SiegeCopyPasteKeys() { }

    public static KeyMapping openKey() { return OPEN; }
    public static int openKeyBinding() { return OPEN.getKey().getValue(); }

    /** Drain the click used to capture a new key instead of opening the screen. */
    public static boolean consumeOpenClick() {
        boolean clicked = OPEN.consumeClick();
        if (discardPendingOpenClick) {
            discardPendingOpenClick = false;
            return false;
        }
        return clicked;
    }

    /** Persist a user change made from Minecraft's native Controls screen. */
    public static void syncConfiguredBinding() {
        int value = openKeyBinding();
        if (value < 0 || value > GLFW.GLFW_KEY_LAST || value == GLFW.GLFW_KEY_UNKNOWN
                || value == SiegeConfig.copyPasteOpenKey) return;
        SiegeConfig.copyPasteOpenKey = value;
        SiegeConfig.save();
    }

    public static void register(RegisterKeyMappingsEvent event) {
        OPEN.setKey(InputConstants.Type.KEYSYM.getOrCreate(SiegeConfig.copyPasteOpenKey));
        event.register(OPEN);
        KeyMapping.resetMapping();
    }

    public static boolean applyOpenKey(int keyCode) {
        if (keyCode < 0 || keyCode > GLFW.GLFW_KEY_LAST || keyCode == GLFW.GLFW_KEY_UNKNOWN) return false;
        SiegeConfig.copyPasteOpenKey = keyCode;
        discardPendingOpenClick = true;
        OPEN.setKey(InputConstants.Type.KEYSYM.getOrCreate(keyCode));
        KeyMapping.resetMapping();
        SiegeConfig.save();
        return true;
    }
}
