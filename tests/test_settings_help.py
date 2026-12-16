"""Ensure each Settings control has player-facing, specific help text."""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SCREEN = (ROOT / "src/main/java/uy/santipdr/siege/client/SiegeSettingsScreen.java").read_text(encoding="utf-8")
TITLE = (ROOT / "src/main/java/uy/santipdr/siege/client/SiegeTitleScreen.java").read_text(encoding="utf-8")

HELP = SCREEN[SCREEN.index("private String help(String text)"):SCREEN.index("private String sectionLabel(Section value)")]
# Each marker corresponds to a distinct player setting, not a refactor or test-only change.
controls = [
    "SOMBRA DE INTERFAZ", "FONDOS ANIMADOS", "SCENE DRIFT", "TIME BETWEEN SCENES",
    "SCENE TRANSITION", "SCENE SHADE", "SCAN LINES", "TACTICAL ATMOSPHERE",
    "SIGNAL STRENGTH", "TITLE SIGNAL", "MUSIC VOLUME", "REPERTORIO",
    "NEW TRACK NOTICE", "NOTICE DURATION", "CUE VOLUME", "SELECTION SOUND", "SIEGE CUES",
    "OPEN IN READING MODE", "COMFORTABLE READING", "DARK PAPER", "HOME INTEL",
    "INTEL ANIMATIONS", "AUTO ROTATE", "PAUSE WHILE READING", "ROTATION PROGRESS",
    "DOSSIER STATE", "AUTO CONTRAST", "HIGH CONTRAST", "REDUCE FLASHES",
    "REDUCED MOTION", "MESSAGE KEYS", "CONFIRM BEFORE QUIT",
]
for marker in controls:
    assert marker in HELP, f"Missing specific help for {marker}"
    branch_start = HELP.rfind("        if (", 0, HELP.index(marker))
    branch_end = HELP.find("\n        if (", HELP.index(marker))
    branch = HELP[branch_start:branch_end if branch_end >= 0 else len(HELP)]
    assert "return label(" in branch and branch.count('"') >= 4, f"No bilingual explanation for {marker}"

assert "widget instanceof SiegeSlider" in SCREEN
assert "help(widget.getMessage().getString())" in SCREEN
assert "sourceMode.setTooltip" in SCREEN
assert "withFaceLabel(updated)" in SCREEN
assert "restart.setTooltip" in SCREEN and "prev.setTooltip" in SCREEN and "next.setTooltip" in SCREEN
assert "shuffleButton.setTooltip" in SCREEN
assert "gallery.setTooltip" in SCREEN and "resume.setTooltip" in SCREEN
assert "report.setTooltip" in SCREEN and "minecraftOptions.setTooltip" in SCREEN and "reset.setTooltip" in SCREEN
announcement = TITLE[TITLE.index("private void renderTrackAnnouncement"):TITLE.index("private void renderIntelPreview")]
assert "if (compact) return;" not in announcement
assert "int boxHeight = compact ? 30 : 34;" in announcement
assert "if (y + boxHeight + 18 > height) return;" in announcement
assert len(controls) >= 25
print(f"Settings help: {len(controls)} individual player controls have explicit contextual explanations")
