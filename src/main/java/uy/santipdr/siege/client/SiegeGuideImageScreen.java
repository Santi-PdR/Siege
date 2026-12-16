package uy.santipdr.siege.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import uy.santipdr.siege.SiegeMod;

/** Aspect-correct viewer of supplied originals; never crops or synthesizes artwork. */
public final class SiegeGuideImageScreen extends Screen {
    private final Screen parent;
    private final List<SiegeGuideData.Art> images;
    private int index;
    private ResourceLocation texture;
    public SiegeGuideImageScreen(Screen parent, List<SiegeGuideData.Art> images, int index) {
        super(Component.literal("SIEGE"));
        this.parent = parent; this.images = List.copyOf(images);
        this.index = Math.floorMod(index, images.size()); updateTexture();
    }
    private boolean spanish() { return SiegeUiText.spanish(); }

    private void updateTexture() { texture = new ResourceLocation(SiegeMod.MOD_ID, "textures/gui/guide/" + images.get(index).file()); }

    @Override protected void init() {
        SiegeUiSounds.resetHover();
        int buttonW = Math.min(100, (width - 32) / 3);
        SiegeButton back = addRenderableWidget(new SiegeButton(8, height - 27, buttonW, 19,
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
    }
    @Override public void render(GuiGraphics g, int mx, int my, float partialTick) {
        SiegeMusic.ensurePlaying(); g.fill(0, 0, width, height, 0xFF111012);
        var art = images.get(index);
        String title = (index + 1) + "/" + images.size() + " · " + art.caption(spanish())
                + (images.size() > 1 ? (spanish() ? "  ·  ←→ · Inicio/Fin" : "  ·  ←→ · Home/End") : "");
        g.drawCenteredString(font, SiegeTextFit.cutPlain(title, width - 16), width / 2, 8, SiegeTheme.INK);
        var box = SiegeGuideLayout.fitNative(new SiegeGuideLayout.Rect(8, 26, Math.max(1, width - 16), Math.max(1, height - 62)), art.width(), art.height());
        g.blit(texture, box.x(), box.y(), box.w(), box.h(), 0, 0, art.width(), art.height(), art.width(), art.height());
        super.render(g, mx, my, partialTick); SiegeUiSounds.updateHover(children());

        if (my >= 5 && my < 21 && font.width(title) > width - 16) g.renderTooltip(font, Component.literal(title), mx, my);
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
