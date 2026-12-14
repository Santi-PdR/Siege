import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import uy.santipdr.siege.client.SiegeCopyPasteKeys;
import uy.santipdr.siege.client.SiegeKeyHints;
import uy.santipdr.siege.client.SiegeListKeys;
import uy.santipdr.siege.client.SiegeStatusLine;

/**
 * Ayuda de teclas y estado unico (5.70).
 *
 * Se compila sin pantallas: el resumen, el reparto por ancho y el modelo de
 * estado son logica pura. Lo que se cuida aca es que la ayuda nunca dibuje una
 * linea vacia ni pierda la tecla de cierre, y que el estado no invente tramos
 * cuando no hay datos.
 */
public final class KeyHintsTest {
    private static int checks;

    public static void main(String[] args) {
        summaries();
        fitting();
        drawing();
        status();
        System.out.println("KeyHintsTest: " + checks + " chequeos OK");
    }

    private static void summaries() {
        SiegeKeyHints.Keys keys = new SiegeKeyHints.Keys()
                .add("Enter", "abrir")
                .add("F1", "ver esta ayuda");
        equal(keys.size() == 2 ? 1 : 0, 1, "dos entradas");
        equal(keys.summary(true, 4), "Enter abrir · F1 ver esta ayuda", "resumen con separador");
        // Una entrada repetida no se duplica: la primera descripcion gana.
        keys.add("Enter", "otra cosa");
        equal(keys.size() == 2 ? 1 : 0, 1, "la tecla repetida no se duplica");
        // Ni etiquetas vacias ni nulas entran al panel.
        keys.add("", "sin tecla").add("Esc", "   ").add(null, "nada");
        equal(keys.size() == 2 ? 1 : 0, 1, "las entradas vacias se descartan");
        // add(boolean,...) es la puerta para las teclas que solo aplican a veces.
        keys.add(false, "Supr", "borrar");
        equal(keys.size() == 2 ? 1 : 0, 1, "la tecla condicional apagada no entra");
        keys.add(true, "Supr", "borrar");
        equal(keys.size() == 3 ? 1 : 0, 1, "la tecla condicional encendida si entra");
        // Cuando sobran entradas, el resumen avisa que hay ayuda completa.
        String longSummary = keys.summary(true, 1);
        equal(longSummary.contains("F1 ayuda") ? 1 : 0, 1, "el resumen anuncia la ayuda completa");
        equal(new SiegeKeyHints.Keys().summary(true, 4), "", "sin teclas no hay resumen");
    }

    private static void fitting() {
        Font font = Minecraft.getInstance().font;
        SiegeKeyHints.Keys keys = new SiegeKeyHints.Keys()
                .add("Enter", "abrir la ficha completa del tema")
                .add("Re Pág / Av Pág", "cambiar de página")
                .add("F1", "ver esta ayuda");
        String hint = SiegeKeyHints.hint(keys, true, 200, 0);
        // La fuente del stub mide 6 px por caracter: 200 px son 33 caracteres.
        equal(hint.length() <= 33 ? 1 : 0, 1, "el resumen se recorta al ancho disponible");
        equal(SiegeKeyHints.hint(keys, true, 0, 0), "", "sin ancho no hay texto");
        equal(SiegeKeyHints.hint(null, true, 200, 0), "", "sin teclas no hay texto");
        equal(font.width(hint) <= 200 ? 1 : 0, 1, "el recorte respeta el ancho");
    }

    private static void drawing() {
        GuiGraphics g = new GuiGraphics();
        SiegeKeyHints.Keys keys = new SiegeKeyHints.Keys()
                .add("↑ ↓", "recorrer")
                .add("Enter", "abrir")
                .add("F1", "ayuda");
        // Cerrado: no dibuja nada.
        SiegeKeyHints.reset();
        SiegeKeyHints.render(g, keys, true, 0, 0, 400, 300);
        equal(g.fills.isEmpty() ? 1 : 0, 1, "cerrado no dibuja");
        // Abierto: dibuja el panel con su marco y una placa por tecla.
        check(SiegeKeyHints.toggle(), "toggle abre");
        SiegeKeyHints.render(g, keys, true, 0, 0, 400, 300);
        equal(g.fills.size() >= 3 + 3 ? 1 : 0, 1, "el panel dibuja marco y placas");
        // Esc cierra la ayuda antes que la pantalla, y F1 tambien.
        check(SiegeKeyHints.handle(256), "Esc cierra la ayuda");
        check(!SiegeKeyHints.visible(), "la ayuda queda cerrada");
        check(SiegeKeyHints.handle(290), "F1 abre");
        check(SiegeKeyHints.visible(), "la ayuda queda abierta");
        check(SiegeKeyHints.handle(47), "la barra inclinada tambien cierra");
        check(!SiegeKeyHints.visible(), "cerrada otra vez");
        // Con el panel cerrado, una tecla cualquiera no se consume.
        check(!SiegeKeyHints.handle(257), "Enter no lo maneja la ayuda");
        // Una ventana demasiado chica no intenta dibujar el panel completo.
        SiegeKeyHints.toggle();
        GuiGraphics tiny = new GuiGraphics();
        SiegeKeyHints.render(tiny, keys, true, 0, 0, 60, 40);
        equal(tiny.fills.isEmpty() ? 1 : 0, 1, "sin espacio no dibuja");
        SiegeKeyHints.reset();
        check(!SiegeKeyHints.visible(), "reset cierra");
        // El atajo de ayuda sale de Controles: si el jugador lo cambia, la ayuda
        // escucha la tecla nueva.
        equal(SiegeKeyHints.help(47) ? 1 : 0, 1, "la barra siempre responde");
        equal(SiegeKeyHints.help(SiegeCopyPasteKeys.helpBinding()) ? 1 : 0, 1,
                "la tecla configurada en Controles responde");
        equal(SiegeCopyPasteKeys.helpBinding() > 0 ? 1 : 0, 1, "la tecla de ayuda tiene valor de fabrica");
    }

