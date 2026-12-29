package uy.santipdr.siege.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import uy.santipdr.siege.SiegeMod;

import java.util.List;
import java.util.stream.IntStream;

public final class SiegeBackgrounds {
    private static final List<ResourceLocation> SCENES = IntStream.range(0, SiegeSceneCatalog.count())
            .mapToObj(index -> scene(SiegeSceneCatalog.id(index))).toList();

    private SiegeBackgrounds() { }

    /** Timing is read live so Settings/config changes do not require a restart. */
    private static long sceneMs() {
        return Math.max(12_000L, Math.min(60_000L, SiegeConfig.backgroundSceneSeconds * 1_000L));
    }

    private static long crossfadeMs() {
        long requested = Math.max(0L, Math.min(10_000L, SiegeConfig.backgroundCrossfadeSeconds * 1_000L));
        return SiegeSceneSchedule.crossfadeDuration(requested, sceneMs(), SiegeConfig.reducedMotion);
    }

    // Slots are stable for the whole scene duration, but several callers ask per
    // frame (renderer, chrome, labels). One-slot memo per query removes the
    // repeated shuffle math without ever showing a stale scene.
    // Cambio a mano de escena: se funde desde la que estaba, no salta de golpe.
    private static int shownScene = -1;
    private static int fadingFrom = -1;
    private static long fadeBegan = 0L;

    private static long memoSlot = Long.MIN_VALUE;
    private static long memoDuration = -1L;
    private static int memoIndex = -1;

    public static int currentIndex(long now) {
        if (SiegeConfig.selectedScene >= 0) return Math.floorMod(SiegeConfig.selectedScene, SCENES.size());
        long duration = sceneMs();
        if (!SiegeConfig.animatedBackgrounds) return 0;
        long slot = Math.floorDiv(now, duration);
        if (memoIndex >= 0 && slot == memoSlot && duration == memoDuration) return memoIndex;
        int index = rotationIndex(slot);
        memoSlot = slot;
        memoDuration = duration;
        memoIndex = index;
        return index;
    }

    public static int nextIndex(long now) {
        int current = currentIndex(now);
        if (SiegeConfig.selectedScene >= 0 || !SiegeConfig.animatedBackgrounds) return current;
        return rotationIndex(Math.floorDiv(now, sceneMs()) + 1L);
    }

    private static int rotationIndex(long slot) {
        return SiegeSceneSchedule.index(slot, !SiegeConfig.reducedMotion && !SiegeConfig.reduceFlashes);
    }

    private static int sourceWidth(int index) { return SiegeSceneCatalog.width(index); }
    private static int sourceHeight(int index) { return SiegeSceneCatalog.height(index); }

    public static long rotationRemainingMs(long now) {
        if (SiegeConfig.selectedScene >= 0 || !SiegeConfig.animatedBackgrounds) return -1L;
        long duration = sceneMs();
        long local = Math.floorMod(now, duration);
        return duration - local;
    }

    public static float rotationProgress(long now) {
        if (SiegeConfig.selectedScene >= 0 || !SiegeConfig.animatedBackgrounds) return 0.0F;
        long duration = sceneMs();
        return Math.max(0.0F, Math.min(1.0F, Math.floorMod(now, duration) / (float)duration));
    }

    public static String rotationState(boolean spanish, long now) {
        if (SiegeConfig.selectedScene >= 0) return spanish ? "Fondo fijado" : "Background pinned";
        if (!SiegeConfig.animatedBackgrounds) return spanish ? "Rotación desactivada" : "Rotation disabled";
        long remaining = rotationRemainingMs(now);
        long seconds = Math.max(0, (remaining + 999L) / 1000L);
        return (spanish ? "Siguiente escena en " : "Next scene in ") + seconds + " s";
    }

    public static String rotationDetail(boolean spanish, long now) {
        if (SiegeConfig.selectedScene >= 0 || !SiegeConfig.animatedBackgrounds) return rotationState(spanish, now);
        int next = nextIndex(now);
        long seconds = Math.max(0, (rotationRemainingMs(now) + 999L) / 1000L);
        return (spanish ? "SIGUIENTE: " : "NEXT: ") + name(next, spanish) + " · " + seconds + " s";
    }

    public static void renderContainedRegion(GuiGraphics g, int x, int y, int w, int h, int index, float alpha) {
        if (w <= 0 || h <= 0) return;
        double scale = Math.min(w / (double)sourceWidth(index), h / (double)sourceHeight(index));
        int drawW = Math.max(1, (int)Math.floor(sourceWidth(index) * scale));
        int drawH = Math.max(1, (int)Math.floor(sourceHeight(index) * scale));
        renderRegion(g, x + (w - drawW) / 2, y + (h - drawH) / 2, drawW, drawH, index, alpha);
    }

