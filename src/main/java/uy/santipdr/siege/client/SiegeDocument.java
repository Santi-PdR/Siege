package uy.santipdr.siege.client;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Papel propio de cada sección.
 *
 * Todas las áreas de SIEGE compartían la misma hoja rayada: la enciclopedia, el
 * atlas, el tablero de amenazas y la sala multimedia se leían como la misma
 * pantalla con distinto título. Cada sección tiene ahora su trama impresa —rayado
 * de margen, cuadrícula de levantamiento, columnas de boletín— y su forma de
 * montaje sobre la mesa: perforaciones de archivador, clip, cinta de película o
 * esquineras de fotografía. La familia es la misma hoja; el documento, no.
 *
 * Todo lo que se dibuja aquí va por debajo o por fuera de la columna de texto, con
 * tramas de opacidad muy baja: la identidad no puede costar legibilidad.
 */
final class SiegeDocument {
    /** Trama impresa en el papel. */
    enum Grain { RULED, GRID, LEDGER, COLUMNS, PLAIN }

    /** Cómo está sujeto el folio al escritorio. */
    enum Mount { NONE, PUNCH, CLIP, FILM, CORNERS }

    /** Canto impreso bajo el filete de la sección: el galón que la distingue. */
    enum Edge { NONE, TICKS, HAZARD, DASHES, LABEL, THREAD }

    /** Tipo de documento, sigla, trama y sujeción de una sección. */
    record Style(String kind, String code, Grain grain, Mount mount, Edge edge, int tone) { }

    private SiegeDocument() { }

    static Style of(SiegeNavigationModel.Section section) {
        if (section == null) return new Style("REGISTRO", "SYS", Grain.PLAIN, Mount.NONE, Edge.NONE, 0);
        return switch (section) {
            case KNOWLEDGE -> new Style("FICHA DE ARCHIVO", "ENC", Grain.RULED, Mount.PUNCH, Edge.TICKS, 0x14);
            case RACES -> new Style("LÁMINA DE ESPECIE", "RAC", Grain.PLAIN, Mount.CORNERS, Edge.LABEL, 0x1C);
            case ATLAS -> new Style("LÁMINA TÁCTICA", "ATL", Grain.GRID, Mount.CORNERS, Edge.THREAD, 0x18);
            case THREATS -> new Style("PARTE DE AMENAZA", "THR", Grain.RULED, Mount.CLIP, Edge.HAZARD, 0x16);
            case PROGRESSION -> new Style("HOJA DE RUTA", "PRG", Grain.GRID, Mount.CLIP, Edge.DASHES, 0x18);
            case MEDIA -> new Style("REGISTRO SONORO", "MED", Grain.PLAIN, Mount.FILM, Edge.NONE, 0x1A);
            case REFERENCE -> new Style("BOLETÍN DE CONSULTA", "REF", Grain.COLUMNS, Mount.PUNCH, Edge.LABEL, 0x12);
            case FIELD_MANUAL -> new Style("MANUAL DE CAMPO", "FLD", Grain.COLUMNS, Mount.NONE, Edge.LABEL, 0x14);
            case INTEL -> new Style("EXPEDIENTE INTEL", "INT", Grain.LEDGER, Mount.CORNERS, Edge.TICKS, 0x14);
            case SETTINGS -> new Style("HOJA DE SERVICIO", "CFG", Grain.GRID, Mount.NONE, Edge.TICKS, 0x10);
            case BRIEFING -> new Style("ORDEN DE INGRESO", "BRF", Grain.PLAIN, Mount.CLIP, Edge.HAZARD, 0x14);
            case HOME -> new Style("PORTADA", "HOME", Grain.PLAIN, Mount.NONE, Edge.NONE, 0);
            default -> new Style("REGISTRO", "SYS", Grain.PLAIN, Mount.NONE, Edge.NONE, 0);
        };
    }

    /** La hoja de la sección: papel común con la trama y el montaje que le tocan. */
    static void sheet(GuiGraphics g, int x, int y, int w, int h, SiegeNavigationModel.Section section, int accent) {
        sheet(g, x, y, w, h, section, accent, true);
    }

