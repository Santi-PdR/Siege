package uy.santipdr.siege.client;

/**
 * El único lugar donde las piezas de CopyPasteMod se conocen entre sí.
 *
 * El lector de teclas de CopyPasteMod no importa pantallas y el punto de
 * entrada del mod no importa nada de la interfaz: acá se enchufa la ficha al
 * atajo. Así el lector y el modelo se pueden compilar y probar solos, y si
 * mañana la ficha cambia de nombre nada más se toca en este archivo.
 */
public final class SiegeClientWiring {
    private static boolean installed;

    private SiegeClientWiring() { }

    public static synchronized void install() {
        if (installed) return;
        installed = true;
        SiegeCopyPasteHotkeys.setOpener(SiegeCopyPasteScreen.OPENER);
    }

    public static synchronized boolean isInstalled() {
        return installed;
    }
}