    public static int count() { return SCENES.size(); }
    public static String name(int index) { return name(index, false); }
    public static String name(int index, boolean spanish) { return SiegeSceneCatalog.label(index, spanish); }
    public static boolean isAnomaly(int index) { return SiegeSceneCatalog.kind(index) == SiegeSceneCatalog.Kind.ANOMALY; }
    public static boolean isFeatured(int index) { return SiegeSceneCatalog.kind(index) == SiegeSceneCatalog.Kind.FEATURED; }

    public static String sceneTag(int index, boolean spanish) {
        return switch (SiegeSceneCatalog.kind(index)) {
            case STANDARD -> spanish ? "ESCENA" : "SCENE";
            case FEATURED -> spanish ? "DESTACADO" : "FEATURED";
            case ANOMALY -> spanish ? "ANOMALÍA VISUAL" : "VISUAL ANOMALY";
        };
    }

    public static String sourceTag(int index, boolean spanish) {
        return SiegeSceneCatalog.sourceLabel(index, spanish);
    }

    public static void renderPreview(GuiGraphics graphics, int width, int height, int index) {
        if (width <= 0 || height <= 0) return;
        int safeIndex = Math.floorMod(index, SCENES.size());
        drawScene(graphics, SCENES.get(safeIndex), width, height, 1.0F, safeIndex, 0.5F, false);
    }

    public static void renderRegion(GuiGraphics g, int x, int y, int w, int h, int index, float alpha) {
        if (w <= 0 || h <= 0 || alpha <= 0.0F) return;
        g.enableScissor(x, y, x + w, y + h);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        drawScene(g, SCENES.get(Math.floorMod(index, SCENES.size())), w, h, alpha, index, 0.5F, false);
        g.pose().popPose();
        g.disableScissor();
    }

    /**
     * Encuadre de una escena sobre el escritorio.
     *
     * {@code zoom} acerca la copia y las anclas —0 a 1— eligen qué parte del
     * original queda a la vista cuando la ventana no tiene su mismo formato. Es
     * el mismo archivo visto desde otro ángulo: la portada respira el encuadre
     * completo y cada sección se queda con el plano que le sirve a su lectura.
     */
    public record Framing(float zoom, float anchorX, float anchorY, int extraDarkness) {
        public static final Framing COVER = new Framing(1.0F, 0.5F, 0.5F, 0);

        public Framing(float zoom, float anchorX, float anchorY) {
            this(zoom, anchorX, anchorY, 0);
        }

        public Framing {
            zoom = Math.max(1.0F, Math.min(1.30F, zoom));
            anchorX = Math.max(0.0F, Math.min(1.0F, anchorX));
            anchorY = Math.max(0.0F, Math.min(1.0F, anchorY));
            extraDarkness = Math.max(0, Math.min(16, extraDarkness));
        }
    }

    /**
     * Encuadre de cada sección.
     *
     * Las secciones no llevan escenas propias —el archivo es uno— pero sí un
     * plano propio: la biblioteca deja aire a la izquierda donde apoya su índice,
     * el manual de campo y el tablero de amenazas se acercan, el mapa de
     * progresión baja el encuadre y la sala de medios deja la escena entera
     * porque su consola es la que manda. Sin sección conocida, encuadre neutro.
     */
    public static Framing framingFor(String sectionCode) {
        String code = sectionCode == null ? "" : sectionCode.trim().toUpperCase(java.util.Locale.ROOT);
        return switch (code) {
            case "HOME" -> new Framing(1.05F, 0.5F, 0.5F);
            case "REF" -> new Framing(1.02F, 0.42F, 0.5F, 2);
            case "ENC" -> new Framing(1.10F, 0.58F, 0.46F, 6);
            case "ATL" -> new Framing(1.14F, 0.36F, 0.44F, 4);
            case "RAC" -> new Framing(1.08F, 0.62F, 0.5F, 3);
            case "PRG" -> new Framing(1.04F, 0.5F, 0.58F, 3);
            case "THR" -> new Framing(1.16F, 0.64F, 0.42F, 5);
            case "FLD" -> new Framing(1.18F, 0.3F, 0.38F, 6);
            case "INT" -> new Framing(1.06F, 0.44F, 0.5F, 4);
            case "DEP" -> new Framing(1.08F, 0.5F, 0.42F);
            case "DIA" -> new Framing(1.02F, 0.5F, 0.5F, 3);
            case "MED", "CFG", "CPM", "BG" -> Framing.COVER;
            default -> Framing.COVER;
        };
    }