    static void sheet(GuiGraphics g, int x, int y, int w, int h, SiegeNavigationModel.Section section,
                      int accent, boolean ruledMargin) {
        if (w < 12 || h < 12) return;
        SiegePaper.sheet(g, x, y, w, h, accent, ruledMargin);
        Style style = of(section);
        // Un velo del color de la sección sobre el papel: la enciclopedia tira a
        // verde de archivo, el atlas a ocre, las amenazas a rojo de sello. Muy bajo,
        // para no tocar la lectura, suficiente para saber dónde se está.
        if (style.tone() > 0 && !SiegeConfig.highContrast && w > 40 && h > 30)
            g.fill(x + 1, y + 2, x + w - 1, y + h - 1, (style.tone() << 24) | (accent & 0xFFFFFF));
        edge(g, x, y, w, style.edge(), accent);
        grain(g, x, y, w, h, style.grain());
        mount(g, x, y, w, h, style.mount(), accent);
    }

    /** Galón bajo el filete: rayitas, cinta de peligro, guiones o etiqueta corta. */
    private static void edge(GuiGraphics g, int x, int y, int width, Edge edge, int accent) {
        if (SiegeConfig.highContrast || edge == Edge.NONE || width < 40) return;
        int ink = (0x80 << 24) | (accent & 0xFFFFFF);
        switch (edge) {
            case TICKS -> {
                for (int column = x + 8; column < x + width - 8; column += 8)
                    g.fill(column, y + 3, column + 3, y + 4, ink);
            }
            case HAZARD -> {
                // Cinta de peligro: bloques alternados, como el canto de un parte urgente.
                for (int column = x + 4; column < x + width - 4; column += 8) {
                    g.fill(column, y + 3, Math.min(column + 4, x + width - 4), y + 6, ink);
                    g.fill(column + 4, y + 3, Math.min(column + 8, x + width - 4), y + 6, 0x40000000);
                }
            }
            case DASHES -> {
                for (int column = x + 10; column < x + width - 10; column += 14)
                    g.fill(column, y + 4, Math.min(column + 7, x + width - 10), y + 5, ink);
            }
            case LABEL -> {
                int arm = Math.min(26, width / 4);
                g.fill(x + width / 2 - arm, y + 4, x + width / 2 + arm, y + 5, ink);
                g.fill(x + width / 2 - arm, y + 3, x + width / 2 - arm + 4, y + 4, ink);
                g.fill(x + width / 2 + arm - 4, y + 3, x + width / 2 + arm, y + 4, ink);
            }
            case THREAD -> {
                // Hilo de reconocimiento: la misma linea con que el atlas une sus nodos.
                int step = 10;
                for (int column = x + 8; column + step < x + width - 8; column += step)
                    g.fill(column, y + 5, Math.min(column + step, x + width - 8), y + 6, ink);
                for (int column = x + 8; column + step < x + width - 8; column += step * 3)
                    g.fill(column - 1, y + 4, column + 1, y + 7, ink);
            }
            default -> { }
        }
    }

    /** Trama fina: identifica la sección sin competir con lo impreso encima. */
    private static void grain(GuiGraphics g, int x, int y, int w, int h, Grain grain) {
        // En alto contraste el papel va limpio: las tramas restan y no suman.
        if (SiegeConfig.highContrast || grain == Grain.PLAIN || w < 60 || h < 40) return;
        int mark = SiegePaper.dark() ? 0x1AF1E2CF : 0x1A4A3A20;
        switch (grain) {
            case RULED -> {
                // Regla de margen: muescas cortas, como el canto de un talonario.
                for (int line = y + 12; line < y + h - 8; line += 11)
                    g.fill(x + 8, line, x + 11, line + 1, mark);
            }
            case GRID -> {
                for (int column = x + 22; column < x + w - 8; column += 16)
                    g.fill(column, y + 5, column + 1, y + h - 5, 0x0E000000 | (mark & 0xFFFFFF));
            }
            case LEDGER -> {
                // Libro de registro: columnas anchas y su filete vertical propio.
                for (int column = x + 60; column < x + w - 12; column += 64)
                    g.fill(column, y + 5, column + 1, y + h - 5, mark);
            }
            case COLUMNS -> {
                int third = (w - 16) / 3;
                if (third > 40) {
                    g.fill(x + 8 + third, y + 5, x + 9 + third, y + h - 5, mark);
                    g.fill(x + 8 + third * 2, y + 5, x + 9 + third * 2, y + h - 5, mark);
                }
            }
            default -> { }
        }
    }

