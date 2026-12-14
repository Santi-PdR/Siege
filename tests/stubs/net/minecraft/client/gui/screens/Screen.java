package net.minecraft.client.gui.screens;
import net.minecraft.network.chat.Component;
public abstract class Screen {
    public int width = 854, height = 480;
    protected final Component title;
    private boolean paused;
    protected Screen(Component title) { this.title = title; }
    public Component getTitle() { return title; }
    public void onClose() { }
    public boolean isPauseScreen() { return true; }
    public void removed() { }
    public static boolean hasControlDown() { return false; }
    public static boolean hasShiftDown() { return false; }
    public boolean mouseClicked(double x, double y, int button) { return false; }
    public boolean mouseScrolled(double x, double y, double delta) { return false; }
    public boolean mouseReleased(double x, double y, int button) { return false; }
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) { return false; }
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) { return false; }
    public boolean charTyped(char character, int modifiers) { return false; }
    public void render(net.minecraft.client.gui.GuiGraphics graphics, int mouseX, int mouseY, float partialTick) { }
    public void init() { }
    public void tick() { }
    public void renderBackground(net.minecraft.client.gui.GuiGraphics graphics) { }
    public net.minecraft.client.gui.components.events.GuiEventListener getFocused() { return null; }
    public void setFocused(net.minecraft.client.gui.components.events.GuiEventListener listener) { }
    public java.util.List<net.minecraft.client.gui.components.events.GuiEventListener> children() { return java.util.List.of(); }
    public net.minecraft.client.Minecraft getMinecraft() { return net.minecraft.client.Minecraft.getInstance(); }
    public net.minecraft.client.gui.Font getFont() { return net.minecraft.client.Minecraft.getInstance().font; }
    protected <T extends net.minecraft.client.gui.components.events.GuiEventListener> T addRenderableWidget(T widget) { return widget; }
}
