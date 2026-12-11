package uy.santipdr.siege.client;

import net.minecraft.client.Minecraft;

/**
 * Un solo lugar decide si el cliente habla español o ingles.
 *
 * Cada pantalla arrastraba su propio helper privado; con CopyPasteMod siendo
 * compartido entre la ficha, los atajos y los ajustes, una unica fuente evita
 * que el mismo mensaje salga en dos idiomas en la misma sesion.
 */
public final class SiegeUiText {
    private SiegeUiText() { }

    public static boolean spanish() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getLanguageManager() == null) return true;
        String selected = minecraft.getLanguageManager().getSelected();
        return selected == null || selected.isEmpty() || selected.startsWith("es");
    }

    public static String of(String es, String en) {
        return spanish() ? es : en;
    }
}
