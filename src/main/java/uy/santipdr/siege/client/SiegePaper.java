package uy.santipdr.siege.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Hoja de expediente: el papel, sus tintas y su filete.
 *
 * Solo Intel se leia sobre papel y las demas fichas parecian otro programa.
 * Todas comparten ahora la misma hoja y la misma opcion «Papel oscuro».
 */
final class SiegePaper {
    private static final int LIGHT = 0xFFE7D8C6;
    private static final int DARK = 0xFF29241D;

    private SiegePaper() { }

    static boolean dark() { return SiegeConfig.darkIntelPaper; }

    static int ink() {
        if (SiegeConfig.highContrast) return dark() ? 0xFFFFFFFF : 0xFF000000;
        return dark() ? 0xFFF1E2CF : 0xFF2B261F;
    }

    static int muted() {
        if (SiegeConfig.highContrast) return dark() ? 0xFFE8DDCB : 0xFF332D25;
        return dark() ? 0xFFBEB3A3 : 0xFF5F5849;
    }

    /** Color liso de la hoja, para volver a escribir sobre algo ya impreso. */
    static int face() { return dark() ? DARK : SiegeConfig.highContrast ? 0xFFFBF5EA : LIGHT; }

    static int rule() { return dark() ? 0xFF625C54 : 0xFFB0A38E; }

    /**
     * Tinta equivalente a un color pensado para fondo oscuro. Los tonos claros
     * se bajan hasta que se leen sobre papel; con papel oscuro no cambian.
     */
    static int tint(int color) {
        if (color == SiegeTheme.INK || color == 0xFFFFFFFF) return ink();
        if (color == SiegeTheme.MUTED) return muted();
        if (color == SiegeTheme.RULE) return rule();
        if (dark()) return color;
        int r = color >> 16 & 255, green = color >> 8 & 255, b = color & 255;
        int light = Math.max(1, (r * 30 + green * 59 + b * 11) / 100);
        int limit = SiegeConfig.highContrast ? 52 : 74;
        if (light <= limit) return color;
        // El tono se aviva un poco: al oscurecerlo sin mas, los verdes y azules
        // acaban todos en el mismo gris.
        r = Math.max(0, Math.min(255, light + (r - light) * 3 / 2)) * limit / light;
        green = Math.max(0, Math.min(255, light + (green - light) * 3 / 2)) * limit / light;
        b = Math.max(0, Math.min(255, light + (b - light) * 3 / 2)) * limit / light;
        return color & 0xFF000000 | Math.min(255, r) << 16 | Math.min(255, green) << 8 | Math.min(255, b);
    }

    /** Hoja suelta sobre la carpeta: sombra, grano, canto de la seccion y margen. */
    static void sheet(GuiGraphics g, int x, int y, int w, int h, int accent) {
        sheet(g, x, y, w, h, accent, true);
    }

    /** Sin margen de cuaderno cuando los controles llegan hasta el borde de la hoja. */
    static void sheet(GuiGraphics g, int x, int y, int w, int h, int accent, boolean ruledMargin) {
        if (w < 6 || h < 6) return;
        g.fill(x + 2, y + 2, x + w + 2, y + h + 2, 0x66000000);
        g.fill(x, y, x + w, y + h, face());
        SiegeTheme.paper(g, x, y, w, h, dark());
        int edge = dark() ? 0xFF4F483E : 0xFFBFAF99;
        g.fill(x, y + 2, x + 1, y + h, edge);
        g.fill(x + w - 1, y + 2, x + w, y + h, edge);
        g.fill(x, y + h - 1, x + w, y + h, edge);
        g.fill(x, y, x + w, y + 2, accent);
        // El canto de la seccion se desvanece hacia el papel en dos filas: la hoja
        // deja de verse plana sin dibujar un bisel.
        int rgb = accent & 0xFFFFFF;
        g.fill(x, y + 2, x + w, y + 3, rgb | (dark() ? 0x3A000000 : 0x2E000000));
        g.fill(x, y + 3, x + w, y + 4, rgb | (dark() ? 0x16000000 : 0x14000000));
        // Margen de cuaderno, siempre por fuera de la columna de texto.
        if (ruledMargin && w >= 180 && h >= 60) g.fill(x + 6, y + 6, x + 7, y + h - 5, dark() ? 0x55A0564B : 0x559E3B31);
    }

