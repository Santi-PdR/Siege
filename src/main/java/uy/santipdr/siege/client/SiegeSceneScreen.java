package uy.santipdr.siege.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.List;

/** Contact sheet and large preview; selection is committed only by Pin. */
public final class SiegeSceneScreen extends Screen {
    private final Screen parent;
    private int index, previousIndex, page;
    private long changedAt;
    private boolean cleanView, menuPreview, undoAvailable, favoritesOnly, compareView;
    private int undoScene;
    private boolean undoAnimated;
    private long cleanViewStartedAt;
    private double galleryWheel;
    private int wheelRegion;
    private int liveScene = -1;
    private SiegeButton contrast, undo, current, favorite, compare, favoritesFilter;
    private SiegeButton pin, auto, clean, previousPage, nextPage;
    private SiegeGalleryLayout layout;
    private final List<Thumbnail> thumbnails = new ArrayList<>();

    public SiegeSceneScreen(Screen parent) {
        super(Component.literal("SIEGE"));
        this.parent = parent;
        index = SiegeBackgrounds.currentIndex(System.currentTimeMillis());
        previousIndex = index;
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        thumbnails.clear();
        int firstVisible = layout == null ? index : page * layout.capacity();
        layout = SiegeGalleryLayout.of(width, height);
        addAction(0, width < 380 ? text("ANTERIOR", "PREVIOUS") : text("← ANTERIOR", "← PREVIOUS"), b -> step(-1), SiegeTheme.RED);
        addAction(1, width < 380 ? text("SIGUIENTE", "NEXT") : text("SIGUIENTE →", "NEXT →"), b -> step(1), SiegeTheme.RED);
        pin = addAction(2, text("FIJAR FONDO", "PIN BACKGROUND"), b -> pinCurrent(), SiegeTheme.GOLD);
        auto = addAction(3, width < 380 ? text("ROTAR", "ROTATE") : text("ROTACIÓN", "ROTATION"), b -> resumeRotation(), SiegeTheme.GOLD);
        addRenderableWidget(new SiegeButton(8, 7, 64, 19, text("VOLVER", "BACK"), b -> onClose(), SiegeTheme.RED)
                .setCompactCenter(true));
        int topWidth = Math.min(116, Math.max(60, width / 4));
        clean = addRenderableWidget(new SiegeButton(width - topWidth - 8, 7, topWidth, 19,
                width < 380 ? text("LIMPIA", "CLEAN") : text("VISTA LIMPIA", "CLEAN VIEW"), b -> toggleCleanView(), SiegeTheme.RED));
        previousPage = addRenderableWidget(new SiegeButton(width - 60, 36, 24, 20,
                Component.literal("←"), b -> changePage(-1), SiegeTheme.RED));
        nextPage = addRenderableWidget(new SiegeButton(width - 32, 36, 24, 20,
                Component.literal("→"), b -> changePage(1), SiegeTheme.RED));
        // Cada boton recibe el ancho de su nombre: nadie queda en «DESH.».
        String[] optionNames = {label("CONTRASTE", "CONTRAST"), label("DESHACER", "UNDO"), label("ACTUAL", "CURRENT"),
                "★", "A / B", label("SOLO ★", "★ ONLY")};
        int[] optionText = new int[optionNames.length];
        for (int i = 0; i < optionText.length; i++) optionText[i] = font.width(optionNames[i]);
        int[] optionW = SiegeUiLayout.tabWidths(optionText, width - 16, 4);
        int[] optionX = new int[optionW.length];
        for (int i = 0, next = 8; i < optionW.length; next += optionW[i] + 4, i++) optionX[i] = next;
        contrast = addRenderableWidget(new SiegeButton(optionX[0], 65, optionW[0], 18, Component.literal(optionNames[0]), b -> {
            menuPreview = !menuPreview; refresh(); SiegeUiSounds.click();
        }, SiegeTheme.RED).setCompactCenter(true));
        undo = addRenderableWidget(new SiegeButton(optionX[1], 65, optionW[1], 18, Component.literal(optionNames[1]), b -> {
            if (undoAvailable) {
                int oldScene = SiegeConfig.selectedScene;
                boolean oldAnimated = SiegeConfig.animatedBackgrounds;
                SiegeConfig.selectedScene = undoScene; SiegeConfig.animatedBackgrounds = undoAnimated;
                SiegeConfig.save();
                if (!SiegeConfig.lastSaveSucceeded) {
                    SiegeConfig.selectedScene = oldScene; SiegeConfig.animatedBackgrounds = oldAnimated;
                    showNotice(text("No se pudo guardar el fondo.", "Could not save the background."));
                    SiegeUiSounds.warning();
                    return;
                }
                undoAvailable = false;
                select(SiegeBackgrounds.currentIndex(System.currentTimeMillis())); refresh(); SiegeUiSounds.click();
            }
        }, SiegeTheme.GOLD).setCompactCenter(true));
        current = addRenderableWidget(new SiegeButton(optionX[2], 65, optionW[2], 18, Component.literal(optionNames[2]),
                b -> select(SiegeBackgrounds.currentIndex(System.currentTimeMillis())), SiegeTheme.GOLD).setCompactCenter(true));
        favorite = addRenderableWidget(new SiegeButton(optionX[3], 65, optionW[3], 18,
                Component.literal("★"), b -> toggleFavorite(), SiegeTheme.CYAN).setCompactCenter(true));
        compare = addRenderableWidget(new SiegeButton(optionX[4], 65, optionW[4], 18,
                Component.literal("A / B"), b -> { compareView = !compareView; refresh(); SiegeUiSounds.category(); },
                SiegeTheme.GREEN).setCompactCenter(true));
        favoritesFilter = addRenderableWidget(new SiegeButton(optionX[5], 65, optionW[5], 18, Component.literal(optionNames[5]),
                b -> toggleFavoritesFilter(), SiegeTheme.CYAN).setCompactCenter(true));
        favorite.setTooltip(Tooltip.create(text("★ guarda esta escena; V alterna favorito y G filtra la galería.",
                "★ save this scene; V toggles favorite and G filters the gallery.")));
        compare.setTooltip(Tooltip.create(text("Comparar la selección con el fondo en uso sin aplicarla.",
                "Compare the selection with the active background without applying it.")));
        favoritesFilter.setTooltip(Tooltip.create(text("Mostrar todas las escenas o solo las favoritas (G).",
                "Show all scenes or favorites only (G).")));
        current.setTooltip(Tooltip.create(text("Ver el fondo que está usando el menú", "Show the background currently used by the menu")));
        auto.setTooltip(Tooltip.create(text("Volver al cambio automático de fondos completos", "Resume automatic cycling of complete backgrounds")));
        pin.setTooltip(Tooltip.create(text("Usar esta imagen como fondo fijo", "Use this image as the fixed background")));
        undo.setTooltip(Tooltip.create(text("Restaurar la selección de fondo anterior", "Restore the previous background selection")));
        for (int slot = 0; slot < layout.capacity(); slot++) {
            Thumbnail tile = new Thumbnail(layout.tile(slot));
            thumbnails.add(addRenderableWidget(tile));
        }
        List<Integer> shownScenes = visibleScenes();
        int selectedOrdinal = shownScenes.indexOf(index);
        if (selectedOrdinal < 0 && !shownScenes.isEmpty()) selectedOrdinal = 0;
        page = shownScenes.isEmpty() ? 0 : Math.min((shownScenes.size() - 1) / layout.capacity(),
                Math.max(firstVisible / layout.capacity(), selectedOrdinal / layout.capacity()));
        refresh();
        applyVisibility();
    }

