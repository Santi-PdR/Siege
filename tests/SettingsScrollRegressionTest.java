import uy.santipdr.siege.client.SiegeSettingsScroll;
import uy.santipdr.siege.client.SiegeSettingsScroll.Command;

/** Regression coverage for Settings scrolling in pixel rather than row units. */
public final class SettingsScrollRegressionTest {
    private static int checks;

    public static void main(String[] args) {
        int max = 1_000;
        int rows = 5;
        int rowStep = 28;
        check(SiegeSettingsScroll.apply(300, max, rows, rowStep, Command.PREVIOUS) == 272,
                "Up moves exactly one row");
        check(SiegeSettingsScroll.apply(300, max, rows, rowStep, Command.NEXT) == 328,
                "Down moves exactly one row");
        check(SiegeSettingsScroll.apply(300, max, rows, rowStep, Command.PAGE_UP) == 188,
                "Page Up moves visibleRows minus one rows");
        check(SiegeSettingsScroll.apply(300, max, rows, rowStep, Command.PAGE_DOWN) == 412,
                "Page Down moves visibleRows minus one rows from a nonzero offset");
        check(SiegeSettingsScroll.apply(0, max, rows, rowStep, Command.PAGE_DOWN) == 112,
                "Page Down starts at the top rather than jumping to the end");
        check(SiegeSettingsScroll.apply(0, max, rows, rowStep, Command.FIRST) == 0,
                "Home returns to the beginning");
        check(SiegeSettingsScroll.apply(300, max, rows, rowStep, Command.LAST) == max,
                "End reaches the exact pixel maximum");
        check(SiegeSettingsScroll.apply(950, max, rows, rowStep, Command.PAGE_DOWN) == max,
                "Page Down clamps at the content end");
        check(SiegeSettingsScroll.apply(0, max, rows, rowStep, Command.PAGE_UP) == 0,
                "Page Up clamps at the content start");
        check(SiegeSettingsScroll.apply(70, max, 1, rowStep, Command.PAGE_DOWN) == 98,
                "A one-row viewport still advances by one row");
        check(SiegeSettingsScroll.apply(-10, max, rows, rowStep, Command.NONE) == 0,
                "Offsets are clamped and no-op navigation is stable");
        check(SiegeSettingsScroll.apply(10, max, rows, rowStep, null) == 10,
                "Null command safely behaves as no-op");
        check(SiegeSettingsScroll.applyWheel(300, max, -1.0D, 30) == 330,
                "Wheel down advances by the requested pixel amount");
        check(SiegeSettingsScroll.applyWheel(300, max, 1.0D, 30) == 270,
                "Wheel up retreats by the requested pixel amount");
        check(SiegeSettingsScroll.applyWheel(10, max, 1_000.0D, 30) == 0,
                "Large wheel movement clamps at the top");
        check(SiegeSettingsScroll.applyWheel(990, max, -1_000.0D, 30) == max,
                "Large wheel movement clamps at the bottom");
        check(SiegeSettingsScroll.applyWheel(300, max, Double.NaN, 30) == 300,
                "NaN wheel input is ignored");
        check(SiegeSettingsScroll.applyWheel(300, max, Double.POSITIVE_INFINITY, 30) == 300,
                "Infinite wheel input is ignored");
        check(SiegeSettingsScroll.applyWheel(300, max, 0.0D, 30) == 300,
                "Zero wheel input is a no-op");
        check(SiegeSettingsScroll.applyWheel(-10, 0, -1.0D, 30) == 0,
                "Empty content remains at zero");
        System.out.println("Settings scroll: " + checks + " pixel-based navigation checks passed");
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
}
