package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraftforge.fml.ModList;
import uy.santipdr.siege.SiegeMod;

/** Live client status shared by command, diagnostics and operational chrome. */
public final class SiegeRuntimeStatus {
    public enum Health { READY, ATTENTION, ERROR }

    private SiegeRuntimeStatus() { }

    public static String version() {
        return ModList.get().getModContainerById(SiegeMod.MOD_ID)
                .map(container -> container.getModInfo().getVersion().toString()).orElse("DEV");
    }

    public static String forgeVersion() { return version("forge"); }
    public static String minecraftVersion() { return SharedConstants.getCurrentVersion().getName(); }

    public static String renderBackend() {
        ModList mods = ModList.get();
        if (mods.isLoaded("embeddium")) return "Embeddium " + version("embeddium");
        if (mods.isLoaded("rubidium")) return "Rubidium " + version("rubidium");
        if (mods.isLoaded("sodium")) return "Sodium " + version("sodium");
        return "Minecraft";
    }

    public static Health health() {
        if (SiegeDiagnosticReport.errors(false) > 0) return Health.ERROR;
        if (SiegeDiagnosticReport.warnings(false) > 0 || SiegeDiagnosticReport.notices(false) > 0) return Health.ATTENTION;
        return Health.READY;
    }

    public static List<String> warnings(boolean spanish) {
        List<String> warnings = new ArrayList<>();
        for (SiegeDiagnosticReport.Entry entry : SiegeDiagnosticReport.entries(spanish)) {
            if (entry.severity() != SiegeDiagnosticReport.Severity.OK) warnings.add(entry.detail());
        }
        return List.copyOf(warnings);
    }

    public static String healthLabel(boolean spanish) {
        return switch (health()) {
            case READY -> spanish ? "OPERATIVO" : "OPERATIONAL";
            case ATTENTION -> spanish ? "ATENCIÓN" : "ATTENTION";
            case ERROR -> spanish ? "CRÍTICO" : "CRITICAL";
        };
    }

    public static int healthAccent() {
        return switch (health()) {
            case READY -> SiegeTheme.GREEN;
            case ATTENTION -> SiegeTheme.GOLD;
            case ERROR -> SiegeTheme.RED;
        };
    }

    public static String audioLabel(boolean spanish) {
        int tracks = SiegeMusic.trackNames().size();
        String catalog = tracks + " " + (spanish ? (tracks == 1 ? "pista" : "pistas") : (tracks == 1 ? "track" : "tracks"));
        String order = SiegeMusic.shuffleEnabled()
                ? (spanish ? "orden aleatorio" : "shuffled")
                : (spanish ? "pista fijada: " : "pinned track: ") + SiegeMusic.pinnedTrackNumber();
        if (!SiegeConfig.music) return (spanish ? "Música apagada" : "Music off") + " · " + order + " · " + catalog;
        if (SiegeConfig.musicVolume == 0) return (spanish ? "Volumen al 0 %" : "Volume at 0%") + " · " + order + " · " + catalog;
        String state = SiegeMusic.isActuallyPlaying() ? SiegeMusic.currentTrackName() : (spanish ? "En espera" : "Waiting");
        return state + " · " + (spanish ? "volumen " + SiegeConfig.musicVolume + " %" : "volume " + SiegeConfig.musicVolume + "%") + " · " + order + " · " + catalog;
    }

