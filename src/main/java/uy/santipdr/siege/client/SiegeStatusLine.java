package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;

/**
 * Estado del cliente en una sola linea, igual en todas las pantallas.
 *
 * Antes cada superficie inventaba su resumen: la portada mostraba perfil y
 * escena, ajustes mostraba perfil y volumen, el diagnostico mostraba su propio
 * conteo, y la ficha de Intel no mostraba nada. El jugador tenia que entrar y
 * salir de tres pantallas para saber si el audio estaba silenciado o si habia
 * un fallo registrado.
 *
 * Este modelo no dibuja: arma la lista de tramos con su color y su prioridad,
 * para que la tira de mando, el pie de una ficha o el panel de diagnostico
 * muestren exactamente los mismos datos en el mismo orden. La prioridad decide
 * que se descarta cuando el ancho alcanza para tres de siete tramos: primero
 * los estados que el jugador olvida (silencio, movimiento reducido, fallos),
 * despues los numeros.
 *
 * Es independiente de Minecraft: se prueba sin ventana ni GPU.
 */
public final class SiegeStatusLine {
    /** Un tramo de la linea: texto y color. */
    public record Segment(String text, int accent) { }

    /**
     * Datos de entrada.
     *
     * @param version version del mod ("5.70.0" o "DEV")
     * @param faults fallos registrados en la sesion
     * @param readiness porcentaje del diagnostico (0-100)
     * @param audible el audio esta sonando ahora
     * @param volume volumen de musica en uso
     * @param silenced silencio temporal (F8) activo
     * @param silenceLeft segundos que quedan de silencio
     * @param muted el audio esta apagado en ajustes
     * @param reducedMotion movimiento reducido activo
     * @param highContrast alto contraste activo
     * @param intel cantidad de expedientes
     * @param texts ranuras con texto en la libreta
     */
    public record Fields(String version, int faults, int readiness, boolean audible,
                         int volume, boolean silenced, long silenceLeft, boolean muted,
                         boolean reducedMotion, boolean highContrast, boolean intel, int texts) { }

    private SiegeStatusLine() { }

    /**
     * Tramos en orden de lectura, con los estados olvidables primero.
     *
     * Devuelve la lista completa; cada consumidor decide cuantos entran con
     * {@link #fit(List, int, WidthMeasure)}.
     */
    public static List<Segment> segments(boolean spanish, Fields f) {
        List<Segment> out = new ArrayList<>();
        if (f == null) return out;
        String version = f.version() == null || f.version().isBlank() ? "DEV" : f.version();

        // 1. Estados que no se ven en ningun otro lado.
        if (f.muted()) {
            out.add(new Segment(spanish ? "AUDIO APAGADO" : "AUDIO OFF", SiegeTheme.RED));
        } else if (f.silenced()) {
            long left = Math.max(0L, f.silenceLeft());
            out.add(new Segment(left > 0L
                    ? (spanish ? "SILENCIO " + left + "s" : "MUTED " + left + "s")
                    : (spanish ? "SILENCIO" : "MUTED"), SiegeTheme.ORANGE));
        } else if (f.audible()) {
            out.add(new Segment((spanish ? "MÚSICA " : "MUSIC ") + clamp(f.volume()) + "%", SiegeTheme.GOLD));
        }
        if (f.reducedMotion()) {
            out.add(new Segment(spanish ? "MOVIMIENTO REDUCIDO" : "REDUCED MOTION", SiegeTheme.BLUE));
        }
        if (f.highContrast()) {
            out.add(new Segment(spanish ? "ALTO CONTRASTE" : "HIGH CONTRAST", SiegeTheme.BLUE));
        }

        // 2. Salud: fallos propios antes que el porcentaje, que sin fallos es 100.
        if (f.faults() > 0) {
            out.add(new Segment((spanish ? "FALLOS " : "FAULTS ") + f.faults(), SiegeTheme.RED));
        }
        out.add(new Segment((spanish ? "PREPARACIÓN " : "READINESS ") + clamp(f.readiness()) + "%",
                f.readiness() >= 90 ? SiegeTheme.GREEN
                        : f.readiness() >= 60 ? SiegeTheme.GOLD : SiegeTheme.RED));

        // 3. Numeros de contenido: informan, no urgen.
        out.add(new Segment("INTEL " + (f.intel() ? (spanish ? "DISPONIBLE" : "READY")
                : (spanish ? "VACÍO" : "EMPTY")), SiegeTheme.CYAN));
        out.add(new Segment((spanish ? "TEXTOS " : "TEXTS ") + Math.max(0, f.texts()), SiegeTheme.CYAN));
        out.add(new Segment("v" + version, SiegeTheme.MUTED));
        return out;
    }

    /** Cuantos tramos entran en un ancho dado. */
    public static List<Segment> fit(List<Segment> all, int width, WidthMeasure measure) {
        List<Segment> out = new ArrayList<>();
        if (all == null || all.isEmpty() || measure == null) return out;
        int used = 0;
        for (Segment segment : all) {
            int cost = measure.width(segment.text()) + (out.isEmpty() ? 0 : SEPARATOR_WIDTH);
            if (used + cost > width) break;
            out.add(segment);
            used += cost;
        }
        return out;
    }

    /** Ancho del separador " · " a la fuente por defecto del menu. */
    public static final int SEPARATOR_WIDTH = 8;

    /**
     * Texto concatenado de los tramos que entran.
     *
     * Se usa donde solo se dibuja una cadena (un pie de una linea) y no hace
     * falta pintar cada tramo con su color.
     */
    public static String join(List<Segment> segments) {
        StringBuilder text = new StringBuilder();
        for (Segment segment : segments) {
            if (text.length() > 0) text.append("  ·  ");
            text.append(segment.text());
        }
        return text.toString();
    }

    /** El tramo mas urgente, o vacio si todo esta en orden. */
    public static String alert(boolean spanish, Fields f) {
        if (f == null) return "";
        if (f.muted()) return spanish ? "Audio apagado en ajustes" : "Audio off in settings";
        if (f.silenced()) return spanish ? "Silencio temporal activo (F8)" : "Temporary silence on (F8)";
        if (f.faults() > 0) return spanish
                ? "Hay fallos registrados en la sesión"
                : "Faults were recorded this session";
        return "";
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(100, value));
    }

    /** Medidor de ancho de texto inyectable: mantiene el modelo libre de Minecraft. */
    public interface WidthMeasure {
        int width(String text);
    }
}
