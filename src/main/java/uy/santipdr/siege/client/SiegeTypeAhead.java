package uy.santipdr.siege.client;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/**
 * Escribir para buscar, en cualquier pantalla con buscador (5.70).
 *
 * En todas las listas el buscador existia, pero habia que apuntarlo y hacer
 * clic antes de poder escribir. Quien busca algo concreto lo hace con el
 * teclado: escribe la palabra y espera que el campo la reciba. Ahora el primer
 * caracter imprimible toma el foco y se escribe en el buscador, como en el
 * inventario creativo de Minecraft.
 *
 * Lo que NO hace: robar caracteres cuando hay un campo con foco (chat, un
 * enlace, una ranura) ni cuando la pantalla esta capturando una tecla.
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
        if (!SiegeConfig.typeToSearch) return false;
        if (screen == null || search == null || !search.visible || !search.active) return false;
        // Un caracter de control nunca llega como texto util.
        if (typed < ' ' || typed == 127) return false;
        // Ya hay un campo escribiendo: el caracter es suyo.
        if (search.isFocused()) return true;
        if (screen.getFocused() instanceof EditBox) return false;
        // Captura de teclas de CopyPasteMod: ahi toda tecla pertenece a la captura.
        if (SiegeKeyCapture.isCapturing()) return false;
        screen.setFocused(search);
        search.setValue(search.getValue() + typed);
        return true;
    }

    /** Texto de ayuda del buscador cuando todavia no se uso el teclado. */
    public static String typeHint(boolean spanish) {
        return spanish ? "escribir para buscar" : "type to search";
    }
}
