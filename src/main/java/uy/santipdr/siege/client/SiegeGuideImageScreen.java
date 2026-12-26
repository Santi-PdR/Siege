package uy.santipdr.siege.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import uy.santipdr.siege.SiegeMod;

/**
 * Archivo fotográfico del manual: la imagen se presenta montada, no suelta.
 *
 * Cada captura va sobre un cartón con su pie de foto y, debajo, una tira de
 * contactos con el resto de imágenes del artículo: se compara sin salir, como se
 * hojea una hoja de negativos. La imagen nunca se recorta ni se deforma.
 */
public final class SiegeGuideImageScreen extends Screen {
    private static final int MAT = 0xFF23201A;
    private static final int MAT_EDGE = 0xFF4A4133;
    private static final int CARD = 0xFF171310;

    private final Screen parent;
    private final List<SiegeGuideData.Art> images;
    private int index;
    private ResourceLocation texture;

    /** Geometría del cartón, del pie y de la tira de contactos. */
    private int matX, matY, matW, matH, labelH;
    private int stripTop, thumbW, thumbH, thumbGap = 4, stripCount, stripStart;
    private int hoverThumb = -1;

    public SiegeGuideImageScreen(Screen parent, List<SiegeGuideData.Art> images, int index) {
        super(Component.literal("SIEGE"));
        this.parent = parent;
        this.images = List.copyOf(images);
        this.index = Math.floorMod(index, images.size());
        updateTexture();
    }

    private boolean spanish() { return SiegeUiText.spanish(); }

    private String label(String es, String en) { return SiegeUiText.of(es, en); }

