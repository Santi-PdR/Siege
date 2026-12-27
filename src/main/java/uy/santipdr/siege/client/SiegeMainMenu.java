package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;

/**
 * Single, explicit definition of the SIEGE home menu.
 *
 * Before 5.63 the rows were assembled by the title screen and then re-cut by
 * {@code Init.Post} event listeners, so widths, gaps and labels drifted apart
 * and a button could silently vanish when a listener order changed. Now one
 * table decides the rows, the widths come from one geometry helper, and the
 * title screen only paints what this class returns.
 *
 * Six rows, max two controls per row, one entry point per destination. Since
 * 5.67 archive, armory and briefing collapse into a single library row, and the
 * The former operations hub is removed; its information is distributed among existing sections.
 */
public final class SiegeMainMenu {
    /** What a slot opens. Kept free of Minecraft types so it stays testable. */
    public enum Action {
        BRIEFING, DEPLOYMENT, MINECRAFT_SETTINGS, INTEL, RESUME, LIBRARY, MEDIA, COPYPE, SETTINGS, QUIT
    }

    public record Item(Action action, String labelEs, String labelEn,
                       String shortEs, String shortEn, String icon, int accent) { }

    public static final class Row {
        private final List<Item> items;

        Row(List<Item> items) { this.items = List.copyOf(items); }

        public List<Item> items() { return items; }

        public boolean paired() { return items.size() > 1; }
    }

    public record Slot(Item item, int x, int y, int width, int height) { }

    public record Layout(List<Slot> slots, int x, int width, int top, int bottom, int rowHeight, int gap) { }

    // Cada puerta lleva un símbolo distinto: dos engranajes en la misma hoja
    // —y había dos— no dicen cuál abre Minecraft y cuál SIEGE.
    private static final List<Row> ROWS = List.of(
            // Deploy is the primary action: it is the only way into the server, so
            // it gets its own full-width row at the top of the index.
            new Row(List.of(
                    new Item(Action.DEPLOYMENT, "DESPLIEGUE", "DEPLOYMENT", "DESPLIEGUE", "DEPLOY", "connect", SiegeTheme.RED))),
            // Entry and the library: what to read first, and where the rest lives.
            new Row(List.of(
                    new Item(Action.BRIEFING, "INFORMACIÓN", "BRIEFING", "INFO", "BRIEF", "shield", SiegeTheme.ORANGE),
                    new Item(Action.LIBRARY, "BIBLIOTECA", "LIBRARY", "ARCHIVO", "LIBRARY", "package", SiegeTheme.GOLD))),
            // Unit dossiers and the audiovisual direction keep their own doors.
            new Row(List.of(
                    new Item(Action.INTEL, "INTEL", "INTEL", "INTEL", "INTEL", "intel", SiegeTheme.GOLD),
                    new Item(Action.MEDIA, "SALA MULTIMEDIA", "MEDIA ROOM", "MULTIMEDIA", "MEDIA", "music", SiegeTheme.CYAN))),
            // Native game options are directly available from the title screen.
            new Row(List.of(
                    new Item(Action.MINECRAFT_SETTINGS, "OPCIONES DE MINECRAFT", "MINECRAFT OPTIONS", "MINECRAFT", "MINECRAFT", "world", SiegeTheme.CYAN),
                    // CopyPasteMod keeps its own door: it is used in game, not in settings,
                    // and hiding it there would make the feature undiscoverable.
                    new Item(Action.COPYPE, "MIS TEXTOS · ATAJOS", "MY TEXTS · HOTKEYS", "MIS TEXTOS", "MY TEXTS", "copy", SiegeTheme.CYAN))),
            // Settings and Quit share the last row so the block always ends aligned.
            new Row(List.of(
                    new Item(Action.SETTINGS, "CONFIGURACIÓN", "SETTINGS", "AJUSTES", "SETTINGS", "settings", SiegeTheme.RED),
                    new Item(Action.QUIT, "SALIR", "QUIT", "SALIR", "QUIT", "", SiegeTheme.RED)))
    );

    private SiegeMainMenu() { }

    public static List<Row> rows() { return ROWS; }

    public static int rowCount() { return ROWS.size(); }

    public static int controlCount() {
        return ROWS.stream().mapToInt(row -> row.items().size()).sum();
    }

    public static List<Action> actions() {
        List<Action> out = new ArrayList<>();
        for (Row row : ROWS) for (Item item : row.items()) out.add(item.action());
        return out;
    }

    /** True when every destination appears exactly once on the home screen. */
    public static boolean hasNoDuplicateActions() {
        List<Action> all = actions();
        return all.stream().distinct().count() == all.size();
    }

