package net.minecraft.client.gui.components;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
public class Button extends AbstractWidget {
    public interface OnPress { void onPress(Button button); }
    public interface CreateNarration { Component get(); }
    public static final CreateNarration DEFAULT_NARRATION = () -> Component.empty();
    private final OnPress onPress;
    protected Button(int x, int y, int width, int height, Component message, OnPress onPress, CreateNarration narration) {
        super(x, y, width, height, message);
        this.onPress = onPress;
    }
    public static Button.Builder builder(Component message, OnPress onPress) { return new Button.Builder(); }
    public void onPress() { if (onPress != null) onPress.onPress(this); }
    public void playDownSound(net.minecraft.client.sounds.SoundManager soundManager) { }
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) { }
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!visible) return;
        renderWidget(g, mouseX, mouseY, partialTick);
    }
    public static class Builder {
        public Builder pos(int x, int y) { return this; }
        public Builder width(int width) { return this; }
        public Builder size(int width, int height) { return this; }
        public Builder bounds(int x, int y, int width, int height) { return this; }
        public Builder tooltip(Object tooltip) { return this; }
        public Button build() { return null; }
    }
}
