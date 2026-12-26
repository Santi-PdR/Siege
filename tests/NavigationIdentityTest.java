import uy.santipdr.siege.client.SiegeMainMenu;
import uy.santipdr.siege.client.SiegeNavigationModel;
import uy.santipdr.siege.client.SiegeUiLayout;

/** SIEGE 4.00 information architecture and native identity contract. */
public final class NavigationIdentityTest {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    public static void main(String[] args) {
        expect("uy.santipdr.siege.client.SiegeTitleScreen", SiegeNavigationModel.Section.HOME, "HOME", "HOME");
        expect("uy.santipdr.siege.client.SiegeBriefingScreen", SiegeNavigationModel.Section.BRIEFING, "BRF", "ENTRY BRIEFING");
        expect("uy.santipdr.siege.client.SiegeAtlasScreen", SiegeNavigationModel.Section.ATLAS, "ATL", "TACTICAL ATLAS");
        expect("uy.santipdr.siege.client.SiegeRaceAtlasScreen", SiegeNavigationModel.Section.RACES, "RAC", "RACE ATLAS");
        expect("uy.santipdr.siege.client.SiegeProgressionMapScreen", SiegeNavigationModel.Section.PROGRESSION, "PRG", "PROGRESSION MAP");
        expect("uy.santipdr.siege.client.SiegeThreatBoardScreen", SiegeNavigationModel.Section.THREATS, "THR", "THREAT BOARD");
        expect("uy.santipdr.siege.client.SiegeKnowledgeFileScreen", SiegeNavigationModel.Section.KNOWLEDGE, "ENC", "SERVER ENCYCLOPEDIA");
        expect("uy.santipdr.siege.client.SiegeKnowledgeScreen", SiegeNavigationModel.Section.KNOWLEDGE, "ENC", "SERVER ENCYCLOPEDIA");
        expect("uy.santipdr.siege.client.SiegeMultiplayerScreen", SiegeNavigationModel.Section.DEPLOYMENT, "DEP", "DEPLOYMENT");
        expect("uy.santipdr.siege.client.IntelScreenV3", SiegeNavigationModel.Section.INTEL, "INT", "INTEL DOSSIERS");
        expect("uy.santipdr.siege.client.SiegeGuideScreen", SiegeNavigationModel.Section.REFERENCE, "REF", "REFERENCE LIBRARY");
        expect("uy.santipdr.siege.client.SiegeArchiveScreen", SiegeNavigationModel.Section.FIELD_MANUAL, "FLD", "FIELD MANUAL");
        expect("uy.santipdr.siege.client.SiegeMediaRoomScreen", SiegeNavigationModel.Section.MEDIA, "MED", "MEDIA ROOM");
        expect("uy.santipdr.siege.client.SiegePersonalMusicScreen", SiegeNavigationModel.Section.MEDIA, "MED", "MEDIA ROOM");
        expect("uy.santipdr.siege.client.SiegeSettingsScreen", SiegeNavigationModel.Section.SETTINGS, "CFG", "SETTINGS");
        // 5.67: el centro de comando es un bloque de Ajustes, no una ventana aparte.
        expect("uy.santipdr.siege.client.SiegeSystemScreen", SiegeNavigationModel.Section.SETTINGS, "CFG", "SETTINGS // SYSTEM");
        expect("uy.santipdr.siege.client.SiegeDiagnosticsScreen", SiegeNavigationModel.Section.DIAGNOSTICS, "DIA", "DIAGNOSTICS");
        // 5.65: CopyPasteMod dejo de caer en SISTEMA y tiene su propia cabecera.
        expect("uy.santipdr.siege.client.SiegeCopyPasteScreen", SiegeNavigationModel.Section.COPYPASTE, "CPM", "MY TEXTS");
        expect("uy.santipdr.siege.client.SiegeSceneScreen", SiegeNavigationModel.Section.BACKGROUNDS, "BG", "BACKGROUNDS");
        expect("uy.santipdr.siege.client.IntelPortraitScreen", SiegeNavigationModel.Section.INSPECTOR, "VIEW", "INTEL INSPECTOR");
        expect("net.minecraft.client.gui.screens.SoundOptionsScreen", SiegeNavigationModel.Section.NATIVE, "AUD", "AUDIO MIX");
        expect("net.minecraft.client.gui.screens.VideoSettingsScreen", SiegeNavigationModel.Section.NATIVE, "VID", "VIDEO");
        expect("net.minecraft.client.gui.screens.controls.ControlsScreen", SiegeNavigationModel.Section.NATIVE, "CTL", "CONTROLS");
        expect("net.minecraft.client.gui.screens.MouseSettingsScreen", SiegeNavigationModel.Section.NATIVE, "MSE", "MOUSE");
        expect("net.minecraft.client.gui.screens.AccessibilityOptionsScreen", SiegeNavigationModel.Section.NATIVE, "ACC", "ACCESSIBILITY");
        expect("net.minecraft.client.gui.screens.LanguageSelectScreen", SiegeNavigationModel.Section.NATIVE, "LNG", "LANGUAGE");
        expect("net.minecraft.client.gui.screens.packs.PackSelectionScreen", SiegeNavigationModel.Section.NATIVE, "PAK", "RESOURCES");
        expect("net.minecraft.client.gui.screens.worldselection.SelectWorldScreen", SiegeNavigationModel.Section.NATIVE, "WRD", "WORLD FILES");
        check(SiegeNavigationModel.topInset(320, 240) < SiegeNavigationModel.topInset(1200, 700), "Compact inset");
        check(SiegeNavigationModel.statusWidth(300) < SiegeNavigationModel.statusWidth(1200), "Responsive status width");
        check(SiegeUiLayout.density(320, 240) == SiegeUiLayout.Density.ULTRA_COMPACT, "Ultra compact identity");
        // 5.63: the home menu is one table with one entry per destination.
        check(SiegeMainMenu.hasNoDuplicateActions(), "Home actions must not duplicate");
        check(SiegeMainMenu.rowCount() == 5, "Home menu keeps five aligned rows: deploy, then paired destinations");
        check(SiegeMainMenu.controlCount() >= SiegeMainMenu.rowCount(), "Every row has at least one control");
        check(SiegeMainMenu.rows().get(0).items().size() == 1
                        && SiegeMainMenu.isPrimary(SiegeMainMenu.rows().get(0).items().get(0)),
                "Deployment is the single primary action and opens the index");
        check(!SiegeMainMenu.actions().contains(SiegeMainMenu.Action.RESUME),
                "Home no longer offers a resume shortcut: it led nowhere the player asked for");
        check(SiegeMainMenu.actions().contains(SiegeMainMenu.Action.COPYPE), "CopyPasteMod is reachable from home");
        check(SiegeMainMenu.actions().contains(SiegeMainMenu.Action.SETTINGS), "Settings keeps its door");
        check(java.util.Arrays.stream(SiegeMainMenu.Action.values()).noneMatch(action -> action.name().equals("OPERATIONS")),
                "Operations entry should be retired");
        check(SiegeMainMenu.actions().contains(SiegeMainMenu.Action.MINECRAFT_SETTINGS), "Native Minecraft settings entry missing");
        check(SiegeMainMenu.actions().contains(SiegeMainMenu.Action.INTEL), "Intel entry missing");
        check(SiegeMainMenu.actions().contains(SiegeMainMenu.Action.LIBRARY), "Library entry missing");
        check(SiegeMainMenu.actions().contains(SiegeMainMenu.Action.MEDIA), "Media Room should be reachable directly from home");
        check(SiegeMainMenu.rowCount() == 5 && SiegeMainMenu.rows().get(1).paired(),
                "Entry and Library share a row without expanding the home menu vertically");
        for (int row = 0; row < SiegeMainMenu.rows().size(); row++) {
            var items = SiegeMainMenu.rows().get(row).items();
            check(SiegeMainMenu.shortcutFor(items.get(0)).equals(Integer.toString(row + 1)),
                    "Primary action must advertise its matching row key " + (row + 1));
            for (int item = 1; item < items.size(); item++) {
                check(SiegeMainMenu.shortcutFor(items.get(item)).isEmpty(),
                        "Secondary action must not advertise a key that opens another destination");
            }
        }
        for (int width : new int[]{320, 480, 640, 960, 1280, 1920}) {
            for (boolean compact : new boolean[]{true, false}) {
                SiegeMainMenu.Layout layout = SiegeMainMenu.layout(width, 240, 9, compact);
                check(layout.slots().size() == SiegeMainMenu.controlCount(), "Slot count " + width);
                for (SiegeMainMenu.Slot slot : layout.slots()) {
                    check(slot.x() >= 0 && slot.x() + slot.width() <= width, "Slot inside viewport " + width);
                    check(slot.width() > 0, "Positive width " + width);
                    // 5.64: with six rows the block must still fit a 240 px window.
                    check(slot.y() >= 0 && slot.y() + slot.height() <= 240, "Slot inside 240 px height " + width);
                }
            }
        }
        check(SiegeUiLayout.density(1280, 720) == SiegeUiLayout.Density.WIDE, "Wide identity");
        System.out.println("SIEGE home menu, native Minecraft options, Reference Library and navigation identities passed");
    }

    private static void expect(String className, SiegeNavigationModel.Section section, String code, String english) {
        var descriptor = SiegeNavigationModel.forClassName(className);
        check(descriptor.section() == section, className + " section -> " + descriptor.section());
        check(descriptor.code().equals(code), className + " code -> " + descriptor.code());
        check(descriptor.label(false).equals(english), className + " label -> " + descriptor.label(false));
    }
}
