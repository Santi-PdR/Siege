import uy.santipdr.siege.client.SiegeCommandPalette;
import uy.santipdr.siege.client.SiegePaletteLayout;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** SIEGE 5.67: la paleta Ctrl+K lista acciones con filtro y Enter. */
public final class CommandPaletteTest {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    public static void main(String[] args) {
        List<SiegeCommandPalette.Command> all = SiegeCommandPalette.all();
        check(all.size() >= 14, "la paleta debe cubrir los destinos de SIEGE: " + all.size());

        Set<String> ids = new HashSet<>();
        Set<String> titlesEs = new HashSet<>();
        Set<String> titlesEn = new HashSet<>();
        for (SiegeCommandPalette.Command command : all) {
            check(ids.add(command.id()), "id duplicado en la paleta: " + command.id());
            check(titlesEs.add(command.title(true)), "titulo ES duplicado: " + command.title(true));
            check(titlesEn.add(command.title(false)), "titulo EN duplicado: " + command.title(false));
            check(!command.title(true).isBlank() && !command.title(false).isBlank(),
                    "accion sin titulo bilingue: " + command.id());
            check(!command.detail(true).isBlank() && !command.detail(false).isBlank(),
                    "accion sin detalle bilingue: " + command.id());
            check(!command.keywords().isBlank(), "accion sin palabras clave: " + command.id());
            check(!command.title(true).equals(command.title(false))
                            || command.id().endsWith("-toggle"),
                    "titulo sin traducir: " + command.id());
        }

        // Sin texto se ve el orden declarado, recortado al limite.
        check(SiegeCommandPalette.search("", true, 6).size() == 6, "el listado vacio debe recortarse al limite");
        check(SiegeCommandPalette.search(null, true, 40).size() == all.size(), "sin texto deben caber todas");

        // Filtro por nombre, por acento y por palabra clave.
        check(first(SiegeCommandPalette.search("atlas", true, 8)).equals("atlas"),
                "escribir 'atlas' debe encabezar el Atlas");
        check(contains(SiegeCommandPalette.search("biblioteca", false, 8), "library"),
                "la busqueda debe alcanzar del espanol al ingles");
        check(contains(SiegeCommandPalette.search("servidor", true, 8), "deployment"),
                "la palabra clave 'servidor' debe llevar a Despliegue");
        check(contains(SiegeCommandPalette.search("EJECUTOR", true, 8), "intel"),
                "la busqueda debe ignorar mayusculas y acentos");
        check(contains(SiegeCommandPalette.search("contraste", true, 8), "contrast-toggle"),
                "los interruptores tambien se buscan");
        check(SiegeCommandPalette.search("zzzz", true, 8).isEmpty(), "sin coincidencias la lista queda vacia");
        check(SiegeCommandPalette.search("diagnostico", true, 8).size() <= 8, "el limite debe respetarse");

        // Ningun destino repetido dentro de un mismo filtro.
        List<SiegeCommandPalette.Command> combo = SiegeCommandPalette.search("audio sonido", true, 12);
        check(combo.size() >= 1, "la busqueda de varias palabras debe devolver la accion que las reune");
        check(combo.stream().map(SiegeCommandPalette.Command::id).distinct().count() == combo.size(),
                "la paleta no debe repetir acciones");

        check(SiegeCommandPalette.byId("settings") != null, "falta la accion de Ajustes");
        check(SiegeCommandPalette.byId("no-existe") == null, "byId debe devolver null sin coincidencia");
        check(SiegeCommandPalette.byId("music-toggle").kind() == SiegeCommandPalette.Kind.TOGGLE,
                "el interruptor de musica debe ser TOGGLE");
        // Los dos interruptores que antes solo vivian en el centro de comando se
        // conmutan tambien desde la paleta, pero su valor se guarda una sola vez.
        check(SiegeCommandPalette.byId("auto-contrast-toggle").kind() == SiegeCommandPalette.Kind.TOGGLE,
                "falta el interruptor de contraste automatico");
        check(SiegeCommandPalette.byId("flashes-toggle").kind() == SiegeCommandPalette.Kind.TOGGLE,
                "falta el interruptor de destellos");
        check(contains(SiegeCommandPalette.search("destellos", true, 8), "flashes-toggle"),
                "'destellos' debe encontrar su interruptor");

        // Geometria: la caja cabe y no deja filas fuera de su propio panel.
        for (int width = 320; width <= 1920; width += 40) {
            for (int height = 180; height <= 1080; height += 45) {
                for (int results : new int[] {0, 1, 3, 8, all.size()}) {
                    SiegePaletteLayout layout = SiegePaletteLayout.of(width, height, results);
                    check(layout.fits(width, height),
                            "la paleta no cabe en " + width + "x" + height + " con " + results + " resultados");
                    check(layout.visibleRows >= 1 || results == 0,
                            "la paleta quedo sin filas en " + width + "x" + height);
                    check(layout.visibleRows <= results, "la paleta promete mas filas que resultados");
                    check(layout.rowsBottom() <= layout.y + layout.height - 14,
                            "las filas deben dejar libre el pie de teclas");
                    int metaBottom = layout.searchY + SiegePaletteLayout.SEARCH_HEIGHT + 11;
                    int detailTop = layout.rowsTop - 11;
                    check(metaBottom <= detailTop && detailTop + 9 <= layout.rowsTop,
                            "rótulo, detalle y resultados deben tener carriles separados");
                    for (int slot = 0; slot < layout.visibleRows; slot++) {
                        int y = layout.rowY(slot);
                        check(y >= layout.rowsTop && y + SiegePaletteLayout.ROW_HEIGHT <= layout.y + layout.height,
                                "fila " + slot + " fuera del panel en " + width + "x" + height);
                    }
                }
            }
        }

        System.out.println("SIEGE 5.67 paleta Ctrl+K con " + all.size() + " acciones, filtro y geometria");
    }

    private static String first(List<SiegeCommandPalette.Command> list) {
        return list.isEmpty() ? "" : list.get(0).id();
    }

    private static boolean contains(List<SiegeCommandPalette.Command> list, String id) {
        return list.stream().anyMatch(c -> c.id().equals(id));
    }
}
