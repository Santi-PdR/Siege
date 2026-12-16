package uy.santipdr.siege.client;

/**
 * CopyPasteMod — quién está escuchando una tecla ahora mismo.
 *
 * La ficha y Ajustes necesitan capturar la próxima tecla que se apriete, pero
 * los atajos no deben conocer las pantallas: si {@link SiegeCopyPasteHotkeys}
 * importara {@code SiegeSettingsScreen} arrastraría medio cliente al mismo
 * archivo y el conjunto se volvería imposible de probar aislado.
 *
 * Así que la pantalla se registra acá mientras dura su captura, y el listener
 * de teclas sólo pregunta a este registro. Cuando no hay nadie escuchando,
 * devuelve false y la tecla sigue su camino normal.
 */
public final class SiegeKeyCapture {
    /** Una pantalla que puede quedarse con la próxima tecla. */
    public interface Listener {
        /**
         * @return true cuando consumió la tecla y no debe llegar a la pantalla.
         */
        boolean captureKey(int keyCode, int modifiers);
    }

    private static Listener active;

    private SiegeKeyCapture() { }

    public static synchronized void begin(Listener listener) {
        active = listener;
    }

    public static synchronized void end(Listener listener) {
        if (active == listener) active = null;
    }

    /** Se llama desde el listener global; nunca deja pasar la tecla si se consumió. */
    public static boolean dispatch(int keyCode, int modifiers) {
        Listener listener;
        synchronized (SiegeKeyCapture.class) {
            listener = active;
        }
        return listener != null && listener.captureKey(keyCode, modifiers);
    }

    public static synchronized boolean isCapturing() {
        return active != null;
    }

    /** Sólo pruebas: deja el registro limpio entre casos. */
    public static synchronized void resetForTests() {
        active = null;
    }
}