    private void updateTexture() {
        texture = new ResourceLocation(SiegeMod.MOD_ID, "textures/gui/guide/" + images.get(index).file());
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        int buttonW = Math.min(100, (width - 32) / 3);
        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, 64, 19,
                Component.literal(spanish() ? "VOLVER" : "BACK"), b -> onClose(), SiegeTheme.RED)
                .withShortcut("Esc").setCompactCenter(true));
        back.setTooltip(Tooltip.create(Component.literal(spanish()
                ? "Vuelve al artículo que contiene estas imágenes."
                : "Return to the article that contains these images.")));
        for (int direction : new int[] {-1, 1}) {
            SiegeButton button = addRenderableWidget(new SiegeButton(width - 8 - (direction < 0 ? buttonW * 2 + 4 : buttonW), height - 27, buttonW, 19,
                    Component.literal(direction < 0 ? "←" : "→"), b -> step(direction), SiegeTheme.GOLD).setCompactCenter(true));
            button.active = images.size() > 1;
            button.setTooltip(Tooltip.create(Component.literal(spanish()
                    ? (direction < 0 ? "Ver la imagen anterior del artículo."
                            : "Ver la imagen siguiente del artículo.")
                    : (direction < 0 ? "View the previous article image."
                            : "View the next article image."))));
        }
        layout();
    }

    /**
     * Reparte la pantalla entre cartón, tira de contactos y flechas.
     *
     * La tira solo aparece cuando hay más de una imagen y alto de sobra; si no, el
     * cartón se queda con todo el espacio y el visor sigue siendo el de siempre.
     */
    private void layout() {
        int arrows = 27;
        boolean room = images.size() > 1 && height >= 200 && width >= 300;
        thumbH = room ? Math.max(14, Math.min(29, (height - 168) / 3)) : 0;
        int stripBand = room ? thumbH + 9 : 0;
        matX = 8;
        matY = 34;
        matW = Math.max(1, width - 16);
        matH = Math.max(1, height - matY - arrows - stripBand - 3);
        labelH = matH >= 96 && matW >= 210 ? 13 : 0;
        stripTop = matY + matH + 5;
        stripCount = 0;
        stripStart = 0;
        if (!room) return;
        thumbW = Math.max(26, Math.round(thumbH * 16.0F / 9.0F));
        int fit = Math.max(1, (matW + thumbGap) / (thumbW + thumbGap));
        stripCount = Math.min(images.size(), fit);
        stripStart = Math.max(0, Math.min(images.size() - stripCount, index - stripCount / 2));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partialTick) {
        SiegeMusic.ensurePlaying();
        g.fill(0, 0, width, height, 0xFF0F0D0A);
        var art = images.get(index);
        SiegeScreenChrome.renderLetterhead(g, this, width, 82, width - 10,
                spanish() ? "REGISTRO FOTOGRÁFICO" : "PHOTOGRAPHIC RECORD", (index + 1) + "/" + images.size()
                        + (images.size() > 1 && width >= 480 ? (spanish() ? "  ·  ←→ · Inicio/Fin" : "  ·  ←→ · Home/End") : ""),
                SiegeTheme.GOLD);
        layout();
        renderMat(g, art);
        renderStrip(g, mx, my);
        super.render(g, mx, my, partialTick);
        SiegeUiSounds.updateHover(children());
        tooltips(g, mx, my);
    }

    /** Cartón con la copia montada, su filete y el pie de foto. */
    private void renderMat(GuiGraphics g, SiegeGuideData.Art art) {
        g.fill(matX, matY, matX + matW, matY + matH, MAT);
        g.fill(matX, matY, matX + matW, matY + 1, MAT_EDGE);
        g.fill(matX, matY + matH - 1, matX + matW, matY + matH, MAT_EDGE);
        g.fill(matX, matY, matX + 1, matY + matH, MAT_EDGE);
        g.fill(matX + matW - 1, matY, matX + matW, matY + matH, MAT_EDGE);
        // La copia respira dentro del cartón: margen mayor abajo cuando hay pie.
        int inset = Math.max(6, Math.min(14, matW / 40));
        int copyTop = matY + Math.max(5, inset - 3);
        int copyBottom = matY + matH - Math.max(6, inset) - labelH;
        var box = SiegeGuideLayout.fit(new SiegeGuideLayout.Rect(matX + inset, copyTop,
                Math.max(1, matW - inset * 2), Math.max(1, copyBottom - copyTop)), art.width(), art.height());
        // Sombra bajo la copia: la separa del cartón sin dibujar otro marco.
        g.fill(box.x() + 2, box.y() + box.h() + 1, box.x() + box.w() + 2, box.y() + box.h() + 3, 0x66000000);
        g.blit(texture, box.x(), box.y(), box.w(), box.h(), 0, 0, art.width(), art.height(), art.width(), art.height());
        g.fill(box.x() - 1, box.y() - 1, box.x() + box.w() + 1, box.y(), 0xFF6A5D4A);
        g.fill(box.x() - 1, box.y() + box.h(), box.x() + box.w() + 1, box.y() + box.h() + 1, 0xFF6A5D4A);
        g.fill(box.x() - 1, box.y(), box.x(), box.y() + box.h(), 0xFF6A5D4A);
        g.fill(box.x() + box.w(), box.y(), box.x() + box.w() + 1, box.y() + box.h(), 0xFF6A5D4A);
        if (labelH == 0) return;
        int labelY = matY + matH - labelH + 2;
        String figure = "FIG. " + (index + 1 < 10 ? "0" : "") + (index + 1);
        int right = matX + matW - inset - font.width(figure);
        g.drawString(font, figure, right, labelY, SiegeTheme.MUTED, false);
        String caption = SiegeTextFit.cut(art.caption(spanish()), Math.max(20, right - matX - inset - 8));
        g.drawString(font, caption, matX + inset, labelY, SiegeTheme.INK, false);
    }

    /** Tira de contactos: el resto de imágenes del artículo, a un clic. */
    private void renderStrip(GuiGraphics g, int mx, int my) {
        hoverThumb = -1;
        if (stripCount <= 1) return;
        int total = stripCount * thumbW + (stripCount - 1) * thumbGap;
        int x = matX + (matW - total) / 2;
        for (int i = 0; i < stripCount; i++) {
            int source = stripStart + i;
            var art = images.get(source);
            int tx = x + i * (thumbW + thumbGap);
            boolean hot = mx >= tx && mx < tx + thumbW && my >= stripTop && my < stripTop + thumbH;
            if (hot) hoverThumb = i;
            boolean current = source == index;
            g.fill(tx - 1, stripTop - 1, tx + thumbW + 1, stripTop + thumbH + 1,
                    current ? SiegeTheme.GOLD : hot ? 0xFF6A5D4A : CARD);
            g.fill(tx, stripTop, tx + thumbW, stripTop + thumbH, 0xFF0E0C0A);
            var box = SiegeGuideLayout.fit(new SiegeGuideLayout.Rect(tx + 1, stripTop + 1,
                    Math.max(1, thumbW - 2), Math.max(1, thumbH - 2)), art.width(), art.height());
            ResourceLocation thumb = new ResourceLocation(SiegeMod.MOD_ID, "textures/gui/guide/" + art.file());
            if (current) {
                g.blit(thumb, box.x(), box.y(), box.w(), box.h(), 0, 0, art.width(), art.height(), art.width(), art.height());
            } else {
                // Las demás copias van veladas: se reconocen sin competir con la montada.
                net.minecraft.client.renderer.RenderSystem.enableBlend();
                net.minecraft.client.renderer.RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, hot ? 0.85F : 0.62F);
                g.blit(thumb, box.x(), box.y(), box.w(), box.h(), 0, 0, art.width(), art.height(), art.width(), art.height());
                net.minecraft.client.renderer.RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            }
            g.drawString(font, String.valueOf(source + 1), tx + 2, stripTop + thumbH - 10, 0xFFE0D6C4, true);
        }
        if (stripCount < images.size()) {
            String more = label("+" + (images.size() - stripCount) + " EN EL ARTÍCULO", "+" + (images.size() - stripCount) + " IN THE ARTICLE");
            g.drawString(font, SiegeTextFit.cut(more, Math.max(40, matW / 2)), matX + matW - font.width(SiegeTextFit.cut(more, Math.max(40, matW / 2))),
                    stripTop + thumbH + 1, SiegeTheme.MUTED, false);
        }
    }

    /** Ayuda en el lugar señalado: pie completo y número de figura de cada copia. */
    private void tooltips(GuiGraphics g, int mx, int my) {
        if (hoverThumb >= 0 && stripCount > 1) {
            var art = images.get(stripStart + hoverThumb);
            g.renderTooltip(font, Component.literal("FIG. " + (stripStart + hoverThumb + 1) + " · " + art.caption(spanish())), mx, my);
            return;
        }
        var art = images.get(index);
        String title = art.caption(spanish());
        int labelW = Math.max(20, matW - 2 * Math.max(6, Math.min(14, matW / 40)) - font.width("FIG. 99") - 8);
        boolean cut = font.width(title) > labelW && labelH > 0;
        if (cut && my >= matY + matH - labelH && my < matY + matH && mx >= matX && mx < matX + matW) {
            g.renderTooltip(font, Component.literal(title), mx, my);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && stripCount > 1 && my >= stripTop && my < stripTop + thumbH) {
            int total = stripCount * thumbW + (stripCount - 1) * thumbGap;
            int x = matX + (matW - total) / 2;
            for (int i = 0; i < stripCount; i++) {
                int tx = x + i * (thumbW + thumbGap);
                if (mx >= tx && mx < tx + thumbW) {
                    jump(stripStart + i);
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    /**
     * Teclado del visor: flechas (o A/D) cambian de imagen y Esc vuelve.
     *
     * Las capturas de Third Justice se miran seguidas; obligar a apuntar a dos
     * botones de 100 px en cada cambio hacia que la comparacion se abandonara.
     */
    /** Teclas del visor, declaradas una sola vez (5.70). */

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {

        // Inicio/Fin llevan directo a la primera y a la ultima captura: con cinco
        // imagenes, cuatro pulsaciones de flecha para llegar al final sobraban.
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_HOME) { jump(0); return true; }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_END) { jump(images.size() - 1); return true; }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_A) {
            step(-1); return true;
        }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_D) {
            step(1); return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** Salta a una captura concreta, sin recorrer el resto. */
    private void jump(int target) {
        if (images.size() < 2 || target == index) return;
        index = Math.floorMod(target, images.size());
        updateTexture();
        SiegeUiSounds.click();
    }

    private void step(int direction) {
        if (images.size() < 2) return;
        index = Math.floorMod(index + direction, images.size());
        updateTexture();
        SiegeUiSounds.click();
    }

    @Override public void onClose() { SiegeUiSounds.back(); minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
