"""Regression gate for the requested SIEGE navigation and interface cleanup."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
read = lambda path: (ROOT / path).read_text(encoding="utf-8")

menu = read("src/main/java/uy/santipdr/siege/client/SiegeMainMenu.java")
title = read("src/main/java/uy/santipdr/siege/client/SiegeTitleScreen.java")
guide_data = read("src/main/java/uy/santipdr/siege/client/SiegeGuideData.java")
guide = read("src/main/java/uy/santipdr/siege/client/SiegeGuideScreen.java")
settings = read("src/main/java/uy/santipdr/siege/client/SiegeSettingsScreen.java")
system = read("src/main/java/uy/santipdr/siege/client/SiegeSystemScreen.java")
diagnostics = read("src/main/java/uy/santipdr/siege/client/SiegeDiagnosticsScreen.java")
diagnostic_report = read("src/main/java/uy/santipdr/siege/client/SiegeDiagnosticReport.java")
hotkeys = read("src/main/java/uy/santipdr/siege/client/SiegeCopyPasteHotkeys.java")
copy_screen = read("src/main/java/uy/santipdr/siege/client/SiegeCopyPasteScreen.java")
chrome = read("src/main/java/uy/santipdr/siege/client/SiegeScreenChrome.java")
status = read("src/main/java/uy/santipdr/siege/client/SiegeStatusLine.java")

# Operations is no longer a home destination; its briefing records remain in the library.
assert "OPERATIONS" not in menu
assert "Action.MINECRAFT_SETTINGS" in menu
assert "new net.minecraft.client.gui.screens.OptionsScreen(this, minecraft.options)" in title
assert 'case MINECRAFT_SETTINGS ->' in title
assert "SiegeOperationsHubScreen.java" not in {p.name for p in CLIENT.glob("*.java")}
assert "new SiegeOperationsHubScreen" not in "\n".join(p.read_text(encoding="utf-8") for p in CLIENT.glob("*.java"))
assert "Category.OPERATIONS" not in guide_data and "OPERATIONS(" not in guide_data
assert "Category.BRIEFING" in guide_data
assert "OPERATIONS" not in guide
assert "Apariencia, audio, lectura, atajos y sistema." in title
assert "One center: presentation and scenes, audio, reading and accessibility, hotkeys and system." in title
assert "accessibility, backgrounds, hotkeys, system and your music" not in title

# No profile presets or CUSTOM presentation remains in live configuration screens.
for obsolete in ("SiegeClientProfile.java", "SiegeProfileSpec.java", "SiegeProfileMetrics.java"):
    assert not (CLIENT / obsolete).exists(), obsolete
for surface in (settings, system, diagnostics, diagnostic_report):
    assert "SiegeClientProfile" not in surface
    assert "CUSTOM" not in surface and "PERSONALIZADO" not in surface
assert "applyCalmPreset" not in read("src/main/java/uy/santipdr/siege/client/SiegeConfig.java")
assert "applyReadingPreset" not in read("src/main/java/uy/santipdr/siege/client/SiegeConfig.java")

# The on-screen F1/key-help subsystem and its configuration are gone.
assert not (CLIENT / "SiegeKeyHints.java").exists()
for p in CLIENT.glob("*.java"):
    text = p.read_text(encoding="utf-8")
    assert "SiegeKeyHints" not in text, p.name
    assert "key.siege.help" not in text, p.name
assert "keyHints" not in read("src/main/java/uy/santipdr/siege/client/SiegeConfig.java")
assert "F1" not in settings and "F1" not in diagnostics

# CopyPasteMod only reacts to assigned snippet keys and sends their text to chat.
assert "pollSlots(minecraft)" in hotkeys
assert "SiegeCopyPaste.send(minecraft, slot)" in hotkeys
for obsolete in ("pollOpen", "pollSilence", "ScreenOpener", "silenceKey"):
    assert obsolete not in hotkeys
assert "openKey" not in copy_screen
assert "CONTROLES NATIVOS DE MINECRAFT" not in settings
keys = read("src/main/java/uy/santipdr/siege/client/SiegeCopyPasteKeys.java")
assert "key.siege.copypaste.open" in keys
assert "key.siege.help" not in keys
assert "captureCopyPasteOpenKey" in settings
assert "SiegeCopyPasteKeys.applyOpenKey(selectedKey)" in settings
assert "key.siege.help" not in "\\n".join(p.read_text(encoding="utf-8") for p in CLIENT.glob("*.java"))

# Footer readiness/profile-fit metrics and generic build tags are not drawn.
assert "readiness()" not in diagnostic_report
assert "PREPARACIÓN" not in diagnostics and "READINESS" not in diagnostics
assert "renderSectionTag" not in chrome and "SiegeCommandStrip.render" not in chrome
assert "public static void render(Screen screen, GuiGraphics graphics) { }" in read("src/main/java/uy/santipdr/siege/client/SiegeCommandStrip.java")
assert "READINESS" not in status and "PREPARACIÓN" not in status
assert "Mod Menu" not in "\n".join(p.read_text(encoding="utf-8") for p in CLIENT.glob("*.java"))
readme = read("README.md")
assert "**SIEGE 5.71.0**" in readme
assert "Ajustes reorganizados" in readme
assert "SHA-256:" in readme
assert "La puerta **Operations** se retiró" not in readme
assert "ayuda emergente de **F1**" not in readme
assert "que aporta el jugador** (no se incluyen)" not in readme

# The default soundtrack uses SIEGE's bundled Minecraft audio path, independent of optional imports.
music = read("src/main/java/uy/santipdr/siege/client/SiegeMusic.java")
assert "public static void ensurePlaying()" in music
assert "SiegeMusic.ensurePlaying()" in title
assert "SiegeMenuAudio.ensurePlaying()" in music
config = read("src/main/java/uy/santipdr/siege/client/SiegeConfig.java")
menu_audio = read("src/main/java/uy/santipdr/siege/client/SiegeMenuAudio.java")
settings_audio = read("src/main/java/uy/santipdr/siege/client/SiegeSettingsScreen.java")
workflow = read(".github/workflows/build.yml")
for mode in ("MIX", "PERSONAL_ONLY", "BUNDLED_ONLY"):
    assert mode in config and mode in menu_audio
assert "MIS MÚSICAS · AGREGAR POR ENLACE" in settings_audio
assert "PersonalMusicTest.java" in workflow and "MenuAudioEngineTest.java" in workflow
toolchain = read("src/main/java/uy/santipdr/siege/client/SiegeAudioToolchain.java")
assert "sha256()" in toolchain and "SHA-256 verification failed" in toolchain
assert "2026.12.06" in toolchain and "releases/latest/download" not in toolchain
assert "isApprovedPlan" in toolchain and "MAX_DOWNLOAD_BYTES" in toolchain
assert "MAX_INSTALLED_BYTES" in toolchain and "release asset size verification failed" in toolchain
assert "ATOMIC_MOVE" in toolchain and "githubusercontent.com" in toolchain
assert "[A-Za-z0-9][A-Za-z0-9._-]{0,63}" in toolchain

# IMPR (Improbability Scroll) stays discoverable with limits and provenance.
knowledge = read("src/main/java/uy/santipdr/siege/client/SiegeKnowledgeData.java")
assert 'e("item-improbability-scroll"' in knowledge
assert "Can link Assembling or other Steel tables" in knowledge
assert "Acquisition, cost, consumption and limits remain unconfirmed." in knowledge

# Interface prose is operational, not metatext about examples.
for p in CLIENT.glob("*.java"):
    text = p.read_text(encoding="utf-8").lower()
    assert "ejemplos actuales" not in text, p.name
    assert "current examples" not in text, p.name

print("SIEGE navigation, profile removal, CopyPaste scope, key-help cleanup and footer simplification passed")