    /** Sujeción del folio: dice de qué clase de documento se trata antes de leerlo. */
    private static void mount(GuiGraphics g, int x, int y, int w, int h, Mount mount, int accent) {
        if (SiegeConfig.highContrast || mount == Mount.NONE || w < 40 || h < 40) return;
        switch (mount) {
            case PUNCH -> {
                // Dos taladros de archivador en el margen izquierdo.
                for (int i = 0; i < 2; i++) {
                    int holeY = y + (int)(h * (i == 0 ? 0.22F : 0.78F));
                    // Anilla: borde oscuro y centro del propio papel, como un taladro.
                    g.fill(x + 2, holeY, x + 6, holeY + 4, 0x66000000);
                    g.fill(x + 3, holeY + 1, x + 5, holeY + 3, SiegePaper.face());
                }
            }
            case CLIP -> {
                // Clip metálico mordiendo el borde superior.
                int clipX = x + Math.min(w / 3, 46);
                g.fill(clipX, y - 2, clipX + 15, y + 5, 0x66000000);
                g.fill(clipX + 1, y - 2, clipX + 14, y + 4, 0x55302A24);
                g.fill(clipX + 3, y + 1, clipX + 12, y + 2, 0x99C9BFAE);
                g.fill(clipX + 3, y + 3, clipX + 12, y + 4, 0x66C9BFAE);
            }
            case FILM -> {
                // Cinta de película: perforaciones en los dos cantos.
                int ink = 0x55140F0A;
                for (int column = x + 6; column < x + w - 6; column += 9) {
                    g.fill(column, y + 2, column + 4, y + 4, ink);
                    g.fill(column, y + h - 4, column + 4, y + h - 2, ink);
                }
            }
            case CORNERS -> {
                // Esquineras de álbum: la lámina se monta, no se imprime.
                int tone = 0x40C9B48C;
                for (int pass = 0; pass < 2; pass++) {
                    int armX = pass == 0 ? x : x + w - 7;
                    int armY = pass == 0 ? y : y + h - 7;
                    g.fill(armX + 1, armY, armX + 7, armY + 1, tone);
                    g.fill(armX, armY + 1, armX + 1, armY + 7, tone);
                    g.fill(armX + 2, armY + 1, armX + 6, armY + 2, tone);
                }
                g.fill(x + w - 7, y, x + w - 1, y + 1, 0x40C9B48C);
                g.fill(x + w - 2, y, x + w - 1, y + 6, 0x40C9B48C);
                g.fill(x, y + h - 7, x + 6, y + h - 6, 0x40C9B48C);
                g.fill(x + 1, y + h - 6, x + 2, y + h - 1, 0x40C9B48C);
            }
            default -> { }
        }
    }

    /**
     * Franja de identificación que abre un documento: clase de pieza y sigla a la
     * izquierda, nota al pie de la ficha a la derecha. Ocupa 11 px.
     */
    static void banner(GuiGraphics g, int x, int y, int width, String kind, String code, String note, int accent) {
        if (width < 40) return;
        var font = Minecraft.getInstance().font;
        int ink = SiegePaper.tint(accent);
        String lead = (kind == null ? "" : kind) + (code == null || code.isBlank() ? "" : " · " + code);
        // La nota cede antes que la identificación: el numero de la ficha no se
        // recorta nunca, y lo que la nota repite suele estar en el título de abajo.
        String tail = note == null ? "" : note.strip();
        if (tail.isEmpty() || font.width(lead) + font.width(tail) + 8 > width) tail = "";
        int head = Math.max(20, width - (tail.isEmpty() ? 0 : font.width(tail)) - 8);
        g.drawString(font, SiegeTextFit.cut(lead, head), x, y, ink, false);
        if (!tail.isEmpty()) g.drawString(font, tail, x + width - font.width(tail), y, SiegePaper.muted(), false);
        g.fill(x, y + 10, x + width, y + 11, SiegePaper.rule());
        g.fill(x, y + 10, x + Math.min(30, width), y + 11, ink);
    }

    /** Sello de tinta al margen: doble filete y leyenda centrada. */
    static void seal(GuiGraphics g, int x, int y, int width, String text, int accent) {
        if (width < 24) return;
        var font = Minecraft.getInstance().font;
        int ink = SiegePaper.tint(accent);
        int height = 14;
        g.fill(x, y, x + width, y + height, (0x12 << 24) | (ink & 0xFFFFFF));
        SiegeTheme.frame(g, x, y, width, height, ink);
        SiegeTheme.frame(g, x + 2, y + 2, width - 4, height - 4, (0x66 << 24) | (ink & 0xFFFFFF));
        String value = SiegeTextFit.cut(text, width - 8);
        g.drawString(font, value, x + (width - font.width(value)) / 2, y + 3, ink, false);
    }

    /**
     * Carátula de una pieza musical: no hay imágenes que descargar, así que la
     * portada se compone con el nombre —iniciales sobre bandas de la sección—.
     */
    static void plate(GuiGraphics g, int x, int y, int size, String title, int accent) {
        cover(g, x, y, size, size, monogram(title), title, accent);
    }