    /**
     * Margen del índice: la columna donde la portada escribe la sigla de cada
     * sección. Forma parte de la composición del menú —no de la pantalla— para
     * que las puertas y sus siglas no puedan desalinearse.
     */
    public static int indexGutter(boolean compact) { return compact ? 26 : 30; }

    /**
     * Uniform geometry: one button height, one gap, paired rows split evenly.
     * Long labels fall back to their short form when they would not fit.
     */
    public static Layout layout(int width, int height, int margin, boolean compact) {
        int gutter = indexGutter(compact);
        int menuWidth = menuWidth(width, margin + gutter, compact);
        int buttonHeight = buttonHeight(compact);
        int gap = compact ? 5 : 6;
        // La fila de Despliegue es la accion principal y por eso respira distinto:
        // es la unica que crece y la unica que lleva su destino escrito debajo.
        int primaryHeight = buttonHeight + (compact ? 10 : 16);
        int total = primaryHeight + buttonHeight * (ROWS.size() - 1) + gap * (ROWS.size() - 1);
        // El titular de la portada vive arriba: el indice arranca debajo de el.
        int minTop = compact ? 52 : 74;
        int desiredTop = compact ? 72 : 104;
        int top = Math.min(desiredTop, Math.max(minTop, height - total - 12));
        // Ventana muy baja: antes que cortar la ultima puerta, el bloque sube.
        if (top + total > height - 4) top = Math.max(4, height - total - 4);
        int bottom = top + total;

        List<Slot> slots = new ArrayList<>();
        int y = top;
        for (int rowIndex = 0; rowIndex < ROWS.size(); rowIndex++) {
            Row row = ROWS.get(rowIndex);
            int rowHeight = rowIndex == 0 ? primaryHeight : buttonHeight;
            // La primera fila va sola a todo el ancho: un destino no comparte
            // fila con otro cuando es la accion que abre el servidor.
            int count = row.items().size();
            int cellWidth = count == 1 ? menuWidth : Math.max(1, (menuWidth - gap) / 2);
            for (int column = 0; column < count; column++) {
                int x = margin + gutter + column * (cellWidth + gap);
                int w = column == count - 1 ? margin + gutter + menuWidth - x : cellWidth;
                slots.add(new Slot(row.items().get(column), x, y, w, rowHeight));
            }
            y += rowHeight + gap;
        }
        return new Layout(List.copyOf(slots), margin + gutter, menuWidth, top, bottom, buttonHeight, gap);
    }

    /** La fila de Despliegue, unica accion principal de la portada. */
    public static boolean isPrimary(Item item) {
        return item != null && item.action() == Action.DEPLOYMENT;
    }

    public static int menuWidth(int width, int margin, boolean compact) {
        int ideal = compact ? 176 : 212;
        int minimum = 138;
        int available = Math.max(1, width - margin * 2);
        return Math.max(Math.min(minimum, available), Math.min(ideal, available));
    }

    public static int buttonHeight(boolean compact) { return compact ? 19 : 22; }

    /** Numeric row identifier (not a shortcut for every item in a paired row). */
    public static String rowNumber(Item item) {
        for (int row = 0; row < ROWS.size(); row++) {
            if (ROWS.get(row).items().contains(item)) return Integer.toString(row + 1);
        }
        return "";
    }

    /**
     * Number-key hint that matches the actual key router. Only the first item
     * in a row is activated by that row's digit; later items must not advertise
     * a shortcut that opens a different destination.
     */
    public static String shortcutFor(Item item) {
        if (item == null) return "";
        for (int row = 0; row < ROWS.size(); row++) {
            List<Item> items = ROWS.get(row).items();
            if (items.contains(item)) return items.get(0).equals(item) ? Integer.toString(row + 1) : "";
        }
        return "";
    }

    /** Item de la fila {@code row} (base 0), o null si la fila no existe. */
    public static Item firstOfRow(int row) {
        if (row < 0 || row >= ROWS.size()) return null;
        Row target = ROWS.get(row);
        return target.items().isEmpty() ? null : target.items().get(0);
    }

    /**
     * Picks the label that actually fits. The measurement is injected so this
     * class never needs Minecraft's font.
     */
    public static String labelFor(Item item, int width, boolean spanish, WidthMeasure measure) {
        String full = spanish ? item.labelEs() : item.labelEn();
        String shortLabel = spanish ? item.shortEs() : item.shortEn();
        if (measure == null) return full;
        // Bajo 100 px el boton va sin simbolo: el nombre entero vale mas que un
        // icono al lado de una abreviatura.
        int usable = Math.max(1, width - (showsIcon(width) ? 30 : 17));
        return measure.width(full) <= usable ? full : shortLabel;
    }

    public static boolean showsIcon(int width) { return width >= 100; }

    public interface WidthMeasure { int width(String text); }
}
