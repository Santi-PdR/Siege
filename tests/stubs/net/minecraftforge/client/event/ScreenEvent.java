package net.minecraftforge.client.event;
import net.minecraft.client.gui.screens.Screen;
public class ScreenEvent {
    private final Screen screen;
    public ScreenEvent(Screen screen) { this.screen = screen; }
    public Screen getScreen() { return screen; }
    public static class KeyPressed extends ScreenEvent {
        private final int keyCode, scanCode, modifiers;
        private boolean canceled;
        public KeyPressed(Screen screen, int keyCode, int scanCode, int modifiers) {
            super(screen); this.keyCode = keyCode; this.scanCode = scanCode; this.modifiers = modifiers;
        }
        public int getKeyCode() { return keyCode; }
        public int getScanCode() { return scanCode; }
        public int getModifiers() { return modifiers; }
        public boolean isCanceled() { return canceled; }
        public void setCanceled(boolean value) { canceled = value; }
        public static class Pre extends KeyPressed {
            public Pre(Screen screen, int keyCode, int scanCode, int modifiers) {
                super(screen, keyCode, scanCode, modifiers);
            }
        }
    }
}
