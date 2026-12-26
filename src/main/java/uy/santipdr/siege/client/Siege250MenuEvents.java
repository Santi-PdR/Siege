package uy.santipdr.siege.client;

import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import uy.santipdr.siege.SiegeMod;

/** SIEGE home integration and session navigation trail. */
@Mod.EventBusSubscriber(modid = SiegeMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Siege250MenuEvents {
    private Siege250MenuEvents() { }

    /**
     * Home buttons are no longer re-cut here. Since 5.63 {@link SiegeMainMenu}
     * owns the rows, their widths and their destinations, so this listener only
     * keeps the session trail.
     */
    @SubscribeEvent
    public static void initialized(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof SiegeTitleScreen)) return;
        SiegeOperationsIndex.Route route = routeFor("SiegeTitleScreen");
        if (route != null) SiegeRouteHistory.record(route);
    }

    @SubscribeEvent
    public static void opening(ScreenEvent.Opening event) {
        Screen next = event.getNewScreen();
        if (next == null) return;
        SiegeOperationsIndex.Route route = routeFor(next.getClass().getSimpleName());
        if (route != null) SiegeRouteHistory.record(route);
    }

    private static SiegeOperationsIndex.Route routeFor(String simple) {
        return switch (simple) {
            case "SiegeBriefingScreen" -> SiegeOperationsIndex.Route.BRIEFING;
            // Detail pages have many possible parents; leave the originating
            // route intact rather than claiming every article came from Atlas.
            case "SiegeAtlasScreen" -> SiegeOperationsIndex.Route.ATLAS;
            case "SiegeGuideScreen" -> SiegeOperationsIndex.Route.ARMORY;
            case "SiegeRaceAtlasScreen" -> SiegeOperationsIndex.Route.RACES;
            case "SiegeProgressionMapScreen" -> SiegeOperationsIndex.Route.PROGRESSION;
            case "SiegeThreatBoardScreen" -> SiegeOperationsIndex.Route.THREATS;
            case "SiegeMediaRoomScreen" -> SiegeOperationsIndex.Route.MEDIA;
            case "SiegeMultiplayerScreen", "JoinMultiplayerScreen", "DirectJoinServerScreen", "ConnectScreen" -> SiegeOperationsIndex.Route.DEPLOYMENT;
            case "IntelScreenV3", "IntelPortraitScreen" -> SiegeOperationsIndex.Route.INTEL;
            case "SiegeKnowledgeScreen" -> SiegeOperationsIndex.Route.KNOWLEDGE;
            case "SiegeArchiveScreen" -> SiegeOperationsIndex.Route.FIELD_MANUAL;
            case "SiegeSystemScreen" -> SiegeOperationsIndex.Route.COMMAND;
            case "SiegeDiagnosticsScreen" -> SiegeOperationsIndex.Route.DIAGNOSTICS;
            case "SiegeSettingsScreen" -> SiegeOperationsIndex.Route.SETTINGS;
            case "SiegeSceneScreen" -> SiegeOperationsIndex.Route.BACKGROUNDS;
            default -> null;
        };
    }
}