    /** Portada/cubierta con encuadre propio: mantiene la deriva lenta. */
    public static void renderFramed(GuiGraphics g, int width, int height, long now, Framing framing) {
        renderInternal(g, width, height, now, true, framing == null ? Framing.COVER : framing, true, 0);
    }

    private static int sceneSlot(int index, int shift) {
        return Math.floorMod(index + shift, SCENES.size());
    }

    /**
     * Lámina que le toca a cada sección.
     *
     * El archivo tiene una sola colección y rota despacio; cada sección se queda
     * con una lámina distinta de esa misma colección, así dos pantallas no
     * muestran el mismo plano del mismo cuadro. Los desplazamientos son fijos y
     * no se repiten, y la rotación los avanza a todos a la vez: la colección gira
     * una vez y cada hoja tiene su propia copia encima de la mesa.
     */
    static int sectionShift(String sectionCode) {
        String code = sectionCode == null ? "" : sectionCode.trim().toUpperCase(java.util.Locale.ROOT);
        return switch (code) {
            case "ENC" -> 3;
            case "INT" -> 5;
            case "ATL" -> 6;
            case "DEP" -> 8;
            case "RAC" -> 9;
            case "DIA" -> 11;
            case "PRG" -> 12;
            case "CFG" -> 14;
            case "THR" -> 15;
            case "FLD" -> 18;
            case "CPM" -> 20;
            default -> 0;
        };
    }

    /**
     * Escena de una hoja: quieta y encuadrada para su sección.
     *
     * Adentro de una hoja el fondo no se desplaza. El movimiento lento queda para
     * la portada y las previsualizaciones —donde la escena es lo que se mira— y
     * así nada se mueve detrás de un texto que se está leyendo.
     */
    public static void renderDeskScene(GuiGraphics g, int width, int height, long now, Framing framing) {
        renderDeskScene(g, width, height, now, framing, null);
    }

    /**
     * Escena de una hoja con la lámina de su sección.
     *
     * Con una escena fijada a mano manda esa: el jugador eligió el cuadro y todas
     * las hojas lo muestran (solo cambia el encuadre). Sin fijar, cada sección
     * toma su propia lámina de la rotación.
     */
    public static void renderDeskScene(GuiGraphics g, int width, int height, long now, Framing framing,
                                       String sectionCode) {
        int shift = SiegeConfig.selectedScene >= 0 ? 0 : sectionShift(sectionCode);
        renderInternal(g, width, height, now, true, framing == null ? Framing.COVER : framing, false, shift);
    }

    public static double panelFraction(int width, int height, double guiScale) {
        if (width <= 0) return 1.0D;
        boolean compact = width < 520 || height < 290;
        boolean three = guiScale >= 2.75 && guiScale < 3.75 && !compact;
        int margin = compact ? 9 : Math.max(14, width / 55);
        int menu = three ? Math.min(218, Math.max(198, width / 5))
                : Math.min(compact ? 176 : 212, Math.max(138, width / (compact ? 2 : 5)));
        menu = Math.max(0, Math.min(menu, width - margin * 2));
        return Math.max(0.0D, Math.min(1.0D, Math.min(width, margin + menu + (compact ? 12 : 18)) / (double)width));
    }

    public static int effectiveBackgroundDarkness() {
        return effectiveBackgroundDarkness(currentIndex(System.currentTimeMillis()));
    }

    public static int effectiveBackgroundDarkness(int sceneIndex) {
        int value = SiegeConfig.backgroundDarkness + SiegeSceneCatalog.darknessBias(sceneIndex);
        if (SiegeConfig.autoContrast) value = Math.max(value, SiegeConfig.highContrast ? 40 : 24);
        return Math.max(0, Math.min(76, value));
    }

    public static int effectivePanelDarkness() {
        int value = SiegeConfig.panelDarkness;
        if (SiegeConfig.autoContrast) value = Math.max(value, SiegeConfig.highContrast ? 78 : 66);
        return Math.max(20, Math.min(90, value));
    }

