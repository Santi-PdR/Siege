package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Indice de acciones de la paleta Ctrl+K.
 *
 * La paleta no es un menu nuevo: es la misma lista de destinos de SIEGE, mas los
 * interruptores de configuracion que hoy obligan a entrar a Ajustes. Se mantiene
 * fuera de Minecraft para que la busqueda se pueda medir sin abrir una ventana.
 */
public final class SiegeCommandPalette {

    /** De donde sale la accion, para agrupar y para pintar el acento. */
    public enum Group {
        DEPLOY("DESPLIEGUE", "DEPLOYMENT"),
        INTEL("INTELIGENCIA", "INTELLIGENCE"),
        LIBRARY("BIBLIOTECA", "LIBRARY"),
        SYSTEM("SISTEMA", "SYSTEM");

        private final String es;
        private final String en;
        Group(String es, String en) { this.es = es; this.en = en; }
        public String label(boolean spanish) { return spanish ? es : en; }
    }

    /** Que hace la accion al confirmarse. */
    public enum Kind {
        /** Abre una pantalla de SIEGE. */
        ROUTE,
        /** Invierte un interruptor de {@link SiegeConfig}. */
        TOGGLE
    }

    /**
     * Una accion de la paleta.
     *
     * {@code id} es estable: es lo que la paleta ejecuta y lo que las pruebas
     * comparan. {@code keywords} suma las palabras con las que se busca una
     * accion cuyo nombre no coincide con lo que se recuerda.
     */
    public record Command(String id, Kind kind, Group group,
                          String titleEs, String titleEn,
                          String detailEs, String detailEn,
                          String keywords) {
        public Command {
            id = id == null ? "" : id;
            kind = kind == null ? Kind.ROUTE : kind;
            group = group == null ? Group.SYSTEM : group;
            titleEs = titleEs == null ? "" : titleEs;
            titleEn = titleEn == null ? "" : titleEn;
            detailEs = detailEs == null ? "" : detailEs;
            detailEn = detailEn == null ? "" : detailEn;
            keywords = keywords == null ? "" : keywords;
        }

        public String title(boolean spanish) { return spanish ? titleEs : titleEn; }
        public String detail(boolean spanish) { return spanish ? detailEs : detailEn; }
    }

    private SiegeCommandPalette() { }

