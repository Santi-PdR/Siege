package uy.santipdr.siege.client;

import org.lwjgl.glfw.GLFW;

/**
 * Teclado en las pantallas de lista: una sola regla para todas.
 *
 * Antes cada pantalla resolvia el desplazamiento a mano (o no lo resolvia), y
 * el resultado era que la rueda del mouse movia la lista pero el teclado no
 * hacia nada. Esta clase traduce la tecla a una intencion concreta y deja el
 * calculo del tope en un unico lugar, para que ninguna pantalla quede fuera de
 * rango ni cambie el paso segun donde este dibujada.
 */
public final class SiegeListKeys {
    private SiegeListKeys() { }

    /** Que pidio el jugador al presionar una tecla. */
    public enum Action { NONE, PREVIOUS, NEXT, PAGE_UP, PAGE_DOWN, FIRST, LAST }

    /**
     * Teclas de lista compartidas.
     *
     * Se aceptan las dos flechas verticales y sus variantes de pagina; las
     * horizontales quedan para cambiar de tema, que es otra decision.
     */
    public static Action action(int keyCode) {
        return switch (keyCode) {
            case GLFW.GLFW_KEY_UP -> Action.PREVIOUS;
            case GLFW.GLFW_KEY_DOWN -> Action.NEXT;
            case GLFW.GLFW_KEY_PAGE_UP -> Action.PAGE_UP;
            case GLFW.GLFW_KEY_PAGE_DOWN -> Action.PAGE_DOWN;
            case GLFW.GLFW_KEY_HOME -> Action.FIRST;
            case GLFW.GLFW_KEY_END -> Action.LAST;
            default -> Action.NONE;
        };
    }

    /**
     * Nuevo desplazamiento pedido por la tecla.
     *
     * {@code visibleRows} es cuantas filas entran a la vez: una pagina se mueve
     * eso menos una, para que el jugador nunca pierda la referencia de donde
     * estaba leyendo.
     */
    public static int apply(int offset, int maximum, Action action, int visibleRows) {
        int max = Math.max(0, maximum);
        int rows = Math.max(1, visibleRows);
        int page = Math.max(1, rows - 1);
        int next = switch (action) {
            case PREVIOUS -> offset - 1;
            case NEXT -> offset + 1;
            case PAGE_UP -> offset - page;
            case PAGE_DOWN -> offset + page;
            case FIRST -> 0;
            case LAST -> max;
            case NONE -> offset;
        };
        return Math.max(0, Math.min(max, next));
    }

    /**
     * Desplazamiento necesario para que una fila quede a la vista.
     *
     * Sirve cuando las flechas cambian de elemento y no solo mueven la ventana:
     * la lista acompania a la seleccion, sin saltar si la fila ya se veia.
     */
    public static int reveal(int offset, int index, int visibleRows) {
        int rows = Math.max(1, visibleRows);
        if (index < offset) return Math.max(0, index);
        if (index >= offset + rows) return Math.max(0, index - rows + 1);
        return Math.max(0, offset);
    }

    /**
     * Igual que {@link #apply} pero con pasos por linea de texto: las pantallas
     * que muestran un articulo largo se mueven de a un renglon y no de a una fila
     * de lista.
     */
    public static int applyLines(int offset, int maximum, Action action, int visibleLines) {
        int max = Math.max(0, maximum);
        int lines = Math.max(1, visibleLines);
        int page = Math.max(1, lines - 1);
        int next = switch (action) {
            case PREVIOUS -> offset - 1;
            case NEXT -> offset + 1;
            case PAGE_UP -> offset - page;
            case PAGE_DOWN -> offset + page;
            case FIRST -> 0;
            case LAST -> max;
            case NONE -> offset;
        };
        return Math.max(0, Math.min(max, next));
    }
}
