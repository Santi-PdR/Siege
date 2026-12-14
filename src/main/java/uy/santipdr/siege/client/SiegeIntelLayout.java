package uy.santipdr.siege.client;

/** Layout is independent of GUI scale: inputs are Minecraft logical pixel dimensions. */
public record SiegeIntelLayout(boolean wide, boolean ultraCompact, int sidebarWidth,
                               int columns, int categoryHeight, int categoryTop,
                               int listTop, int listBottom, int contentTop) {
    /**
     * Ancho del retrato dentro de la ficha.
     *
     * 5.68 lo achica en ventanas normales: con el 43 % del ancho, el texto de la
     * ficha quedaba en una columna de ~180 px a 1280x720 y cada parrafo se partia
     * en seis renglones. El retrato cede ancho antes que la lectura; en pantallas
     * muy anchas el tope de 292 px sigue mandando.
     */
    public static int portraitWidth(int inner, int availableHeight) {
        int share = inner >= 900 ? 34 : 38;
        return Math.max(1, Math.min(Math.min(292, inner * share / 100), Math.max(1, availableHeight - 80) * 16 / 9));
    }
    public static SiegeIntelLayout of(int width, int height, int categories) {
        boolean shortWindow = height < 330;
        int sidebar = Math.min(210, Math.max(112, width / 4));
        int h = shortWindow ? 13 : 18;
        int top = shortWindow ? 40 : 64;
        int list = top + categories * (h + (shortWindow ? 2 : 3)) + (shortWindow ? 18 : 30);
        return new SiegeIntelLayout(true, shortWindow, sidebar, 1, h, top, list, height - 37, 96);
    }
}
