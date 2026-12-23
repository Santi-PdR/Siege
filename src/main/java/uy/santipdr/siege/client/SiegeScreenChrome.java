package uy.santipdr.siege.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/**
 * Shared operational chrome for SIEGE surfaces. Screen content remains
 * authoritative while navigation remains focused on the current screen.
 */
public final class SiegeScreenChrome {
    private static final long ENTRANCE_NS = 180_000_000L;
    private static final int ENTRANCE_ALPHA = 34;
    private static final Map<Screen, Long> ENTRANCE_STARTS = new WeakHashMap<>();

    private SiegeScreenChrome() { }

    /** Shared, low-opacity entrance transition for every custom SIEGE surface. */
    private static void renderEntrance(Screen screen, GuiGraphics g) {
        if (screen == null || SiegeConfig.reducedMotion || SiegeConfig.reduceFlashes || !SiegeConfig.menuEffects) {
            ENTRANCE_STARTS.remove(screen);
            return;
        }
        long now = System.nanoTime();
        long start = ENTRANCE_STARTS.computeIfAbsent(screen, ignored -> now);
        float progress = Math.max(0.0F, Math.min(1.0F, (now - start) / (float)ENTRANCE_NS));
        // Keep the completed timestamp while this screen instance lives.
        // Removing it here would make computeIfAbsent restart the transition on
        // the next frame; weak keys still release closed screens naturally.
        if (progress >= 1.0F) return;
        float eased = progress * progress * (3.0F - 2.0F * progress);
        int alpha = Math.round(ENTRANCE_ALPHA * (1.0F - eased));
        if (alpha > 0) g.fill(0, 0, screen.width, screen.height, (alpha << 24));
    }

    public static void renderOverlay(Screen screen, GuiGraphics g) {
        renderEntrance(screen, g);
        if (screen instanceof SiegeTitleScreen && screen.width >= 520 && screen.height >= 300)
            renderSceneTag(screen, g, spanish());
    }

    public static void renderHeader(GuiGraphics g, Screen screen, int x, int y, int width, String detail) {
        renderHeaderWithAction(g, screen, x, y, width, detail, 0);
    }

    /**
     * Encabezado que deja un hueco a la derecha para un boton.
     *
     * Antes el "detalle" se dibujaba alineado a la derecha del todo y sin saber
     * que la pantalla ponia un boton ahi arriba: el texto y el boton se pisaban
     * (se leia "ABRIR: ALT GRHRT"). Con {@code actionWidth} el detalle y el
     * titulo se recortan antes del hueco, y el boton va encima sin peleas.
     */
    public static void renderHeaderWithAction(GuiGraphics g, Screen screen, int x, int y, int width,
                                              String detail, int actionWidth) {
        if (screen == null || width < 24) return;
        var font = Minecraft.getInstance().font;
        boolean spanish = spanish();
        SiegeNavigationModel.Descriptor descriptor = SiegeNavigationModel.forClassName(screen.getClass().getName());
        int accent = descriptor.accent();
        String left = "SIEGE // " + descriptor.label(spanish);
        String right = detail == null ? "" : detail;
        int reserved = actionWidth <= 0 ? 8 : Math.min(width / 2, actionWidth + 8);
        int usable = Math.max(1, width - reserved);
        int ink = SiegeConfig.highContrast ? 0xFFFFFFFF : SiegeTheme.INK;
        int panel = SiegeConfig.highContrast ? 0xF708090B : 0xE70B0D10;
        // A quiet document tab rather than a floating software toolbar. Keep
        // all marks inside the header and preserve the full-contrast surface.
        g.fill(x, y, x + width, y + 18, panel);
        g.fill(x, y, x + Math.min(3, width), y + 18, accent);
        g.fill(x + 7, y + 16, x + width - 5, y + 17, 0xFF494441);
        g.fill(x + 7, y + 16, x + Math.min(width - 5, 27), y + 17, accent);
        // Alcance a la izquierda del detalle: el titulo se recorta ahi y nunca
        // se dibuja debajo de el, tenga el largo que tenga.
        int leftRoom = usable;
        if (!right.isBlank()) {
            // El detalle se recorta a la mitad del ancho disponible: si fuera
            // mas largo se comeria el titulo y volveriamos al texto encimado.
            String clipped = fit(right, Math.max(1, usable / 2));
            int rightStart = x + usable - font.width(clipped);
            g.drawString(font, clipped, rightStart, y + 4, accent, false);
            leftRoom = Math.max(1, rightStart - 10 - (x + 9));
        }
        // 5.70: si el nombre completo no entra, en lugar de dejarlo cortado a la
        // mitad ("SIEGE // BIBLIOTECA DE…") se muestra la sigla de la seccion,
        // que identifica el destino igual y nunca miente sobre donde se esta.
        String title = left;
        if (font.width(title) > leftRoom) {
            String acronym = "SIEGE // " + descriptor.acronym();
            if (font.width(acronym) <= leftRoom) title = acronym;
        }
        g.drawString(font, fit(title, leftRoom), x + 9, y + 4, ink, false);
    }

    private static void renderSceneTag(Screen screen, GuiGraphics g, boolean spanish) {
        if (screen.width < 520 || screen.height < 300) return;
        long now = System.currentTimeMillis();
        int index = SiegeBackgrounds.currentIndex(now);
        var font = Minecraft.getInstance().font;
        String kind = SiegeBackgrounds.sceneTag(index, spanish);
        String name = SiegeBackgrounds.name(index, spanish);
        long remaining = SiegeBackgrounds.rotationRemainingMs(now);
        String countdown = remaining < 0L ? "" : " · " + Math.max(0L, (remaining + 999L) / 1_000L) + "s";
        String text = kind + " // " + name + countdown;
        int accent = SiegeBackgrounds.isAnomaly(index) ? SiegeTheme.GOLD
                : SiegeBackgrounds.isFeatured(index) ? SiegeTheme.CYAN : SiegeTheme.MUTED;
        int w = Math.min(screen.width / 3, Math.max(128, font.width(text) + 14));
        int x = screen.width - w - 7;
        int y = 34;
        g.fill(x, y, x + w, y + 13, SiegeConfig.highContrast ? 0xF708090B : 0xD90B0D10);
        g.fill(x, y, x + 2, y + 13, accent);
        g.drawString(font, fit(text, w - 10), x + 6, y + 2,
                SiegeBackgrounds.isAnomaly(index) ? SiegeTheme.GOLD : SiegeTheme.MUTED, false);
    }

    private static String fit(String value, int width) { return SiegeTextFit.cut(value, width); }

    private static boolean spanish() {
        return SiegeUiText.spanish();
    }
}