    private List<Integer> visibleScenes() {
        List<Integer> scenes = new ArrayList<>();
        for (int scene = 0; scene < SiegeBackgrounds.count(); scene++)
            if (!favoritesOnly || SiegeConfig.isSceneFavorite(scene)) scenes.add(scene);
        return scenes;
    }

    private void toggleFavorite() {
        if (!SiegeConfig.toggleSceneFavorite(index)) {
            showNotice(text("No se pudo guardar el favorito.", "Could not save the favorite."));
            SiegeUiSounds.back();
            return;
        }
        boolean nowFavorite = SiegeConfig.isSceneFavorite(index);
        if (favoritesOnly && !nowFavorite) {
            List<Integer> remaining = visibleScenes();
            if (remaining.isEmpty()) favoritesOnly = false;
            else if (!remaining.contains(index)) { index = remaining.get(0); page = 0; }
        }
        showNotice(text(nowFavorite ? "ESCENA GUARDADA" : "FAVORITO RETIRADO",
                nowFavorite ? "SCENE SAVED" : "FAVORITE REMOVED"));
        SiegeUiSounds.confirm();
        refresh();
    }

    private String notice = "";
    private long noticeUntil;
    private void showNotice(Component value) {
        notice = value == null ? "" : value.getString();
        noticeUntil = System.currentTimeMillis() + 2_500L;
    }

