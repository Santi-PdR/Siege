package uy.santipdr.siege.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

/**
 * Recorte de texto con puntos suspensivos, en un solo lugar.
 *
 * Dieciocho pantallas tenian su propia copia del mismo metodo, con tres
 * variantes que se comportaban distinto en los bordes (una devolvia la cadena
 * vacia con ancho 0, otra un caracter suelto, otra recortaba sin puntos). Como
 * el resultado decide que texto se ve, la diferencia se notaba: en un panel
 * angosto una fila mostraba "…" y la de al lado "Mens…".
 *
 * Reglas, ahora unicas:
 * - ancho no positivo: cadena vacia (no hay lugar para nada);
 * - si el texto entra, se devuelve tal cual, sin tocar;
 * - si no entra, se recorta por palabras y se cierra con "…", y si ni el punto suspensivo
 *   entra, se recorta sin el (mejor un carácter que un signo de la nada).
 */
public final class SiegeTextFit {
    private static final String ELLIPSIS = "…";
    private static final java.util.Set<String> LINKS = java.util.Set.of(
            "de", "del", "la", "las", "el", "los", "en", "y", "a", "al", "con", "que", "un", "una", "por", "para", "o",
            "the", "of", "in", "and", "an", "to", "for", "with", "on", "or", "that");

    private SiegeTextFit() { }

    /** Recorta con la fuente del cliente. */
    public static String cut(String value, int width) {
        return cut(font(), value, width);
    }

    /** Recorta con una fuente explicita: util en pruebas y en pantallas con otra fuente. */
    public static String cut(Font font, String value, int width) {
        if (value == null || value.isEmpty() || width <= 0) return "";
        if (font == null) return value;
        if (font.width(value) <= width) return value;
        int ellipsis = font.width(ELLIPSIS);
        if (width <= ellipsis) return font.plainSubstrByWidth(value, width);
        String kept = font.plainSubstrByWidth(value, width - ellipsis);
        // Mejor perder una palabra que ensenar tres letras de ella, salvo que
        // retroceder hasta el espacio se lleve la mitad del texto.
        int space = kept.lastIndexOf(' ');
        if (space > kept.length() / 2 && value.charAt(kept.length()) != ' ') kept = kept.substring(0, space);
        return trimmed(withoutLink(trimmed(kept))) + ELLIPSIS;
    }

    /** «Combate en el…» queda en «Combate…»: un articulo suelto no anuncia nada. */
    private static String withoutLink(String value) {
        String text = value;
        for (int space = text.lastIndexOf(' '); space > 3; space = text.lastIndexOf(' ')) {
            if (!LINKS.contains(text.substring(space + 1))) break;
            text = text.substring(0, space);
        }
        return text;
    }

    /**
     * Frases enteras: las que quepan completas, sin puntos suspensivos. Una
     * bajada de pantalla se entiende con su primera frase y no con media segunda.
     */
    public static String sentences(String value, int width) {
        return whole(font(), value, width, ". ", ".");
    }

    /** Datos separados por « · »: se muestran los que quepan enteros. */
    public static String records(String value, int width) {
        return whole(font(), value, width, " · ", "");
    }

    /** Ejemplos separados por comas: los que quepan enteros y «…». */
    public static String examples(Font font, String value, int width) {
        return whole(font, value, width, ", ", ELLIPSIS);
    }

    /** Reparte un rotulo en dos renglones; solo el segundo puede recortarse. */
    public static String[] twoLines(Font font, String value, int width) {
        if (value == null || font == null || width <= 0 || font.width(value) <= width)
            return new String[] {cut(font, value, width)};
        String first = font.plainSubstrByWidth(value, width);
        int space = value.charAt(first.length()) == ' ' ? first.length() : first.lastIndexOf(' ');
        if (space <= 0) return new String[] {cut(font, value, width)};
        String head = value.substring(0, space);
        String tail = value.substring(space + 1);
        // «01 · Eternal» parte en el dato, no deja el separador colgando.
        if (head.endsWith(" ·")) head = head.substring(0, head.length() - 2);
        if (tail.startsWith("· ")) tail = tail.substring(2);
        return new String[] {head, cut(font, tail, width)};
    }

    private static String whole(Font font, String value, int width, String separator, String ending) {
        if (value == null || value.isEmpty() || width <= 0) return "";
        if (font == null || font.width(value) <= width) return value;
        for (int end = value.lastIndexOf(separator); end > 0; end = value.lastIndexOf(separator, end - 1)) {
            String kept = value.substring(0, end) + ending;
            if (font.width(kept) <= width) return kept;
        }
        return cut(font, value, width);
    }

    /** Un separador suelto antes de los puntos no dice nada. */
    private static String trimmed(String value) {
        String text = value;
        while (!text.isEmpty() && " ·,;:-—/".indexOf(text.charAt(text.length() - 1)) >= 0)
            text = text.substring(0, text.length() - 1);
        return text.isEmpty() ? value : text;
    }

    /** Recorta sin agregar puntos: para textos donde el corte ya se entiende. */
    public static String cutPlain(String value, int width) {
        return cutPlain(font(), value, width);
    }

    public static String cutPlain(Font font, String value, int width) {
        if (value == null || value.isEmpty() || width <= 0) return "";
        if (font == null) return value;
        return font.width(value) <= width ? value : font.plainSubstrByWidth(value, width);
    }

    private static Font font() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft == null ? null : minecraft.font;
    }
}
