import uy.santipdr.siege.client.SiegeFaults;

/**
 * Registro de fallos tragados: corto, ordenado y sin rutas del disco.
 *
 * Se compila sin Minecraft porque la clase no toca el juego: solo guarda los
 * ultimos errores para que el informe de diagnostico pueda nombrarlos.
 */
public final class FaultsTest {
    private static int checks;

    public static void main(String[] args) {
        basics();
        ring();
        text();
        System.out.println("FaultsTest: " + checks + " chequeos OK");
    }

    private static void basics() {
        SiegeFaults.clear();
        check(SiegeFaults.size() == 0, "arranca vacio");
        check(SiegeFaults.total() == 0, "total en cero");

        SiegeFaults.record("MUS", new IllegalStateException("sin audio"));
        check(SiegeFaults.size() == 1, "se anota un fallo");
        check(SiegeFaults.total() == 1, "el total sube");
        check(SiegeFaults.recent().get(0).where().equals("MUS"), "guarda el lugar");
        check(SiegeFaults.recent().get(0).message().contains("sin audio"), "guarda el mensaje");

        // Sin excepcion: vale un motivo escrito a mano.
        SiegeFaults.record("CFG", "no se pudo guardar");
        check(SiegeFaults.recent().get(0).where().equals("CFG"), "el ultimo va primero");

        // Lugar vacio: no se pierde el aviso, cae en GEN.
        SiegeFaults.record("  ", "sin contexto");
        check(SiegeFaults.recent().get(0).where().equals("GEN"), "lugar vacio cae en GEN");
    }

    private static void ring() {
        SiegeFaults.clear();
        for (int i = 0; i < SiegeFaults.KEEP + 6; i++) {
            SiegeFaults.record("PCM", "fallo " + i);
        }
        check(SiegeFaults.size() == SiegeFaults.KEEP, "el anillo no crece sin limite");
        check(SiegeFaults.total() == SiegeFaults.KEEP + 6, "el total cuenta todos");
        check(SiegeFaults.recent().get(0).message().equals("fallo " + (SiegeFaults.KEEP + 5)),
                "el mas reciente queda primero");

        // Lugares distintos sin repetir: el informe no dice MUS cinco veces.
        SiegeFaults.clear();
        for (int i = 0; i < 5; i++) SiegeFaults.record("MUS", "x");
        SiegeFaults.record("CFG", "y");
        check(SiegeFaults.places().size() == 2, "los lugares no se repiten");
        check(SiegeFaults.places().get(0).equals("CFG"), "el lugar mas reciente va primero");
    }

    private static void text() {
        SiegeFaults.clear();
        SiegeFaults.record("MUS", new RuntimeException());
        check(SiegeFaults.recent().get(0).message().equals("RuntimeException"),
                "sin mensaje queda el tipo de error");

        String home = System.getProperty("user.home", "");
        if (!home.isEmpty()) {
            SiegeFaults.clear();
            SiegeFaults.record("PAT", new java.io.IOException("no puedo abrir " + home + "/config"));
            check(!SiegeFaults.recent().get(0).message().contains(home),
                    "la ruta del jugador se recorta a ~");
        }

        SiegeFaults.clear();
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 400; i++) longText.append('x');
        SiegeFaults.record("MUS", new IllegalStateException(longText.toString()));
        check(SiegeFaults.recent().get(0).message().length() <= 130, "el mensaje se acota");
    }

    private static void check(boolean value, String what) {
        checks++;
        if (!value) throw new AssertionError(what);
    }
}
