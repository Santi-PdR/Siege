import net.minecraft.client.gui.Font;
import uy.santipdr.siege.client.SiegeTextFit;
import uy.santipdr.siege.client.SiegeUiText;

/**
 * 5.67: un solo recorte de texto y un solo idioma para todo el cliente.
 *
 * El recorte decide qué se ve en paneles angostos, así que sus bordes importan:
 * con ancho 0 no hay texto, un texto que entra se ve completo, y uno que no
 * entra termina en "…" sin perder el último carácter útil.
 */
public final class TextFitTest {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    public static void main(String[] args) {
        // La fuente de pruebas mide 6 px por carácter.
        Font font = new Font();

        check(SiegeTextFit.cut(font, null, 40).isEmpty(), "null no rompe");
        check(SiegeTextFit.cut(font, "texto", 0).isEmpty(), "ancho 0 no muestra nada");
        check(SiegeTextFit.cut(font, "texto", -5).isEmpty(), "ancho negativo tampoco");
        check(SiegeTextFit.cut(font, "texto", 60).equals("texto"), "lo que entra se ve completo");
        check(SiegeTextFit.cut(font, "texto largo", 30).endsWith("…"), "lo que no entra termina en puntos");
        check(SiegeTextFit.cut(font, "texto largo", 30).length() * 6 <= 30 + 6, "el recorte no se pasa del ancho");
        // Con menos ancho que el propio punto suspensivo no se agrega uno suelto.
        check(!SiegeTextFit.cut(font, "texto largo", 4).endsWith("…"), "sin lugar para puntos no se agregan");
        check(SiegeTextFit.cutPlain(font, "texto largo", 30).length() * 6 <= 30, "recorte sin puntos respeta el ancho");
        check(SiegeTextFit.cutPlain(font, "abc", 100).equals("abc"), "sin puntos tambien respeta lo que entra");

        // El idioma sale de un solo lugar y no explota sin cliente.
        boolean spanish = SiegeUiText.spanish();
        String text = SiegeUiText.of("hola", "hello");
        check(spanish ? text.equals("hola") : text.equals("hello"), "el idioma es coherente: " + text);

        System.out.println("SIEGE 5.67 recorte de texto e idioma unicos pasaron");
    }
}
