package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Hoja de lectura de una ficha: corte de parrafos, titulos internos y avance.
 *
 * Cada pantalla repetia el mismo corte de texto en todos los cuadros y ninguna
 * decia cuanto faltaba por leer. La hoja recuerda el ultimo corte y el dibujo,
 * el teclado y la rueda trabajan con las mismas lineas.
 */
final class SiegeSheet {
    static final int GUTTER = 8;
    private static final int LEADING = 2;

    private record Line(FormattedCharSequence text, boolean heading) { }

    private String source;
    private int sourceWidth = -1;
    private List<Line> lines = List.of();

    /** Prepara el texto; solo vuelve a cortar si cambia el contenido o el ancho. */
    SiegeSheet set(Font font, String text, int width) {
        String value = text == null ? "" : text;
        int usable = Math.max(24, width - GUTTER);
        if (value.equals(source) && usable == sourceWidth) return this;
        source = value;
        sourceWidth = usable;
        List<Line> next = new ArrayList<>();
        FormattedCharSequence blank = Component.empty().getVisualOrderText();
        for (String paragraph : value.split("\\n", -1)) {
            if (paragraph.isBlank()) {
                next.add(new Line(blank, false));
                continue;
            }
            boolean heading = heading(paragraph);
            for (FormattedCharSequence part : font.split(Component.literal(paragraph), usable))
                next.add(new Line(part, heading));
        }
        lines = next;
        return this;
    }

    /** Un parrafo corto escrito entero en mayusculas funciona como epigrafe. */
    static boolean heading(String paragraph) {
        String value = paragraph.trim();
        if (value.length() < 4 || value.length() > 64) return false;
        int letters = 0;
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            if (Character.isLowerCase(character)) return false;
            if (Character.isLetter(character)) letters++;
        }
        return letters >= 4;
    }

    int size() { return lines.size(); }

    static int visibleLines(Font font, int top, int bottom) {
        return Math.max(1, 1 + Math.floorDiv(bottom - top - font.lineHeight, font.lineHeight + LEADING));
    }

    int maxOffset(Font font, int top, int bottom) {
        return Math.max(0, lines.size() - visibleLines(font, top, bottom));
    }

    /** Dibuja la hoja y devuelve el avance ya corregido. */
    int render(GuiGraphics g, Font font, int x, int top, int width, int bottom, int offset, int accent) {
        int safe = SiegeUiLayout.clampScroll(offset, maxOffset(font, top, bottom));
        if (top >= bottom || lines.isEmpty()) return safe;
        SiegePaper.ruled(g, x, top, width - GUTTER, bottom, font.lineHeight + LEADING);
        g.enableScissor(x - 1, top - 1, x + width, bottom);
        int ink = SiegePaper.ink(), epigraph = SiegePaper.tint(accent);
        int y = top;
        for (int i = safe; i < lines.size() && y + font.lineHeight <= bottom + 1; i++) {
            Line line = lines.get(i);
            g.drawString(font, line.text(), x, y, line.heading() ? epigraph : ink, false);
            y += font.lineHeight + LEADING;
        }
        g.disableScissor();
        SiegeScreenChrome.renderScroll(g, x + width - 2, top, bottom - top, safe,
                visibleLines(font, top, bottom), lines.size(), epigraph);
        return safe;
    }
}
