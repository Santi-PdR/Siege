package uy.santipdr.siege.client;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Search index for routes and information that actually belong in SIEGE Operations. */
public final class SiegeOperationsIndex {
    public enum Kind { ROUTE, INTEL, KNOWLEDGE }
    public enum Route {
        BRIEFING, ATLAS, RACES, PROGRESSION, THREATS, MEDIA,
        DEPLOYMENT, INTEL, KNOWLEDGE, ARCHIVE, ARMORY, FIELD_MANUAL,
        COMMAND, DIAGNOSTICS, SETTINGS, BACKGROUNDS
    }

    public record Entry(Kind kind, String id, String title, String subtitle,
                        String keywords, Route route, IntelEntry intel, String knowledgeId) {
        public Entry {
            id = id == null ? "" : id;
            title = title == null ? "" : title;
            subtitle = subtitle == null ? "" : subtitle;
            keywords = keywords == null ? "" : keywords;
            knowledgeId = knowledgeId == null ? "" : knowledgeId;
        }
    }

    private SiegeOperationsIndex() { }

    /**
     * The whole index used to be rebuilt (and every keyword string re-joined)
     * on each keystroke in the Operations search box. Entries are immutable
     * records, so the list is memoised once per language.
     */
    private static final List<Entry>[] ALL_CACHE = createAllCache();

    @SuppressWarnings("unchecked")
    private static List<Entry>[] createAllCache() {
        return (List<Entry>[]) new List<?>[2];
    }

    public static synchronized List<Entry> all(boolean spanish) {
        int slot = spanish ? 0 : 1;
        List<Entry> cached = ALL_CACHE[slot];
        if (cached != null) return cached;
        List<Entry> out = new ArrayList<>();
        addVisibleRoutes(out, spanish);

        for (IntelEntry intel : IntelCatalog.files()) {
            IntelEntry.IntelText text = intel.text(spanish);
            String keywords = String.join(" ", intel.category(), intel.hp(), text.origin(), text.armament(),
                    text.variants(), text.status(), text.description(), text.advisory());
            out.add(new Entry(Kind.INTEL, intel.code(), intel.name(),
                    spanish ? "Unidad / amenaza" : "Unit / threat",
                    keywords, Route.INTEL, intel, ""));
        }

        for (SiegeKnowledgeData.Entry knowledge : SiegeKnowledgeRegistry.entries()) {
            out.add(new Entry(Kind.KNOWLEDGE, knowledge.id(), knowledge.title(spanish),
                    knowledge.domain().label(spanish),
                    SiegeKnowledgeRegistry.searchable(knowledge, spanish), Route.ATLAS, null, knowledge.id()));
        }
        List<Entry> built = List.copyOf(out);
        ALL_CACHE[slot] = built;
        return built;
    }

    public static List<Entry> search(String query, boolean spanish, int limit) {
        int safeLimit = Math.max(1, Math.min(12, limit));
        String q = normalize(query);
        if (q.isBlank()) return List.of();
        record Ranked(Entry entry, int score) { }
        List<Ranked> ranked = new ArrayList<>();
        for (Entry entry : all(spanish)) {
            int score = score(entry, q, spanish);
            if (score > 0) ranked.add(new Ranked(entry, score));
        }
        ranked.sort(Comparator.comparingInt(Ranked::score).reversed()
                .thenComparing(r -> normalize(r.entry().title())).thenComparing(r -> r.entry().id()));
        return ranked.stream().limit(safeLimit).map(Ranked::entry).toList();
    }

    /**
     * Texto ya normalizado por entrada.
     *
     * La busqueda corria normalize() sobre cuatro campos de cada una de las 149
     * entradas por cada tecla: NFD + dos regex, alrededor de 600 normalizaciones
     * por pulsacion. Las entradas son inmutables, asi que se precalcula una vez
     * por idioma y por teclado solo se recorre el texto.
     */
    private record Needles(String id, String title, String subtitle, String keywords, String haystack) { }

    private static final java.util.Map<String, Needles>[] NEEDLE_CACHE = createNeedleCache();

    @SuppressWarnings("unchecked")
    private static java.util.Map<String, Needles>[] createNeedleCache() {
        return (java.util.Map<String, Needles>[]) new java.util.Map<?, ?>[2];
    }

    private static Needles needles(Entry entry, boolean spanish) {
        int slot = spanish ? 0 : 1;
        java.util.Map<String, Needles> cache = NEEDLE_CACHE[slot];
        if (cache == null) {
            cache = new java.util.concurrent.ConcurrentHashMap<>();
            NEEDLE_CACHE[slot] = cache;
        }
        Needles cached = cache.get(entry.id());
        if (cached != null) return cached;
        String id = normalize(entry.id());
        String title = normalize(entry.title());
        String subtitle = normalize(entry.subtitle());
        String keywords = normalize(entry.keywords());
        Needles built = new Needles(id, title, subtitle, keywords,
                id + " " + title + " " + subtitle + " " + keywords);
        cache.put(entry.id(), built);
        return built;
    }

    private static int score(Entry entry, String query, boolean spanish) {
        Needles n = needles(entry, spanish);
        String id = n.id(), title = n.title(), subtitle = n.subtitle(), keywords = n.keywords();
        if (id.equals(query) || title.equals(query)) return 140;
        if (id.startsWith(query)) return 125;
        if (title.startsWith(query)) return 115;
        if (title.contains(query)) return 95;
        if (id.contains(query)) return 85;
        if (subtitle.contains(query)) return 70;
        if (keywords.contains(query)) return 45;
        String[] tokens = query.split("\\s+");
        int matched = 0;
        String haystack = n.haystack();
        for (String token : tokens) if (!token.isBlank() && haystack.contains(token)) matched++;
        return matched == tokens.length && matched > 0 ? 28 + matched * 4 : 0;
    }

