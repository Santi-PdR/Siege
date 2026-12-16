package uy.santipdr.siege.client;

import net.minecraft.client.gui.GuiGraphics;

/** Small code-drawn surfaces; no new textures, shaders or gameplay hooks. */
public final class SiegeTheme {
    public static final int RED = 0xFFE54852;
    public static final int GOLD = 0xFFD6AE65;
    public static final int CYAN = 0xFF68C6D8;
    public static final int BLUE = 0xFF789BFF;
    public static final int ORANGE = 0xFFE89B59;
    public static final int GREEN = 0xFF72C98B;
    public static final int INK = 0xFFF0EDEA;
    public static final int MUTED = 0xFFA4A3A1;
    public static final int SURFACE = 0xF00D1317;
    public static final int FOCUS = 0xFFF2D36F;
    private SiegeTheme() { }

    public static void frame(GuiGraphics g, int x, int y, int w, int h, int color) {
        if (w < 2 || h < 2) return;
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    public static void panel(GuiGraphics g, int x, int y, int w, int h, int accent) {
        if (w < 6 || h < 6) return;
        g.fill(x, y, x + w, y + h, SURFACE);
        frame(g, x, y, w, h, 0xFF35434A);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFF53636A);
        g.fill(x + 2, y + 2, x + w - 2, y + 3, 0x183F555D);
        g.fill(x + 1, y + h - 3, x + w - 1, y + h - 2, 0x28000000);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0xFF080D10);
        g.fill(x + 1, y + 3, x + 2, y + h - 3, 0x204F6972);
        g.fill(x + w - 2, y + 3, x + w - 1, y + h - 3, 0x26000000);
        int rail = Math.min(w - 1, Math.min(24, Math.max(8, w / 12)));
        g.fill(x + 1, y + 1, x + rail, y + 3, accent);
        g.fill(x + w - Math.min(10, w / 4), y + h - 3, x + w - 1, y + h - 2, 0xFF53636A);
        // Small registration ticks signal a technical surface without adding a
        // texture, noisy grid or per-pixel work to every frame.
        if (w >= 72 && h >= 28) {
            g.fill(x + w - 15, y + 1, x + w - 14, y + 4, accent);
            g.fill(x + w - 11, y + 1, x + w - 10, y + 3, 0xFF53636A);
            g.fill(x + 1, y + h - 7, x + 4, y + h - 6, 0xFF53636A);
        }
    }

    public static void focusCorners(GuiGraphics g, int x, int y, int w, int h, int color) {
        if (w < 4 || h < 4) return;
        int arm = Math.min(6, Math.max(3, Math.min(w, h) / 3));
        g.fill(x, y, x + arm, y + 1, color);
        g.fill(x, y, x + 1, y + arm, color);
        g.fill(x + w - arm, y, x + w, y + 1, color);
        g.fill(x + w - 1, y, x + w, y + arm, color);
        g.fill(x, y + h - 1, x + arm, y + h, color);
        g.fill(x, y + h - arm, x + 1, y + h, color);
        g.fill(x + w - arm, y + h - 1, x + w, y + h, color);
        g.fill(x + w - 1, y + h - arm, x + w, y + h, color);
    }

    public static void divider(GuiGraphics g, int x, int y, int w, int accent) {
        if (w <= 0) return;
        g.fill(x, y, x + w, y + 1, 0xFF2A2D30);
        g.fill(x, y, x + Math.min(56, w), y + 2, accent);
    }

    public static void paper(GuiGraphics g, int x, int y, int w, int h, boolean dark) {
        if (w < 40 || h < 40) return;
        int grain = dark ? 0x224B4843 : 0x224C4130;
        for (int offset = 11; offset < h - 8; offset += 13) {
            g.fill(x + 2, y + offset, x + 4, y + offset + 1, grain);
            g.fill(x + w - 4, y + offset + 4, x + w - 2, y + offset + 5, grain);
        }
        g.fill(x + 3, y + 3, x + w - 3, y + 4, dark ? 0x334E4E48 : 0x44FFFFFF);
        if (w >= 260) {
            for (int staple : new int[] {x + w / 2 - 16, x + w / 2 + 10}) {
                g.fill(staple, y + 2, staple + 6, y + 4, 0x88585651);
                g.fill(staple + 1, y + 2, staple + 5, y + 3, 0x99C8C5BB);
            }
        }
    }

    /** 9x9 pictograms, rendered as exact pixels at every GUI scale. */
    public static void icon(GuiGraphics g, int x, int y, String kind, int color) {
        switch (kind) {
            case "connect" -> {
                frame(g, x, y + 1, 9, 6, color);
                g.fill(x + 4, y + 7, x + 5, y + 9, color);
                g.fill(x + 2, y + 8, x + 7, y + 9, color);
            }
            case "intel" -> {
                frame(g, x + 1, y, 7, 9, color);
                g.fill(x + 3, y + 2, x + 6, y + 3, color);
                g.fill(x + 3, y + 5, x + 6, y + 6, color);
            }
            case "settings" -> {
                for (int i = 1; i <= 7; i += 3) g.fill(x, y + i, x + 9, y + i + 1, color);
                g.fill(x + 2, y, x + 3, y + 3, color);
                g.fill(x + 6, y + 3, x + 7, y + 6, color);
                g.fill(x + 3, y + 6, x + 4, y + 9, color);
            }
            case "music" -> {
                g.fill(x + 3, y, x + 4, y + 7, color);
                g.fill(x + 3, y, x + 8, y + 1, color);
                g.fill(x + 7, y, x + 8, y + 7, color);
                g.fill(x + 1, y + 6, x + 4, y + 8, color);
                g.fill(x + 5, y + 6, x + 8, y + 8, color);
            }
            case "mouse" -> {
                frame(g, x + 2, y, 5, 9, color);
                g.fill(x + 4, y + 1, x + 5, y + 4, color);
                g.fill(x + 2, y + 4, x + 7, y + 5, color);
            }
            case "pin" -> {
                frame(g, x + 2, y, 5, 4, color);
                g.fill(x + 1, y + 4, x + 8, y + 5, color);
                g.fill(x + 4, y + 5, x + 5, y + 9, color);
            }
            case "check" -> { g.fill(x + 1, y + 4, x + 3, y + 6, color); g.fill(x + 3, y + 6, x + 5, y + 8, color); g.fill(x + 5, y + 4, x + 7, y + 6, color); g.fill(x + 7, y + 2, x + 9, y + 4, color); }
            case "play" -> { for (int i = 0; i < 4; i++) g.fill(x + 2 + i, y + 1 + i, x + 3 + i, y + 8 - i, color); }
            case "pause" -> { g.fill(x + 1, y + 1, x + 3, y + 8, color); g.fill(x + 6, y + 1, x + 8, y + 8, color); }
            case "eye" -> { frame(g, x, y + 2, 9, 5, color); g.fill(x + 4, y + 3, x + 5, y + 6, color); }
            case "image" -> { frame(g, x, y, 9, 9, color); g.fill(x + 2, y + 2, x + 4, y + 4, color); g.fill(x + 4, y + 5, x + 7, y + 7, color); }
            case "shield" -> { frame(g, x + 1, y, 7, 6, color); g.fill(x + 2, y + 6, x + 7, y + 7, color); g.fill(x + 3, y + 7, x + 6, y + 8, color); g.fill(x + 4, y + 8, x + 5, y + 9, color); }
            case "overview" -> { frame(g, x, y, 4, 4, color); frame(g, x + 5, y, 4, 4, color); frame(g, x, y + 5, 4, 4, color); frame(g, x + 5, y + 5, 4, 4, color); }
            case "lock" -> { frame(g, x + 2, y, 5, 5, color); frame(g, x + 1, y + 4, 7, 5, color); g.fill(x + 4, y + 6, x + 5, y + 8, color); }
            case "search" -> { frame(g, x, y, 6, 6, color); g.fill(x + 5, y + 5, x + 7, y + 7, color); g.fill(x + 7, y + 7, x + 9, y + 9, color); }
            case "back" -> {
                g.fill(x + 1, y + 4, x + 8, y + 5, color);
                g.fill(x + 1, y + 4, x + 4, y + 5, color);
                g.fill(x + 2, y + 2, x + 3, y + 7, color);
                g.fill(x + 3, y + 1, x + 4, y + 3, color);
                g.fill(x + 3, y + 6, x + 4, y + 8, color);
            }
            case "globe" -> {
                g.fill(x + 3, y, x + 6, y + 1, color);
                g.fill(x + 1, y + 1, x + 8, y + 2, color);
                g.fill(x, y + 3, x + 1, y + 6, color);
                g.fill(x + 8, y + 3, x + 9, y + 6, color);
                g.fill(x + 1, y + 7, x + 8, y + 8, color);
                g.fill(x + 3, y + 8, x + 6, y + 9, color);
                g.fill(x + 4, y + 1, x + 5, y + 8, color);
                g.fill(x + 1, y + 4, x + 8, y + 5, color);
            }
            case "copy" -> {
                frame(g, x + 3, y, 6, 6, color);
                frame(g, x, y + 3, 6, 6, color);
            }
            case "keyboard" -> {
                frame(g, x, y + 1, 9, 7, color);
                for (int xx : new int[] {2, 4, 6}) g.fill(x + xx, y + 3, x + xx + 1, y + 4, color);
                g.fill(x + 2, y + 5, x + 7, y + 6, color);
            }
            case "package" -> {
                frame(g, x, y + 1, 9, 7, color);
                g.fill(x + 1, y + 3, x + 8, y + 4, color);
                g.fill(x + 4, y + 1, x + 5, y + 8, color);
            }
            case "chat" -> {
                frame(g, x, y, 9, 7, color);
                g.fill(x + 2, y + 7, x + 4, y + 8, color);
                g.fill(x + 1, y + 8, x + 3, y + 9, color);
                g.fill(x + 2, y + 2, x + 7, y + 3, color);
                g.fill(x + 2, y + 4, x + 6, y + 5, color);
            }
            case "user" -> {
                frame(g, x + 3, y, 3, 3, color);
                g.fill(x + 2, y + 4, x + 7, y + 5, color);
                g.fill(x + 1, y + 5, x + 8, y + 8, color);
                g.fill(x, y + 8, x + 9, y + 9, color);
            }
            case "world" -> {
                frame(g, x, y, 9, 9, color);
                g.fill(x + 1, y + 6, x + 8, y + 8, color);
                g.fill(x + 2, y + 5, x + 4, y + 6, color);
                g.fill(x + 4, y + 4, x + 6, y + 6, color);
                g.fill(x + 6, y + 3, x + 8, y + 6, color);
            }
            case "warning" -> {
                g.fill(x + 4, y, x + 5, y + 2, color);
                g.fill(x + 3, y + 2, x + 6, y + 4, color);
                g.fill(x + 2, y + 4, x + 7, y + 6, color);
                g.fill(x + 1, y + 6, x + 8, y + 8, color);
                g.fill(x, y + 8, x + 9, y + 9, color);
                g.fill(x + 4, y + 4, x + 5, y + 7, 0xFF18181A);
            }
            default -> { }
        }
    }
}
