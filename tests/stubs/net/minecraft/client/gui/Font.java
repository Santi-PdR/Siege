package net.minecraft.client.gui;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import java.util.ArrayList;
import java.util.List;
/** Deterministic 6px-per-character metrics so layout math is reproducible. */
public class Font {
    public int lineHeight = 9;
    public int width(String text) { return text == null ? 0 : text.length() * 6; }
    public String plainSubstrByWidth(String text, int width) {
        if (text == null) return "";
        int max = Math.max(0, width / 6);
        return text.length() <= max ? text : text.substring(0, max);
    }
    public void drawShadow(net.minecraft.client.gui.GuiGraphics g, String text, int x, int y, int color) { }
    public int draw(net.minecraft.client.gui.GuiGraphics g, String text, int x, int y, int color) { return width(text); }
    public List<FormattedCharSequence> split(Component component, int width) {
        List<FormattedCharSequence> out = new ArrayList<>();
        String text = component.getString();
        int max = Math.max(1, width / 6);
        for (int i = 0; i < text.length(); i += max) out.add(new FormattedCharSequence(text.substring(i, Math.min(text.length(), i + max))));
        if (out.isEmpty()) out.add(new FormattedCharSequence(""));
        return out;
    }
}
