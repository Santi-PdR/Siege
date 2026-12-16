package net.minecraft.client.gui.components;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
public abstract class AbstractWidget implements GuiEventListener {
    private int x, y, width, height;
    public boolean visible = true, active = true;
    private Component message;
    private boolean hovered;
    protected AbstractWidget(int x, int y, int width, int height, Component message) {
        this.x = x; this.y = y; this.width = width; this.height = height; this.message = message;
    }
    public int getX() { return x; }
    public int getY() { return y; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public void setX(int value) { x = value; }
    public void setY(int value) { y = value; }
    public void setWidth(int value) { width = value; }
    public void setHeight(int value) { height = value; }
    public Component getMessage() { return message; }
    public void setMessage(Component value) { message = value; }
    public boolean isHovered() { return hovered; }
    public void setHovered(boolean value) { hovered = value; }
    public boolean isFocused() { return false; }
    public boolean isMouseOver(double mx, double my) {
        return mx >= x && mx < x + width && my >= y && my < y + height;
    }
    public void setTooltip(Tooltip tooltip) { }
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) { }
}
