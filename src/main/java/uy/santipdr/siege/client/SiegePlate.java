package uy.santipdr.siege.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Copias montadas sobre el escritorio.
 *
 * Varias secciones guardan material gráfico original —las escenas del menú y los
 * retratos de Intel— y hasta ahora solo la portada y las fichas lo aprovechaban.
 * Esta pieza monta una imagen como una copia de archivo: cartón oscuro, sombra,
 * filete fino, esquinas marcadas y pie con el nombre y la procedencia. No recorta
 * el original: lo contiene, así que ninguna escena pierde encuadre al montarse.
 */
final class SiegePlate {
    private SiegePlate() { }

    /** Copia de una escena del catálogo, con pie y procedencia. */
    static void scene(GuiGraphics g, int x, int y, int w, int h, int scene, String caption, int accent) {
        if (w < 24 || h < 20) return;
        int band = h >= 54 ? 11 : 0;
        int margin = 3;
        int innerW = w - margin * 2;
        int innerH = h - margin * 2 - band;
        if (innerW < 8 || innerH < 6) return;
        mount(g, x, y, w, h, innerW, innerH, band, caption,
                SiegeBackgrounds.sourceTag(scene, SiegeUiText.spanish()), accent);
        SiegeBackgrounds.renderContainedRegion(g, x + margin, y + margin, innerW, innerH, scene, 1.0F);
        wash(g, x + margin, y + margin, innerW, innerH);
        frame(g, x + margin, y + margin, innerW, innerH, accent);
    }

    /** Copia de un retrato de Intel (640×360), con el mismo montaje. */
    static void portrait(GuiGraphics g, int x, int y, int w, int h, ResourceLocation texture, String caption, int accent) {
        picture(g, x, y, w, h, texture, 640, 360, caption, null, accent);
    }

    /** Copia de una imagen del mod, con su tamaño real y la procedencia en el pie. */
    static void picture(GuiGraphics g, int x, int y, int w, int h, ResourceLocation texture,
                        int sourceW, int sourceH, String caption, String source, int accent) {
        if (w < 24 || h < 20 || texture == null) return;
        int band = h >= 54 ? 11 : 0;
        int margin = 3;
        int innerW = w - margin * 2;
        int innerH = h - margin * 2 - band;
        if (innerW < 8 || innerH < 6) return;
        mount(g, x, y, w, h, innerW, innerH, band, caption, source, accent);
        if (SiegeTextures.drawable(texture)) {
            g.blit(texture, x + margin, y + margin, innerW, innerH, 0, 0, sourceW, sourceH, sourceW, sourceH);
        }
        wash(g, x + margin, y + margin, innerW, innerH);
        frame(g, x + margin, y + margin, innerW, innerH, accent);
    }

    private static void mount(GuiGraphics g, int x, int y, int w, int h, int innerW, int innerH, int band,
                              String caption, String source, int accent) {
        g.fill(x + 2, y + 2, x + w + 2, y + h + 2, 0x66000000);
        g.fill(x, y, x + w, y + h, 0xFF16130F);
        // Esquinas: dos trazos por vértice, como una copia fijada con cinta.
        g.fill(x, y, x + Math.min(7, w), y + 1, accent & 0x66FFFFFF);
        g.fill(x, y, x + 1, y + Math.min(7, h), accent & 0x66FFFFFF);
        g.fill(x + w - Math.min(7, w), y + h - 1, x + w, y + h, accent & 0x66FFFFFF);
        g.fill(x + w - 1, y + h - Math.min(7, h), x + w, y + h, accent & 0x66FFFFFF);
        if (band <= 0) return;
        int bandY = y + h - band;
        g.fill(x + 1, bandY, x + w - 1, y + h - 1, 0xFF0E0C09);
        var font = net.minecraft.client.Minecraft.getInstance().font;
        String text = SiegeTextFit.cutPlain(caption == null ? "" : caption, Math.max(10, w - 12));
        g.drawString(font, text, x + 4, bandY + 2, 0xFFE3D8C4, false);
        if (source == null || source.isBlank()) return;
        int sourceX = x + w - 4 - font.width(source);
        if (sourceX > x + 6 + font.width(text) + 4) g.drawString(font, source, sourceX, bandY + 2, accent, false);
    }

    /**
     * Caída de luz de la copia.
     *
     * Un filo claro arriba y una sombra suave en el pie: la imagen deja de ser un
     * rectángulo pegado y se lee como una copia montada bajo el mismo foco que el
     * resto del escritorio. Es tenue a propósito: no debe tapar la imagen.
     */
    private static void wash(GuiGraphics g, int x, int y, int w, int h) {
        if (w < 6 || h < 8) return;
        g.fillGradient(x, y + h - Math.max(6, h / 4), x + w, y + h, 0x00000000, 0x46000000);
        g.fill(x, y, x + w, y + 1, 0x22FFF3DE);
    }

    /** Filete y marcas de registro del borde de la copia. */
    private static void frame(GuiGraphics g, int x, int y, int w, int h, int accent) {
        int edge = (accent & 0x00FFFFFF) | 0x55000000;
        g.fill(x, y, x + w, y + 1, edge);
        g.fill(x, y + h - 1, x + w, y + h, edge);
        g.fill(x, y, x + 1, y + h, edge);
        g.fill(x + w - 1, y, x + w, y + h, edge);
    }
}
