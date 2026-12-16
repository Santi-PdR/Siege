package uy.santipdr.siege.client;

/** Logical-pixel geometry shared with tests, independent of GUI scale. */
public record SiegeGuideLayout(int width, int height, int columns, int tabWidth, int tabStep,
                               int searchY, Rect list, Rect article, int footerY, int capacity) {
    public record Rect(int x, int y, int w, int h) {
        public int right() { return x + w; }
        public int bottom() { return y + h; }
        public boolean contains(double px, double py) { return px >= x && px < right() && py >= y && py < bottom(); }
    }
    public static SiegeGuideLayout of(int width, int height) {
        return of(width, height, SiegeGuideData.Category.values().length);
    }

    /**
     * Geometria con un numero explicito de secciones.
     *
     * La biblioteca de 5.67 junta siete familias en una sola pantalla (antes eran
     * seis en Archivo y una en Arsenal). La prueba recorre todas con la cuenta
     * real en vez de suponer seis.
     */
    public static SiegeGuideLayout of(int width, int height, int sections) {
        int tabCount = Math.max(1, sections);
        // Seven families keep one row on normal menu widths. Narrow logical
        // viewports use more rows instead of shrinking labels into unreadable tabs.
        int wideColumns = width >= 1100 ? tabCount : width >= 700 ? 4 : 3;
        int columns = Math.min(wideColumns, tabCount);
        int tabs = Math.max(1, (width - 16 - (columns - 1) * 4) / columns);
        int rows = (tabCount + columns - 1) / columns;
        // Con siete familias y ventanas bajas, tres filas de pestanas se comian el
        // area de busqueda y de lectura: la ultima pestana quedaba encima del
        // buscador. A partir de la tercera fila la pestana se achica.
        int step = rows >= 3 ? 17 : 22;
        int searchY = 34 + rows * step + 4;
        int top = searchY + 26;
        int bottom = Math.max(top + 24, height - 34);
        int nav = Math.min(190, Math.max(88, width / 4));
        return new SiegeGuideLayout(width, height, columns, tabs, step, searchY,
                new Rect(8, top, nav, Math.max(1, bottom - top)),
                new Rect(nav + 16, top, Math.max(1, width - nav - 24), Math.max(1, bottom - top)),
                height - 26, Math.max(1, (bottom - top) / 24));
    }
    /** Alto de la pestana; se reduce cuando hay tres filas. */
    public int tabHeight() { return tabStep - 4; }

    /** Y de la pestana numero {@code index}, para que dibujo y prueba coincidan. */
    public int tabY(int index) { return 34 + index / columns * tabStep; }

    public static Rect fit(Rect area, int sourceWidth, int sourceHeight) {
        if (sourceWidth <= 0 || sourceHeight <= 0) throw new IllegalArgumentException("Image dimensions");
        double scale = Math.min(area.w() / (double)sourceWidth, area.h() / (double)sourceHeight);
        int w = Math.max(1, Math.min(area.w(), (int)Math.floor(sourceWidth * scale)));
        int h = Math.max(1, Math.min(area.h(), (int)Math.floor(sourceHeight * scale)));
        return new Rect(area.x() + (area.w() - w) / 2, area.y() + (area.h() - h) / 2, w, h);
    }

    /** Aspect-correct fit capped at 1:1; never enlarges beyond the supplied pixels. */
    public static Rect fitNative(Rect area, int sourceWidth, int sourceHeight) {
        if (sourceWidth <= 0 || sourceHeight <= 0) throw new IllegalArgumentException("Image dimensions");
        if (area.w() <= 0 || area.h() <= 0) return new Rect(area.x(), area.y(), 1, 1);
        double scale = Math.min(1.0, Math.min(area.w() / (double)sourceWidth, area.h() / (double)sourceHeight));
        int w = Math.max(1, Math.min(area.w(), (int)Math.floor(sourceWidth * scale)));
        int h = Math.max(1, Math.min(area.h(), (int)Math.floor(sourceHeight * scale)));
        return new Rect(area.x() + (area.w() - w) / 2, area.y() + (area.h() - h) / 2, w, h);
    }
}