    public static String backgroundLabel(boolean spanish) {
        long now = System.currentTimeMillis();
        int index = SiegeBackgrounds.currentIndex(now);
        String state = SiegeConfig.selectedScene >= 0 ? (spanish ? "Escena fijada" : "Pinned scene")
                : SiegeConfig.animatedBackgrounds ? (spanish ? "Rotación automática" : "Automatic rotation") : (spanish ? "Sin rotación" : "Not rotating");
        boolean motionSuppressed = SiegeConfig.reducedMotion || SiegeConfig.reduceFlashes;
        String motion = motionSuppressed
                ? (spanish ? "sin movimiento" : "no motion")
                : (spanish ? "movimiento " + SiegeConfig.backgroundMotionIntensity + " %" : "motion " + SiegeConfig.backgroundMotionIntensity + "%");
        String timing = (spanish ? "cada " : "every ") + SiegeConfig.backgroundSceneSeconds + " s · "
                + (spanish ? "fundido " : "fade ") + SiegeConfig.backgroundCrossfadeSeconds + " s · " + motion;
        String next = SiegeConfig.selectedScene < 0 && SiegeConfig.animatedBackgrounds
                ? " · " + (spanish ? "sigue " : "next ") + scene(SiegeBackgrounds.nextIndex(now), spanish)
                : "";
        String source = SiegeBackgrounds.sourceTag(index, spanish);
        return state + " · " + scene(index, spanish) + " · " + source + next + " · " + timing;
    }

    /** « · » separa datos; dentro de un nombre de escena se leeria como dos. */
    private static String scene(int index, boolean spanish) {
        return SiegeBackgrounds.name(index, spanish).replace(" · ", ": ");
    }

    /** Escena en uso en una sola frase; los tiempos se consultan en Ajustes. */
    public static String sceneLabel(boolean spanish) {
        long now = System.currentTimeMillis();
        String name = scene(SiegeBackgrounds.currentIndex(now), spanish);
        if (SiegeConfig.selectedScene >= 0) return name + (spanish ? " · fijada" : " · pinned");
        if (!SiegeConfig.animatedBackgrounds) return name + (spanish ? " · sin rotación" : " · not rotating");
        return name + (spanish ? " · sigue " : " · next ") + scene(SiegeBackgrounds.nextIndex(now), spanish);
    }

    public static String intelLabel(boolean spanish) {
        return IntelCatalog.total() + (spanish ? " expedientes · " : " dossiers · ")
                + IntelCatalog.count("UNIT") + (spanish ? " unidades · " : " units · ")
                + IntelCatalog.count("ADVANCED") + (spanish ? " avanzadas · " : " advanced · ")
                + IntelCatalog.count("TANK") + (spanish ? " tanques · " : " tanks · ")
                + IntelCatalog.count("BOSS") + (spanish ? " jefes · " : " bosses · ")
                + IntelCatalog.count("ELITE") + (spanish ? " élites · " : " elites · ")
                + IntelCatalog.count("SUPER-UNIT") + (spanish ? " superunidades · " : " super-units · ")
                + IntelCatalog.count("UNKNOWN") + (spanish ? " sin clasificar" : " unclassified");
    }

    public static String accessibilityLabel(boolean spanish) {
        List<String> states = new ArrayList<>();
        if (SiegeConfig.autoContrast) states.add(spanish ? "contraste automático" : "automatic contrast");
        if (SiegeConfig.highContrast) states.add(spanish ? "alto contraste" : "high contrast");
        if (SiegeConfig.reducedMotion) states.add(spanish ? "movimiento reducido" : "reduced motion");
        if (SiegeConfig.reduceFlashes) states.add(spanish ? "destellos reducidos" : "reduced flashes");
        if (states.isEmpty()) return spanish ? "Sin ajustes de accesibilidad" : "No accessibility settings";
        String text = String.join(" · ", states);
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    public static String prioritySummary(boolean spanish) {
        int critical = SiegeDiagnosticReport.errors(spanish);
        int attention = SiegeDiagnosticReport.warnings(spanish) + SiegeDiagnosticReport.notices(spanish);
        return (spanish ? "CRÍTICO " : "CRITICAL ") + critical + " · "
                + (spanish ? "ATENCIÓN " : "ATTENTION ") + attention + " · "
                + (spanish ? "OPERATIVO " : "OPERATIONAL ") + SiegeDiagnosticReport.operational(spanish);
    }

    private static String version(String modId) {
        return ModList.get().getModContainerById(modId)
                .map(container -> container.getModInfo().getVersion().toString()).orElse("-");
    }
}