    private static void status() {
        SiegeStatusLine.Fields all = new SiegeStatusLine.Fields(
                "5.70.0", 0, 100, true, 75, false, 0L, false, false, false, true, 3);
        var segments = SiegeStatusLine.segments(true, all);
        check(segments.size() >= 5, "el estado arma todos sus tramos");
        equal(SiegeStatusLine.join(segments).contains("MÚSICA 75%") ? 1 : 0, 1, "volumen visible");
        equal(SiegeStatusLine.join(segments).contains("PREPARACIÓN 100%") ? 1 : 0, 1, "preparacion visible");
        equal(SiegeStatusLine.join(segments).contains("INTEL DISPONIBLE") ? 1 : 0, 1,
                "la disponibilidad de Intel se expresa como estado");
        equal(SiegeStatusLine.alert(true, all), "", "todo en orden no tiene alerta");

        // El silencio y los fallos mandan: son estados que se olvidan.
        SiegeStatusLine.Fields silenced = new SiegeStatusLine.Fields(
                "5.70.0", 0, 100, false, 75, true, 12L, false, false, false, true, 3);
        equal(SiegeStatusLine.segments(true, silenced).get(0).text(), "SILENCIO 12s", "el silencio va primero");
        check(SiegeStatusLine.alert(true, silenced).contains("Silencio"), "el silencio avisa");

        SiegeStatusLine.Fields muted = new SiegeStatusLine.Fields(
                "5.70.0", 0, 100, false, 0, false, 0L, true, false, false, true, 3);
        equal(SiegeStatusLine.segments(true, muted).get(0).text(), "AUDIO APAGADO", "el audio apagado va primero");
        check(SiegeStatusLine.alert(true, muted).contains("Audio"), "el audio apagado avisa");

        SiegeStatusLine.Fields faults = new SiegeStatusLine.Fields(
                "5.70.0", 4, 60, true, 50, false, 0L, false, true, true, false, 0);
        String joined = SiegeStatusLine.join(SiegeStatusLine.segments(true, faults));
        check(joined.contains("FALLOS 4"), "los fallos se cuentan");
        check(joined.contains("MOVIMIENTO REDUCIDO"), "el movimiento reducido se anuncia");
        check(joined.contains("ALTO CONTRASTE"), "el alto contraste se anuncia");
        check(SiegeStatusLine.alert(true, faults).contains("fallos"), "los fallos avisan");

        // El reparto por ancho nunca deja un tramo a medias ni desborda.
        Font font = Minecraft.getInstance().font;
        var fitted = SiegeStatusLine.fit(segments, 60, font::width);
        check(fitted.size() < segments.size(), "el ancho recorta la lista");
        check(font.width(SiegeStatusLine.join(fitted)) <= 60 + 3, "lo que entra se dibuja entero");
        equal(SiegeStatusLine.fit(segments, 0, font::width).isEmpty() ? 1 : 0, 1, "sin ancho no hay tramos");
        equal(SiegeStatusLine.segments(true, null).isEmpty() ? 1 : 0, 1, "sin datos no hay tramos");
        // Version vacia no deja el tramo en blanco.
        SiegeStatusLine.Fields dev = new SiegeStatusLine.Fields(
                null, 0, 100, true, 10, false, 0L, false, false, false, false, 0);
        String devText = SiegeStatusLine.join(SiegeStatusLine.segments(true, dev));
        check(devText.contains("vDEV"), "la version vacia cae en DEV");
        check(devText.contains("INTEL VACÍO"), "sin Intel se informa un estado vacío");
        // Los porcentajes fuera de rango se corrigen solos.
        SiegeStatusLine.Fields wild = new SiegeStatusLine.Fields(
                "5.70.0", 0, 250, true, 900, false, 0L, false, false, false, false, 0);
        String wildText = SiegeStatusLine.join(SiegeStatusLine.segments(true, wild));
        check(wildText.contains("100%"), "el porcentaje se acota");
        check(wildText.contains("MÚSICA 100%"), "el volumen se acota");
    }

    // ------------------------------------------------------------- utilidades

    private static void check(boolean condition, String what) {
        checks++;
        if (!condition) throw new AssertionError(what);
    }

    private static void equal(int actual, int expected, String what) {
        checks++;
        if (actual != expected) throw new AssertionError(what + " (esperado " + expected + ", fue " + actual + ")");
    }

    private static void equal(String actual, String expected, String what) {
        checks++;
        if (!expected.equals(actual)) throw new AssertionError(what + " (esperado '" + expected + "', fue '" + actual + "')");
    }
}
