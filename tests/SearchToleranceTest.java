import uy.santipdr.siege.client.IntelSearch;

/** La búsqueda del menú tiene que encontrar con un error de tipeo y no inventar. */
public final class SearchToleranceTest {
    private static int checks;

    private static void hits(String query, String content) {
        checks++;
        if (!IntelSearch.matchesLoose(query, content))
            throw new AssertionError("no encontró \"" + query + "\" en \"" + content + "\"");
    }

    private static void misses(String query, String content) {
        checks++;
        if (IntelSearch.matchesLoose(query, content))
            throw new AssertionError("inventó \"" + query + "\" en \"" + content + "\"");
    }

    private static void fail(String message) {
        throw new AssertionError(message);
    }

    public static void main(String[] args) {
        hits("artillero", "El ARTILLERO dispara desde la loma");
        hits("artillro", "El artillero dispara desde la loma");   // una letra de menos
        hits("artilleroo", "El artillero dispara");               // una letra de más
        hits("nucleo", "El Núcleo interfiere la señal");          // sin acento
        hits("núcleo", "El nucleo interfiere la señal");          // con acento de más
        hits("sniper hp", "Sniper · AMENAZA 3/5 · HP 90");
        hits("\"ventana de respuesta\"", "La ventana de respuesta es de 0,1 s");
        misses("zapador", "El artillero dispara desde la loma");
        misses("tanque", "Sniper con rifle de precisión");
        // La pasada exacta sigue siendo exacta: sólo la tolerante adivina.
        if (IntelSearch.matches("artillro", "El artillero dispara")) fail("la búsqueda exacta no debe adivinar");
        misses("hp !90", "Sniper · HP 90");                        // la exclusión sigue mandando
        hits("hp !tanque", "Sniper · HP 90");                      // excluir algo que no está no estorba
        System.out.println("Búsqueda tolerante: " + checks + " comprobaciones (typos, acentos, frases y exclusiones)");
    }
}
