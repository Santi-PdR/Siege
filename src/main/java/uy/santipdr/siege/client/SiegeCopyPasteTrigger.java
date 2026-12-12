package uy.santipdr.siege.client;

/**
 * CopyPasteMod — deteccion de "recien apretada".
 *
 * GLFW manda un evento al apretar y otro por cada repeticion mientras la tecla
 * sigue hundida, y el sondeo del teclado fisico ve todo el tiempo que el dedo
 * esta apoyado. Sin este pestillo, dejar el dedo sobre la tecla de un mensaje
 * mandaria el mismo texto treinta veces por segundo.
 *
 * Se guarda el estado anterior de cada ranura y tambien la tecla que estaba
 * atada: si el jugador cambia la asignacion en caliente, la ranura vuelve a
 * empezar de cero en lugar de dispararse sola.
 *
 * Vive aparte y sin Minecraft para poder probarse sin abrir el juego.
 */
public final class SiegeCopyPasteTrigger {
    private final boolean[] down = new boolean[SiegeCopyPasteLibrary.SLOT_COUNT];
    private final int[] seenKeys = new int[SiegeCopyPasteLibrary.SLOT_COUNT];
    private boolean openDown;
    private int seenOpenKey = Integer.MIN_VALUE;

    public SiegeCopyPasteTrigger() {
        reset();
    }

    public void reset() {
        java.util.Arrays.fill(down, false);
        java.util.Arrays.fill(seenKeys, Integer.MIN_VALUE);
        openDown = false;
        seenOpenKey = Integer.MIN_VALUE;
    }

    /**
     * True solo en el cuadro en que la tecla paso de suelta a apretada.
     * Una tecla recien asignada estando ya hundida no cuenta como pulsacion.
     */
    public boolean rising(int slot, int binding, boolean physicallyDown) {
        if (slot < 0 || slot >= SiegeCopyPasteLibrary.SLOT_COUNT) return false;
        boolean pressed = binding != SiegeCopyPasteLibrary.UNBOUND && physicallyDown;
        if (seenKeys[slot] != binding) {
            seenKeys[slot] = binding;
            down[slot] = pressed;
            return false;
        }
        boolean rising = pressed && !down[slot];
        down[slot] = pressed;
        return rising;
    }

    /** Lo mismo para la tecla que abre la ficha. */
    public boolean risingOpen(int binding, boolean physicallyDown) {
        boolean pressed = binding != SiegeCopyPasteLibrary.UNBOUND && physicallyDown;
        if (seenOpenKey != binding) {
            seenOpenKey = binding;
            openDown = pressed;
            return false;
        }
        boolean rising = pressed && !openDown;
        openDown = pressed;
        return rising;
    }

    public boolean isDown(int slot) {
        return slot >= 0 && slot < down.length && down[slot];
    }
}
