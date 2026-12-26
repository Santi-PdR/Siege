package uy.santipdr.siege.client;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Memoria de consulta del archivo.
 *
 * Volver a un expediente que se estaba leyendo y encontrar el texto arriba del
 * todo obliga a buscar otra vez el párrafo. El archivo recuerda en qué renglón
 * quedó cada ficha y cuál fue la última consultada, mientras la partida siga
 * abierta: es la misma libreta que un archivero deja sobre la mesa.
 */
final class SiegeReadingTrail {
    private static final int REMEMBERED = 24;
    private static final Map<String, Integer> OFFSETS = new LinkedHashMap<>();
    private static String lastId = "";

    private SiegeReadingTrail() { }

    /** Anota la ficha abierta: pasa a ser la última consultada. */
    static void opened(String id) {
        if (id == null || id.isBlank()) return;
        lastId = id;
    }

    /** Guarda el renglón donde quedó la lectura. */
    static void remember(String id, int offset) {
        if (id == null || id.isBlank() || offset < 0) return;
        OFFSETS.remove(id);
        OFFSETS.put(id, offset);
        while (OFFSETS.size() > REMEMBERED) {
            String oldest = OFFSETS.keySet().iterator().next();
            OFFSETS.remove(oldest);
        }
    }

    /** Renglón recordado, o 0 si es la primera consulta. */
    static int offsetFor(String id) {
        return id == null ? 0 : Math.max(0, OFFSETS.getOrDefault(id, 0));
    }

    static String last() { return lastId; }
}