    private static void addVisibleRoutes(List<Entry> out, boolean es) {
        routeIfVisible(out, Route.BRIEFING, "BRIEFING",
                es ? "Primeros pasos para empezar" : "First steps for getting started",
                "start empezar newcomer nuevo beginner principiante basics básico survival supervivencia");
        routeIfVisible(out, Route.ATLAS, "ATLAS",
                es ? "Razas, progresión, sistemas y objetos" : "Races, progression, systems and items",
                "atlas knowledge conocimiento wiki encyclopedia enciclopedia systems sistemas trials executors reliquias items objetos");
        routeIfVisible(out, Route.RACES, es ? "ATLAS DE RAZAS" : "RACE ATLAS",
                es ? "Rarezas, razas y variantes" : "Rarities, races and variants",
                "race races raza razas rarity rareza obsainan fabled eternal saiyan ghoul subhuman cyborg human progression progresion");
        routeIfVisible(out, Route.PROGRESSION, es ? "PROGRESIÓN" : "PROGRESSION",
                es ? "V1→V4, rutas especiales y Trials" : "V1→V4, special routes and Trials",
                "progression progresion v1 v2 v3 v4 trials transformations transformaciones ghoul saiyan");
        routeIfVisible(out, Route.THREATS, es ? "AMENAZAS" : "THREATS",
                es ? "Unidades, Executores y bosses" : "Units, Executors and bosses",
                "threat threats amenaza amenazas dossier unit unidad boss bosses executor ejecutor raid event evento intel");
        routeIfVisible(out, Route.MEDIA, es ? "MULTIMEDIA" : "MEDIA",
                es ? "Música, ambientes y fondos" : "Music, moods and backgrounds",
                "media multimedia music musica soundtrack background fondo dvn dummies noobs gallery galeria");
        routeIfVisible(out, Route.DEPLOYMENT, es ? "DESPLIEGUE" : "DEPLOYMENT",
                es ? "Entrar al servidor oficial" : "Join the official server",
                "server servidor online offline ping latency latencia connect conectar destino compatibility compatibilidad");
        routeIfVisible(out, Route.INTEL, "INTEL", es ? "Dossiers de unidades y amenazas" : "Unit and threat dossiers",
                "dossier unit unidad advanced avanzado tank boss elite super unknown threat hp armament");
        routeIfVisible(out, Route.KNOWLEDGE, es ? "ENCICLOPEDIA" : "ENCYCLOPEDIA",
                es ? "Información actual del servidor" : "Current server information",
                "knowledge conocimiento server servidor raza trial executor item reliquia");
        routeIfVisible(out, Route.FIELD_MANUAL, es ? "MANUAL DE CAMPO" : "FIELD MANUAL",
                es ? "Heridas, muerte, misiones y protocolos" : "Injuries, death, missions and protocols",
                "downed mangled mutilated dismembered disfigured bleeding burned death muerte trauma states estados protocol mision");
    }

    private static void routeIfVisible(List<Entry> out, Route route, String title, String subtitle, String keywords) {
        if (SiegeCommandNetwork.isVisible(route)) route(out, route, title, subtitle, keywords);
    }

    private static void route(List<Entry> out, Route route, String title, String subtitle, String keywords) {
        out.add(new Entry(Kind.ROUTE, "route:" + route.name().toLowerCase(Locale.ROOT), title, subtitle, keywords, route, null, ""));
    }

    /**
     * Minusculas, sin acentos y sin signos, en una sola pasada.
     *
     * Antes eran NFD + dos regex por llamada. Ahora los diacriticos se
     * descartan mientras se copia el texto, y la busqueda precalcula el
     * resultado por entrada, asi que escribir no vuelve a normalizar nada.
     */
    static String normalize(String value) {
        if (value == null || value.isEmpty()) return "";
        // NFD parte "á" en "a" + acento: el acento se descarta en el recorrido
        // de abajo. Sin regex y sin volver a recorrer el texto.
        String decomposed = Normalizer.isNormalized(value, Normalizer.Form.NFD)
                ? value : Normalizer.normalize(value, Normalizer.Form.NFD);
        StringBuilder out = new StringBuilder(decomposed.length());
        boolean pendingSpace = false;
        for (int i = 0; i < decomposed.length(); i++) {
            char raw = decomposed.charAt(i);
            char lower = Character.toLowerCase(raw);
            if (lower == '\u00b7') {
                pendingSpace = out.length() > 0;
                continue;
            }
            // Marcas combinantes que quedaron del NFD: acentos, tildes, dieresis.
            int type = Character.getType(lower);
            if (type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK
                    || type == Character.ENCLOSING_MARK) {
                continue;
            }
            boolean keep = (lower >= 'a' && lower <= 'z') || (lower >= '0' && lower <= '9')
                    || lower == '?' || lower == '_' || lower == '-';
            if (keep) {
                if (pendingSpace && out.length() > 0) out.append(' ');
                pendingSpace = false;
                out.append(lower);
            } else if (out.length() > 0) {
                pendingSpace = true;
            }
        }
        return out.toString();
    }
}
