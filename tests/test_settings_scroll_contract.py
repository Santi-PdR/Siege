"""Check that the Settings screen uses the pixel-based scroll regression fix."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
SCREEN = (CLIENT / "SiegeSettingsScreen.java").read_text(encoding="utf-8")
SCROLL = (CLIENT / "SiegeSettingsScroll.java").read_text(encoding="utf-8")
JAVA_TEST = (ROOT / "tests/SettingsScrollRegressionTest.java").read_text(encoding="utf-8")
WORKFLOW = (ROOT / ".github/workflows/build.yml").read_text(encoding="utf-8")

assert "SiegeSettingsScroll.apply(scrollOffset, scrollMax, visibleRows, rowStep, command)" in SCREEN
assert "SiegeListKeys.apply(scrollOffset, scrollMax, action, visibleRows)" not in SCREEN
assert "int pagePixels = Math.max(1, rows - 1) * step;" in SCROLL
assert "case PAGE_UP -> current - pagePixels;" in SCROLL
assert "case PAGE_DOWN -> current + pagePixels;" in SCROLL
assert "SiegeSettingsScroll.applyWheel(scrollOffset, scrollMax, delta, 30)" in SCREEN
assert "Double.isFinite(delta) && delta != 0.0D" in SCREEN
assert "y >= controlStart && y < viewportBottom" in SCREEN
assert "public static int applyWheel(int offset, int maxOffset, double delta, int pixelsPerNotch)" in SCROLL
assert "double target = current - delta * Math.max(1, pixelsPerNotch);" in SCROLL
release = SCREEN.split("public boolean mouseReleased(", 1)[1].split("private void scrollTo", 1)[0]
assert "SiegeConfig.save()" not in release, "Mouse release must not rewrite config on every click"
for result in ("== 188", "== 412", "== 112", "== max", "== 98"):
    assert result in JAVA_TEST, f"Missing Settings keyboard-scroll regression case {result}"
for result in ("== 330", "== 270", "Double.NaN", "Double.POSITIVE_INFINITY", "== 0"):
    assert result in JAVA_TEST, f"Missing Settings wheel regression case {result}"
assert "SettingsScrollRegressionTest.java" in WORKFLOW
assert "java -cp build/layout-tests SettingsScrollRegressionTest" in WORKFLOW
print("Settings scroll contract: pixel/row units are separated and regression cases are wired")
