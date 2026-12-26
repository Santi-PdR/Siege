package uy.santipdr.siege.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Escudo de una raza: la identidad visual del Atlas.
 *
 * El archivo tiene láminas de unidades y capturas del manual, pero ninguna imagen
 * por raza, y repetir el mismo marcador para todas dejaba el índice en una lista de
 * nombres. El escudo se dibuja con los datos que la raza ya declara: el monograma de
 * su nombre, la banda de su rareza y una marca de su forma de progresar. Así dos
 * razas de la misma rareza siguen distinguiéndose de un vistazo, y la rareza es un
 * acento, no la única diferencia.
 */
final class SiegeRaceSeal {
    private SiegeRaceSeal() { }

    /** Escudo completo: cuerpo, banda de rareza, monograma y marca de progresión. */
    static void draw(GuiGraphics g, int x, int y, int size, SiegeRaceAtlasData.Race race,
                     int accent, boolean hot) {
        draw(g, x, y, size, race, accent, hot, 1F);
    }

    /** Con avance de entrada: la banda de la rareza se completa al abrir la lámina. */
    static void draw(GuiGraphics g, int x, int y, int size, SiegeRaceAtlasData.Race race,
                     int accent, boolean hot, float reveal) {
        if (race == null || size < 10) return;
        float shown = Math.max(0F, Math.min(1F, reveal));
        int tone = SiegePaper.tint(accent);
        int body = SiegePaper.dark() ? 0xFF17140F : 0xFF2B241C;
        int edge = hot ? tone : SiegePaper.dark() ? blend(tone, SiegePaper.rule(), 0.55F) : SiegePaper.rule();
        shield(g, x, y, size, size, edge);
        shield(g, x + 1, y + 1, size - 2, size - 2, body);

        // Banda de la rareza en el canto superior: el mismo código que el índice.
        int band = Math.max(1, size / 14);
        int inset = Math.max(2, size / 5);
        int bandW = Math.round((size - inset * 2) * shown);
        if (bandW > 0) g.fill(x + inset, y + 1, x + inset + bandW, y + 1 + band, tone);

        // Monograma: la marca que hace única a la raza dentro de su clase.
        String mark = markOf(race.name());
        var font = Minecraft.getInstance().font;
        float scale = size >= 40 ? 2.0F : size >= 26 ? 1.5F : 1.0F;
        int markW = Math.round(font.width(mark) * scale);
        if (markW <= size - 8) {
            int markY = y + (size - Math.round(8 * scale)) / 2 - (size >= 26 ? 1 : 0);
            g.pose().pushPose();
            g.pose().translate(x + (size - markW) / 2.0F, markY, 0);
            g.pose().scale(scale, scale, 1F);
            g.drawString(font, mark, 0, 0, SiegePaper.ink(), false);
            g.pose().popPose();
        }

        // Marca de progresión: cuatro formas de leer una ruta sin abrir la ficha.
        if (size >= 24) drawSigil(g, x, y, size, race.progression(), tone);
        // Estados del registro: los pasos cambiaron, o la rareza es una incógnita.
        if (race.mayHaveChanged() && size >= 16)
            g.fill(x + size - 5, y + 3, x + size - 3, y + 5, SiegePaper.tint(SiegeTheme.ORANGE));
    }

    /**
     * Marca de la raza: iniciales de sus palabras o, si el nombre es una sola,
     * sus dos primeras letras. «Human» y «Hacker» no pueden compartir la «H».
     */
    static String markOf(String name) {
        String value = name == null ? "" : name.trim();
        if (value.isEmpty()) return "?";
        String[] words = value.split("[^\\p{L}\\p{N}]+");
        StringBuilder out = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty() || out.length() == 2) continue;
            out.append(Character.toUpperCase(word.charAt(0)));
        }
        if (out.length() >= 2) return out.substring(0, 2);
        String letters = value.replaceAll("[^\\p{L}\\p{N}]", "");
        if (letters.length() >= 2) return letters.substring(0, 2).toUpperCase(java.util.Locale.ROOT);
        return out.length() == 0 ? "?" : out.toString();
    }

    /** Escudo macizo por filas: el ancho se cierra en la punta inferior. */
    private static void shield(GuiGraphics g, int x, int y, int w, int h, int color) {
        int cut = Math.max(2, h / 4);
        for (int row = 0; row < h; row++) {
            int inset = 0;
            if (row >= h - cut) {
                inset = (row - (h - cut) + 1) * (w / 2) / cut;
                inset = Math.min(w / 2 - 1, inset);
            }
            if (inset * 2 >= w) continue;
            g.fill(x + inset, y + row, x + w - inset, y + row + 1, color);
        }
    }

    /** Forma de la ruta, al pie del escudo. */
    private static void drawSigil(GuiGraphics g, int x, int y, int size,
                                  SiegeRaceAtlasData.Progression progression, int tone) {
        int base = y + size - Math.max(5, size / 5);
        int cx = x + size / 2;
        int ink = blend(tone, SiegePaper.muted(), 0.35F);
        switch (progression) {
            case VERSIONED -> {
                for (int i = 0; i < 3; i++)
                    g.fill(cx - 5 + i * 4, base - 4, cx - 3 + i * 4, base, ink);
            }
            case TRANSFORMATIONS -> {
                for (int i = 0; i < 4; i++) {
                    g.fill(cx - i, base - 1 - i, cx + i + 1, base - i, ink);
                }
            }
            case SPECIAL -> {
                for (int i = 0; i < 2; i++) {
                    g.fill(cx - 2 + i, base - 3 + i, cx + 2 - i, base - 2 + i, ink);
                }
                g.fill(cx - 1, base - 5, cx + 1, base - 4, ink);
            }
            case ASSEMBLING -> {
                g.fill(cx - 4, base - 4, cx - 1, base - 1, ink);
                g.fill(cx + 1, base - 3, cx + 4, base, ink);
            }
            case STEPS_TRIALS -> {
                g.fill(cx - 4, base - 1, cx - 1, base, ink);
                g.fill(cx - 1, base - 3, cx + 2, base, ink);
                g.fill(cx + 2, base - 5, cx + 5, base, ink);
            }
            case UNKNOWN -> {
                g.fill(cx - 4, base - 2, cx - 2, base, ink);
                g.fill(cx + 2, base - 2, cx + 4, base, ink);
            }
        }
    }

    private static int blend(int from, int to, float amount) {
        float t = Math.max(0F, Math.min(1F, amount));
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int a = (from >>> shift) & 255;
            int b = (to >>> shift) & 255;
            result |= Math.round(a + (b - a) * t) << shift;
        }
        return result;
    }
}
