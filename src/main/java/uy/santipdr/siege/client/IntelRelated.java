package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;

/**
 * Lo que el archivo tiene escrito además de esta ficha.
 *
 * Un expediente de unidad no termina en sí mismo: la misma unidad aparece citada
 * en el manual de campo (las superunidades de Operation Exodus, por ejemplo),
 * tiene hermanas de clase con las que se compara y pertenece a un tablero de
 * amenazas donde se lee junto al resto. Antes esa relación existía en los datos
 * pero no en la pantalla, así que el lector tenía que salir y buscar a mano.
 *
 * Las referencias se calculan desde los datos, no se escriben a mano: si el
 * manual deja de citar una unidad, la referencia desaparece con ella.
 */
final class IntelRelated {
    private IntelRelated() { }

    /** De dónde viene la referencia; decide a qué pantalla lleva. */
    enum Kind {
        ARCHIVE, KNOWLEDGE, BOARD
    }

    /**
     * Una referencia pulsable.
     *
     * @param kind a dónde lleva
     * @param label rótulo ya compuesto para el lector
     * @param payload nombre que se lleva escrito a la otra sección
     */
    record Link(Kind kind, String label, String payload) { }

    private static final int MAX = 4;

    /**
     * Referencias de una ficha, en orden de cercanía: primero lo que ya habla de
     * esta unidad, después el tablero completo.
     *
     * Lo que viaja a la otra sección es el título del registro citado, no el
     * nombre de la unidad: así el buscador de destino abre en el registro que
     * hablaba de ella y no en una lista de coincidencias sueltas.
     */
    static List<Link> of(IntelEntry entry, boolean spanish) {
        List<Link> links = new ArrayList<>();
        if (entry == null) return links;
        String name = entry.name() == null ? "" : entry.name().strip();
        String manual = spanish ? "MANUAL DE CAMPO" : "FIELD MANUAL";
        String knowledge = spanish ? "ENCICLOPEDIA" : "ENCYCLOPEDIA";

        if (!name.isEmpty()) {
            // El manual cita unidades por su nombre en las misiones y protocolos.
            outer:
            for (SiegeArchiveData.Category category : SiegeArchiveData.Category.values()) {
                for (SiegeArchiveData.Entry cited : SiegeArchiveData.entries(category, name, spanish)) {
                    if (links.size() >= 2) break outer;
                    links.add(new Link(Kind.ARCHIVE,
                            manual + " · " + cited.title(spanish), cited.title(spanish)));
                }
            }
            // La enciclopedia explica sistemas que mencionan a la unidad.
            for (SiegeKnowledgeData.Entry cited : SiegeKnowledgeRegistry.search(name, spanish, 8)) {
                if (links.size() >= 2) break;
                links.add(new Link(Kind.KNOWLEDGE,
                        knowledge + " · " + cited.title(spanish), cited.title(spanish)));
            }
        }
        // El enlace al tablero completo se retiro: quien esta leyendo una amenaza
        // ya esta en el tablero, y esa linea no decia nada de esta ficha. Solo
        // quedan las citas reales (mision del manual, sistema de la enciclopedia);
        // si no hay ninguna, el bloque no se dibuja.
        return links.size() > MAX ? List.copyOf(links.subList(0, MAX)) : List.copyOf(links);
    }
}
