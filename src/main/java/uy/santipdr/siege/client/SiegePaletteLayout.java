package uy.santipdr.siege.client;

/**
 * Geometria de la paleta Ctrl+K.
 *
 * Vive fuera de la pantalla para poder medirla sin abrir una ventana: alturas,
 * cantidad de filas y ancho de la caja de busqueda son las tres cosas que se
 * rompen cuando la ventana se achica.
 */
public final class SiegePaletteLayout {
    public static final int ROW_HEIGHT = 20;
    public static final int ROW_GAP = 2;
    public static final int SEARCH_HEIGHT = 20;

    public final int x;
    public final int y;
    public final int width;
    public final int height;
    public final int searchY;
    public final int rowsTop;
    public final int rows;
    public final int visibleRows;

    private SiegePaletteLayout(int x, int y, int width, int height,
                               int searchY, int rowsTop, int rows, int visibleRows) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.searchY = searchY;
        this.rowsTop = rowsTop;
        this.rows = rows;
        this.visibleRows = visibleRows;
    }

    /**
     * Caja de la paleta para un tamano de ventana y una cantidad de resultados.
     *
     * El ancho se acota a 560 px: una paleta mas ancha obliga a recorrer la
     * pantalla con la vista para leer una sola linea. La altura se recorta al
     * espacio disponible, no al numero de resultados, para que la ventana chica
     * siga mostrando el buscador y al menos dos filas.
     */
    public static SiegePaletteLayout of(int width, int height, int results) {
        int w = Math.max(1, width);
        int h = Math.max(1, height);
        int margin = w < 420 ? 6 : 14;
        int boxWidth = Math.max(120, Math.min(560, w - margin * 2));
        int x = (w - boxWidth) / 2;
        int top = Math.max(10, h / 7);
        int searchY = top + 26;

        int count = Math.max(0, results);
        int desiredRows = Math.max(2, Math.min(8, count));
        int rowsHeight = desiredRows * ROW_HEIGHT + (desiredRows - 1) * ROW_GAP;
        // Reserva carriles para el rótulo de resultados, el detalle seleccionado
        // y el pie de teclas; ninguno debe quedar debajo de una fila.
        int rowsTopOffset = SEARCH_HEIGHT + 23;
        int footerReserve = 14;
        int wanted = 26 + rowsTopOffset + rowsHeight + footerReserve;
        int available = Math.max(0, h - top - 12);
        int boxHeight = Math.max(Math.min(wanted, available), Math.min(available, 78));
        int rowsTop = searchY + rowsTopOffset;
        int usable = Math.max(0, top + boxHeight - footerReserve - rowsTop);
        int visible = usable <= 0 ? 0 : Math.max(1, (usable + ROW_GAP) / (ROW_HEIGHT + ROW_GAP));
        return new SiegePaletteLayout(x, top, boxWidth, boxHeight, searchY, rowsTop,
                count, Math.min(count, visible));
    }

    /** Y de la fila visible {@code slot}; 0 si no entra en la caja. */
    public int rowY(int slot) {
        if (slot < 0 || slot >= visibleRows) return 0;
        return rowsTop + slot * (ROW_HEIGHT + ROW_GAP);
    }

    /** Borde inferior real de la última fila visible, sin sumar un hueco final inexistente. */
    public int rowsBottom() {
        int count = Math.max(0, visibleRows);
        if (count == 0) return rowsTop;
        return rowsTop + count * ROW_HEIGHT + (count - 1) * ROW_GAP;
    }

    /** La caja cabe entera en la ventana. */
    public boolean fits(int viewportWidth, int viewportHeight) {
        return x >= 0 && y >= 0 && x + width <= viewportWidth && y + height <= viewportHeight
                && rowsBottom() <= y + height;
    }
}
