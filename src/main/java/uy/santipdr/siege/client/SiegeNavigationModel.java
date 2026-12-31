package uy.santipdr.siege.client;

/** Minecraft-independent identity map for completed SIEGE 4.00 surfaces. */
public final class SiegeNavigationModel {
    public enum Section {
        HOME, BRIEFING, ATLAS, RACES, PROGRESSION, THREATS, KNOWLEDGE, DEPLOYMENT, INTEL,
        REFERENCE, FIELD_MANUAL, SETTINGS, COMMAND, DIAGNOSTICS, BACKGROUNDS, INSPECTOR, MEDIA, NATIVE, COPYPASTE
    }

    public record Descriptor(Section section, String es, String en, String code, int accent) {
        public String label(boolean spanish) { return spanish ? es : en; }

        /**
         * Sigla de la seccion para el encabezado.
         *
         * 5.70: el titulo dejaba de decir donde estaba el jugador en cuanto la
         * ventana era angosta (se recortaba el nombre completo). La sigla turno
         * no ocupa lugar y es unica por seccion, asi que el destino nunca se
         * pierde; el nombre largo se recupera en la ayuda de teclas.
         */
        public String acronym() {
            if (code != null && !code.isBlank()) return code;
            String source = en == null || en.isBlank() ? es : en;
            if (source == null || source.isBlank()) return "SIEGE";
            return source.substring(0, Math.min(3, source.length())).toUpperCase(java.util.Locale.ROOT);
        }
    }

    private SiegeNavigationModel() { }

    public static Descriptor forClassName(String className) {
        String simple = className == null ? "" : className.substring(className.lastIndexOf('.') + 1);
        return switch (simple) {
            case "SiegeTitleScreen" -> d(Section.HOME, "PORTADA", "HOME", "HOME", SiegeTheme.RED);
            case "SiegeBriefingScreen" -> d(Section.BRIEFING, "BRIEFING DE INGRESO", "ENTRY BRIEFING", "BRF", SiegeTheme.ORANGE);
            case "SiegeAtlasScreen" -> d(Section.ATLAS, "ATLAS TÁCTICO", "TACTICAL ATLAS", "ATL", SiegeTheme.GREEN);
            case "SiegeRaceAtlasScreen", "SiegeRaceVariantsScreen" ->
                    d(Section.RACES, "ATLAS DE RAZAS", "RACE ATLAS", "RAC", SiegeTheme.GOLD);
            case "SiegeProgressionMapScreen" -> d(Section.PROGRESSION, "MAPA DE PROGRESIÓN", "PROGRESSION MAP", "PRG", SiegeTheme.GOLD);
            case "SiegeThreatBoardScreen" -> d(Section.THREATS, "TABLERO DE AMENAZAS", "THREAT BOARD", "THR", SiegeTheme.RED);
            case "SiegeKnowledgeScreen", "SiegeKnowledgeFileScreen" ->
                    d(Section.KNOWLEDGE, "ENCICLOPEDIA DEL SERVIDOR", "SERVER ENCYCLOPEDIA", "ENC", SiegeTheme.GREEN);
            case "SiegeMultiplayerScreen", "JoinMultiplayerScreen", "DirectJoinServerScreen", "EditServerScreen",
                 "ConnectScreen", "DisconnectedScreen" -> d(Section.DEPLOYMENT, "DESPLIEGUE", "DEPLOYMENT", "DEP", SiegeTheme.RED);
            case "IntelScreenV3" -> d(Section.INTEL, "EXPEDIENTES DE INTEL", "INTEL DOSSIERS", "INT", SiegeTheme.GOLD);
            case "SiegeArchiveScreen" -> d(Section.FIELD_MANUAL, "MANUAL DE CAMPO", "FIELD MANUAL", "FLD", SiegeTheme.ORANGE);
            case "SiegeGuideScreen", "SiegeGuideImageScreen" -> d(Section.REFERENCE, "BIBLIOTECA DE REFERENCIA", "REFERENCE LIBRARY", "REF", SiegeTheme.GOLD);
            case "SiegePersonalMusicScreen", "SiegeMediaRoomScreen" -> d(Section.MEDIA, "SALA MULTIMEDIA", "MEDIA ROOM", "MED", SiegeTheme.CYAN);
            // CopyPasteMod es una seccion propia: antes caia en SISTEMA y la
            // cabecera decia "SIEGE // SISTEMA" adentro de un modulo de chat.
            case "SiegeCopyPasteScreen" -> d(Section.COPYPASTE, "MIS TEXTOS", "MY TEXTS", "CPM", SiegeTheme.CYAN);
            case "SiegeSettingsScreen" -> d(Section.SETTINGS, "CONFIGURACIÓN", "SETTINGS", "CFG", SiegeTheme.RED);
            // 5.67: el centro de comando vive dentro de Ajustes > Sistema.
            case "SiegeSystemScreen" -> d(Section.SETTINGS, "AJUSTES // SISTEMA", "SETTINGS // SYSTEM", "CFG", SiegeTheme.RED);
            case "SiegeDiagnosticsScreen" -> d(Section.DIAGNOSTICS, "DIAGNÓSTICO", "DIAGNOSTICS", "DIA", SiegeTheme.ORANGE);
            case "SiegeSceneScreen" -> d(Section.BACKGROUNDS, "FONDOS", "BACKGROUNDS", "BG", SiegeTheme.BLUE);
            case "IntelPortraitScreen" -> d(Section.INSPECTOR, "INSPECTOR INTEL", "INTEL INSPECTOR", "VIEW", SiegeTheme.GOLD);
            case "SoundOptionsScreen" -> d(Section.NATIVE, "MEZCLA DE AUDIO", "AUDIO MIX", "AUD", SiegeTheme.GOLD);
            case "VideoSettingsScreen" -> d(Section.NATIVE, "VIDEO", "VIDEO", "VID", SiegeTheme.CYAN);
            case "ControlsScreen", "KeyBindsScreen" -> d(Section.NATIVE, "CONTROLES", "CONTROLS", "CTL", SiegeTheme.BLUE);
            case "MouseSettingsScreen" -> d(Section.NATIVE, "MOUSE", "MOUSE", "MSE", SiegeTheme.BLUE);
            case "AccessibilityOptionsScreen", "AccessibilityOnboardingScreen" -> d(Section.NATIVE, "ACCESIBILIDAD", "ACCESSIBILITY", "ACC", SiegeTheme.GREEN);
            case "LanguageSelectScreen" -> d(Section.NATIVE, "IDIOMA", "LANGUAGE", "LNG", SiegeTheme.CYAN);
            case "PackSelectionScreen" -> d(Section.NATIVE, "RECURSOS", "RESOURCES", "PAK", SiegeTheme.GOLD);
            case "SelectWorldScreen", "CreateWorldScreen", "EditWorldScreen", "ExperimentsScreen",
                 "OptimizeWorldScreen", "BackupConfirmScreen", "CreateFlatWorldScreen", "PresetFlatWorldScreen" ->
                    d(Section.NATIVE, "ARCHIVOS DE MUNDO", "WORLD FILES", "WRD", SiegeTheme.GREEN);
            case "OptionsScreen", "SkinCustomizationScreen", "OnlineOptionsScreen", "ChatOptionsScreen" ->
                    d(Section.NATIVE, "SISTEMA", "SYSTEM", "SYS", SiegeTheme.ORANGE);
            default -> d(Section.NATIVE, "SISTEMA", "SYSTEM", "SYS", SiegeTheme.CYAN);
        };
    }