    private void toggleFavoritesFilter() {
        favoritesOnly = !favoritesOnly;
        List<Integer> scenes = visibleScenes();
        if (favoritesOnly && scenes.isEmpty()) showNotice(text("Aún no hay escenas favoritas · V guarda la actual.",
                "No favorite scenes yet · press V to save the current one."));
        int ordinal = scenes.indexOf(index);
        if (ordinal < 0 && !scenes.isEmpty()) { index = scenes.get(0); ordinal = 0; }
        page = scenes.isEmpty() ? 0 : ordinal / layout.capacity();
        refresh();
        SiegeUiSounds.category();
    }

    private SiegeButton addAction(int slot, Component label, Button.OnPress action, int color) {
        var r = layout.action(slot);
        return addRenderableWidget(new SiegeButton(r.x(), r.y(), r.w(), r.h(), label, action, color));
    }

    private void refresh() {
        List<Integer> scenes = visibleScenes();
        page = Math.max(0, Math.min(Math.max(0, (scenes.size() - 1) / layout.capacity()), page));
        pin.setSelected(SiegeConfig.selectedScene == index);
        pin.active = SiegeConfig.selectedScene != index;
        pin.setMessage(SiegeConfig.selectedScene == index ? text("FIJADO", "PINNED") : width < 380 ? text("FIJAR", "PIN") : text("FIJAR FONDO", "PIN BACKGROUND"));
        auto.setSelected(SiegeConfig.selectedScene < 0 && SiegeConfig.animatedBackgrounds);
        auto.active = !(SiegeConfig.selectedScene < 0 && SiegeConfig.animatedBackgrounds);
        int start = page * layout.capacity();
        for (int i = 0; i < thumbnails.size(); i++) {
            Thumbnail tile = thumbnails.get(i);
            int ordinal = start + i;
            int nextScene = ordinal < scenes.size() ? scenes.get(ordinal) : -1;
            // Thumbnail widgets are reused across pages and favorite filters.
            // A focused tile must not silently become a different scene.
            if (tile.scene != nextScene && getFocused() == tile) setFocused(null);
            tile.scene = nextScene;
            tile.active = tile.scene >= 0;
            tile.visible = tile.active && !cleanView;
            if (!tile.active && getFocused() == tile) setFocused(null);
            tile.setMessage(tile.active ? Component.literal((SiegeConfig.isSceneFavorite(tile.scene) ? "★ " : "")
                    + SiegeBackgrounds.name(tile.scene, spanish())) : Component.empty());
            if (tile.active) tile.setTooltip(Tooltip.create(Component.literal((tile.scene + 1) + " / " + SiegeBackgrounds.count()
                    + " · " + SiegeBackgrounds.sourceTag(tile.scene, spanish())
                    + " · " + SiegeBackgrounds.sceneTag(tile.scene, spanish())
                    + (SiegeConfig.isSceneFavorite(tile.scene) ? " · ★ " + text("FAVORITA", "FAVORITE").getString() : "")
                    + " · " + tile.getMessage().getString())));
        }
        for (var child : children()) if (child instanceof AbstractWidget widget)
            if (widget.getTooltip() == null) widget.setTooltip(Tooltip.create(widget.getMessage()));
        current.setTooltip(Tooltip.create(text("Ver el fondo que está usando el menú", "Show the background currently used by the menu")));
        contrast.setSelected(menuPreview).withFaceLabel(font.width(label("CONTRASTE", "CONTRAST")) + 11 > contrast.getWidth() ? label("VELO", "VEIL") : label("CONTRASTE", "CONTRAST"))
                .withBadge(contrast.getWidth() < 84 ? "" : menuPreview ? label("SÍ", "ON") : label("NO", "OFF"));
        pin.withIcon("pin"); auto.withIcon("image");
        if (width >= 480) clean.withIcon("eye");
        contrast.setTooltip(Tooltip.create(text("Previsualizar la oscuridad efectiva y el panel exactamente como los aplica el menú", "Preview effective darkness and panel exactly as the menu applies them")));
        undo.active = undoAvailable;
        favorite.setSelected(SiegeConfig.isSceneFavorite(index));
        favorite.setTooltip(Tooltip.create(text(SiegeConfig.isSceneFavorite(index)
                        ? "Quitar esta escena de favoritos. V alterna; G muestra solo favoritos."
                        : "Guardar esta escena en favoritos. V alterna; G muestra solo favoritos.",
                SiegeConfig.isSceneFavorite(index)
                        ? "Remove this scene from favorites. V toggles; G filters to favorites."
                        : "Save this scene to favorites. V toggles; G filters to favorites.")));
        compare.setSelected(compareView);
        favoritesFilter.setSelected(favoritesOnly);
        favoritesFilter.setMessage(text(favoritesOnly ? "SOLO ★" : "TODAS", favoritesOnly ? "★ ONLY" : "ALL"));
        favoritesFilter.setTooltip(Tooltip.create(text("Mostrar todas las escenas o solo las favoritas (G).",
                "Show all scenes or favorites only (G).")));
        compare.setTooltip(Tooltip.create(text("Comparar la selección con el fondo en uso sin aplicarla.",
                "Compare the selection with the active background without applying it.")));
        undo.setTooltip(Tooltip.create(undoAvailable ? text("Restaurar el fondo y la rotación anteriores", "Restore the previous background and rotation")
                : text("Disponible después de fijar un fondo o reactivar la rotación", "Available after pinning a background or resuming rotation")));
        pin.setTooltip(Tooltip.create(SiegeConfig.selectedScene == index ? text("Este fondo ya está fijado", "This background is already pinned")
                : text("Aplicar la imagen seleccionada al menú", "Apply the selected image to the menu")));
        auto.setTooltip(Tooltip.create(auto.active ? text("Reactivar los cambios automáticos de fondo", "Resume automatic background changes")
                : text("La rotación automática ya está activa", "Automatic rotation is already active")));
        previousPage.active = page > 0;
        nextPage.active = (page + 1) * layout.capacity() < scenes.size();
        previousPage.setTooltip(Tooltip.create(text("Página anterior de miniaturas", "Previous thumbnail page")));
        nextPage.setTooltip(Tooltip.create(text("Página siguiente de miniaturas", "Next thumbnail page")));
        clean.setSelected(cleanView);
        clean.setTooltip(Tooltip.create(text("Ver sin interfaz. Clic o Escape para volver.", "Hide the interface. Click or Escape to return.")));
    }

