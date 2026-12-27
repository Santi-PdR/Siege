package uy.santipdr.siege.client;

import net.minecraft.client.gui.GuiGraphics;

/**
 * Superficies dibujadas por codigo: carpeta oscura, tinta marfil y lacre.
 *
 * Todo SIEGE se lee como un mismo archivo en papel. Los acentos son tintas de
 * sello, no luces de pantalla, y cada marca queda dentro de su recuadro.
 */
public final class SiegeTheme {
    public static final int RED = 0xFFD85A4A;
    public static final int GOLD = 0xFFD2AC68;
    public static final int CYAN = 0xFF93B7B0;
    public static final int BLUE = 0xFF93A5C4;
    public static final int ORANGE = 0xFFD9935A;
    public static final int GREEN = 0xFF9DB583;
    public static final int INK = 0xFFF1E9D8;
    public static final int MUTED = 0xFFB9AF9D;
    public static final int SURFACE = 0xF41B1814;
    public static final int FOCUS = 0xFFF0D28A;
    /** Filete de imprenta: separa registros sin competir con el texto. */
    public static final int RULE = 0xFF4A4236;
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
        // El borde superior recibe la luz del escritorio; el inferior, la sombra.
        g.fill(x + 1, y + 1, x + w - 1, y + Math.min(h - 1, 12), 0x0CFFF0D0);
        g.fill(x + 1, y + 1, x + w - 1, y + Math.min(h - 1, 5), 0x0CFFF0D0);
        // Canto interior: la luz entra por arriba a la izquierda y el panel se
        // hunde en su borde inferior derecho. La profundidad queda dentro del
        // rectángulo del panel, así que no invade lo que tiene al lado.
        g.fill(x + w - 2, y + 2, x + w, y + h - 1, 0x24000000);
        g.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, 0x3A000000);
        frame(g, x, y, w, h, 0xFF574D3F);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, 0x40C9B48C);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0xFF0E0C0A);
        // Lengueta de la seccion y escuadras de montaje en las otras esquinas.
        int corner = Math.min(26, Math.min(w, h) / 3);
        g.fill(x, y, x + corner, y + 2, accent);
        int arm = Math.min(5, Math.min(w, h) / 4);
        int mount = 0xFF8C7D64;
        g.fill(x + w - arm, y, x + w, y + 1, mount);
        g.fill(x + w - 1, y, x + w, y + arm, mount);
        g.fill(x, y + h - 1, x + arm, y + h, mount);
        g.fill(x, y + h - arm, x + 1, y + h, mount);
        g.fill(x + w - arm, y + h - 1, x + w, y + h, mount);
        g.fill(x + w - 1, y + h - arm, x + w, y + h, mount);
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
        g.fill(x, y, x + w, y + 1, RULE);
        g.fill(x, y, x + Math.min(34, w), y + 2, accent);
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
                g.fill(x + 4, y + 4, x + 5, y + 7, 0xFF1B1814);
            }
            default -> { }
        }
    }
}
