package uy.santipdr.siege.client;

/**
 * Exact vanilla-screen allowlist. SIEGE may reskin title-menu flows, but it must
 * never leak into gameplay screens or third-party GUI classes.
 */
public final class SiegeMenuPolicy {
    public enum NativeFamily {
        NONE,
        NETWORK,
        SYSTEM,
        AUDIO,
        VIDEO,
        CONTROLS,
        MOUSE,
        ACCESSIBILITY,
        LANGUAGE,
        PACKS,
        WORLD,
        CONFIRM
    }

    private static final String ROOT = "net.minecraft.client.gui.screens.";
    private static final String OPTIONS = ROOT + "OptionsScreen";
    private static final String CREDITS = ROOT + "CreditsAndAttributionScreen";

    private SiegeMenuPolicy() { }

    public static NativeFamily nativeFamily(String name) {
        if (name == null) return NativeFamily.NONE;
        return switch (name) {
            case "net.minecraft.client.gui.screens.ConnectScreen",
                 "net.minecraft.client.gui.screens.DisconnectedScreen",
                 "net.minecraft.client.gui.screens.EditServerScreen",
                 "net.minecraft.client.gui.screens.DirectJoinServerScreen",
                 "net.minecraft.client.gui.screens.ReceivingLevelScreen",
                 "net.minecraft.client.gui.screens.DownloadingTerrainScreen",
                 "net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen" -> NativeFamily.NETWORK;

            case "net.minecraft.client.gui.screens.OptionsScreen",
                 "net.minecraft.client.gui.screens.SkinCustomizationScreen",
                 "net.minecraft.client.gui.screens.OnlineOptionsScreen",
                 "net.minecraft.client.gui.screens.ChatOptionsScreen",
                 "net.minecraft.client.gui.screens.CreditsAndAttributionScreen",
                 "net.minecraft.client.gui.screens.GenericDirtMessageScreen",
                 "net.minecraft.client.gui.screens.telemetry.TelemetryInfoScreen" -> NativeFamily.SYSTEM;

            case "net.minecraft.client.gui.screens.SoundOptionsScreen" -> NativeFamily.AUDIO;
            case "net.minecraft.client.gui.screens.VideoSettingsScreen" -> NativeFamily.VIDEO;
            case "net.minecraft.client.gui.screens.controls.ControlsScreen",
                 "net.minecraft.client.gui.screens.controls.KeyBindsScreen" -> NativeFamily.CONTROLS;

            // Forge 1.20.1 places MouseSettingsScreen directly under gui.screens.
            // Keep the controls-package alias as a harmless compatibility guard for
            // mappings/ports so this screen can never silently fall back to vanilla.
            case "net.minecraft.client.gui.screens.MouseSettingsScreen",
                 "net.minecraft.client.gui.screens.controls.MouseSettingsScreen" -> NativeFamily.MOUSE;

            case "net.minecraft.client.gui.screens.AccessibilityOptionsScreen",
                 "net.minecraft.client.gui.screens.AccessibilityOnboardingScreen" -> NativeFamily.ACCESSIBILITY;
            case "net.minecraft.client.gui.screens.LanguageSelectScreen" -> NativeFamily.LANGUAGE;
            case "net.minecraft.client.gui.screens.packs.PackSelectionScreen" -> NativeFamily.PACKS;

            case "net.minecraft.client.gui.screens.worldselection.SelectWorldScreen",
                 "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen",
                 "net.minecraft.client.gui.screens.worldselection.EditWorldScreen",
                 "net.minecraft.client.gui.screens.worldselection.ExperimentsScreen",
                 "net.minecraft.client.gui.screens.worldselection.OptimizeWorldScreen",
                 "net.minecraft.client.gui.screens.worldselection.BackupConfirmScreen",
                 "net.minecraft.client.gui.screens.worldselection.CreateFlatWorldScreen",
                 "net.minecraft.client.gui.screens.worldselection.PresetFlatWorldScreen",
                 "net.minecraft.client.gui.screens.worldselection.DatapackLoadFailureScreen" -> NativeFamily.WORLD;

            case "net.minecraft.client.gui.screens.ConfirmScreen" -> NativeFamily.CONFIRM;
            default -> NativeFamily.NONE;
        };
    }

    public static boolean nativeDialog(String name, boolean worldLoaded, boolean ownedConfirmation) {
        if (worldLoaded) return false;
        NativeFamily family = nativeFamily(name);
        if (family == NativeFamily.CONFIRM) return ownedConfirmation;
        return family != NativeFamily.NONE;
    }

    public static boolean hideNativeButton(String screenName, String translationKey) {
        if (screenName == null || translationKey == null) return false;
        if (OPTIONS.equals(screenName)) {
            return translationKey.equals("options.telemetry")
                    || translationKey.equals("options.credits_and_attribution");
        }
        if (CREDITS.equals(screenName)) {
            return translationKey.equals("credits_and_attribution.button.credits")
                    || translationKey.equals("credits_and_attribution.button.attribution");
        }
        return false;
    }

