package uy.santipdr.siege.client;

/**
 * Escala única de amenaza del archivo.
 *
 * Intel guardaba el grado como un número que solo se dibujaba con estrellas dentro
 * de su propia ficha, y el tablero de amenazas no lo usaba en absoluto: el mismo
 * registro podía leerse como «★★★★☆» en una pantalla y como nada en la otra. Aquí
 * viven el rótulo, la tinta y la notación de los seis grados para que una unidad
 * clasificada signifique lo mismo en el expediente, en el parte y en el tablero.
 *
 * El grado 0 no es una amenaza baja: es la ausencia de datos, y se rotula como tal.
 */
final class SiegeThreatScale {
    static final int MAX = 5;

    private SiegeThreatScale() { }

    /** Grado de amenaza: valor, rótulo en ambos idiomas y tinta del parte. */
    record Level(int value, String spanish, String english, int accent) {
        String label(boolean useSpanish) { return useSpanish ? spanish : english; }

        /**
         * La misma tinta sobre papel claro.
         *
         * El grado se leía siempre en el rojo de aviso, así que «BAJA» y «CRÍTICA»
         * pesaban lo mismo en la cédula; bajando el brillo sin tocar el tono, el
         * verde, el ámbar y el rojo siguen distinguiéndose y se leen sobre la hoja.
         */
        int paper() {
            int r = accent >> 16 & 255, green = accent >> 8 & 255, b = accent & 255;
            int max = Math.max(r, Math.max(green, b));
            if (max <= 0) return 0xFF6B6454;
            int target = 124;
            return 0xFF000000 | r * target / max << 16 | green * target / max << 8 | b * target / max;
        }

        /** Notación de cinco marcas: rellenas hasta el grado, huecas después. */
        String marks() {
            int filled = Math.max(0, Math.min(MAX, value));
            return "★".repeat(filled) + "☆".repeat(MAX - filled);
        }
    }

    private static final Level[] STEPS = {
            new Level(0, "SIN DATOS", "NO DATA", SiegeTheme.MUTED),
            new Level(1, "BAJA", "LOW", SiegeTheme.GREEN),
            new Level(2, "MODERADA", "MODERATE", SiegeTheme.CYAN),
            new Level(3, "ELEVADA", "ELEVATED", SiegeTheme.GOLD),
            new Level(4, "ALTA", "HIGH", SiegeTheme.ORANGE),
            new Level(5, "CRÍTICA", "CRITICAL", SiegeTheme.RED)
    };

    static Level from(int value) {
        return STEPS[Math.max(0, Math.min(MAX, value))];
    }

    /** Grado de una ficha de Intel; sin dato declarado queda en «sin datos». */
    static Level of(IntelEntry entry) {
        return entry == null ? from(0) : from(entry.threat());
    }

    /**
     * Rótulo corto para la franja del parte: el grado con su palabra, sin las
     * marcas, que ya se dibujan aparte cuando hay sitio.
     */
    static String note(IntelEntry entry, boolean spanish) {
        Level level = of(entry);
        return level.value() <= 0
                ? (spanish ? "SIN GRADO ASIGNADO" : "NO GRADE ASSIGNED")
                : (spanish ? "GRADO " + level.label(true) : "GRADE " + level.label(false).toUpperCase(java.util.Locale.ROOT));
    }
}
