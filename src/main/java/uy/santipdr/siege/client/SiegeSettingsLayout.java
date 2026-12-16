package uy.santipdr.siege.client;

/**
 * Geometry rules for Settings chrome, kept independent from Minecraft widgets.
 *
 * The compact screen used to start its section buttons at the same Y as the
 * header. It also forced a 278 px panel into narrower viewports, creating a
 * second, horizontal collision on very small GUI scales. These rules reserve
 * explicit lanes for the header, section navigation and introduction text.
 */
public final class SiegeSettingsLayout {
    public static final int HEADER_TOP = 7;
    public static final int HEADER_HEIGHT = 18;
    public static final int COMPACT_NAV_TOP = 31;
    public static final int NAV_BUTTON_HEIGHT = 17;
    public static final int NAV_GAP = 3;
    public static final int NAV_TO_INTRO_GAP = 13;
    public static final int INTRO_PROFILE_ROW = 24;
    public static final int NARROW_INTRO_WIDTH = 420;

    private SiegeSettingsLayout() { }

    /** Panel width that always honours the viewport and safe margins. */
    public static int panelWidth(int viewportWidth, int margin) {
        int width = Math.max(0, viewportWidth);
        int safe = Math.max(0, margin);
        return Math.max(0, Math.min(980, width - safe * 2));
    }

    public static int headerBottom(int panelY) {
        return panelY + HEADER_TOP + HEADER_HEIGHT;
    }

    public static int compactNavigationTop(int panelY) {
        return panelY + COMPACT_NAV_TOP;
    }

    /** Exclusive bottom edge of the compact section buttons. */
    public static int compactNavigationBottom(int panelY, int rows) {
        int count = Math.max(0, rows);
        if (count == 0) return compactNavigationTop(panelY);
        return compactNavigationTop(panelY) + count * (NAV_BUTTON_HEIGHT + NAV_GAP) - NAV_GAP;
    }

    public static int compactIntroTop(int panelY, int rows) {
        return compactNavigationBottom(panelY, rows) + NAV_TO_INTRO_GAP;
    }

    /** Returns only as many section columns as the current rail can contain. */
    public static int navigationColumns(int navWidth) {
        if (navWidth < 111) return 1;
        return SiegeUiLayout.settingsSectionColumns(navWidth);
    }

    public static int navigationCellWidth(int navWidth, int columns) {
        int count = Math.max(1, columns);
        int gap = NAV_GAP * (count - 1);
        return Math.max(1, (Math.max(0, navWidth) - gap) / count);
    }

    /**
     * Separates the intro's profile line when the two right/left labels would
     * compete for the same short row.
     */
    public static Intro intro(int contentWidth, int profileTextWidth) {
        int width = Math.max(0, contentWidth);
        int profile = Math.max(0, profileTextWidth);
        if (width < NARROW_INTRO_WIDTH) {
            return new Intro(width, width, INTRO_PROFILE_ROW, true);
        }
        int profileLimit = Math.min(width / 2, profile);
        int kickerLimit = Math.max(0, width - profileLimit - 8);
        return new Intro(kickerLimit, profileLimit, 0, false);
    }

    /** Maximum text widths and placement for the section intro. */
    public record Intro(int kickerWidth, int profileWidth, int profileY, boolean centerProfile) { }
}