    public static int adjustedButtonY(String screenName, String translationKey, int y) {
        if (OPTIONS.equals(screenName) && "gui.done".equals(translationKey)) return Math.max(0, y - 24);
        return y;
    }

    /**
     * Pantallas nativas que se escriben sobre papel.
     *
     * Solo aquellas en las que todo el texto va dentro de un control: el juego
     * escribe lo demas en blanco y sobre una hoja no se leeria.
     */
    /**
     * Solo Opciones y Confirmacion: todo su texto va dentro de controles y se
     * vuelve a escribir con tinta. Aspecto de la piel y Controles traen ademas una
     * lista del juego, que onPaper rechaza, asi que conservan la lamina oscura.
     */
    public static boolean paperScreen(String screenName) {
        if (screenName == null) return false;
        return screenName.equals(OPTIONS) || screenName.equals(ROOT + "ConfirmScreen");
    }

    /**
     * La banda superior de Mundos solo lleva el titulo: su lista empieza mas abajo.
     *
     * Las demas pantallas de mundo con elementos propios escriben ademas rotulos o
     * pestanas ahi arriba, y esas conservan la banda entera.
     */
    public static boolean titleOnlyBand(String screenName) {
        return (ROOT + "worldselection.SelectWorldScreen").equals(screenName);
    }

    /**
     * Altura a la que ConfirmScreen escribe su titulo: centra el texto en la ventana,
     * entre 10 y 80 px. Con mensajes largos sube hasta el sitio del membrete.
     */
    public static int nativeQuestionTop(int screenHeight, int messageLines) {
        return Math.max(10, Math.min(80, (screenHeight - Math.max(0, messageLines) * 9) / 2 - 29));
    }

    /** Baja el buscador de Mundos: el juego lo deja a 3 px del titulo y al ras de la lamina. */
    public static int adjustedFieldY(String screenName, int y) {
        return titleOnlyBand(screenName) && y == 22 ? 28 : y;
    }

    public static boolean listRail(String screenName) {
        if (screenName == null) return false;
        return switch (screenName) {
            case "net.minecraft.client.gui.screens.LanguageSelectScreen",
                 "net.minecraft.client.gui.screens.packs.PackSelectionScreen",
                 "net.minecraft.client.gui.screens.controls.KeyBindsScreen",
                 "net.minecraft.client.gui.screens.worldselection.SelectWorldScreen",
                 "net.minecraft.client.gui.screens.worldselection.PresetFlatWorldScreen" -> true;
            default -> false;
        };
    }

    /**
     * Vanilla option screens draw their own title after their background. The
     * SIEGE overlay is later in the frame, so this returns the maximum safe band
     * that may be repainted before the custom header/context strip is drawn.
     * The 34px cap fully covers vanilla's title row while staying above ordinary
     * option controls; cramped layouts stop two pixels before their first widget.
     */
    public static int vanillaTitleMaskBottom(int firstWidgetY, int screenHeight) {
        int safeHeight = Math.max(0, screenHeight);
        if (safeHeight == 0) return 0;
        int beforeWidgets = firstWidgetY <= 0 ? 34 : Math.max(20, firstWidgetY - 2);
        return Math.min(safeHeight, Math.min(34, beforeWidgets));
    }

    /**
     * True when the screen keeps controls in the very top band (y < 20) near the
     * horizontal centre.
     *
     * World creation (1.20.1) puts its World/More/Game Rules tabs exactly there.
     * SIEGE painted its opaque header over that band, so the tabs were covered by
     * a strip reading "SIEGE // WORLD" and the screen lost every tab: the advanced
     * options existed but could not be reached. When this returns true the chrome
     * draws its identity as a small corner tag instead of the full header, and
     * never erases the vanilla title band.
     */
    public static boolean topBandOccupied(int screenWidth, int[] widgetXs, int[] widgetYs) {
        if (screenWidth <= 0 || widgetXs == null || widgetYs == null) return false;
        int count = Math.min(widgetXs.length, widgetYs.length);
        int leftLimit = screenWidth / 4;
        int rightLimit = screenWidth - screenWidth / 4;
        for (int i = 0; i < count; i++) {
            if (widgetYs[i] < 0 || widgetYs[i] >= 20) continue;
            if (widgetXs[i] >= leftLimit && widgetXs[i] <= rightLimit) return true;
        }
        return false;
    }

    public static int entryShade(long age, boolean effects, boolean reducedMotion) {
        if (!effects || reducedMotion || age < 0 || age >= 180) return 0;
        // Smoothstep removes the abrupt speed change of a linear veil at both
        // ends, while keeping the same short duration and low maximum opacity.
        double progress = age / 180.0;
        double eased = progress * progress * (3.0 - 2.0 * progress);
        return (int)Math.round(42.0 * (1.0 - eased));
    }
}
