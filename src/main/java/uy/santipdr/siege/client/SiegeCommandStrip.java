package uy.santipdr.siege.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/** Legacy status-strip entry point retained without drawing screen-edge metrics. */
public final class SiegeCommandStrip {
    private SiegeCommandStrip() { }

    public static void render(Screen screen, GuiGraphics graphics) { }

    /** Shared live state for the diagnostic report; it is not rendered as a footer. */
    public static SiegeStatusLine.Fields fields() {
        boolean muted = !SiegeConfig.music || SiegeConfig.musicVolume <= 0;
        boolean audible = !muted && !SiegeMenuAudio.silenced();
        int texts;
        try { texts = SiegeCopyPaste.library().countWithText(); }
        catch (RuntimeException error) { texts = 0; }
        return new SiegeStatusLine.Fields(
                SiegeFaults.size(), audible, SiegeConfig.musicVolume, SiegeMenuAudio.silenced(),
                SiegeMenuAudio.silenceRemainingSeconds(), muted, SiegeConfig.reducedMotion,
                SiegeConfig.highContrast, IntelCatalog.total() > 0, texts);
    }
}
