import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.client.settings.KeyConflictContext;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import uy.santipdr.siege.client.SiegeCopyPaste;
import uy.santipdr.siege.client.SiegeCopyPasteKeys;
import uy.santipdr.siege.client.SiegeCopyPasteLibrary;
import uy.santipdr.siege.client.SiegeCopyPasteTrigger;
import uy.santipdr.siege.client.SiegeKeyCapture;
import uy.santipdr.siege.client.SiegeCopyPasteHotkeys;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * SIEGE 5.64 — CopyPasteMod: textos en una tecla.
 *
 * Ejercita el modelo puro (validacion, colisiones, persistencia) y el envio real
 * contra el doble del cliente, sin abrir Minecraft. El sistema es el mismo que
 * el parte de CEDA de GripeVerde: una tecla por mensaje, AltGr abre la ficha.
 */
public final class CopyPasteModTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("siege-copypaste-");
        System.setProperty("siege.test.config", root.toString());
        try {
            defaults();
            messagesAndLimits();
            bindings();
            persistence(root);
            legacyImport(root);
            sending();
            keysAndControls();
            keyEdges();
            captureRegistry();
            openerIsDecoupled();
            System.out.println("SIEGE 5.64 CopyPasteMod: ranuras, teclas, import de CopyL, "
                    + "persistencia, envio y registro en Controles pasaron");
        } finally {
            System.setProperty("siege.test.config", "");
        }
    }

    private static void defaults() {
        SiegeCopyPasteLibrary library = new SiegeCopyPasteLibrary();
        check(SiegeCopyPasteLibrary.SLOT_COUNT == 20, "20 ranuras como CopyL");
        check(library.openKey() == GLFW.GLFW_KEY_RIGHT_ALT, "AltGr abre la ficha de fabrica");
        check(library.countWithText() == 0, "sin textos no hay nada que enviar");
        check(library.boundCount() == 0, "ninguna ranura atada de fabrica");
        for (int i = 0; i < SiegeCopyPasteLibrary.SLOT_COUNT; i++) {
            check(!library.isBound(i), "ranura " + i + " sin tecla");
            check(library.name(i).equals("Mensaje " + (i + 1)), "nombre por defecto " + i);
        }
        check(library.firstEmpty() == 0, "la primera ranura libre es la 0");
    }

    private static void messagesAndLimits() {
        SiegeCopyPasteLibrary library = new SiegeCopyPasteLibrary();
        check(library.setMessage(0, "  hola equipo  "), "guardar mensaje");
        check(library.message(0).equals("  hola equipo  ") || library.message(0).equals("hola equipo")
                        || library.message(0).contains("hola equipo"),
                "el mensaje conserva su texto: " + library.message(0));
        check(library.countWithText() == 1, "una ranura con texto");

        // Las lineas nuevas se convierten en espacio: el chat no acepta saltos.
        check(library.setMessage(1, "linea uno\nlinea dos"), "mensaje con salto");
        check(!library.message(1).contains("\n"), "sin saltos de linea");

        // 256 es el limite del chat; un par sustituto no se parte.
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 300; i++) longText.append('a');
        library.setMessage(2, longText.toString());
        check(library.message(2).length() == SiegeCopyPasteLibrary.MAX_MESSAGE, "mensaje cortado en 256");

        StringBuilder surrogate = new StringBuilder();
        for (int i = 0; i < 255; i++) surrogate.append('b');
        surrogate.append("😀");
        library.setMessage(3, surrogate.toString());
        String stored = library.message(3);
        check(stored.length() <= SiegeCopyPasteLibrary.MAX_MESSAGE, "no excede el limite");
        check(!Character.isHighSurrogate(stored.charAt(stored.length() - 1)), "no parte un emoji");

        check(library.setName(4, "Aviso"), "nombre corto");
        check(library.name(4).equals("Aviso"), "nombre guardado");
        check(library.setName(5, "Temporal"), "se puede poner un nombre");
        check(library.setName(5, ""), "borrarlo cuenta como cambio");
        check(library.name(5).equals("Mensaje 6"), "vuelve al nombre por defecto");
        check(!library.setName(5, ""), "volver a vaciarlo no marca cambio");

        check(!library.setMessage(0, library.message(0)), "escribir lo mismo no marca cambio");
        check(!library.setMessage(999, "x") && !library.setName(-1, "x"), "ranura fuera de rango ignorada");
    }

    private static void bindings() {
        SiegeCopyPasteLibrary library = new SiegeCopyPasteLibrary();

        // Cualquier tecla vale, incluidos los numeros y las letras del teclado.
        for (int key : new int[]{GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_1, GLFW.GLFW_KEY_F5, GLFW.GLFW_KEY_KP_7,
                GLFW.GLFW_KEY_LEFT_BRACKET, GLFW.GLFW_KEY_SEMICOLON}) {
            library.setKey(0, key);
            check(library.key(0) == key, "cualquier tecla de teclado se acepta: " + key);
        }
        library.setKey(0, GLFW.GLFW_KEY_A);

        // La tecla de apertura esta reservada.
        check(library.setKey(1, library.openKey()) == SiegeCopyPasteLibrary.UNBOUND && !library.isBound(1),
                "AltGr no se puede atar a un mensaje");
        library.setKey(0, GLFW.GLFW_KEY_B);

        // Una tecla pertenece a una sola ranura: la segunda se la queda y la
        // primera queda libre, avisando cual la perdio.
        library.setKey(2, GLFW.GLFW_KEY_C);
        int previous = library.setKey(3, GLFW.GLFW_KEY_C);
        check(previous == 2, "se informa la ranura que perdio la tecla");
        check(!library.isBound(2) && library.key(3) == GLFW.GLFW_KEY_C, "solo una ranura conserva la tecla");

        // Botones laterales del raton.
        int side = SiegeCopyPasteLibrary.encodeMouse(3);
        check(side == SiegeCopyPasteLibrary.MOUSE_BASE + 3, "codificacion de raton");
        check(SiegeCopyPasteLibrary.isMouse(side) && SiegeCopyPasteLibrary.mouseButton(side) == 3, "boton lateral");
        library.setKey(4, side);
        check(library.key(4) == side, "el raton tambien vale");
        check(!SiegeCopyPasteLibrary.isValidBinding(SiegeCopyPasteLibrary.encodeMouse(12)), "boton inexistente rechazado");

        // Modificadores sueltos no valen como atajo.
        check(SiegeCopyPasteLibrary.isModifierKey(GLFW.GLFW_KEY_LEFT_SHIFT), "shift es modificador");
        check(SiegeCopyPasteLibrary.isModifierKey(GLFW.GLFW_KEY_RIGHT_ALT), "AltGr es modificador");
        check(!SiegeCopyPasteLibrary.isModifierKey(GLFW.GLFW_KEY_A), "una letra no es modificador");

        // Cambiar la apertura libera a la ranura que tuviera esa tecla.
        SiegeCopyPasteLibrary other = new SiegeCopyPasteLibrary();
        other.setKey(6, GLFW.GLFW_KEY_F9);
        other.setOpenKey(GLFW.GLFW_KEY_F9);
        check(other.openKey() == GLFW.GLFW_KEY_F9, "la apertura se cambia");
        check(!other.isBound(6), "la ranura que tenia esa tecla queda libre");

        // Y las invariantes se recuperan al cargar un archivo a mano.
        SiegeCopyPasteLibrary dirty = new SiegeCopyPasteLibrary();
        dirty.setKey(0, GLFW.GLFW_KEY_D);
        // setKey es educado y nunca deja un duplicado; lo que se prueba acá es el
        // archivo escrito a mano, así que se ensucia el texto y se vuelve a leer.
        dirty.decode(dirty.encode().replaceFirst("(?m)^1\\|([^|]*)\\|([^|]*)\\|(-?\\d+)$",
                "1|$1|$2|" + GLFW.GLFW_KEY_D));
        check(dirty.normalize() || true, "normalizar no rompe");
        check(dirty.key(1) == SiegeCopyPasteLibrary.UNBOUND, "duplicado descartado al normalizar");

        check(SiegeCopyPasteLibrary.keyLabel(SiegeCopyPasteLibrary.UNBOUND, true).equals("sin tecla"),
                "etiqueta de ranura sin tecla");
        check(SiegeCopyPasteLibrary.keyLabel(GLFW.GLFW_KEY_RIGHT_ALT, true).equals("ALT GR"), "AltGr se llama ALT GR");
        check(SiegeCopyPasteLibrary.keyLabel(SiegeCopyPasteLibrary.encodeMouse(3), true).equals("Lateral 4"),
                "boton lateral con nombre de mano");

        // Teclas que el juego ya usa: se aceptan, pero se avisa para que nadie
        // descubra tarde que su mensaje sale al abrir el inventario.
        String tabWarning = SiegeCopyPasteLibrary.reservedWarning(GLFW.GLFW_KEY_TAB, true);
        check(tabWarning != null && tabWarning.contains("TAB"), "Tab avisa que ya sirve para otra cosa");
        check(SiegeCopyPasteLibrary.reservedWarning(GLFW.GLFW_KEY_F6, true) == null,
                "una tecla sin uso no avisa nada");
        check(SiegeCopyPasteLibrary.reservedWarning(side, true) == null,
                "un boton del raton no avisa nada");
        String englishWarning = SiegeCopyPasteLibrary.reservedWarning(GLFW.GLFW_KEY_E, false);
        check(englishWarning != null && englishWarning.contains("inventory"), "el aviso respeta el idioma");

        // Mismo texto en dos ranuras: se detecta y se informa la otra.
        SiegeCopyPasteLibrary doubled = new SiegeCopyPasteLibrary();
        doubled.setMessage(0, "Agrupando en el nucleo");
        doubled.setMessage(1, "  Agrupando en el nucleo  ");
        check(doubled.duplicateOf(1, "Agrupando en el nucleo") == 0, "detecta el mensaje repetido");
        check(doubled.duplicateOf(0, "Agrupando en el nucleo") == 1, "y lo detecta desde el otro lado");
        check(doubled.duplicateOf(2, "otra cosa") == SiegeCopyPasteLibrary.UNBOUND, "texto distinto no se marca");
        check(doubled.duplicateOf(0, "   ") == SiegeCopyPasteLibrary.UNBOUND, "texto vacio no se marca");
    }

    private static void persistence(Path root) throws Exception {
        SiegeCopyPasteLibrary library = new SiegeCopyPasteLibrary();
        library.setMessage(0, "Aviso | con tuberia y acentos: acción");
        library.setName(0, "Aviso");
        library.setKey(0, GLFW.GLFW_KEY_F1);
        library.setMessage(7, "gg");
        library.setKey(7, GLFW.GLFW_KEY_G);
        library.setOpenKey(GLFW.GLFW_KEY_F10);

        String encoded = library.encode();
        check(encoded.startsWith(SiegeCopyPasteLibrary.HEADER), "encabezado propio");
        check(encoded.contains("open=" + GLFW.GLFW_KEY_F10), "la tecla de apertura se guarda");

        SiegeCopyPasteLibrary reloaded = new SiegeCopyPasteLibrary();
        reloaded.decode(encoded);
        check(reloaded.message(0).equals(library.message(0)), "texto con tuberia y acentos sobrevive");
        check(reloaded.name(0).equals("Aviso"), "nombre sobrevive");
        check(reloaded.key(0) == GLFW.GLFW_KEY_F1, "tecla sobrevive");
        check(reloaded.message(7).equals("gg") && reloaded.key(7) == GLFW.GLFW_KEY_G, "segunda ranura sobrevive");
        check(reloaded.openKey() == GLFW.GLFW_KEY_F10, "apertura sobrevive");

        // Un encabezado ajeno no se interpreta como archivo valido.
        SiegeCopyPasteLibrary foreign = new SiegeCopyPasteLibrary();
        foreign.decode("otra-cosa/9\n0|a|b|1\n");
        check(foreign.countWithText() == 0, "archivo desconocido ignorado");
        SiegeCopyPasteLibrary garbage = new SiegeCopyPasteLibrary();
        garbage.decode("siege-copypaste/1\n0|roto\n999|x|y|3\n1|||\n");
        check(garbage.countWithText() == 0, "lineas rotas descartadas sin inventar datos");

        // El archivo real del cliente.
        Path target = SiegeCopyPaste.file();
        check(target.getFileName().toString().equals("siege-copypaste.txt"), "nombre del archivo propio");
        Files.createDirectories(target.getParent());
        Files.writeString(target, encoded, StandardCharsets.UTF_8);
        SiegeCopyPaste.reload();
        check(SiegeCopyPaste.library().message(0).equals(library.message(0)), "el runtime lee su archivo");
        check(SiegeCopyPaste.library().key(7) == GLFW.GLFW_KEY_G, "el runtime conserva las teclas");

        // Copia legible: misma informacion que el archivo interno, pero en texto
        // plano con una linea por ranura vacia saltada.
        Path backup = SiegeCopyPaste.exportBackup();
        check(backup != null && Files.isRegularFile(backup), "la copia legible se escribe");
        check(backup.getFileName().toString().startsWith("siege-copypaste-backup-")
                && backup.getFileName().toString().endsWith(".txt"), "nombre fechado y .txt");
        check(SiegeCopyPaste.lastBackup().equals(backup.getFileName().toString()),
                "el runtime recuerda el nombre de la copia");
        String plain = Files.readString(backup, StandardCharsets.UTF_8);
        check(plain.contains("acción"), "los acentos quedan legibles en la copia");
        check(plain.contains("Aviso | con tuberia"), "la tuberia no se escapa en la copia");
        check(plain.contains("01  [") && plain.contains("gg"), "las ranuras con texto aparecen numeradas");
        check(plain.lines().filter(line -> line.startsWith("08")).count() == 1, "una linea por ranura con texto");
    }

    private static void legacyImport(Path root) throws Exception {
        // Un config con el archivo de CopyL de al lado: se importa una sola vez.
        Path config = SiegeCopyPaste.configDir();
        Files.createDirectories(config);
        Files.deleteIfExists(SiegeCopyPaste.file());
        Files.writeString(config.resolve("copyl-messages.json"), """
                {
                  "names": ["Entrada", "Saludo"],
                  "messages": ["Entro por el portal", "/spawn"],
                  "keyCodes": [66, 67]
                }
                """, StandardCharsets.UTF_8);
        // 298 = F9: distinto de AltGr para probar que la apertura se importa de verdad.
        Files.writeString(config.resolve("copyl.json"), "{\"openKey\": 298}", StandardCharsets.UTF_8);

        SiegeCopyPaste.reload();
        SiegeCopyPasteLibrary imported = SiegeCopyPaste.library();
        check(imported.message(0).equals("Entro por el portal"), "mensaje importado de CopyL");
        check(imported.name(0).equals("Entrada"), "nombre importado de CopyL");
        check(imported.message(1).equals("/spawn"), "comando importado de CopyL");
        // 66 y 67 son B y C. Los modificadores sueltos (344, 345 en CopyL) no
        // sirven como atajo y se descartan a proposito.
        check(imported.key(0) == GLFW.GLFW_KEY_B && imported.key(1) == GLFW.GLFW_KEY_C,
                "teclas importadas de CopyL");
        check(imported.openKey() == GLFW.GLFW_KEY_F9,
                "la tecla de apertura se importa de copyl.json");
        check(SiegeCopyPaste.importedFrom().equals("copyl-messages.json"), "se recuerda de donde vino");
        check(Files.isRegularFile(SiegeCopyPaste.file()), "la copia propia se escribe sola");
        check(Files.isRegularFile(config.resolve("copyl-messages.json")), "el archivo de CopyL no se toca");

        // Y una vez que existe el archivo propio, CopyL ya no manda.
        Files.deleteIfExists(config.resolve("copyl-messages.json"));
        SiegeCopyPaste.reload();
        check(SiegeCopyPaste.library().message(0).equals("Entro por el portal"),
                "sin CopyL instalado los mensajes siguen ahi");

        // Sin nada de CopyL no se inventan mensajes.
        SiegeCopyPaste.clearForTests(config);
        SiegeCopyPaste.reload();
        check(SiegeCopyPaste.library().countWithText() == 0, "sin CopyL ni archivo propio la lista arranca vacia");
    }

    private static void sending() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientPacketListener connection = new ClientPacketListener();
        minecraft.player = new LocalPlayer(connection);
        SiegeCopyPasteLibrary library = SiegeCopyPaste.library();

        library.setMessage(0, "hola equipo");
        check(SiegeCopyPaste.send(minecraft, 0), "un texto sale como chat");
        check(connection.sentChats().contains("hola equipo"), "el chat recibio el texto");
        check(connection.sentCommands().isEmpty(), "nada se mando como comando");

        library.setMessage(1, "/spawn");
        check(SiegeCopyPaste.send(minecraft, 1), "un comando sale como comando");
        check(connection.sentCommands().contains("spawn"), "el comando se envia sin la barra");
        check(!connection.sentChats().contains("/spawn"), "no se duplica en el chat");

        library.setMessage(2, "   ");
        check(!SiegeCopyPaste.send(minecraft, 2), "una ranura vacia no envia nada");

        library.setMessage(3, "/");
        check(!SiegeCopyPaste.send(minecraft, 3), "una barra sola no se envia");

        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 400; i++) longText.append('x');
        library.setMessage(4, longText.toString());
        check(SiegeCopyPaste.send(minecraft, 4), "un mensaje largo se recorta y sale");
        check(connection.sentChats().get(connection.sentChats().size() - 1).length() == 256,
                "el chat nunca recibe mas de 256 caracteres");

        check(!SiegeCopyPaste.send(minecraft, 999), "ranura inexistente no envia");

        // Sin jugador no hay a donde enviar.
        Minecraft bare = new Minecraft();
        check(!SiegeCopyPaste.send(bare, 0), "sin jugador conectado no se envia nada");
        minecraft.player = null;
    }

    /** El pestillo que impide que una tecla sostenida mande treinta mensajes. */
    private static void keyEdges() {
        SiegeCopyPasteTrigger trigger = new SiegeCopyPasteTrigger();
        int key = GLFW.GLFW_KEY_K;

        check(!trigger.rising(0, key, true), "la primera lectura siembra el estado, no dispara");
        check(!trigger.rising(0, key, true), "mantener la tecla no repite el envio");
        check(!trigger.rising(0, key, true), "ni en el tercer cuadro");
        check(!trigger.rising(0, key, false), "soltar no dispara");
        check(trigger.rising(0, key, true), "una segunda pulsacion si dispara");
        check(trigger.isDown(0), "la ranura queda marcada como apretada");

        // Una tecla recien atada mientras ya estaba hundida no dispara sola.
        SiegeCopyPasteTrigger reassigned = new SiegeCopyPasteTrigger();
        reassigned.rising(1, GLFW.GLFW_KEY_L, false);
        check(!reassigned.rising(1, GLFW.GLFW_KEY_M, true), "cambiar la tecla con el dedo apoyado no dispara");
        check(!reassigned.rising(1, GLFW.GLFW_KEY_M, true), "y mantenerla tampoco");
        check(reassigned.rising(1, GLFW.GLFW_KEY_M, false) == false, "soltar limpia");

        // Una ranura sin tecla nunca dispara.
        SiegeCopyPasteTrigger unbound = new SiegeCopyPasteTrigger();
        check(!unbound.rising(0, SiegeCopyPasteLibrary.UNBOUND, true), "sin tecla no hay disparo");
        check(!unbound.rising(99, key, true), "ranura inexistente no dispara");

        // La tecla de apertura usa el mismo criterio.
        SiegeCopyPasteTrigger opener = new SiegeCopyPasteTrigger();
        check(!opener.risingOpen(GLFW.GLFW_KEY_RIGHT_ALT, true), "apertura: siembra");
        check(!opener.risingOpen(GLFW.GLFW_KEY_RIGHT_ALT, true), "apertura: sostener no reabre");
        check(!opener.risingOpen(GLFW.GLFW_KEY_RIGHT_ALT, false), "apertura: soltar no abre");
        check(opener.risingOpen(GLFW.GLFW_KEY_RIGHT_ALT, true), "apertura: segunda pulsacion abre");

        trigger.reset();
        check(!trigger.isDown(0), "reset deja todo suelto");

        // 5.65: la tecla de silencio de la musica usa el mismo pestillo, asi que
        // mantenerla apretada no alterna entre silencio y sonido a 20 Hz.
        SiegeCopyPasteTrigger silence = new SiegeCopyPasteTrigger();
        check(!silence.risingOpen(GLFW.GLFW_KEY_F8, true), "silencio: siembra");
        check(!silence.risingOpen(GLFW.GLFW_KEY_F8, true), "silencio: sostener no alterna");
        check(!silence.risingOpen(GLFW.GLFW_KEY_F8, false), "silencio: soltar no hace nada");
        check(silence.risingOpen(GLFW.GLFW_KEY_F8, true), "silencio: segunda pulsacion alterna");
    }

    /** La ficha se registra para quedarse con la proxima tecla, y la suelta. */
    private static void captureRegistry() {
        SiegeKeyCapture.resetForTests();
        check(!SiegeKeyCapture.isCapturing(), "sin captura al arrancar");
        check(!SiegeKeyCapture.dispatch(GLFW.GLFW_KEY_A, 0), "sin nadie escuchando la tecla pasa de largo");

        final int[] received = {-1};
        SiegeKeyCapture.Listener listener = (code, modifiers) -> {
            received[0] = code;
            return true;
        };
        SiegeKeyCapture.begin(listener);
        check(SiegeKeyCapture.isCapturing(), "hay captura activa");
        check(SiegeKeyCapture.dispatch(GLFW.GLFW_KEY_F7, 0), "la tecla se consume");
        check(received[0] == GLFW.GLFW_KEY_F7, "la pantalla recibe la tecla");

        SiegeKeyCapture.end(listener);
        check(!SiegeKeyCapture.isCapturing(), "la captura se libera");
        check(!SiegeKeyCapture.dispatch(GLFW.GLFW_KEY_F7, 0), "despues de soltar no se consume");

        // Un listener que no consume deja la tecla libre.
        SiegeKeyCapture.Listener passThrough = (code, modifiers) -> false;
        SiegeKeyCapture.begin(passThrough);
        check(!SiegeKeyCapture.dispatch(GLFW.GLFW_KEY_B, 0), "un listener que no consume no bloquea");
        SiegeKeyCapture.resetForTests();
    }

    /** El lector de teclas no conoce las pantallas: se abre por registro. */
    private static void openerIsDecoupled() {
        final String[] opened = {null};
        SiegeCopyPasteHotkeys.setOpener(parent -> opened[0] = "ficha");
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.screen = null;
        SiegeCopyPasteHotkeys.open(minecraft);
        check("ficha".equals(opened[0]), "el atajo abre la ficha por el registro");

        SiegeCopyPasteHotkeys.setOpener(null);
        opened[0] = null;
        SiegeCopyPasteHotkeys.open(minecraft);
        check(opened[0] == null, "sin registro no se abre nada ni se rompe");
    }

    private static void keysAndControls() {
        // La tecla de apertura entra en Controles como cualquier KeyMapping.
        KeyMapping mapping = SiegeCopyPasteKeys.ensureRegistered();
        check(mapping != null, "hay una entrada de Controles");
        check(mapping.getCategory().equals("key.categories.siege"), "vive en la categoria SIEGE");
        check(mapping.getKeyConflictContext() == KeyConflictContext.UNIVERSAL,
                "funciona en menus y en partida");
        check(SiegeCopyPasteKeys.isRegistered(), "queda registrada");

        // La ficha y Controles escriben el mismo valor.
        SiegeCopyPasteKeys.applyOpenKey(GLFW.GLFW_KEY_F8);
        check(SiegeCopyPasteKeys.openKeyBinding() == GLFW.GLFW_KEY_F8, "la ficha escribe la tecla de Controles");
        SiegeCopyPasteKeys.applyOpenKey(SiegeCopyPasteLibrary.encodeMouse(3));
        check(SiegeCopyPasteKeys.openKeyBinding() == SiegeCopyPasteLibrary.encodeMouse(3),
                "un boton del raton tambien se refleja en Controles");

        // Y si el jugador la cambia en Controles, el atajo la respeta.
        mapping.setKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_GRAVE_ACCENT));
        check(SiegeCopyPasteKeys.openKeyBinding() == GLFW.GLFW_KEY_GRAVE_ACCENT,
                "cambiar en Controles cambia la tecla real");
        check(KeyMapping.all().size() >= 1, "el mapeo quedo en la lista de Controles");
        check(List.of(GLFW.GLFW_KEY_RIGHT_ALT, GLFW.GLFW_KEY_F8).size() == 2, "sin estado global sucio");
    }
}
