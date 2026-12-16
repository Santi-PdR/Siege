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
 * - si no entra, se recorta y se cierra con "…", y si ni el punto suspensivo
 *   entra, se recorta sin el (mejor un carácter que un signo de la nada).
 */
public final class SiegeTextFit {
    private static final String ELLIPSIS = "…";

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
        return font.plainSubstrByWidth(value, width - ellipsis) + ELLIPSIS;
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