    /**
     * Carátula de archivo, cuadrada o rectangular.
     *
     * El lomo, las bandas y la onda salen del propio título: dos piezas distintas
     * nunca se leen igual, y la misma pieza se ve igual en la lista, en la ficha
     * y en la sala. No inventa datos: es la carátula de una cinta que sí existe.
     */
    static void cover(GuiGraphics g, int x, int y, int w, int h, String mark, String key, int accent) {
        if (w < 10 || h < 10) return;
        int tone = SiegePaper.tint(accent);
        int rgb = tone & 0xFFFFFF;
        int seed = key == null ? 0 : key.hashCode();
        g.fill(x, y, x + w, y + h, SiegePaper.dark() ? 0xFF15120E : 0xFF221D17);

        // Lomo de color: la misma pieza se reconoce por su canto en todas las vistas.
        int spine = Math.max(1, w / 12);
        g.fill(x, y, x + spine, y + h, (0xAA << 24) | rgb);

        // Bandas horizontales deterministas, sin salir de la carátula.
        int bands = 3 + Math.floorMod(seed, 3);
        for (int i = 0; i < bands; i++) {
            int by = y + 2 + Math.floorMod(seed + i * 7, Math.max(1, h - 4));
            int bh = Math.min(1 + Math.floorMod(seed + i * 13, 2), y + h - 1 - by);
            if (bh <= 0) continue;
            g.fill(x + spine + 1, by, x + w - 1, by + bh, (0x1E << 24) | rgb);
        }

        // Onda al pie: la firma de la pista, distinta en cada una.
        int waveBase = y + h - 2;
        int waveTop = y + h - Math.max(4, h / 3);
        int steps = Math.max(4, Math.min(14, Math.max(4, w - spine) / 3));
        int span = Math.max(1, w - spine - 3);
        for (int i = 0; i < steps; i++) {
            int cx = x + spine + 1 + i * span / steps;
            int height = 1 + Math.floorMod(seed + i * 11, Math.max(1, waveBase - waveTop));
            g.fill(cx, waveBase - height, cx + 1, waveBase, (0x88 << 24) | rgb);
        }

        // Marca: el numero de corte en la fila, el monograma en la caratula grande.
        // Solo se escribe si de verdad cabe; una caratula diminuta se queda en color.
        if (mark != null && !mark.isBlank()) {
            var font = Minecraft.getInstance().font;
            int room = w - spine - 4;
            String text = SiegeTextFit.cutPlain(mark, Math.max(1, room));
            if (h >= 10 && font.width(text) <= room) {
                g.drawString(font, text, x + spine + 2 + (room - font.width(text)) / 2,
                        y + (h - 8) / 2, 0xFFF1E9D8, false);
            }
        }
        SiegeTheme.frame(g, x, y, w, h, tone);
    }

    /** Tono estable por pieza: la misma clave da siempre el mismo acento. */
    static int toneFor(String key, int fallback) {
        if (key == null || key.isBlank()) return fallback;
        int[] palette = { SiegeTheme.GOLD, SiegeTheme.CYAN, SiegeTheme.ORANGE, SiegeTheme.GREEN,
                SiegeTheme.BLUE, SiegeTheme.RED };
        return palette[Math.floorMod(key.hashCode(), palette.length)];
    }

    /** Dos letras del título; sin título, la sigla de la casa. */
    static String monogram(String title) {
        String value = title == null ? "" : title.trim();
        StringBuilder out = new StringBuilder();
        // Las palabras de enlace no cuentan: «Tale of a Cruel World» es TC, no TO.
        for (String word : value.split("[^\\p{L}\\p{N}]+")) {
            if (out.length() == 2) break;
            if (word.length() < 3 && !value.equalsIgnoreCase(word)) continue;
            out.append(Character.toUpperCase(word.charAt(0)));
        }
        return out.length() == 0 ? "SG" : out.toString();
    }

    /**
     * Rótulo del canto de una pila: la sección y el número de folio dentro de su
     * carpeta. Se lee como el lomo de un legajo, no como un contador de pantalla.
     */
    static String folio(SiegeNavigationModel.Section section, int number, int total) {
        Style style = of(section);
        if (number <= 0) return style.code().toUpperCase(Locale.ROOT);
        String index = (number < 10 ? "0" : "") + number;
        String limit = (total < 10 ? "0" : "") + Math.max(number, total);
        return style.code().toUpperCase(Locale.ROOT) + "-" + index + "/" + limit;
    }
}
