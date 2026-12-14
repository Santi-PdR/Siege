package uy.santipdr.siege.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/**
 * Tira operativa compartida por las superficies del menu.
 *
 * Desde 5.70 no arma su propio texto: pide los tramos a {@link SiegeStatusLine}
 * y dibuja los que entran, cada uno con su color. Asi la portada, los ajustes y
 * la ficha de ayuda dicen exactamente lo mismo, en el mismo orden, y un tramo
 * nuevo aparece en todas a la vez.
 */
public final class SiegeCommandStrip {
    private SiegeCommandStrip() { }

    public static void render(Screen screen, GuiGraphics g) {
        boolean title = screen instanceof SiegeTitleScreen;
        boolean settings = screen instanceof SiegeSettingsScreen;
        // 5.70: la tira tambien acompana al centro de comando y al diagnostico,
        // que son las dos pantallas donde se resuelven los estados que muestra.
        boolean system = screen instanceof SiegeSystemScreen || screen instanceof SiegeDiagnosticsScreen;
        boolean any = title || settings || system;
        if (!any || screen.width < (title ? 650 : 520) || screen.height < 260) return;
        // En Crear mundo la banda pertenece al juego y el pie a sus botones.
        if (SiegeVanillaChrome.topBandBusy(screen)) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) return;

        boolean spanish = SiegeUiText.spanish();
        SiegeClientProfile.Profile profile = SiegeRuntimeStatus.profile();
        int accent = SiegeClientProfile.accent(profile);
        int health = SiegeRuntimeStatus.healthAccent();
        var font = minecraft.font;

        int maxWidth = title ? Math.max(260, screen.width - 320) : Math.max(280, screen.width - 80);
        int width = Math.min(settings || system ? 560 : 430, maxWidth);
        int x = (screen.width - width) / 2;
        int y = title ? screen.height - 33 : screen.height - 17;
        int h = 13;

        String profileText = profileText(profile, spanish);
        String healthText = SiegeRuntimeStatus.healthLabel(spanish);
        // El silencio temporal (F8) y la escucha de una pista son estados que se
        // activan a proposito y se olvidan: la tira los muestra para que el
        // jugador sepa por que no suena nada o que esta oyendo.
        if (SiegeMenuAudio.silenced()) {
            long left = SiegeMenuAudio.silenceRemainingSeconds();
            audioText = left > 0L ? (spanish ? "SILENCIO " + left + "s" : "MUTED " + left + "s")
                    : (spanish ? "SILENCIO" : "MUTED");
        } else if (SiegeMenuAudio.previewing()) {
            audioText = (spanish ? "ESCUCHA " : "PREVIEW ") + SiegeMenuAudio.currentTrackName();
        }

        // La escena y la pista que suena son contexto de la portada; en el resto
        // de las pantallas manda el estado operativo.
        String detail;
        if (title) {
            long now = System.currentTimeMillis();
            int scene = SiegeBackgrounds.currentIndex(now);
            String sceneText = SiegeBackgrounds.sceneTag(scene, spanish) + " " + SiegeBackgrounds.name(scene, spanish);
            detail = profileText + "  ·  " + sceneText;
        } else {
            detail = profileText;
        }
        int leftX = x + 6;
        int rightWidth = font.width(healthText);
        int rightX = x + width - 6 - rightWidth;
        // El centro de la tira lo ocupa el estado comun; lo de la portada se
        // recorta antes si no entra entero.
        int centerSpace = Math.max(1, rightX - leftX - 10);
        java.util.List<SiegeStatusLine.Segment> segments =
                SiegeStatusLine.fit(SiegeStatusLine.segments(spanish, fields()), centerSpace, font::width);
        String left = segments.isEmpty() ? SiegeTextFit.cutPlain(detail, centerSpace)
                : SiegeStatusLine.join(segments);

        g.pose().pushPose();
        g.pose().translate(0, 0, 448);
        g.fill(x, y, x + width, y + h, SiegeConfig.highContrast ? 0xF20A0B0D : 0xD90C0E10);
        g.fill(x, y, x + width, y + 1, 0xFF2E353A);
        g.fill(x, y, x + Math.min(70, width), y + 2, accent);
        g.fill(x + width - Math.min(52, width), y + h - 2, x + width, y + h, health);

        g.drawString(font, SiegeTextFit.cutPlain(left, centerSpace), leftX, y + 3,
                SiegeConfig.highContrast ? 0xFFFFFFFF : 0xFFC7CDD1, false);
        g.drawString(font, healthText, rightX, y + 3, health, false);
        g.pose().popPose();
    }

    /** Estado vivo del cliente, en un solo lugar. */
    public static SiegeStatusLine.Fields fields() {
        boolean muted = !SiegeConfig.music || SiegeConfig.musicVolume <= 0;
        boolean audible = !muted && !SiegeMenuAudio.silenced();
        int texts;
        try {
            texts = SiegeCopyPaste.library().countWithText();
        } catch (RuntimeException error) {
            texts = 0;
        }
        return new SiegeStatusLine.Fields(
                SiegeRuntimeStatus.version(),
                SiegeFaults.size(),
                SiegeRuntimeStatus.readiness(),
                audible,
                SiegeConfig.musicVolume,
                SiegeMenuAudio.silenced(),
                SiegeMenuAudio.silenceRemainingSeconds(),
                muted,
                SiegeConfig.reducedMotion,
                SiegeConfig.highContrast,
                IntelCatalog.total() > 0,
                texts);
    }

    private static String profileText(SiegeClientProfile.Profile profile, boolean spanish) {
        if (profile == SiegeClientProfile.Profile.CUSTOM) {
            SiegeClientProfile.Profile nearest = SiegeProfileMetrics.nearest();
            return "CUSTOM→" + SiegeClientProfile.shortLabel(nearest, spanish)
                    + " " + SiegeProfileMetrics.fitPercent(nearest) + "%";
        }
        return (spanish ? "PERFIL " : "PROFILE ") + SiegeClientProfile.label(profile, spanish);
    }
}
