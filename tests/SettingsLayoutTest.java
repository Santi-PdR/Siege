import uy.santipdr.siege.client.SiegeSettingsLayout;

/** Regression tests for Settings header, section navigation and intro spacing. */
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

                var narrow = SiegeSettingsLayout.intro(320, 190);
                check(narrow.centerProfile() && narrow.profileY() >= 20,
                        "narrow profile should use a separate row");
                check(narrow.profileY() + 9 < 34,
                        "narrow profile overlaps the first control row");

                var wide = SiegeSettingsLayout.intro(560, 240);
                check(!wide.centerProfile() && wide.kickerWidth() + 8 + wide.profileWidth() <= 560,
                        "wide intro labels overlap");
                check(wide.profileWidth() <= 280, "profile must leave room for the section label");
                check(SiegeSettingsLayout.intro(419, 180).centerProfile(), "419px should stack the profile");
                check(!SiegeSettingsLayout.intro(420, 180).centerProfile(), "420px should use split labels");
            }
        }
        // Minecraft's minimum practical logical viewport is 320x240. At that
        // size, compact tabs must still leave at least one complete control row.
        for (int width : new int[] {320, 400, 600, 679}) {
            int margin = 6;
            int panel = SiegeSettingsLayout.panelWidth(width, margin);
            int navWidth = panel - 16;
            int columns = SiegeSettingsLayout.navigationColumns(navWidth);
            int rows = (5 + columns - 1) / columns;
            int intro = SiegeSettingsLayout.compactIntroTop(34, rows);
            int controlTop = intro + 34;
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