    /** Acciones disponibles en el orden en que se muestran sin escribir nada. */
    public static List<Command> all() {
        return List.of(
                c("deployment", Kind.ROUTE, Group.DEPLOY, "Ir a Despliegue", "Go to Deployment",
                        "Servidores, destino y estado de la conexión.", "Servers, destination and connection state.",
                        "servidor jugar conectar multijugador server play connect"),
                c("intel", Kind.ROUTE, Group.INTEL, "Abrir dossiers Intel", "Open Intel dossiers",
                        "Unidades, Executores y bosses con su ficha.", "Units, Executors and bosses with their record.",
                        "unidad unidad ejecutor boss dossier amenaza unit threat executor"),
                c("threats", Kind.ROUTE, Group.INTEL, "Abrir tablero de amenazas", "Open threat board",
                        "Todo lo hostil en una sola lista.", "Everything hostile in one list.",
                        "amenaza hostil raid evento threat hostile event"),
                c("library", Kind.ROUTE, Group.LIBRARY, "Abrir biblioteca", "Open library",
                        "Entrada, lore, operaciones y crónicas.", "Entry, lore, operations and chronicles.",
                        "biblioteca guia manual lore cronicas library guide chronicles"),
                c("atlas", Kind.ROUTE, Group.LIBRARY, "Abrir Atlas", "Open Atlas",
                        "Temas agrupados por dominio.", "Topics grouped by domain.",
                        "atlas enciclopedia tema topic encyclopedia"),
                c("races", Kind.ROUTE, Group.LIBRARY, "Abrir Atlas de Razas", "Open Race Atlas",
                        "Rarezas, progresión y variantes.", "Rarities, progression and variants.",
                        "raza razas race rarity evolucion"),
                c("progression", Kind.ROUTE, Group.LIBRARY, "Abrir mapa de progresión", "Open progression map",
                        "Etapas V1 a V4 y requisitos conocidos.", "Stages V1 to V4 and known requirements.",
                        "progresion etapa v1 v2 v3 v4 progression"),
                c("manual", Kind.ROUTE, Group.LIBRARY, "Abrir manual de campo", "Open field manual",
                        "Misiones, estados de trauma y protocolos, dentro de la biblioteca.",
                        "Missions, trauma states and protocols, inside the library.",
                        "manual campo misiones protocolo field manual missions protocol"),
                c("media", Kind.ROUTE, Group.LIBRARY, "Abrir sala multimedia", "Open media room",
                        "Evidencia audiovisual y reels.", "Audiovisual evidence and reels.",
                        "video reel imagen media evidencia"),
                c("references", Kind.ROUTE, Group.LIBRARY, "Abrir biblioteca visual", "Open visual library",
                        "Referencias externas declaradas.", "Declared external references.",
                        "referencia inspiracion fondo visual reference"),
                c("copypaste", Kind.ROUTE, Group.SYSTEM, "Abrir Mis Textos", "Open My Texts",
                        "Ranuras de CopyPasteMod y teclas de apertura.", "CopyPasteMod slots and open keys.",
                        "copypaste texto chat pegar copiar"),
                c("settings", Kind.ROUTE, Group.SYSTEM, "Abrir Ajustes", "Open Settings",
                        "Apariencia, audio, lectura, atajos y sistema.", "Visuals, audio, reading, hotkeys and system.",
                        "ajuste configuracion opciones settings config options"),
                c("diagnostics", Kind.ROUTE, Group.SYSTEM, "Abrir diagnóstico", "Open diagnostics",
                        "Salud del cliente y reparaciones.", "Client health and repairs.",
                        "diagnostico error fallo reparar diagnostics error repair"),
                // 5.70: lo que hasta ahora solo estaba en el pie de cada ficha.
                c("keys-toggle", Kind.TOGGLE, Group.SYSTEM, "Ayuda de teclas: mostrar u ocultar",
                        "Key hints: show or hide",
                        "La línea al pie de cada ficha que recuerda sus teclas.",
                        "The line at the foot of every screen that recalls its keys.",
                        "ayuda teclas atajos ayuda pantalla keys hints shortcuts"),
                c("typesearch-toggle", Kind.TOGGLE, Group.SYSTEM, "Escribir para buscar: encender o apagar",
                        "Type to search: on or off",
                        "El primer carácter escribe en el buscador sin hacer clic.",
                        "The first character types into the search box without a click.",
                        "buscar escribir buscador teclado search type keyboard"),
                c("command", Kind.ROUTE, Group.SYSTEM, "Perfiles y estado del cliente", "Client profiles and status",
                        "Perfiles y prioridades, dentro de Ajustes.", "Profiles and priorities, inside Settings.",
                        "comando perfil perfiles command profile"),
                c("music-toggle", Kind.TOGGLE, Group.SYSTEM, "Música: encender o apagar", "Music: on or off",
                        "Interruptor de música del cliente.", "Client music switch.",
                        "musica audio sonido music audio sound"),
                // Los tres viven en Ajustes > Visuales; la paleta no guarda
                // copias propias de su valor.
                c("contrast-toggle", Kind.TOGGLE, Group.SYSTEM, "Alto contraste: contorno de texto",
                        "High contrast: text outline",
                        "Refuerza el contorno de paneles y texto.", "Strengthens panel and text outlines.",
                        "contraste accesibilidad legibilidad contrast accessibility readability"),
                c("auto-contrast-toggle", Kind.TOGGLE, Group.SYSTEM, "Contraste automático: encender o apagar",
                        "Auto contrast: on or off",
                        "Mínimos de oscuridad detrás del texto.", "Minimum darkness behind text.",
                        "contraste automatico fondo legibilidad auto contrast"),
                c("flashes-toggle", Kind.TOGGLE, Group.SYSTEM, "Reducir destellos: encender o apagar",
                        "Reduce flashes: on or off",
                        "Prioridad sobre interferencias y cambios de luminancia.", "Priority over interference and luminance changes.",
                        "destellos flashes epilepsia fotosensibilidad luminancia"));
    }

