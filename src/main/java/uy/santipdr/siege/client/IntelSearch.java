package uy.santipdr.siege.client;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** Literal search; parsing is performed once per query, never once per dossier. */
public final class IntelSearch {
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern SPACES = Pattern.compile("[\\s\\p{Z}]+");
    private static final Pattern NUMBERS = Pattern.compile("(?<=\\d)[,._'’](?=\\d)");
    private IntelSearch() { }
    static String normalize(String value) {
        if (value == null) return "";
        String text = Normalizer.normalize(value, Normalizer.Form.NFKD);
        text = MARKS.matcher(text).replaceAll("").toLowerCase(Locale.ROOT);
        text = NUMBERS.matcher(text).replaceAll("");
        return SPACES.matcher(text.replace('−', ' ').replace('–', ' ').replace('—', ' ').replace('-', ' ')
                .replace("\u200B", "").replace("\uFEFF", "")).replaceAll(" ").trim();
    }
    public static boolean matches(String query, String content) { return compile(query).test(content); }

    public static Predicate<String> compile(String query) {
        List<Term> terms = terms(query);
        return content -> strict(normalize(content), terms);
    }

    /**
     * Pasada tolerante, **sólo** para cuando la exacta no encontró nada.
     *
     * Acepta un error de tipeo por palabra de cuatro letras o más: así «artillro»
     * o «nucleoo» siguen encontrando la ficha. No se mezcla con la búsqueda
     * normal porque una lista con aproximaciones de más es peor que una vacía: la
     * pantalla decide cuándo usarla y lo avisa.
     */
    public static boolean matchesLoose(String query, String content) {
        return compileLoose(query).test(content);
    }

    public static Predicate<String> compileLoose(String query) {
        List<Term> terms = terms(query);
        return content -> {
            String haystack = normalize(content);
            return strict(haystack, terms) || tolerant(haystack, terms);
        };
    }

    private static boolean strict(String haystack, List<Term> terms) {
        for (Term term : terms) {
            boolean present = haystack.contains(term.value());
            if (term.excluded() ? present : !present) return false;
        }
        return true;
    }

    private static boolean tolerant(String haystack, List<Term> terms) {
        if (terms.isEmpty()) return false;
        for (Term term : terms) {
            boolean present = near(haystack, term.value());
            if (term.excluded() ? present : !present) return false;
        }
        return true;
    }

    /** ¿Aparece la palabra, o algo a un solo error de distancia? */
    static boolean near(String haystack, String needle) {
        if (haystack.contains(needle)) return true;
        if (needle.length() < 4) return false;
        for (String word : haystack.split(" ")) {
            if (word.isEmpty()) continue;
            if (Math.abs(word.length() - needle.length()) <= 1 && oneEditApart(word, needle)) return true;
        }
        return false;
    }

    /** Distancia de edición de a lo sumo uno (inserción, borrado o cambio). */
    static boolean oneEditApart(String a, String b) {
        if (a.equals(b)) return true;
        int la = a.length(), lb = b.length();
        if (Math.abs(la - lb) > 1) return false;
        int i = 0, j = 0, edits = 0;
        while (i < la && j < lb) {
            if (a.charAt(i) == b.charAt(j)) { i++; j++; continue; }
            if (++edits > 1) return false;
            if (la > lb) i++;
            else if (lb > la) j++;
            else { i++; j++; }
        }
        return edits + (la - i) + (lb - j) <= 1;
    }
    private static List<Term> terms(String query) {
        String raw = query == null ? "" : query;
        raw = raw.replace('“', '"').replace('”', '"').replace('«', '"').replace('»', '"');
        List<Term> result = new ArrayList<>();
        StringBuilder token = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if (ch == '"') { quoted = !quoted; continue; }
            if ((Character.isWhitespace(ch) || Character.isSpaceChar(ch)) && !quoted) {
                add(result, token); token.setLength(0);
            } else token.append(ch);
        }
        add(result, token); // Also flush a phrase with an unfinished closing quote.
        return List.copyOf(result);
    }
    private static void add(List<Term> terms, StringBuilder token) {
        String raw = token.toString();
        boolean excluded = raw.startsWith("!");
        String value = normalize(excluded ? raw.substring(1) : raw);
        if (value.isEmpty()) return;
        Term term = new Term(value, excluded);
        if (!terms.contains(term)) terms.add(term);
    }
    private record Term(String value, boolean excluded) { }
}
