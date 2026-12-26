package uy.santipdr.siege.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import uy.santipdr.siege.SiegeMod;

/** Original-art inspector with pointer-centered zoom and an interactive overview map. */
public final class IntelPortraitScreen extends Screen {
    private final Screen parent;
    private IntelEntry entry;
    private final SiegeImageViewport camera = new SiegeImageViewport();
    private ResourceLocation texture;
    /** Fichas de la misma clase por las que se puede seguir con las flechas. */
    private final java.util.List<IntelEntry> siblings;
    private int index;
    private SiegeButton minus, plus, fitButton, backgroundButton, mapButton, zoomPresetButton, centerButton;
    private final int top = 64;
    private int bottom;
    private boolean draggingImage, draggingMap;

    public IntelPortraitScreen(Screen parent, IntelEntry entry) {
        this(parent, java.util.List.of(entry), 0);
    }

    /**
     * Inspector que puede seguir con la clase abierta.
     *
     * Ampliar una unidad y querer compararla con la siguiente obligaba a volver a
     * la ficha, salir de la ampliación y repetir el zoom. Con la lista de la clase
     * el registro se cambia sin mover la ventana ni el encuadre.
     */
    public IntelPortraitScreen(Screen parent, java.util.List<IntelEntry> siblings, int index) {
        super(Component.literal(siblings.isEmpty() ? "" : siblings.get(Math.max(0, Math.min(index, siblings.size() - 1))).name()));
        this.parent = parent;
        this.siblings = siblings == null || siblings.isEmpty() ? java.util.List.of() : java.util.List.copyOf(siblings);
        this.index = this.siblings.isEmpty() ? 0 : Math.max(0, Math.min(index, this.siblings.size() - 1));
        this.entry = this.siblings.isEmpty() ? null : this.siblings.get(this.index);
        texture = entry == null ? SiegePortraits.resolve("placeholder/classified") : SiegePortraits.resolve(entry.image());
    }
    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        draggingImage = draggingMap = false;
        bottom = Math.max(top + 1, height - 35);
        camera.resize(width - 16, bottom - top);
        int w = Math.min(92, (width - 28) / 4);
        int x = 8;
        minus = addRenderableWidget(new SiegeButton(x, height - 27, w, 19, Component.literal("−"), b -> changeZoom(camera.zoom() / 1.25, width / 2.0, (top + bottom) / 2.0), SiegeTheme.RED).setCompactCenter(true));
        plus = addRenderableWidget(new SiegeButton(x + w + 4, height - 27, w, 19, Component.literal("+"), b -> changeZoom(camera.zoom() * 1.25, width / 2.0, (top + bottom) / 2.0), SiegeTheme.RED).setCompactCenter(true));
        fitButton = addRenderableWidget(new SiegeButton(x + (w + 4) * 2, height - 27, w, 19,
                text("AJUSTAR", "FIT"), b -> { camera.reset(); refresh(); SiegeUiSounds.click(); }, SiegeTheme.GOLD));
        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, 64, 19,
                text("VOLVER", "BACK"), b -> onClose(), SiegeTheme.RED).setCompactCenter(true));
        back.setTooltip(Tooltip.create(text("Cierra el visor y vuelve a la ficha.",
                "Close the viewer and return to the dossier.")));
        int optionW = (width - 28) / 4;
        backgroundButton = addRenderableWidget(new SiegeButton(8, 39, optionW, 18, text(backgroundLabelEs(), backgroundLabelEn()), b -> {
            SiegeConfig.inspectorBackground = (SiegeConfig.inspectorBackground + 1) % 3; SiegeConfig.save(); SiegeUiSounds.click(); refresh();
        }, SiegeTheme.GOLD));
        backgroundButton.setTooltip(Tooltip.create(text("Alternar fondo negro, gris o papel", "Cycle black, gray or paper background")));
        mapButton = addRenderableWidget(new SiegeButton(12 + optionW, 39, optionW, 18, text(width < 480 ? "MAPA" : "MINIMAPA", width < 480 ? "MAP" : "MINIMAP"), b -> {
            SiegeConfig.inspectorMap = !SiegeConfig.inspectorMap; SiegeConfig.save();
            ((SiegeButton)b).setSelected(SiegeConfig.inspectorMap); refresh(); SiegeUiSounds.click();
        }, SiegeTheme.RED).setSelected(SiegeConfig.inspectorMap));
        // Con poco ancho el rotulo vale mas que el icono: "FONDO N…" no decia nada.
        if (optionW >= 116) { mapButton.withIcon("overview"); backgroundButton.withIcon("image"); }
        zoomPresetButton = addRenderableWidget(new SiegeButton(16 + optionW * 2, 39, optionW, 18, text("ZOOM 2×", "ZOOM 2×"), b -> {
            changeZoom(camera.zoom() < 1.99 || camera.zoom() >= 3.99 ? 2 : 4, width / 2.0, (top + bottom) / 2.0);
        }, SiegeTheme.RED));
        zoomPresetButton.setTooltip(Tooltip.create(text("Alternar ampliación precisa entre 2× y 4×", "Toggle precise magnification between 2× and 4×")));
        centerButton = addRenderableWidget(new SiegeButton(20 + optionW * 3, 39, optionW, 18, text("CENTRAR", "CENTER"), b -> {
            camera.centerOn(0.5, 0.5); refresh(); SiegeUiSounds.click();
        }, SiegeTheme.RED));
        centerButton.setTooltip(Tooltip.create(text("Centrar sin cambiar el zoom", "Center without changing zoom")));
        if (optionW >= 116) { fitButton.withIcon("image"); centerButton.withIcon("overview"); }
        minus.setTooltip(Tooltip.create(text("Alejar la imagen", "Zoom out")));
        plus.setTooltip(Tooltip.create(text("Ampliar la imagen", "Zoom in")));
        fitButton.setTooltip(Tooltip.create(text("Centrar y mostrar el expediente completo", "Center and show the complete artwork")));
        refresh();
    }
    private void changeZoom(double value, double x, double y) {
        if (camera.zoomAt(value, x - 8, y - top)) SiegeUiSounds.click();
        refresh();
    }
    private void refresh() {
        minus.active = camera.zoom() > 1.001;
        plus.active = camera.zoom() < 3.999;
        fitButton.active = camera.zoom() > 1.001;
        centerButton.active = camera.zoom() > 1.001 && (Math.abs(camera.visibleLeft() + camera.visibleRight() - 1) > 0.001
                || Math.abs(camera.visibleTop() + camera.visibleBottom() - 1) > 0.001);
        mapButton.active = width >= 500 && height >= 300;
        mapButton.setTooltip(Tooltip.create(!mapButton.active ? text("El minimapa necesita una ventana más amplia", "The minimap needs a larger window")
                : camera.zoom() <= 1.001 ? text("Aparecerá al ampliar la imagen", "Appears when the image is zoomed")
                : text("Clic o arrastre en el minimapa para desplazarte", "Click or drag the minimap to move")));
        mapButton.withBadge(SiegeConfig.inspectorMap ? label("SÍ", "ON") : label("NO", "OFF"));
        minus.setTooltip(Tooltip.create(minus.active ? text("Alejar la imagen", "Zoom out") : text("La imagen ya está ajustada completa", "The full image already fits")));
        plus.setTooltip(Tooltip.create(plus.active ? text("Ampliar la imagen", "Zoom in") : text("Ampliación máxima: 400%", "Maximum magnification: 400%")));
        zoomPresetButton.setMessage(text(camera.zoom() < 1.99 || camera.zoom() >= 3.99 ? "ZOOM 2×" : "ZOOM 4×",
                camera.zoom() < 1.99 || camera.zoom() >= 3.99 ? "ZOOM 2×" : "ZOOM 4×"));
        backgroundButton.setMessage(text(backgroundLabelEs(), backgroundLabelEn()));
    }
    private boolean hasMap() { return SiegeConfig.inspectorMap && camera.zoom() > 1.001 && width >= 500 && height >= 300; }
    private SiegeGalleryLayout.Rect map() { return new SiegeGalleryLayout.Rect(width - 120, top + 8, 104, 59); }
    /** Zona de la flecha «anterior» sobre el borde izquierdo de la imagen. */
    private int[] stepLeft() { return new int[]{10, (top + bottom - 46) / 2, 18, 46}; }

    /** Zona de la flecha «siguiente» sobre el borde derecho de la imagen. */
    private int[] stepRight() { return new int[]{width - 28, (top + bottom - 46) / 2, 18, 46}; }

    private boolean stepAvailable() { return siblings.size() > 1; }

    /** Cambia de ficha dentro de la clase, conservando el encuadre y el fondo. */
    private void step(int direction) {
        if (!stepAvailable()) return;
        index = Math.floorMod(index + direction, siblings.size());
        entry = siblings.get(index);
        texture = SiegePortraits.resolve(entry.image());
        SiegeUiSounds.click();
    }

    private void renderStepArrows(GuiGraphics g, int accent, int mouseX, int mouseY) {
        if (!stepAvailable()) return;
        int[] left = stepLeft();
        int[] right = stepRight();
        boolean hotLeft = mouseX >= left[0] && mouseX < left[0] + left[2] && mouseY >= left[1] && mouseY < left[1] + left[3];
        boolean hotRight = mouseX >= right[0] && mouseX < right[0] + right[2] && mouseY >= right[1] && mouseY < right[1] + right[3];
        g.fill(left[0], left[1], left[0] + left[2], left[1] + left[3], hotLeft ? 0xF0181512 : 0xB8100E0C);
        g.fill(right[0], right[1], right[0] + right[2], right[1] + right[3], hotRight ? 0xF0181512 : 0xB8100E0C);
        g.fill(left[0], left[1], left[0] + left[2], left[1] + 1, hotLeft ? SiegeTheme.GOLD : accent);
        g.fill(right[0], right[1], right[0] + right[2], right[1] + 1, hotRight ? SiegeTheme.GOLD : accent);
        // La fuente del juego no trae comillas angulares: se usan las flechas del
        // archivo, que ya se leen en el resto de la interfaz.
        g.drawCenteredString(font, "\u2190", left[0] + left[2] / 2, left[1] + left[3] / 2 - 4, hotLeft ? SiegeTheme.GOLD : 0xFFF1E2CF);
        g.drawCenteredString(font, "\u2192", right[0] + right[2] / 2, right[1] + right[3] / 2 - 4, hotRight ? SiegeTheme.GOLD : 0xFFF1E2CF);
    }

    private boolean inImage(double x, double y) { return x >= 8 && x < width - 8 && y >= top && y < bottom; }
    private void moveMap(double x, double y) {
        var map = map();
        camera.centerOn((x - map.x()) / map.w(), (y - map.y()) / map.h());
        updateCenterState();
    }
    private void updateCenterState() {
        centerButton.active = camera.zoom() > 1.001 && (Math.abs(camera.visibleLeft() + camera.visibleRight() - 1) > 0.001
                || Math.abs(camera.visibleTop() + camera.visibleBottom() - 1) > 0.001);
    }
    /** Teclas de la ficha, declaradas una sola vez (5.70). */

    /**
     * Inspector con teclado (5.70).
     *
     * Antes solo respondia al puntero: para ampliar habia que buscar el boton,
     * y para moverse por la imagen ampliada, arrastrar. Con una imagen de 640x360
     * a 400 % el arrastre era la unica forma de llegar a una esquina, y la rueda
     * no llega si el puntero salio del area.
     */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {

        switch (keyCode) {
            case org.lwjgl.glfw.GLFW.GLFW_KEY_EQUAL, org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ADD -> {
                changeZoom(camera.zoom() * 1.25, width / 2.0, (top + bottom) / 2.0);
                return true;
            }
            case org.lwjgl.glfw.GLFW.GLFW_KEY_MINUS, org.lwjgl.glfw.GLFW.GLFW_KEY_KP_SUBTRACT -> {
                changeZoom(camera.zoom() / 1.25, width / 2.0, (top + bottom) / 2.0);
                return true;
            }
            case org.lwjgl.glfw.GLFW.GLFW_KEY_0, org.lwjgl.glfw.GLFW.GLFW_KEY_KP_0 -> {
                camera.reset();
                refresh();
                SiegeUiSounds.click();
                return true;
            }
            case org.lwjgl.glfw.GLFW.GLFW_KEY_B -> {
                SiegeConfig.inspectorBackground = (SiegeConfig.inspectorBackground + 1) % 3;
                SiegeConfig.save();
                refresh();
                SiegeUiSounds.click();
                return true;
            }
            case org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT,
                 org.lwjgl.glfw.GLFW.GLFW_KEY_UP, org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN -> {
                if (camera.zoom() <= 1.001) return true;
                int step = (modifiers & org.lwjgl.glfw.GLFW.GLFW_MOD_SHIFT) != 0 ? 60 : 20;
                // Flecha izquierda descubre el borde izquierdo: la imagen se
                // mueve a la derecha, igual que al arrastrarla con el puntero.
                camera.drag(keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT ? step
                                : keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT ? -step : 0,
                        keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_UP ? step
                                : keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN ? -step : 0);
                updateCenterState();
                return true;
            }
            default -> { return super.keyPressed(keyCode, scanCode, modifiers); }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying();
        g.fill(0, 0, width, height, 0xFF0E0D0A);
        int accent = IntelPresentation.accent(entry.category());
        String amount = Math.round(camera.zoom() * 100) + "%";
        String sub = entry.code() + (stepAvailable() ? " · " + (index + 1) + "/" + siblings.size() : "") + " · " + amount;
        SiegeScreenChrome.renderLetterhead(g, this, width, 82, width - 10, entry.name(), sub, accent);
        String hint = draggingImage || draggingMap ? label("MOVIENDO IMAGEN · Flechas también exploran", "PANNING IMAGE · Arrow keys also pan")
                : camera.zoom() <= 1.001 ? label("IMAGEN COMPLETA · Rueda o +/- amplía · 0 ajusta",
                        "FULL IMAGE · Wheel or +/- zooms · 0 fits")
                : label("+/- zoom · Flechas exploran · Mayús acelera · 0 ajusta",
                        "+/- zoom · Arrows pan · Shift speeds up · 0 fits");
        int hintX = 8 + (Math.min(92, (width - 28) / 4) + 4) * 3 + 6;
        int hintW = width - 10 - hintX;
        if (hintW >= 150) g.drawString(font, SiegeTextFit.cutPlain(hint, hintW), hintX, height - 21, 0xFFADA294, false);
        int backdrop = switch (SiegeConfig.inspectorBackground) {
            case 1 -> 0xFF7D756B; case 2 -> 0xFFE7DFC9; default -> 0xFF0A0907;
        };
        g.fill(8, top, width - 8, bottom, backdrop);
        g.fill(8, top, width - 8, top + 1, accent);
        g.fill(8, bottom - 1, width - 8, bottom, accent);
        SiegeTheme.frame(g, 7, top - 1, width - 14, bottom - top + 2,
                draggingImage ? SiegeTheme.GOLD : accent);
        g.enableScissor(8, top, width - 8, bottom);
        g.blit(texture, 8 + (int)Math.round(camera.x()), top + (int)Math.round(camera.y()),
                (int)Math.round(camera.imageWidth()), (int)Math.round(camera.imageHeight()), 0, 0, 640, 360, 640, 360);
        g.disableScissor();
        renderStepArrows(g, accent, mouseX, mouseY);
        if (hasMap()) {
            var m = map();
            g.fill(m.x() - 3, m.y() - 3, m.right() + 3, m.bottom() + 3, 0xEE0E0D0A);
            g.fill(m.x() - 2, m.y() - 2, m.right() + 2, m.y() - 1, accent);
            g.blit(texture, m.x(), m.y(), m.w(), m.h(), 0, 0, 640, 360, 640, 360);
            int x1 = m.x() + (int)(camera.visibleLeft() * m.w());
            int x2 = m.x() + (int)(camera.visibleRight() * m.w());
            int y1 = m.y() + (int)(camera.visibleTop() * m.h());
            int y2 = m.y() + (int)(camera.visibleBottom() * m.h());
            g.fill(m.x(), m.y(), m.right(), y1, 0x88000000);
            g.fill(m.x(), y2, m.right(), m.bottom(), 0x88000000);
            g.fill(m.x(), y1, x1, y2, 0x88000000);
            g.fill(x2, y1, m.right(), y2, 0x88000000);
            SiegeTheme.frame(g, m.x() - 2, m.y() - 2, m.w() + 4, m.h() + 4,
                    draggingMap || m.contains(mouseX, mouseY) ? SiegeTheme.GOLD : accent);
            g.fill(x1, y1, x2, y1 + 1, 0xFFFFD978);
            g.fill(x1, y2 - 1, x2, y2, 0xFFFFD978);
            g.fill(x1, y1, x1 + 1, y2, 0xFFFFD978);
            g.fill(x2 - 1, y1, x2, y2, 0xFFFFD978);
            int cx = (x1 + x2) / 2;
            int cy = (y1 + y2) / 2;
            g.fill(cx - 2, cy, cx + 3, cy + 1, accent);
            g.fill(cx, cy - 2, cx + 1, cy + 3, accent);
        }
        int zoomBar = Math.max(1, Math.round((float)((camera.zoom() - 1) / 3.0) * (width - 16)));
        g.fill(8, bottom + 2, width - 8, bottom + 3, 0xFF46423C);
        if (camera.zoom() > 1.001) g.fill(8, bottom + 2, 8 + zoomBar, bottom + 3, accent);
        for (int mark = 0; mark < 4; mark++) {
            int mx = 8 + (width - 17) * mark / 3;
            g.fill(mx, bottom + 1, mx + 1, bottom + 4, SiegeTheme.MUTED);
        }
        super.render(g, mouseX, mouseY, partialTick);

        if (mouseY >= 5 && mouseY < 28 && mouseX >= 82 && font.width(entry.name()) > width - 110)
            g.renderTooltip(font, Component.literal(entry.code() + " · " + entry.name()), mouseX, mouseY);
        else if (mouseY >= height - 27 && mouseX >= hintX && hintW >= 150 && font.width(hint) > hintW)
            g.renderTooltip(font, Component.literal(hint), mouseX, mouseY);
        SiegeUiSounds.updateHover(children());
    }
    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        if (inImage(x, y) && Double.isFinite(delta) && delta != 0) {
            // The minimap is an overview, not the point in the artwork beneath it.
            boolean overMap = hasMap() && map().contains(x, y);
            changeZoom(camera.zoom() * Math.pow(1.25, Math.max(-4, Math.min(4, delta))), overMap ? width / 2.0 : x, overMap ? (top + bottom) / 2.0 : y);
            return true;
        }
        return super.mouseScrolled(x, y, delta);
    }
    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && stepAvailable()) {
            int[] left = stepLeft();
            int[] right = stepRight();
            if (x >= left[0] && x < left[0] + left[2] && y >= left[1] && y < left[1] + left[3]) { step(-1); return true; }
            if (x >= right[0] && x < right[0] + right[2] && y >= right[1] && y < right[1] + right[3]) { step(1); return true; }
        }
        if (button == 0 && hasMap() && map().contains(x, y)) {
            draggingMap = true;
            moveMap(x, y);
            return true;
        }
        if (button == 0 && inImage(x, y) && camera.zoom() > 1) {
            draggingImage = true;
            return true;
        }
        return super.mouseClicked(x, y, button);
    }
    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button == 0 && draggingMap) { moveMap(x, y); return true; }
        if (button == 0 && draggingImage) { camera.drag(dx, dy); updateCenterState(); return true; }
        return super.mouseDragged(x, y, button, dx, dy);
    }
    @Override
    public boolean mouseReleased(double x, double y, int button) {
        boolean handled = button == 0 && (draggingImage || draggingMap);
        if (button == 0) { draggingImage = draggingMap = false; }
        return super.mouseReleased(x, y, button) || handled;
    }
    @Override
    public void onClose() { SiegeUiSounds.back(); minecraft.setScreen(parent); }
    @Override
    public boolean isPauseScreen() { return false; }
    private Component text(String es, String en) { return Component.literal(label(es, en)); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
    private String backgroundLabelEs() {
        return switch (SiegeConfig.inspectorBackground) { case 1 -> width < 480 ? "GRIS" : "FONDO GRIS"; case 2 -> width < 480 ? "PAPEL" : "FONDO PAPEL"; default -> width < 480 ? "NEGRO" : "FONDO NEGRO"; };
    }
    private String backgroundLabelEn() {
        return switch (SiegeConfig.inspectorBackground) { case 1 -> width < 480 ? "GRAY" : "GRAY BACKGROUND"; case 2 -> width < 480 ? "PAPER" : "PAPER BACKGROUND"; default -> width < 480 ? "BLACK" : "BLACK BACKGROUND"; };
    }
}