    /** Renglones de registro bajo el texto. */
    static void ruled(GuiGraphics g, int x, int top, int width, int bottom, int step) {
        if (step < 6 || SiegeConfig.highContrast) return;
        int color = dark() ? 0x14F1E2CF : 0x1A5A4630;
        for (int y = top + step - 2; y < bottom; y += step) g.fill(x, y, x + width, y + 1, color);
    }

    /** Titulo de una ficha con su referencia y el filete que abre el texto. Ocupa 32 px. */
    static void title(GuiGraphics g, int x, int y, int width, String title, String reference, int accent) {
        var font = Minecraft.getInstance().font;
        if (font.width(title) * 3 / 2 <= width) {
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().scale(1.5F, 1.5F, 1.0F);
            g.drawString(font, title, 0, 0, ink(), false);
            g.pose().popPose();
        } else {
            g.drawString(font, SiegeTextFit.cut(title, width), x, y + 3, ink(), false);
        }
        g.drawString(font, SiegeTextFit.records(reference, width), x, y + 16, tint(accent), false);
        g.fill(x, y + 28, x + width, y + 29, rule());
        g.fill(x, y + 28, x + Math.min(34, width), y + 30, tint(accent));
    }

    /**
     * Encabezado de apartado dentro de un documento.
     *
     * Los cuerpos del manual ya traían sus epígrafes en mayúsculas, pero se
     * dibujaban como un renglón más: mismo tamaño, mismo aire. Aquí el epígrafe
     * tiene marca al margen, filete hasta el canto y un renglón de aire antes y
     * después, así que se lee como lo que es.
     */
    static void subhead(GuiGraphics g, int x, int y, int width, String text, int accent) {
        if (width < 24 || text == null || text.isBlank()) return;
        var font = Minecraft.getInstance().font;
        int tone = tint(accent);
        String label = SiegeTextFit.cutPlain(text.trim(), Math.max(12, width - 12));
        g.fill(x, y + 2, x + 2, y + 10, tone);
        g.drawString(font, label, x + 7, y + 2, tone, false);
        int ruleX = x + 9 + font.width(label);
        if (ruleX < x + width) g.fill(ruleX, y + 6, x + width, y + 7, rule());
    }

    /** Renglón de procedencia: la fuente del registro, en voz baja y al pie. */
    static void provenance(GuiGraphics g, int x, int y, int width, String text, int accent) {
        if (width < 30 || text == null || text.isBlank()) return;
        var font = Minecraft.getInstance().font;
        g.fill(x, y - 3, x + width, y - 2, rule());
        g.fill(x, y - 3, x + Math.min(26, width), y - 2, tint(accent));
        g.drawString(font, SiegeTextFit.cutPlain(text, width), x, y, muted(), false);
    }

    /** Sello al pie de la hoja: abre el expediente completo. */
    static void stamp(GuiGraphics g, int x, int y, int width, int height, String text, int accent, boolean hot) {
        var font = Minecraft.getInstance().font;
        int color = tint(accent);
        if (hot) g.fill(x, y, x + width, y + height, color);
        SiegeTheme.frame(g, x, y, width, height, color);
        String value = SiegeTextFit.cut(text, width - 12);
        int face = !hot ? color : dark() ? 0xFF1B1814 : 0xFFF7EEDF;
        g.drawString(font, value, x + (width - font.width(value)) / 2, y + (height - 8) / 2, face, false);
    }
}
