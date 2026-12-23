package uy.santipdr.siege.client;

/** Pixel-based keyboard scrolling for the Settings content viewport. */
public final class SiegeSettingsScroll {
    public enum Command { PREVIOUS, NEXT, PAGE_UP, PAGE_DOWN, FIRST, LAST, NONE }

    private SiegeSettingsScroll() { }

    /**
     * Applies a navigation command to a pixel offset. Page movement is measured
     * in visible rows, then converted to pixels exactly once. The previous
     * screen code passed a pixel offset to a row-based helper and multiplied
     * the result by the row height, making Page Up/Down jump to the wrong end.
     */
    /** Apply a bounded wheel gesture in pixels; invalid deltas leave the offset unchanged. */
    public static int applyWheel(int offset, int maxOffset, double delta, int pixelsPerNotch) {
        int maximum = Math.max(0, maxOffset);
        int current = Math.max(0, Math.min(maximum, offset));
        if (!Double.isFinite(delta) || delta == 0.0D || maximum == 0) return current;
        double target = current - delta * Math.max(1, pixelsPerNotch);
        if (target <= 0.0D) return 0;
        if (target >= maximum) return maximum;
        return (int)Math.round(target);
    }

    public static int apply(int offset, int maxOffset, int visibleRows, int rowStep, Command command) {
        int maximum = Math.max(0, maxOffset);
        int current = Math.max(0, Math.min(maximum, offset));
        int rows = Math.max(1, visibleRows);
        int step = Math.max(1, rowStep);
        int pagePixels = Math.max(1, rows - 1) * step;
        int next = switch (command == null ? Command.NONE : command) {
            case PREVIOUS -> current - step;
            case NEXT -> current + step;
            case PAGE_UP -> current - pagePixels;
            case PAGE_DOWN -> current + pagePixels;
            case FIRST -> 0;
            case LAST -> maximum;
            case NONE -> current;
        };
        return Math.max(0, Math.min(maximum, next));
    }
}