    /**
     * Carpeta de la que sale una ficha: es el primer tramo del camino del
     * membrete. «ENCICLOPEDIA / INFIERNO» dice de donde viene la hoja.
     *
     * Solo figuran las pantallas que son una ficha dentro de una seccion; las de
     * primer nivel no llevan camino porque su titulo ya nombra la seccion.
     */
    public static Descriptor parentOf(String className) {
        String simple = className == null ? "" : className.substring(className.lastIndexOf('.') + 1);
        return switch (simple) {
            case "SiegeKnowledgeFileScreen" -> forClassName("SiegeKnowledgeScreen");
            case "SiegeGuideImageScreen" -> forClassName("SiegeGuideScreen");
            case "SiegeRaceVariantsScreen" -> forClassName("SiegeRaceAtlasScreen");
            case "IntelPortraitScreen" -> forClassName("IntelScreenV3");
            case "SiegeSystemScreen", "SiegeDiagnosticsScreen", "SiegeSceneScreen" ->
                    forClassName("SiegeSettingsScreen");
            default -> null;
        };
    }

    public static int topInset(int width, int height) {
        return switch (SiegeUiLayout.density(width, height)) {
            case ULTRA_COMPACT -> 13;
            case COMPACT -> 15;
            case STANDARD, WIDE -> 17;
        };
    }
    public static int statusWidth(int width) {
        if (width < 420) return Math.max(80, width / 3);
        return Math.min(310, Math.max(180, width / 4));
    }
    private static Descriptor d(Section section, String es, String en, String code, int accent) {
        return new Descriptor(section, es, en, code, accent);
    }
}
