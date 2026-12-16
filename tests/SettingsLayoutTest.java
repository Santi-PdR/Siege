import uy.santipdr.siege.client.SiegeSettingsLayout;

/** Regression tests for compact Settings header, section navigation and control clearance. */
public final class SettingsLayoutTest {
    private static int checks;

    public static void main(String[] args) {
        for (int width = 96; width <= 2560; width += 7) {
            int margin = width < 420 ? 6 : width < 900 ? 8 : 14;
            int panel = SiegeSettingsLayout.panelWidth(width, margin);
            check(panel >= 0 && panel <= width - Math.min(width, margin * 2),
                    "panel escapes safe viewport at width " + width);
            check((width - panel) / 2 >= 0, "negative panel X at width " + width);
            int navWidth = Math.max(0, panel - 16);
            int columns = SiegeSettingsLayout.navigationColumns(navWidth);
            int cellWidth = SiegeSettingsLayout.navigationCellWidth(navWidth, columns);
            check(columns >= 1 && columns * cellWidth + (columns - 1) * SiegeSettingsLayout.NAV_GAP <= navWidth,
                    "section tabs overflow their rail at width " + width);

            for (int rows = 1; rows <= 4; rows++) {
                int panelY = 34;
                int headerBottom = SiegeSettingsLayout.headerBottom(panelY);
                int navTop = SiegeSettingsLayout.compactNavigationTop(panelY);
                int navBottom = SiegeSettingsLayout.compactNavigationBottom(panelY, rows);
                int introTop = SiegeSettingsLayout.compactIntroTop(panelY, rows);
                check(headerBottom <= navTop, "header overlaps tabs");
                check(navTop < navBottom && navBottom + 12 <= introTop,
                        "tabs overlap the introduction");

                int controlStart = SiegeSettingsLayout.compactControlTop(panelY, rows);
                check(controlStart == introTop + SiegeSettingsLayout.COMPACT_CONTROL_GAP,
                        "controls must follow the complete two-line heading");
            }
        }
        // Minecraft's minimum practical logical viewport is 320x240. At that
        // size, compact tabs must still leave at least one complete control row.
        for (int width : new int[] {320, 400, 600, 679}) {
            int margin = 6;
            int panel = SiegeSettingsLayout.panelWidth(width, margin);
            int navWidth = panel - 16;
            int columns = SiegeSettingsLayout.navigationColumns(navWidth);
            int rows = (6 + columns - 1) / columns;
            int intro = SiegeSettingsLayout.compactIntroTop(34, rows);
            int controlTop = intro + 28;
            int viewportBottom = 240 - 17;
            check(viewportBottom - controlTop >= 21,
                    "compact Settings hides its first control at " + width + "x240");
        }
        System.out.println("Settings layout: " + checks + " responsive bounds and no-overlap checks passed");
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
}
