package uy.santipdr.siege.client;

/** Shared, Minecraft-independent responsive geometry helpers. */
public final class SiegeUiLayout {
    public enum Density { ULTRA_COMPACT, COMPACT, STANDARD, WIDE }

    private SiegeUiLayout() { }

    /**
     * Anchos de una fila de pestanas. Iguales mientras todos los nombres quepan;
     * si no, cada una recibe lo que pide su nombre y se reparte lo que sobra. Si
     * ni asi caben, vuelven a ser iguales y la pantalla usa su nombre corto.
     */
    public static int[] tabWidths(int[] names, int total, int gap) {
        int count = names.length;
        int[] widths = new int[count];
        if (count == 0) return widths;
        int free = Math.max(count, total - gap * (count - 1));
        int asked = 0;
        boolean even = true;
        for (int name : names) {
            asked += name + 11;
            if (name + 11 > free / count) even = false;
        }
        boolean proportional = !even && asked <= free;
        int used = 0;
        for (int i = 0; i < count; i++) {
            widths[i] = i == count - 1 ? free - used
                    : proportional ? names[i] + 11 + (free - asked) / count : free / count;
            used += widths[i];
        }
        return widths;
    }

    public static Density density(int width, int height) {
        if (width < 380 || height < 270) return Density.ULTRA_COMPACT;
        if (width < 600 || height < 350) return Density.COMPACT;
        if (width < 960 || height < 540) return Density.STANDARD;
        return Density.WIDE;
    }

    public static boolean compactTitle(int width, int height) {
        return width < 520 || height < 290;
    }

    public static int safeMargin(int width, int height) {
        return switch (density(width, height)) {
            case ULTRA_COMPACT -> 6;
            case COMPACT -> 8;
            case STANDARD -> 12;
            case WIDE -> Math.min(18, Math.max(14, width / 80));
        };
    }

    /**
     * Banda superior de una hoja: el mismo alto en todas las pantallas, para que
     * el panel no salte dos o tres píxeles al pasar de una sección a otra.
     */
    public static int panelTop(boolean compact) { return compact ? 31 : 36; }

    public static int controlHeight(int width, int height) {
        return switch (density(width, height)) {
            case ULTRA_COMPACT -> 17;
            case COMPACT -> 19;
            case STANDARD -> 22;
            case WIDE -> 24;
        };
    }

    public static int centeredPanelWidth(int viewportWidth, int compactMax, int wideMax) {
        int margin = viewportWidth < 600 ? 8 : 14;
        int cap = viewportWidth < 700 ? compactMax : wideMax;
        return Math.max(1, Math.min(cap, viewportWidth - margin * 2));
    }

    public static int centeredTitleWidth(int width, boolean compact, int menuWidth) {
        return Math.max(1, Math.min(compact ? width - 24 : 520, Math.max(menuWidth, width - 32)));
    }

    public static int musicButtonY(int height, boolean compact) {
        return compact ? Math.max(4, height - 27) : 9;
    }

    /** Returns zero when a notice would collide with the left command rail. */
    public static int trackNoticeWidth(int width, int menuX, int menuWidth, boolean compact) {
        int available = width - menuX - menuWidth - 38;
        return available < 96 ? 0 : Math.max(96, Math.min(compact ? 170 : 220, available));
    }

    /** Historical boundary retained for older compact callers. */
    public static int settingsColumns(int panelWidth) {
        return panelWidth < 360 ? 2 : 3;
    }

    /**
     * Columnas de la navegacion de Ajustes.
     *
     * Son cinco secciones: con ancho suficiente van en una sola fila, sin dejar
     * una pestana suelta debajo; en paneles angostos se reparten en tres columnas.
     */
    public static int settingsSectionColumns(int panelWidth) {
        if (panelWidth < 320) return 2;
        if (panelWidth < 400) return 3;
        return 5;
    }

    /** Number of compact list rows that leave a usable detail panel below. */
    public static int compactListRows(int bodyTop, int contentBottom, int rowStep,
                                      int separation, int minimumDetail, int maximumRows) {
        int available = contentBottom - bodyTop - Math.max(0, separation) - Math.max(0, minimumDetail);
        int rows = available / Math.max(1, rowStep);
        return Math.max(1, Math.min(Math.max(1, maximumRows), rows));
    }

    public static int clampScroll(int value, int maximum) {
        return Math.max(0, Math.min(Math.max(0, maximum), value));
    }

    public static int scrollThumb(int viewport, int content) {
        if (viewport <= 0 || content <= 0) return 0;
        return Math.min(viewport, Math.max(10, viewport * viewport / Math.max(viewport, content)));
    }
}
