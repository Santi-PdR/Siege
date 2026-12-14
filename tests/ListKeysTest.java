import uy.santipdr.siege.client.SiegeListKeys;

/**
 * Teclado de las pantallas de lista.
 *
 * Se compila sin Minecraft: el helper solo traduce teclas y topes, y esa es
 * justamente la parte que antes cada pantalla resolvia distinto (o no
 * resolvia). Si algun dia el paso cambia, el test lo dice antes del build.
 */
public final class ListKeysTest {
    private static int checks;

    public static void main(String[] args) {
        keys();
        clamping();
        reveal();
        System.out.println("ListKeysTest: " + checks + " chequeos OK");
    }

    private static void keys() {
        expect(SiegeListKeys.action(265), SiegeListKeys.Action.PREVIOUS, "flecha arriba");
        expect(SiegeListKeys.action(264), SiegeListKeys.Action.NEXT, "flecha abajo");
        expect(SiegeListKeys.action(266), SiegeListKeys.Action.PAGE_UP, "re pag");
        expect(SiegeListKeys.action(267), SiegeListKeys.Action.PAGE_DOWN, "av pag");
        expect(SiegeListKeys.action(268), SiegeListKeys.Action.FIRST, "inicio");
        expect(SiegeListKeys.action(269), SiegeListKeys.Action.LAST, "fin");
        expect(SiegeListKeys.action(262), SiegeListKeys.Action.NONE, "flecha derecha no es de lista");
        expect(SiegeListKeys.action(32), SiegeListKeys.Action.NONE, "espacio no es de lista");
        // 5.70: J y K son las mismas intenciones que las flechas verticales.
        expect(SiegeListKeys.action(75), SiegeListKeys.Action.PREVIOUS, "K sube");
        expect(SiegeListKeys.action(74), SiegeListKeys.Action.NEXT, "J baja");
        // La confirmacion es una sola para las dos Enter del teclado.
        equal(SiegeListKeys.confirm(257) ? 1 : 0, 1, "Enter principal confirma");
        equal(SiegeListKeys.confirm(335) ? 1 : 0, 1, "Enter del teclado numerico confirma");
        equal(SiegeListKeys.confirm(32) ? 1 : 0, 0, "espacio no confirma por si solo");
        equal(SiegeListKeys.space(32) ? 1 : 0, 1, "espacio es su propia confirmacion");
    }

    private static void clamping() {
        equal(SiegeListKeys.apply(0, 20, SiegeListKeys.Action.PREVIOUS, 8), 0, "arriba en el tope");
        equal(SiegeListKeys.apply(20, 20, SiegeListKeys.Action.NEXT, 8), 20, "abajo en el tope");
        equal(SiegeListKeys.apply(5, 20, SiegeListKeys.Action.NEXT, 8), 6, "un paso");
        equal(SiegeListKeys.apply(5, 20, SiegeListKeys.Action.PREVIOUS, 8), 4, "un paso atras");
        // Una pagina deja una fila de referencia: 8 visibles -> 7.
        equal(SiegeListKeys.apply(5, 20, SiegeListKeys.Action.PAGE_DOWN, 8), 12, "pagina abajo");
        equal(SiegeListKeys.apply(5, 20, SiegeListKeys.Action.PAGE_UP, 8), 0, "pagina arriba con tope");
        equal(SiegeListKeys.apply(5, 20, SiegeListKeys.Action.FIRST, 8), 0, "inicio");
        equal(SiegeListKeys.apply(5, 20, SiegeListKeys.Action.LAST, 8), 20, "fin");
        equal(SiegeListKeys.apply(5, 20, SiegeListKeys.Action.NONE, 8), 5, "sin accion");
        equal(SiegeListKeys.apply(3, 0, SiegeListKeys.Action.NEXT, 4), 0, "lista sin desplazamiento");
        equal(SiegeListKeys.apply(0, 10, SiegeListKeys.Action.PAGE_DOWN, 1), 1, "una fila visible avanza una");
        equal(SiegeListKeys.apply(-5, 10, SiegeListKeys.Action.NONE, 4), 0, "offset negativo se corrige");
        equal(SiegeListKeys.apply(99, 10, SiegeListKeys.Action.NONE, 4), 10, "offset pasado del tope se corrige");
    }

    private static void reveal() {
        equal(SiegeListKeys.reveal(0, 3, 8), 0, "ya visible no mueve");
        equal(SiegeListKeys.reveal(0, 8, 8), 1, "justo debajo baja una fila");
        equal(SiegeListKeys.reveal(9, 4, 8), 4, "arriba de la ventana sube al indice");
        equal(SiegeListKeys.reveal(4, 4, 8), 4, "primera fila visible no mueve");
        equal(SiegeListKeys.reveal(4, 11, 8), 4, "ultima fila visible no mueve");
        equal(SiegeListKeys.reveal(4, 12, 8), 5, "una mas abajo avanza una");
        equal(SiegeListKeys.reveal(0, 0, 0), 0, "cero filas visibles no rompe");
    }

    private static void expect(SiegeListKeys.Action actual, SiegeListKeys.Action wanted, String what) {
        checks++;
        if (actual != wanted) throw new AssertionError(what + ": " + actual + " != " + wanted);
    }

    private static void equal(int actual, int wanted, String what) {
        checks++;
        if (actual != wanted) throw new AssertionError(what + ": " + actual + " != " + wanted);
    }
}
