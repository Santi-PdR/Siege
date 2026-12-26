package uy.santipdr.siege.client;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Minimal screen double for compiling the screen-independent hotkey engine. */
public final class SiegeCopyPasteScreen extends Screen {
    public SiegeCopyPasteScreen(Screen parent) {
        super(Component.empty());
    }
}