    private void select(int next) {
        next = Math.floorMod(next, SiegeBackgrounds.count());
        if (favoritesOnly && !SiegeConfig.isSceneFavorite(next)) favoritesOnly = false;
        List<Integer> scenes = visibleScenes();
        int ordinal = scenes.indexOf(next);
        if (ordinal < 0) return;
        if (next == index) { page = ordinal / layout.capacity(); refresh(); return; }
        previousIndex = index;
        index = next;
        changedAt = System.currentTimeMillis();
        page = ordinal / layout.capacity();
        SiegeUiSounds.click();
        refresh();
    }
    private void selectRandomScene() {
        List<Integer> scenes = visibleScenes();
        if (scenes.isEmpty()) return;
        if (scenes.size() == 1) { select(scenes.get(0)); return; }
        int ordinal = scenes.indexOf(index);
        int offset = java.util.concurrent.ThreadLocalRandom.current().nextInt(
                ordinal >= 0 ? scenes.size() - 1 : scenes.size());
        if (ordinal >= 0 && offset >= ordinal) offset++;
        select(scenes.get(offset));
        showNotice(text("VISTA ALEATORIA · no se aplicó", "RANDOM PREVIEW · not applied"));
    }

    private void step(int direction) {
        List<Integer> scenes = visibleScenes();
        if (scenes.isEmpty()) { showNotice(text("No hay favoritos que recorrer.", "No favorite scenes to browse.")); return; }
        int ordinal = scenes.indexOf(index);
        if (ordinal < 0) ordinal = 0;
        select(scenes.get(Math.floorMod(ordinal + direction, scenes.size())));
    }
    private void changePage(int direction) {
        List<Integer> scenes = visibleScenes();
        if (scenes.isEmpty()) return;
        int lastPage = (scenes.size() - 1) / layout.capacity();
        int next = Math.max(0, Math.min(lastPage, page + direction));
        if (next == page) return;
        page = next;
        // The highlighted scene follows the page, including favorites-only view.
        int first = scenes.get(next * layout.capacity());
        if (first != index) {
            previousIndex = index;
            index = first;
            changedAt = System.currentTimeMillis();
        }
        refresh();
        SiegeUiSounds.click();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying();
        int actual = SiegeBackgrounds.currentIndex(System.currentTimeMillis());
        if (actual != liveScene) {
            liveScene = actual;
            current.active = index != actual;
        }
        current.active = index != actual;
        if (cleanView) {
            g.fill(0, 0, width, height, 0xFF0E0D0A);
            renderPreviewImage(g, 0, 0, width, height, index, 1F);
            renderContrast(g, 0, 0, width, height);
            long age = System.currentTimeMillis() - cleanViewStartedAt;
            if (age < 2_600L) {
                int alpha = age < 1_800L ? 220 : Math.max(0, 220 - (int)((age - 1_800L) * 220L / 800L));
                String exit = label("CLIC O ESC PARA VOLVER", "CLICK OR ESC TO RETURN");
                int boxW = font.width(exit) + 18;
                g.fill((width - boxW) / 2, height - 28, (width + boxW) / 2, height - 10, (Math.min(180, alpha) << 24) | 0x000B0908);
                g.drawCenteredString(font, exit, width / 2, height - 23, (alpha << 24) | 0x00F1E9D8);
            }
            return;
        }
        g.fill(0, 0, width, height, 0xFF0E0D0A);
        SiegeScreenChrome.renderLetterhead(g, this, width, 82, width - Math.min(116, Math.max(60, width / 4)) - 18,
                label(width < 380 ? "ÁLBUM" : "ÁLBUM DE ESCENAS", width < 380 ? "ALBUM" : "SCENE ALBUM"), String.format("%02d/%02d", index + 1, SiegeBackgrounds.count()),
                SiegeTheme.GOLD);
        var p = layout.preview();
        SiegeTheme.panel(g, p.x() - 2, p.y() - 2, p.w() + 4, p.h() + 4, SiegeTheme.GOLD);
        float progress = Math.max(0F, Math.min(1F, (System.currentTimeMillis() - changedAt) / 260F));
        if (SiegeConfig.reducedMotion || !SiegeConfig.menuEffects) progress = 1F;
        g.fill(p.x(), p.y(), p.right(), p.bottom(), 0xFF0E0D0A);
        if (compareView) {
            int gap = 3;
            int half = Math.max(1, (p.w() - gap) / 2);
            int rightX = p.x() + half + gap;
            renderPreviewImage(g, p.x(), p.y(), half, p.h(), index, 1F);
            renderPreviewImage(g, rightX, p.y(), p.right() - rightX, p.h(), liveScene, 1F);
            renderContrastScene(g, p.x(), p.y(), half, p.h(), index);
            renderContrastScene(g, rightX, p.y(), p.right() - rightX, p.h(), liveScene);
            g.fill(p.x() + half, p.y(), rightX, p.bottom(), SiegeTheme.GOLD);
            drawCompareTag(g, p.x() + 5, p.y() + 5, half - 10,
                    label("SELECCIÓN · " + SiegeBackgrounds.name(index, true), "SELECTED · " + SiegeBackgrounds.name(index, false)));
            drawCompareTag(g, rightX + 5, p.y() + 5, p.right() - rightX - 10,
                    label("EN USO · " + SiegeBackgrounds.name(liveScene, true), "ACTIVE · " + SiegeBackgrounds.name(liveScene, false)));
        } else {
            if (progress < 1F) renderPreviewImage(g, p.x(), p.y(), p.w(), p.h(), previousIndex, 1F);
            renderPreviewImage(g, p.x(), p.y(), p.w(), p.h(), index, progress * progress * (3 - 2 * progress));
            renderContrast(g, p.x(), p.y(), p.w(), p.h());
        }
        String state = !SiegeConfig.lastSaveSucceeded ? label("NO SE PUDO GUARDAR", "SAVE FAILED")
                : SiegeConfig.selectedScene == index ? label("FIJADO", "PINNED")
                : index == liveScene ? label("EN USO", "IN USE") : label("SIN APLICAR", "NOT APPLIED");
        String heading = String.format("%s%s",
                SiegeBackgrounds.name(index, spanish()), SiegeConfig.isSceneFavorite(index) ? "  ★" : "");
        // Sin ancho para todos los atajos no se muestra una lista cortada; siguen en cada aviso.
        String keys = cleanView || width < 760 ? "" : label("←→ elegir · R al azar · V favorito · G filtrar · C comparar · F fijar",
                "←→ pick · R random · V favorite · G filter · C compare · F pin");
        g.drawString(font, SiegeTextFit.cut(heading, width - 82), 8, 36, 0xFFFAEAD6, false);
        // Las teclas van aparte, a la derecha y en voz baja: no son parte del nombre.
        int keysX = width - 70 - font.width(keys);
        if (!keys.isEmpty() && keysX > 24 + font.width(heading)) g.drawString(font, keys, keysX, 36, SiegeTheme.MUTED, false);
        List<Integer> shownScenes = visibleScenes();
        String detail = state + " · " + SiegeBackgrounds.sourceTag(index, spanish()) + " · "
                + SiegeBackgrounds.sceneTag(index, spanish()) + (favoritesOnly ? label(" · SOLO ★", " · ★ ONLY") : "")
                + " · " + label("GALERÍA", "GALLERY") + " " + (page + 1) + "/"
                + Math.max(1, (shownScenes.size() + layout.capacity() - 1) / layout.capacity());
        g.drawString(font, SiegeTextFit.records(detail, width - 82), 8, 49, 0xFFBCA56D, false);
        renderRecordCard(g, String.join(" \u00b7 ", java.util.List.of(state,
                SiegeBackgrounds.sceneTag(index, spanish()), SiegeBackgrounds.sourceTag(index, spanish()))));
        super.render(g, mouseX, mouseY, partialTick);
        if (System.currentTimeMillis() < noticeUntil && !notice.isBlank()) {
            int toastW = Math.min(width - 16, font.width(notice) + 16);
            int x = (width - toastW) / 2;
            // El aviso va sobre la botonera: en ventanas bajas, encima de ella.
            int y = height - 31;
            int floor = height;
            for (var child : children())
                if (child instanceof net.minecraft.client.gui.components.AbstractWidget widget
                        && widget.visible && widget.getY() >= height / 2)
                    floor = Math.min(floor, widget.getY());
            if (y + 16 > floor) y = Math.max(2, floor - 18);
            g.fill(x, y, x + toastW, y + 16, 0xE80C0A08);
            g.fill(x, y, x + 2, y + 16, SiegeTheme.GOLD);
            g.drawString(font, SiegeTextFit.cutPlain(notice, toastW - 12), x + 6, y + 4, SiegeTheme.INK, false);
        }

        if (mouseX >= 8 && mouseX < width - 70 && mouseY >= 34 && mouseY < 47 && font.width(heading) > width - 82)
            g.renderTooltip(font, Component.literal(heading), mouseX, mouseY);
        SiegeUiSounds.updateHover(children());
        SiegeScreenChrome.renderOverlay(this, g);
    }

