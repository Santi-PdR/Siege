package uy.santipdr.siege.client;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/**
 * Search-field type-ahead used across SIEGE lists.
 *
 * The first printable character focuses the visible search box, just as it does
 * in Minecraft's creative inventory. Existing text fields and key capture keep
 * their input.
 */
public final class SiegeTypeAhead {
    private SiegeTypeAhead() { }

    /**
     * Si el caracter debe ir al buscador.
     *
     * @param screen pantalla activa
     * @param search el buscador de la pantalla, puede ser nulo
     * @param typed caracter que llego (siempre despues de que nadie mas lo tomo)
     * @return true si el buscador tomo el caracter
     */
    public static boolean typed(Screen screen, EditBox search, char typed) {
        if (screen == null || search == null || !search.visible || !search.active) return false;
        // Un caracter de control nunca llega como texto util.
        if (typed < ' ' || typed == 127) return false;
        // Si ya tiene foco, charTyped debe llegar a Screen/vanilla para que
        // EditBox procese el carácter; consumirlo aquí lo haría desaparecer.
        if (search.isFocused()) return false;
        if (screen.getFocused() instanceof EditBox) return false;
        // Captura de teclas de CopyPasteMod: ahi toda tecla pertenece a la captura.
        if (SiegeKeyCapture.isCapturing()) return false;
        screen.setFocused(search);
        search.setValue(search.getValue() + typed);
        return true;
    }

    /** Returns the localized search-box hint. */
    public static String typeHint(boolean spanish) {
        return spanish ? "Buscar" : "Search";
    }
}
