package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** SIEGE 5.00 Atlas: detailed reference, intentionally separate from the newcomer Briefing. */
public final class SiegeAtlasScreen extends Screen {
    private static final int ROWS = 8;

    private final Screen parent;
    private SiegeAtlasIndex.View view;
    private final List<SiegeButton> rows = new ArrayList<>();
    private List<SiegeKnowledgeData.Entry> visible = List.of();
    private SiegeKnowledgeData.Entry selected;
    private EditBox search;
    private String query = "";
    private SiegeButton openButton;
    private int panelX, panelY, panelW, panelH;
    private int listX, listY, listW, detailX, detailY, detailW, detailH;
    private int listOffset;
    private int detailOffset;
    private int totalEntries;
    private SiegeButton clearSearchButton;
    private boolean compact;

    public SiegeAtlasScreen(Screen parent) { this(parent, SiegeAtlasIndex.View.RACES); }

    public SiegeAtlasScreen(Screen parent, SiegeAtlasIndex.View view) {
        super(Component.literal("SIEGE // ATLAS"));
        this.parent = parent;
        this.view = view == null ? SiegeAtlasIndex.View.RACES : view;
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        rows.clear();
        compact = width < 690 || height < 390;
        int margin = compact ? 7 : Math.max(12, width / 80);
        panelX = margin;
        panelY = compact ? 31 : 36;
        panelW = Math.max(1, width - margin * 2);
        panelH = Math.max(1, height - panelY - (compact ? 17 : 23));

        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, compact ? 62 : 86, 19,
                Component.literal(label("VOLVER", "BACK")), b -> onClose(), SiegeTheme.RED).withShortcut("Esc")
                .withIcon("back").setCompactCenter(true));
        back.setTooltip(Tooltip.create(Component.literal(label(
                "Vuelve a la biblioteca de referencia.", "Return to the reference library."))));

        int tabX = panelX + 10;
        int tabY = panelY + 41;
        int gap = 4;
        int tabW = Math.max(46, (panelW - 20 - gap * 3) / 4);
        SiegeAtlasIndex.View[] values = SiegeAtlasIndex.View.values();
        for (int i = 0; i < values.length; i++) {
            SiegeAtlasIndex.View next = values[i];
            int x = tabX + i * (tabW + gap);
            int w = i == values.length - 1 ? panelX + panelW - 10 - x : tabW;
            SiegeButton button = new SiegeButton(x, tabY, w, 19,
                    Component.literal(tabButtonLabel(next, w)), b -> switchView(next), tabAccent(next))
                    .setCompactCenter(true).setSelected(next == view);
            button.setTooltip(Tooltip.create(Component.literal(SiegeAtlasIndex.description(next, spanish()))));
            addRenderableWidget(button);
        }

        search = new EditBox(font, panelX + 10, tabY + 25, panelW - 50, 20,
                Component.literal(label("Buscar en Atlas", "Search Atlas")));
        search.setHint(Component.literal(label(
                "Raza, Trial, Executor, reliquia, desfibrilador, Geography Table…",
                "Race, Trial, Executor, relic, defibrillator, Geography Table…")));
        search.setTooltip(Tooltip.create(Component.literal(label(
                "Busca en títulos, resúmenes y contenido de las cuatro áreas del Atlas.",
                "Search titles, summaries and article text across all four Atlas areas."))));
        clearSearchButton = addRenderableWidget(new SiegeButton(panelX + panelW - 32, tabY + 25, 22, 20,
                Component.literal("×"), b -> { search.setValue(""); setFocused(search); SiegeUiSounds.click(); },
                SiegeTheme.RED).setCompactCenter(true));
        clearSearchButton.setTooltip(Tooltip.create(Component.literal(label(
                "Borra la búsqueda y recupera todos los temas de esta vista.",
                "Clear the search and restore all topics in this view."))));
        search.setValue(query);
        clearSearchButton.visible = clearSearchButton.active = !query.isBlank();
        search.setResponder(value -> {
            query = value;
            listOffset = 0; detailOffset = 0;
            if (clearSearchButton != null) clearSearchButton.visible = clearSearchButton.active = !value.isBlank();
            refresh();
        });
        addRenderableWidget(search);

        int bodyTop = tabY + 52;
        int compactRows = SiegeUiLayout.compactListRows(bodyTop, panelY + panelH - 10, 22, 7, 52, 3);
        if (compact) {
            listX = panelX + 10;
            listY = bodyTop;
            listW = panelW - 20;
            detailX = listX;
            detailY = bodyTop + compactRows * 22 + 7;
            detailW = listW;
            detailH = Math.max(1, panelY + panelH - detailY - 10);
        } else {
            listX = panelX + 10;
            listY = bodyTop;
            listW = Math.max(220, Math.min(360, panelW * 38 / 100));
            detailX = listX + listW + 10;
            detailY = bodyTop;
            detailW = panelX + panelW - 10 - detailX;
            detailH = Math.max(90, panelY + panelH - detailY - 10);
        }

        int rowCount = compact ? compactRows : ROWS;
        for (int i = 0; i < rowCount; i++) {
            int slot = i;
            SiegeButton row = new SiegeButton(listX, listY + i * 22, listW, 19,
                    Component.empty(), b -> select(slot), SiegeTheme.GOLD).withIcon("overview");
            row.visible = false;
            row.active = false;
            rows.add(addRenderableWidget(row));
        }

        openButton = new SiegeButton(detailX + Math.max(0, detailW - (compact ? 108 : 144)),
                detailY + Math.max(0, detailH - 22), Math.min(compact ? 108 : 144, detailW), 18,
                Component.literal(label("ABRIR TEMA", "OPEN TOPIC")), b -> openSelected(), SiegeTheme.CYAN)
                .withIcon("search").setCompactCenter(true);
        openButton.visible = false;
        openButton.setTooltip(Tooltip.create(Component.literal(label(
                "Abre la ficha completa del tema seleccionado.",
                "Open the selected topic's full entry."))));
        addRenderableWidget(openButton);
        refresh();
    }

    private void switchView(SiegeAtlasIndex.View next) {
        if (next == view) return;
        view = next;
        listOffset = 0;
        detailOffset = 0;
        selected = null;
        SiegeUiSounds.category();
        rebuildWidgets();
    }

    private void refresh() {
        String query = search == null ? "" : search.getValue();
        totalEntries = SiegeAtlasIndex.entries(view, "", spanish(), 128).size();
        visible = SiegeAtlasIndex.entries(view, query, spanish(), 128);
        int max = Math.max(0, visible.size() - rows.size());
        listOffset = Math.max(0, Math.min(max, listOffset));
        if (selected == null || visible.stream().noneMatch(e -> e.id().equals(selected.id()))) {
            selected = visible.isEmpty() ? null : visible.get(0);
            detailOffset = 0;
        }
        refreshRows();
    }

    private void refreshRows() {
        for (int i = 0; i < rows.size(); i++) {
            SiegeButton button = rows.get(i);
            int index = listOffset + i;
            boolean present = index >= 0 && index < visible.size();
            button.visible = present;
            button.active = present;
            if (!present) continue;
            SiegeKnowledgeData.Entry entry = visible.get(index);
            button.setMessage(Component.literal(fit(entry.title(spanish()), Math.max(20, listW - 28))));
            button.setTooltip(Tooltip.create(Component.literal(entry.title(spanish()) + " · "
                    + entry.domain().label(spanish()) + "\n\n" + entry.summary(spanish()))));
            button.setSelected(selected != null && selected.id().equals(entry.id()));
        }
        if (openButton != null) {
            openButton.visible = selected != null;
            openButton.active = selected != null;
        }
    }

    private void select(int slot) {
        int index = listOffset + slot;
        if (index < 0 || index >= visible.size()) return;
        selected = visible.get(index);
        detailOffset = 0;
        SiegeUiSounds.selection();
        refreshRows();
    }

    private void openSelected() {
        if (selected == null) return;
        SiegeUiSounds.confirm();
        minecraft.setScreen(new SiegeKnowledgeFileScreen(this, selected));
    }

    /**
     * Teclado: flechas para elegir tema, AvPág/RePág para leer, Enter para abrir.
     *
     * La rueda ya movia lista y detalle, pero con el teclado no pasaba nada. Las
     * flechas cambian de tema (es lo que el jugador espera al ver la lista a la
     * izquierda) y el desplazamiento del texto largo queda en las teclas de
     * pagina. Con el buscador enfocado las teclas siguen siendo del texto.
     */
    /**
     * Teclas de la ficha, declaradas una sola vez (5.70).
     *
     * El Atlas tenia atajos utiles pero ninguno anunciado: la ayuda los muestra
     * sin abrir otra ventana y sin depender de tooltips que solo aparecen con el
     * puntero encima de la zona exacta.
     */

    /**
     * Type-ahead search.
     *
     * El primer caracter imprimible se lleva el buscador: apuntar al campo y
     * hacer clic antes de escribir era un paso de mas en todas las listas.
     */
    @Override
    public boolean charTyped(char character, int modifiers) {
        if (SiegeTypeAhead.typed(this, search, character)) return true;
        return super.charTyped(character, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {

        if (search != null && search.isFocused()) {
            // Esc con el buscador en uso devuelve el teclado a la lista sin
            // borrar lo escrito: el jugador sigue viendo lo que filtro.
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
                setFocused(null);
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        if (SiegeListKeys.confirm(keyCode)) {
            if (getFocused() instanceof SiegeButton) return super.keyPressed(keyCode, scanCode, modifiers);
            openSelected();
            return true;
        }
        SiegeListKeys.Action action = SiegeListKeys.action(keyCode, modifiers);
        if (action == SiegeListKeys.Action.NONE) return super.keyPressed(keyCode, scanCode, modifiers);
        setFocused(null);
        if (action == SiegeListKeys.Action.PREVIOUS || action == SiegeListKeys.Action.NEXT) {
            stepSelection(action == SiegeListKeys.Action.NEXT ? 1 : -1);
            return true;
        }
        if (action == SiegeListKeys.Action.FIRST || action == SiegeListKeys.Action.LAST) {
            // 5.70: Inicio/Fin llevan a la primera y a la ultima entrada; antes
            // saltaban de a una pantalla de lista y nunca llegaban al extremo.
            // Inicio y Fin van al primer y al ultimo tema: antes saltaban de a una
            // pantalla de lista y en un indice largo nunca llegaban al extremo.
            selectAt(action == SiegeListKeys.Action.FIRST ? 0 : visible.size() - 1);
            return true;
        }
        int maxY = detailY + detailH - (openButton != null && openButton.visible ? 28 : 8);
        int visibleLines = Math.max(1, (maxY - detailTextTop()) / (font.lineHeight + 2));
        detailOffset = SiegeListKeys.applyLines(detailOffset, detailLines() - visibleLines, action, visibleLines);
        return true;
    }

    /** Cuantas lineas ocupa el detalle elegido, con el mismo corte que el dibujo. */
    private int detailLines() {
        if (selected == null) return 0;
        int textW = Math.max(40, detailW - 16);
        String text = selected.summary(spanish()) + "\n\n" + selected.body(spanish());
        int total = 0;
        for (String paragraph : text.split("\\n", -1)) {
            total += paragraph.isEmpty() ? 1 : Math.max(1, font.split(Component.literal(paragraph), textW).size());
        }
        return total;
    }

    /** Mueve la seleccion y mantiene la fila elegida a la vista. */
    /** Selecciona la entrada en la posicion dada y la deja a la vista. */
    private void selectAt(int index) {
        if (visible.isEmpty()) return;
        int target = Math.max(0, Math.min(visible.size() - 1, index));
        listOffset = SiegeListKeys.reveal(listOffset, target, rows.size());
        select(target - listOffset);
    }

    private void stepSelection(int delta) {
        if (visible.isEmpty()) return;
        int current = Math.max(0, visible.indexOf(selected));
        int next = Math.max(0, Math.min(visible.size() - 1, current + delta));
        if (next == current && selected != null) return;
        listOffset = SiegeListKeys.reveal(listOffset, next, rows.size());
        select(next - listOffset);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!Double.isFinite(delta) || delta == 0.0D) return false;
        if (mouseX >= listX && mouseX < listX + listW && mouseY >= listY && mouseY < listY + rows.size() * 22) {
            int max = Math.max(0, visible.size() - rows.size());
            int nextOffset = Math.max(0, Math.min(max, listOffset - (int)Math.signum(delta)));
            // Row widgets are recycled for different entries after scrolling.
            // Do not let Enter activate a newly assigned row under stale focus.
            if (nextOffset != listOffset && rows.contains(getFocused())) setFocused(null);
            listOffset = nextOffset;
            int chosen = visible.indexOf(selected);
            if (!visible.isEmpty() && (chosen < listOffset || chosen >= listOffset + rows.size())) {
                selected = visible.get(chosen < listOffset ? listOffset : Math.min(visible.size() - 1, listOffset + rows.size() - 1));
                detailOffset = 0;
            }
            refreshRows();
            return true;
        }
        if (mouseX >= detailX && mouseX < detailX + detailW && mouseY >= detailY && mouseY < detailY + detailH) {
            detailOffset = Math.max(0, detailOffset - (int)Math.signum(delta) * 2);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying();
        SiegeBackgrounds.render(g, width, height, System.currentTimeMillis());
        g.fill(0, 0, width, height, SiegeConfig.highContrast ? 0xC5000000 : 0x98000000);
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, tabAccent(view));

        int x = panelX + 12;
        String title = label("ATLAS // ÍNDICE DE CONSULTA", "ATLAS // REFERENCE INDEX");
        g.drawString(font, fit(title, panelW - 24), x, panelY + 9, SiegeTheme.INK, false);
        g.drawString(font, fit(SiegeAtlasIndex.description(view, spanish()), panelW - 24),
                x, panelY + 21, SiegeTheme.MUTED, false);
        String count = visible.size() + "/" + totalEntries + " " + label("TEMAS", "TOPICS");
        String scope = SiegeAtlasIndex.label(view, spanish()) + " · " + count;
        g.drawString(font, fit(scope, panelW - 24), x, panelY + 32, tabAccent(view), false);

        SiegeTheme.panel(g, listX - 3, listY - 3, listW + 6, rows.size() * 22 + 6, SiegeTheme.GOLD);
        SiegeTheme.panel(g, detailX - 3, detailY - 3, detailW + 6, detailH + 6, tabAccent(view));
        if (visible.isEmpty()) {
            g.drawString(font, fit(label("Sin coincidencias en este índice. Ajuste el término de búsqueda.",
                            "No matches in this index. Adjust the search term."), Math.max(20, listW - 14)),
                    listX + 7, listY + 7, SiegeTheme.MUTED, false);
        }
        renderDetail(g);
        if (search != null) {
            SiegeTheme.frame(g, search.getX() - 1, search.getY() - 1,
                    search.getWidth() + 2, search.getHeight() + 2,
                    search.isFocused() ? SiegeTheme.FOCUS : tabAccent(view));
        }

        super.render(g, mouseX, mouseY, partialTick);
        SiegeUiSounds.updateHover(children());
        SiegeScreenChrome.renderOverlay(this, g);

    }

    private void renderDetail(GuiGraphics g) {
        if (selected == null) {
            g.drawString(font, fit(label("Ningún tema del Atlas seleccionado.", "No Atlas topic selected."), Math.max(0, detailW - 16)),
                    detailX + 8, detailY + 8, SiegeTheme.MUTED, false);
            return;
        }
        int x = detailX + 8;
        int y = detailY + 7;
        int textW = Math.max(40, detailW - 16);
        int accent = tabAccent(view);
        g.drawString(font, fit(selected.title(spanish()), textW), x, y, SiegeTheme.INK, false);
        if (detailH >= 80) {
            g.drawString(font, fit(selected.domain().label(spanish()), textW), x, y + 12, accent, false);
            SiegeTheme.divider(g, x, y + 24, textW, accent);
        }

        String text = selected.summary(spanish()) + "\n\n" + selected.body(spanish());
        List<FormattedCharSequence> lines = new ArrayList<>();
        FormattedCharSequence blank = Component.empty().getVisualOrderText();
        for (String paragraph : text.split("\\n", -1)) {
            if (paragraph.isEmpty()) lines.add(blank);
            else lines.addAll(font.split(Component.literal(paragraph), textW));
        }
        int maxY = detailY + detailH - (openButton != null && openButton.visible ? 28 : 8);
        int visibleLines = Math.max(1, (maxY - detailTextTop()) / (font.lineHeight + 2));
        int maxOffset = Math.max(0, lines.size() - visibleLines);
        detailOffset = Math.max(0, Math.min(detailOffset, maxOffset));
        int yy = detailTextTop();
        if (yy >= maxY) return;
        g.enableScissor(detailX, yy - 1, detailX + detailW, maxY);
        for (int i = detailOffset; i < lines.size() && yy + font.lineHeight <= maxY; i++) {
            g.drawString(font, lines.get(i), x, yy, SiegeTheme.INK, false);
            yy += font.lineHeight + 2;
        }
        g.disableScissor();
    }

    private int detailTextTop() { return detailY + (detailH < 80 ? 20 : 38); }

    private String tabButtonLabel(SiegeAtlasIndex.View value, int width) {
        String full = SiegeAtlasIndex.label(value, spanish());
        if (font.width(full) <= Math.max(8, width - 12)) return full;
        return switch (value) {
            case RACES -> label("RAZAS", "RACES");
            case PROGRESSION -> label("PROG.", "PROG.");
            case SYSTEMS -> label("SIST.", "SYSTEMS");
            case ITEMS -> label("OBJ.", "ITEMS");
        };
    }

    private int tabAccent(SiegeAtlasIndex.View value) {
        return switch (value) {
            case RACES -> SiegeTheme.GREEN;
            case PROGRESSION -> SiegeTheme.GOLD;
            case SYSTEMS -> SiegeTheme.RED;
            case ITEMS -> SiegeTheme.BLUE;
        };
    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }
    @Override public void onClose() { minecraft.setScreen(parent); }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
