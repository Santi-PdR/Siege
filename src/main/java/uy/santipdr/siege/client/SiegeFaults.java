package uy.santipdr.siege.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Los fallos que el cliente se traga a proposito, pero anotados.
 *
 * El cliente tiene veinte {@code catch} vacios: audio que no arranca, un archivo
 * de configuracion que no se puede leer, un sonido que no existe. Tragarse la
 * excepcion es correcto -el juego tiene que seguir andando-, pero hasta ahora no
 * quedaba ningun rastro: cuando el jugador decia "no me suena la musica", el
 * diagnostico contestaba que todo estaba bien.
 *
 * Esta clase guarda los ultimos fallos con su contexto y su mensaje, sin
 * depender de Minecraft, para que el informe pueda contarlos y nombrarlos. Es un
 * anillo acotado: no crece sin limite y no toca el disco.
 */
public final class SiegeFaults {
    /** Cuantos fallos se recuerdan. Mas que esto es ruido, no informacion. */
    public static final int KEEP = 12;

    /** Un fallo con el lugar donde ocurrio y su mensaje. */
    public record Fault(String where, String message, long atMs) {
        @Override
        public String toString() {
            return where + ": " + message;
        }
    }

    private static final Deque<Fault> RECENT = new ArrayDeque<>();
    private static long total;

    private SiegeFaults() { }

    /**
     * Anota un fallo tragado.
     *
     * {@code where} es el nombre corto del lugar (MUS, PCM, CFG…), que es lo que
     * el jugador ve en el informe; nunca el nombre de una clase.
     */
    public static synchronized void record(String where, Throwable error) {
        total++;
        String message = error == null ? "sin detalle" : describe(error);
        RECENT.addFirst(new Fault(where == null || where.isBlank() ? "GEN" : where, message,
                System.currentTimeMillis()));
        while (RECENT.size() > KEEP) RECENT.removeLast();
    }

    /** Atajo cuando no hay excepcion: queda el motivo escrito a mano. */
    public static synchronized void record(String where, String message) {
        total++;
        RECENT.addFirst(new Fault(where == null || where.isBlank() ? "GEN" : where,
                message == null || message.isBlank() ? "sin detalle" : message,
                System.currentTimeMillis()));
        while (RECENT.size() > KEEP) RECENT.removeLast();
    }

    /** Los mas recientes primero. Copia: el llamador no puede tocar el anillo. */
    public static synchronized List<Fault> recent() {
        return new ArrayList<>(RECENT);
    }

    /** Cuantas veces fallo algo desde que arranco el juego. */
    public static synchronized long total() { return total; }

    public static synchronized int size() { return RECENT.size(); }

    /** Distintos lugares que fallaron, para no repetir el mismo aviso doce veces. */
    public static synchronized List<String> places() {
        List<String> out = new ArrayList<>();
        for (Fault fault : RECENT) if (!out.contains(fault.where())) out.add(fault.where());
        return out;
    }

    public static synchronized void clear() {
        RECENT.clear();
        total = 0;
    }

    /**
     * Mensaje corto y sin rutas absolutas.
     *
     * La ruta del disco de cada jugador no le sirve a nadie dentro de un informe
     * que se comparte; el tipo de error y su texto si.
     */
    /** Tope del texto que se guarda: entra en una linea del informe. */
    static final int MAX_TEXT = 120;

    static String describe(Throwable error) {
        String type = error.getClass().getSimpleName();
        String message = error.getMessage();
        if (message == null || message.isBlank()) return type;
        message = message.replace(System.getProperty("user.home", "\u0000"), "~");
        // El tope es del texto completo, no solo del mensaje: el tipo de error
        // se sumaba por fuera y el resultado se pasaba del ancho del informe.
        String full = type + ": " + message;
        if (full.length() > MAX_TEXT) full = full.substring(0, MAX_TEXT - 1) + "…";
        return full;
    }
}
