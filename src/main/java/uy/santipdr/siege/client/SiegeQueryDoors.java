package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/**
 * La consulta sigue al lector de una sección a otra.
 *
 * Enciclopedia, manual de campo, atlas de razas e Intel son cuatro puertas del
 * mismo archivo, pero cada una se abría con su buscador en blanco: quien buscaba
 * «saiyan» en la enciclopedia y no lo encontraba tenía que salir, entrar en el
 * atlas y volver a escribirlo. Cuando una búsqueda no encuentra nada, esta pieza
 * dice en qué otras secciones sí aparece y lleva el texto consigo.
 */
final class SiegeQueryDoors {
    private SiegeQueryDoors() { }

    /** Las cuatro consultas que comparten archivo. */
    enum Section {
        KNOWLEDGE, ARCHIVE, RACES, INTEL;

        String label(boolean spanish) {
            return switch (this) {
                case KNOWLEDGE -> spanish ? "ENCICLOPEDIA" : "ENCYCLOPEDIA";
                case ARCHIVE -> spanish ? "MANUAL DE CAMPO" : "FIELD MANUAL";
                case RACES -> spanish ? "ATLAS DE RAZAS" : "RACE ATLAS";
                case INTEL -> "INTEL";
            };
        }

        int accent() {
            return switch (this) {
                case KNOWLEDGE -> SiegeTheme.CYAN;
                case ARCHIVE -> SiegeTheme.GOLD;
                case RACES -> SiegeTheme.ORANGE;
                case INTEL -> SiegeTheme.RED;
            };
        }
    }

    /** Texto que viaja a la próxima pantalla, y a cuál. */
    private static Section pendingFor;
    private static String pendingText = "";

    static void carry(Section target, String text) {
        pendingFor = target;
        pendingText = text == null ? "" : text;
    }

    /** Texto pendiente para esa sección; se consume una sola vez. */
    static String take(Section section) {
        if (pendingFor != section) return "";
        String text = pendingText;
        pendingFor = null;
        pendingText = "";
        return text;
    }

    /** Cuántos registros de esa sección responden al texto. */
    static int count(Section section, String text, boolean spanish) {
        if (text == null || text.isBlank()) return 0;
        return switch (section) {
            case KNOWLEDGE -> SiegeKnowledgeRegistry.search(text, spanish, 128).size();
            case ARCHIVE -> {
                int total = 0;
                for (SiegeArchiveData.Category category : SiegeArchiveData.Category.values())
                    total += SiegeArchiveData.entries(category, text, spanish).size();
                yield total;
            }
            case RACES -> SiegeRaceAtlasData.search(text, 64).size();
            case INTEL -> {
                int total = 0;
                for (IntelEntry entry : IntelCatalog.files())
                    if (IntelSearch.matches(text, IntelPresentation.searchable(entry, spanish))) total++;
                yield total;
            }
        };
    }

    /** Pantalla de esa sección: se abre después de {@link #carry}. */
    static Screen open(Screen parent, Section section) {
        return switch (section) {
            case KNOWLEDGE -> new SiegeKnowledgeScreen(parent);
            case ARCHIVE -> new SiegeArchiveScreen(parent);
            case RACES -> new SiegeRaceAtlasScreen(parent);
            case INTEL -> new IntelScreenV3(parent);
        };
    }

    /**
     * Renglones dibujados en la pantalla abierta.
     *
     * Cada pantalla guarda el suyo: el dibujo y el clic comparten las mismas
     * coordenadas, así que no hay dos cálculos que se puedan separar.
     */
    static final class Panel {
        private record Row(Section section, int x, int y, int w, int h) { }

        private final List<Row> rows = new ArrayList<>();

        boolean visible() { return !rows.isEmpty(); }

        /**
         * Dibuja las puertas bajo el aviso de «sin coincidencias».
         *
         * @return cuántas se dibujaron; 0 si no hay ninguna con resultados.
         */
        int render(GuiGraphics g, Font font, int x, int y, int width, String text,
                   Section skip, boolean paper, int mouseX, int mouseY) {
            rows.clear();
            if (text == null || text.isBlank() || width < 60) return 0;
            List<Section> found = new ArrayList<>();
            List<Integer> counts = new ArrayList<>();
            boolean spanish = SiegeUiText.spanish();
            for (Section section : Section.values()) {
                if (section == skip) continue;
                int count = count(section, text, spanish);
                if (count <= 0) continue;
                found.add(section);
                counts.add(count);
            }
            if (found.isEmpty()) return 0;
            int ink = paper ? SiegePaper.muted() : SiegeTheme.MUTED;
            g.drawString(font, SiegeTextFit.cut(SiegeUiText.of("TAMBIÉN EN EL ARCHIVO", "ALSO IN THE ARCHIVE"),
                    width), x, y, ink, false);
            int line = y + 12;
            for (int i = 0; i < found.size() && line + 9 < y + 60; i++) {
                Section section = found.get(i);
                String label = "\u2192 " + section.label(spanish) + "  (" + counts.get(i) + ")";
                label = SiegeTextFit.cut(label, width);
                boolean hot = mouseX >= x && mouseX < x + font.width(label) && mouseY >= line - 1 && mouseY < line + 9;
                int accent = paper ? onPaper(section.accent()) : section.accent();
                int hotInk = paper ? onPaper(SiegeTheme.GOLD) : SiegeTheme.GOLD;
                g.drawString(font, label, x, line, hot ? hotInk : accent, false);
                if (hot) g.fill(x, line + 9, x + font.width(label), line + 10, paper ? SiegePaper.tint(SiegeTheme.GOLD) : SiegeTheme.GOLD);
                rows.add(new Row(section, x, line - 1, Math.max(20, font.width(label)), 11));
                line += 10;
            }
            return rows.size();
        }

        /**
         * Tono de la sección sobre la hoja clara.
         *
         * {@link SiegePaper#tint} aplana todos los acentos al mismo nivel de luz y
         * cian, ámbar y rojo acababan iguales; aquí solo se baja el brillo, así
         * cada puerta conserva el color de su sección sin perder contraste.
         */
        private static int onPaper(int color) {
            if (SiegePaper.dark()) return SiegePaper.tint(color);
            int r = color >> 16 & 255, green = color >> 8 & 255, b = color & 255;
            int max = Math.max(r, Math.max(green, b));
            if (max <= 0) return SiegePaper.ink();
            int target = 132;
            return 0xFF000000 | r * target / max << 16 | green * target / max << 8 | b * target / max;
        }

        /** Sección pulsada, o null. */
        Section hit(double mouseX, double mouseY) {
            for (Row row : rows)
                if (mouseX >= row.x() && mouseX < row.x() + row.w() && mouseY >= row.y() && mouseY < row.y() + row.h())
                    return row.section();
            return null;
        }
    }

    /** Abre la puerta señalada llevando el texto; la pantalla lo recoge en su init. */
    static boolean openFrom(Screen current, Panel panel, double mouseX, double mouseY, String text) {
        Section section = panel.hit(mouseX, mouseY);
        Minecraft minecraft = Minecraft.getInstance();
        if (section == null || current == null || minecraft == null) return false;
        carry(section, text);
        SiegeUiSounds.confirm();
        minecraft.setScreen(open(current, section));
        return true;
    }
}