    /**
     * Filtro de la paleta.
     *
     * Sin texto devuelve el orden declarado; con texto puntúa como cualquier otro
     * indice de SIEGE: prefijo del título, palabra completa y aparición en el
     * detalle o en las palabras clave.
     */
    public static List<Command> search(String query, boolean spanish, int limit) {
        String q = SiegeOperationsIndex.normalize(query);
        List<Command> source = all();
        // La paleta puede mostrar el catalogo entero; el limite real lo pone la
        // pantalla, que recorta a las filas visibles. El tope acompania al
        // catalogo: uno fijo recortaba en silencio las acciones nuevas.
        int cap = Math.max(1, Math.min(source.size(), limit));
        if (q.isBlank()) return source.subList(0, Math.min(cap, source.size()));
        String[] terms = q.split(" ");
        record Ranked(Command command, int score) { }
        List<Ranked> ranked = new ArrayList<>();
        for (Command command : source) {
            int score = 0;
            boolean complete = true;
            for (String term : terms) {
                if (term.isEmpty()) continue;
                int termScore = score(command, term, spanish);
                if (termScore == 0) {
                    // "audio sonido" exige las dos palabras: media coincidencia
                    // llena la lista de acciones que no tienen que ver.
                    complete = false;
                    break;
                }
                score += termScore;
            }
            if (complete && score > 0) ranked.add(new Ranked(command, score));
        }
        ranked.sort(Comparator.comparingInt(Ranked::score).reversed()
                .thenComparing(r -> SiegeOperationsIndex.normalize(r.command().title(spanish)))
                .thenComparing(r -> r.command().id()));
        List<Command> out = new ArrayList<>();
        for (Ranked r : ranked) {
            if (out.size() >= cap) break;
            out.add(r.command());
        }
        return List.copyOf(out);
    }

    private static int score(Command command, String query, boolean spanish) {
        String title = SiegeOperationsIndex.normalize(command.title(spanish));
        String detail = SiegeOperationsIndex.normalize(command.detail(spanish));
        String keywords = SiegeOperationsIndex.normalize(command.keywords());
        int score = 0;
        if (title.equals(query)) score += 120;
        else if (title.startsWith(query)) score += 90;
        else if (title.contains(query)) score += 60;
        if (startsWithWord(keywords, query)) score += 45;
        else if (keywords.contains(query)) score += 25;
        if (detail.contains(query)) score += 15;
        return score;
    }

    /**
     * La palabra clave aparece como palabra suelta y no dentro de otra.
     *
     * Importa el borde derecho: sin el, "contraste" no se encontraba porque
     * "contrast" esta dentro de "contraste" sin llegar al final de la cadena.
     */
    private static boolean startsWithWord(String haystack, String needle) {
        int from = 0;
        while (true) {
            int at = haystack.indexOf(needle, from);
            if (at < 0) return false;
            boolean leftEdge = at == 0 || haystack.charAt(at - 1) == ' ';
            int end = at + needle.length();
            boolean rightEdge = end == haystack.length() || haystack.charAt(end) == ' ';
            if (leftEdge && rightEdge) return true;
            from = at + 1;
        }
    }

    /** Accion por identificador; {@code null} si no existe. */
    public static Command byId(String id) {
        if (id == null) return null;
        for (Command command : all()) if (command.id().equals(id)) return command;
        return null;
    }

    private static Command c(String id, Kind kind, Group group, String es, String en,
                             String detailEs, String detailEn, String keywords) {
        return new Command(id, kind, group, es, en, detailEs, detailEn, keywords);
    }
}
