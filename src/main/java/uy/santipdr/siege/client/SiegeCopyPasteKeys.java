package uy.santipdr.siege.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * CopyPasteMod — las teclas de Controles.
 *
 * Hay una sola entrada en {@code Opciones → Controles → SIEGE}: la que abre la
 * ficha. De fabrica es <b>AltGr</b> (Alt derecho), como en CopyL.
 *
 * Las teclas de cada mensaje, en cambio, no se registran aqui: son veinte por
 * jugador y cambian cuando quiere, y meterlas en Controles obligaria a reiniciar
 * el juego y a llenar la lista con entradas que no le importan a nadie. Se
 * configuran dentro de la ficha y se leen del teclado fisico, exactamente como
 * hace CopyL.
 *
 * El registro funciona en los dos caminos posibles: el evento de Forge cuando
 * el bus lo entrega, y una pasada perezosa la primera vez que se consulta la
 * tecla. Es idempotente, asi que no importa cual llegue primero.
 */
@Mod.EventBusSubscriber(modid = SiegeCopyPasteLibrary.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD,
        value = net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class SiegeCopyPasteKeys {
    public static final String CATEGORY = "key.categories.siege";

    private static KeyMapping openKey;
    private static KeyMapping silenceKey;
    private static KeyMapping helpKey;
    private static boolean registered;

    private SiegeCopyPasteKeys() { }

    /** La entrada de Controles que abre la ficha. */
    public static KeyMapping openKey() {
        if (openKey == null) {
            openKey = new KeyMapping("key.siege.copypaste.open", KeyConflictContext.UNIVERSAL,
                    InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_ALT, CATEGORY);
        }
        return openKey;
    }

    /**
     * Silencio rapido de la musica del menu.
     *
     * Estar en Controles (y no dentro de una pantalla) es lo que lo hace util:
     * corta la musica en el momento sin abrir Ajustes ni perder la seleccion.
     */
    public static KeyMapping silenceKey() {
        if (silenceKey == null) {
            silenceKey = new KeyMapping("key.siege.music.silence", KeyConflictContext.UNIVERSAL,
                    InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F8, CATEGORY);
        }
        return silenceKey;
    }

    public static int silenceBinding() {
        return silenceKey().getKey().getValue();
    }

    /**
     * Ayuda de teclas de la ficha abierta (5.70).
     *
     * Es una entrada mas de Controles, no una tecla clavada: quien use F1 para
     * otra cosa la cambia ahi y el panel la sigue. Dentro de una ficha tambien
     * responde la barra inclinada, que no aparece en Controles porque ahi no
     * tiene sentido configurarla.
     */
    public static KeyMapping helpKey() {
        if (helpKey == null) {
            helpKey = new KeyMapping("key.siege.help", KeyConflictContext.GUILESS,
                    InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F1, CATEGORY);
        }
        return helpKey;
    }

    public static int helpBinding() {
        return helpKey().getKey().getValue();
    }

    /** Una tecla de una ranura tambien debe verse linda en Controles/ayuda. */
    public static InputConstants.Key keyOf(int slot) {
        int binding = SiegeCopyPaste.library().key(slot);
        if (SiegeCopyPasteLibrary.isMouse(binding)) {
            return InputConstants.Type.MOUSE.getOrCreate(SiegeCopyPasteLibrary.mouseButton(binding));
        }
        return InputConstants.Type.KEYSYM.getOrCreate(binding);
    }

    /** Se llama desde el bus de mods; registrar dos veces lanzaria excepcion. */
    public static synchronized void register(RegisterKeyMappingsEvent event) {
        if (registered) return;
        registered = true;
        event.register(openKey());
        event.register(silenceKey());
        event.register(helpKey());
    }

    /** Camino de respaldo: registro la primera vez que se necesita la tecla. */
    public static synchronized KeyMapping ensureRegistered() {
        KeyMapping mapping = openKey();
        registered = true;
        return mapping;
    }

    public static boolean isRegistered() { return registered; }

    /** Solo pruebas: vuelve al estado previo al registro. */
    static synchronized void resetForTests() {
        openKey = null;
        registered = false;
    }

    // ---------------------------------------------------------- puente ficha

    /**
     * La ficha escribe la tecla de apertura en los dos lados: en el mapa de
     * Controles (para que el jugador la vea y la pueda cambiar alli) y en la
     * biblioteca (para que el atajo la lea aunque el mapa no exista todavia).
     */
    public static void applyOpenKey(int binding) {
        if (binding == SiegeCopyPasteLibrary.UNBOUND) return;
        KeyMapping mapping = ensureRegistered();
        if (SiegeCopyPasteLibrary.isMouse(binding)) {
            mapping.setKey(InputConstants.Type.MOUSE.getOrCreate(SiegeCopyPasteLibrary.mouseButton(binding)));
        } else {
            mapping.setKey(InputConstants.Type.KEYSYM.getOrCreate(binding));
        }
        KeyMapping.resetMapping();
    }

    /** Relee la tecla que el jugador haya puesto en Controles. */
    public static int openKeyBinding() {
        InputConstants.Key key = ensureRegistered().getKey();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return SiegeCopyPasteLibrary.encodeMouse(key.getValue());
        }
        return SiegeCopyPasteLibrary.sanitize(key.getValue(), SiegeCopyPasteLibrary.DEFAULT_OPEN_KEY);
    }
}