    public static void renderPanel(GuiGraphics g, int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) return;
        int alpha = effectivePanelDarkness() * 255 / 100;
        g.fill(x, y, x + width, y + height, (alpha << 24) | 0x00060504);
    }

    private static ResourceLocation scene(String id) {
        return SiegeTextures.texture("gui/backgrounds/" + id);
    }

    /** Normal full-screen menu rendering uses cover: no bars, no stretching. */
    public static void render(GuiGraphics graphics, int width, int height, long now) {
        renderInternal(graphics, width, height, now, true);
    }

    public static void renderCover(GuiGraphics graphics, int width, int height, long now) {
        renderInternal(graphics, width, height, now, true);
    }

    /** Cubierta/hoja con encuadre neutro y deriva lenta: el caso de la portada. */
    private static void renderInternal(GuiGraphics graphics, int width, int height, long now, boolean cover) {
        renderInternal(graphics, width, height, now, cover, Framing.COVER, true, 0);
    }

    private static void renderInternal(GuiGraphics graphics, int width, int height, long now, boolean cover,
                                       Framing framing, boolean drift, int shift) {
        if (width <= 0 || height <= 0) return;
        graphics.fill(0, 0, width, height, 0xFF0B0A08);

        long duration = sceneMs();
        long fadeDuration = crossfadeMs();
        boolean animated = SiegeConfig.animatedBackgrounds && SiegeConfig.selectedScene < 0;
        long slot = animated ? Math.floorDiv(now, duration) : 0L;
        long localMs = animated ? Math.floorMod(now, duration) : 0L;
        float local = animated ? localMs / (float)duration : 0.5F;
        int current = currentIndex(now);
        int next = rotationIndex(slot + 1);

        boolean allowPan = drift && !SiegeConfig.reducedMotion && !SiegeConfig.reduceFlashes
                && SiegeConfig.backgroundMotionIntensity > 0;
        float currentProgress = allowPan ? local : 0.5F;

        // Elegir escena a mano era un corte seco. Con fundido configurado se mezcla
        // desde la anterior en menos de un segundo; con movimiento reducido, no.
        long manualFade = Math.min(fadeDuration, 700L);
        if (current != shownScene) {
            if (shownScene >= 0 && manualFade > 0L && !SiegeConfig.reducedMotion
                    && SiegeConfig.selectedScene >= 0) {
                fadingFrom = shownScene;
                fadeBegan = now;
            } else {
                fadingFrom = -1;
            }
            shownScene = current;
        }
        float mix = 0.0F;
        if (fadingFrom >= 0) {
            long elapsed = now - fadeBegan;
            if (elapsed < 0L || elapsed >= manualFade || fadingFrom == current) {
                fadingFrom = -1;
            } else {
                mix = smoother(elapsed / (float)manualFade);
            }
        }
        if (fadingFrom >= 0) {
            int from = sceneSlot(fadingFrom, shift);
            drawScene(graphics, SCENES.get(from), width, height, 1.0F, from, 0.5F, false, cover, framing);
            int active = sceneSlot(current, shift);
            drawScene(graphics, SCENES.get(active), width, height, mix, active, currentProgress, allowPan, cover, framing);
        } else {
            int active = sceneSlot(current, shift);
            drawScene(graphics, SCENES.get(active), width, height, 1.0F, active, currentProgress, allowPan, cover, framing);
        }

        int darknessBias = SiegeSceneCatalog.darknessBias(sceneSlot(current, shift));
        if (animated && fadeDuration > 0L) {
            long fadeStart = duration - fadeDuration;
            if (localMs >= fadeStart) {
                float raw = Math.max(0.0F, Math.min(1.0F, (localMs - fadeStart) / (float)fadeDuration));
                float alpha = smoother(raw);
                if (alpha > 0.01F) {
                    float incomingProgress = allowPan ? Math.min(0.18F, raw * 0.18F) : 0.5F;
                    int in = sceneSlot(next, shift);
                    drawScene(graphics, SCENES.get(in), width, height, alpha, in, incomingProgress, allowPan, cover, framing);
                    darknessBias = Math.max(darknessBias,
                            Math.round(SiegeSceneCatalog.darknessBias(in) * alpha));
                }
                if (!SiegeConfig.reduceFlashes) {
                    int veilAlpha = Math.round((float)Math.sin(alpha * Math.PI) * 16.0F);
                    if (veilAlpha > 0) graphics.fill(0, 0, width, height, veilAlpha << 24);
                }
            }
        }

        int base = SiegeConfig.backgroundDarkness + darknessBias
                + (cover && framing != null ? framing.extraDarkness() : 0);
        if (SiegeConfig.autoContrast) base = Math.max(base, SiegeConfig.highContrast ? 40 : 24);
        int darkness = Math.max(0, Math.min(76, base)) * 255 / 100;
        graphics.fill(0, 0, width, height, darkness << 24);

        if (SiegeConfig.scanlines && SiegeConfig.scanlineIntensity > 0) {
            int baseSpacing = 4;
            int spacing = Math.max(baseSpacing, (height + 299) / 300);
            int maxAlpha = SiegeConfig.highContrast ? 10 : 24;
            int alpha = Math.max(1, Math.round(maxAlpha * SiegeConfig.scanlineIntensity / 100.0F));
            int lineColor = alpha << 24;
            for (int y = 0; y < height; y += spacing) graphics.fill(0, y, width, Math.min(height, y + 1), lineColor);
        }
    }

    private static void drawScene(GuiGraphics g, ResourceLocation texture, int w, int h, float alpha,
                                  int sceneIndex, float progress, boolean allowPan) {
        drawScene(g, texture, w, h, alpha, sceneIndex, progress, allowPan, false, Framing.COVER);
    }

    private static void drawScene(GuiGraphics g, ResourceLocation texture, int w, int h, float alpha,
                                  int sceneIndex, float progress, boolean allowPan, boolean cover) {
        drawScene(g, texture, w, h, alpha, sceneIndex, progress, allowPan, cover, Framing.COVER);
    }

    private static void drawScene(GuiGraphics g, ResourceLocation texture, int w, int h, float alpha,
                                  int sceneIndex, float progress, boolean allowPan, boolean cover, Framing framing) {
        if (w <= 0 || h <= 0 || alpha <= 0.0F) return;
        if (!SiegeTextures.drawable(texture)) return;
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, Math.max(0.0F, Math.min(1.0F, alpha)));

        int sourceW = sourceWidth(sceneIndex), sourceH = sourceHeight(sceneIndex);
        double scale = cover ? Math.max(w / (double)sourceW, h / (double)sourceH)
                : Math.min(w / (double)sourceW, h / (double)sourceH);

        // A tiny safe overscan creates real cinematic drift while preserving aspect ratio.
        // It is disabled completely by reduced-motion, flash-reduction and Performance mode.
        double motion = allowPan ? SiegeConfig.backgroundMotionIntensity / 100.0D : 0.0D;
        double overscan = cover && allowPan ? 1.0D + 0.045D * motion : 1.0D;

        // El encuadre de la sección acerca la copia y elige qué parte se ve: el
        // mismo archivo, otro plano. Solo se aplica a la escena de portada/hoja,
        // nunca a una copia montada que deba verse entera.
        double zoom = cover && framing != null ? framing.zoom() : 1.0D;
        int drawW = Math.max(1, (int)Math.ceil(sourceW * scale * overscan * zoom));
        int drawH = Math.max(1, (int)Math.ceil(sourceH * scale * overscan * zoom));
        int centerX = (w - drawW) / 2;
        int centerY = (h - drawH) / 2;
        int x = centerX;
        int y = centerY;
        if (cover && framing != null && drawW > w) {
            float anchor = framing.anchorX();
            x = -Math.min(Math.max(0, drawW - w), Math.round((drawW - w) * anchor));
        }
        if (cover && framing != null && drawH > h) {
            float anchor = framing.anchorY();
            y = -Math.min(Math.max(0, drawH - h), Math.round((drawH - h) * anchor));
        }

        if (cover && allowPan) {
            float eased = smoother(progress);
            float travel = (eased - 0.5F) * 2.0F;
            int availableX = Math.max(0, (drawW - w) / 2);
            int availableY = Math.max(0, (drawH - h) / 2);
            int dirX = ((sceneIndex * 37) % 3) - 1;
            int dirY = ((sceneIndex * 53 + 1) % 3) - 1;
            if (dirX == 0 && dirY == 0) dirX = 1;
            x += Math.round(travel * availableX * dirX * 0.72F);
            y += Math.round(travel * availableY * dirY * 0.58F);
        }
        // El recorte nunca debe dejar ver el fondo vacío. El encuadre de sección
        // mueve la copia a un costado y la deriva suma su propio desplazamiento:
        // sin este tope, la portada podía abrir una franja negra en el canto
        // cuando el acercamiento del encuadre superaba el margen del paneo.
        if (cover) {
            x = drawW <= w ? (w - drawW) / 2 : Math.max(w - drawW, Math.min(x, 0));
            y = drawH <= h ? (h - drawH) / 2 : Math.max(h - drawH, Math.min(y, 0));
        }

        g.blit(texture, x, y, drawW, drawH, 0, 0, sourceW, sourceH, sourceW, sourceH);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static float smoother(float x) {
        x = Math.max(0.0F, Math.min(1.0F, x));
        return x * x * x * (x * (x * 6.0F - 15.0F) + 10.0F);
    }
}
