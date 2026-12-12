package net.minecraft.client.gui;
import java.util.ArrayList;
import java.util.List;
/** Records fills so UI contract tests can assert bounds without a GPU. */
public class GuiGraphics {
    public record Fill(int x, int y, int right, int bottom, int color) { }
    public final List<Fill> fills = new ArrayList<>();
    public void fill(int x, int y, int right, int bottom, int color) {
        if (right < x || bottom < y) throw new AssertionError("Inverted fill");
        fills.add(new Fill(x, y, right, bottom, color));
    }
    public void blit(net.minecraft.resources.ResourceLocation texture, int x, int y, int width, int height,
                     float u, float v, int uw, int uh, int tw, int th) { }
    public void drawString(net.minecraft.client.gui.Font font, String text, int x, int y, int color, boolean shadow) { }
    public void drawString(net.minecraft.client.gui.Font font, String text, int x, int y, int color) { }
    public void enableScissor(int x1, int y1, int x2, int y2) { }
    public void disableScissor() { }
    public PoseStack pose() { return new PoseStack(); }
    public static final class PoseStack {
        public void pushPose() { }
        public void popPose() { }
        public void translate(float x, float y, float z) { }
        public void scale(float x, float y, float z) { }
    }
}