    /**
     * Teclado de la galeria de fondos.
     *
     * Antes solo Esc y el foco de botones: para elegir un fondo habia que usar el
     * mouse sobre las miniaturas. Las flechas recorren la seleccion, AvPag/RePag
     * cambian de pagina y F fija el fondo, como el boton FIJAR.
     */
        /** Teclas de la ficha, declaradas una sola vez (5.70). */
    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (cleanView) toggleCleanView(); else onClose();
            return true;
        }
        if (cleanView) return super.keyPressed(key, scanCode, modifiers);
        if (key == GLFW.GLFW_KEY_LEFT) { step(-1); return true; }
        if (key == GLFW.GLFW_KEY_RIGHT) { step(1); return true; }
        if (key == GLFW.GLFW_KEY_PAGE_UP) { changePage(-1); return true; }
        if (key == GLFW.GLFW_KEY_PAGE_DOWN) { changePage(1); return true; }
        if (key == GLFW.GLFW_KEY_HOME) {
            List<Integer> scenes = visibleScenes(); if (!scenes.isEmpty()) select(scenes.get(0)); return true;
        }
        if (key == GLFW.GLFW_KEY_END) {
            List<Integer> scenes = visibleScenes(); if (!scenes.isEmpty()) select(scenes.get(scenes.size() - 1)); return true;
        }
        if (key == GLFW.GLFW_KEY_V) { toggleFavorite(); return true; }
        if (key == GLFW.GLFW_KEY_G) { toggleFavoritesFilter(); return true; }
        if (key == GLFW.GLFW_KEY_C) { compareView = !compareView; refresh(); SiegeUiSounds.category(); return true; }
        if (key == GLFW.GLFW_KEY_R) { selectRandomScene(); return true; }
        if (key == GLFW.GLFW_KEY_F) { pinCurrent(); return true; }
        return super.keyPressed(key, scanCode, modifiers);
    }
    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        if (Double.isFinite(delta) && delta != 0 && !cleanView) {
            int region = layout.thumbnails().contains(x, y) ? 1 : layout.preview().contains(x, y) ? 2 : 0;
            if (region != 0) {
                if (wheelRegion != region || Math.signum(galleryWheel) != Math.signum(delta)) galleryWheel = 0;
                wheelRegion = region;
                galleryWheel += Math.max(-4, Math.min(4, delta));
                if (Math.abs(galleryWheel) >= 1) {
                    int direction = galleryWheel > 0 ? -1 : 1;
                    galleryWheel = 0;
                    if (region == 1) changePage(direction); else step(direction);
                }
                return true;
            }
        }
        galleryWheel = 0; wheelRegion = 0;
        return super.mouseScrolled(x, y, delta);
    }
    /** Tono estable por coleccion: el mismo dato que se lee arriba, ahora en color. */
    private int collectionTone(int scene) {
        return SiegeDocument.toneFor(SiegeBackgrounds.sourceTag(scene, false), SiegeTheme.GOLD);
    }

    /**
     * Cartela de la copia elegida.
     *
     * La ficha ya nombraba la escena en la cabecera; esto es la etiqueta que iria
     * pegada al borde de la diapositiva: registro, coleccion, tipo y estado, con la
     * caratula del archivo al costado para reconocerla sin leer.
     */
    private void renderRecordCard(GuiGraphics g, String metadata) {
        var p = layout.preview();
        var t = layout.thumbnails();
        int top = Math.max(p.bottom(), t.bottom()) + 6;
        int bottom = layout.actions().y() - 4;
        int h = bottom - top;
        if (h < 24) return;
        int x = 8, w = width - 16;
        int cardH = Math.min(h, 40);
        SiegeDocument.sheet(g, x, top, w, cardH, SiegeNavigationModel.Section.MEDIA, collectionTone(index),
                false);
        int size = Math.min(cardH - 8, 30);
        String number = String.format(java.util.Locale.ROOT, "%02d", index + 1);
        SiegeDocument.cover(g, x + 4, top + (cardH - size) / 2, size, size, number,
                SiegeBackgrounds.name(index, false), collectionTone(index));
        int textX = x + size + 9;
        int textW = Math.max(20, w - size - 14);
        String title = SiegeBackgrounds.name(index, spanish());
        g.drawString(font, SiegeTextFit.cut(title, textW), textX, top + 5, 0xFFFAEAD6, false);
        String right = label("REGISTRO ", "RECORD ") + number + "/"
                + String.format(java.util.Locale.ROOT, "%02d", SiegeBackgrounds.count())
                + " · " + SiegeBackgrounds.sourceTag(index, spanish());
        int rightW = font.width(right);
        int metaY = top + cardH - 12;
        if (rightW + 8 < textW) {
            g.drawString(font, right, textX + textW - rightW, metaY, SiegePaper.tint(collectionTone(index)), false);
            g.drawString(font, SiegeTextFit.cut(metadata, textW - rightW - 8), textX, metaY,
                    SiegePaper.muted(), false);
        } else {
            g.drawString(font, SiegeTextFit.cut(metadata, textW), textX, metaY, SiegePaper.muted(), false);
        }
    }

    private void renderPreviewImage(GuiGraphics g, int x, int y, int w, int h, int scene, float alpha) {
        SiegeBackgrounds.renderRegion(g, x, y, w, h, scene, alpha);
    }
    private void renderContrast(GuiGraphics g, int x, int y, int w, int h) {
        renderContrastScene(g, x, y, w, h, index);
    }
    private void renderContrastScene(GuiGraphics g, int x, int y, int w, int h, int scene) {
        if (!menuPreview) return;
        int darkness = SiegeBackgrounds.effectiveBackgroundDarkness(scene);
        g.fill(x, y, x + w, y + h, (darkness * 255 / 100) << 24);
        SiegeBackgrounds.renderPanel(g, x, y, (int)Math.round(w * SiegeBackgrounds.panelFraction(width, height, minecraft.getWindow().getGuiScale())), h);
    }
    private void drawCompareTag(GuiGraphics g, int x, int y, int maxWidth, String text) {
        if (maxWidth < 18) return;
        String clipped = SiegeTextFit.cutPlain(text, maxWidth - 10);
        g.fill(x, y, x + maxWidth, y + 13, 0xD50C0A08);
        g.drawString(font, clipped, x + 5, y + 2, SiegeTheme.INK, false);
    }
    private void pinCurrent() {
        if (SiegeConfig.selectedScene == index) return;
        int oldScene = SiegeConfig.selectedScene;
        SiegeConfig.selectedScene = index;
        SiegeConfig.save();
        if (!SiegeConfig.lastSaveSucceeded) {
            SiegeConfig.selectedScene = oldScene;
            showNotice(text("No se pudo guardar el fondo.", "Could not save the background."));
            SiegeUiSounds.warning();
            return;
        }
        undoScene = oldScene; undoAnimated = SiegeConfig.animatedBackgrounds; undoAvailable = true;
        SiegeUiSounds.click();
        refresh();
    }
    private void resumeRotation() {
        if (SiegeConfig.selectedScene < 0 && SiegeConfig.animatedBackgrounds) return;
        int oldScene = SiegeConfig.selectedScene;
        boolean oldAnimated = SiegeConfig.animatedBackgrounds;
        SiegeConfig.selectedScene = -1;
        SiegeConfig.animatedBackgrounds = true;
        SiegeConfig.save();
        if (!SiegeConfig.lastSaveSucceeded) {
            SiegeConfig.selectedScene = oldScene; SiegeConfig.animatedBackgrounds = oldAnimated;
            showNotice(text("No se pudo guardar la rotación.", "Could not save rotation."));
            SiegeUiSounds.warning();
            return;
        }
        undoScene = oldScene; undoAnimated = oldAnimated; undoAvailable = true;
        SiegeUiSounds.click();
        refresh();
    }
    private void toggleCleanView() {
        cleanView = !cleanView;
        if (cleanView) cleanViewStartedAt = System.currentTimeMillis();
        setFocused(null);
        applyVisibility();
        SiegeUiSounds.resetHover();
    }
    private void applyVisibility() {
        for (var child : children()) if (child instanceof AbstractWidget widget) widget.visible = !cleanView && (!(widget instanceof Thumbnail tile) || tile.active);
    }
    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (cleanView) {
            if (button == 0) toggleCleanView();
            return true;
        }
        return super.mouseClicked(x, y, button);
    }
    @Override
    public void onClose() { SiegeUiSounds.back(); minecraft.setScreen(parent); }
    @Override
    public boolean isPauseScreen() { return false; }
    private Component text(String es, String en) { return Component.literal(label(es, en)); }
    private final class Thumbnail extends Button {
        private int scene;
        Thumbnail(SiegeGalleryLayout.Rect r) {
            super(r.x(), r.y(), r.w(), r.h(), Component.empty(), b -> {}, DEFAULT_NARRATION);
        }
        @Override
        public void onPress() { select(scene); }
        @Override
        public void playDownSound(SoundManager sounds) { }
        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            if (!active) return;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            int edge = isFocused() ? SiegeTheme.INK : scene == index ? SiegeTheme.GOLD : isHovered() ? SiegeTheme.RED : 0xFF605A52;
            g.fill(x, y, x + w, y + h, 0xFF25211B);
            // Canto de la coleccion: el album deja de ser una rejilla uniforme y cada
            // copia declara de donde viene (archivo, DVN oficial, montaje SIEGE).
            g.fill(x, y, x + 2, y + h, collectionTone(scene));
            SiegeTheme.frame(g, x, y, w, h, edge);
            g.fill(x + 2, y + 2, x + w - 2, y + h - 17, 0xFF0E0D0A);
            SiegeBackgrounds.renderRegion(g, x + 2, y + 2, w - 4, h - 17, scene, 1F);
            g.fill(x + 1, y + h - 15, x + w - 1, y + h - 1, 0xFF1B1813);
            String caption = getMessage().getString();
            int available = Math.max(1, w - 8);
            // La procedencia ya se lee arriba; en la copia chica manda el nombre.
            int origin = caption.indexOf(" · ");
            if (origin > 0 && font.width(caption) > available) caption = caption.substring(origin + 3);
            caption = SiegeTextFit.cut(font, caption, available);
            g.drawString(font, caption, x + 4, y + h - 12,
                    isFocused() || scene == index || isHovered() ? edge : SiegeTheme.MUTED, false);
            String number = String.format(java.util.Locale.ROOT, "%02d", scene + 1);
            g.fill(x + w - font.width(number) - 7, y + 3, x + w - 3, y + 15, 0xDB15130F);
            g.drawString(font, number, x + w - font.width(number) - 5, y + 5, SiegeTheme.INK, false);
            if (scene == index) {
                SiegeTheme.frame(g, x + 1, y + 1, w - 2, h - 2, SiegeTheme.GOLD);
                g.fill(x + w - 16, y + h - 30, x + w - 3, y + h - 17, 0xDB15130F);
                SiegeTheme.icon(g, x + w - 14, y + h - 28, "check", SiegeTheme.GOLD);
            }
            if (scene == liveScene && SiegeConfig.selectedScene != scene) {
                g.fill(x + 3, y + 3, x + 16, y + 16, 0xDB15130F);
                SiegeTheme.icon(g, x + 5, y + 5, "play", SiegeTheme.INK);
            }
            if (SiegeConfig.selectedScene == scene) {
                g.fill(x + 3, y + 3, x + 14, y + 14, 0xDD1B1813);
                SiegeTheme.icon(g, x + 4, y + 4, "pin", SiegeTheme.GOLD);
            }
        }
    }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
