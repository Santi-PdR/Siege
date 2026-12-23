package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** SIEGE 4.00 threat board: units, Executors, bosses and events in one clear view. */
public final class SiegeThreatBoardScreen extends Screen {
    private enum Mode { DOSSIERS, EXECUTORS, BOSSES, EVENTS }
    private record ThreatRef(String id, String title, String subtitle, String body,
                             int accent, IntelEntry intel, SiegeKnowledgeData.Entry knowledge) { }

    private final Screen parent;
    private final List<SiegeButton> rows = new ArrayList<>();
    private List<ThreatRef> visible = List.of();
    private ThreatRef selected;
    private EditBox search;
    private String query = "";
    private SiegeButton openButton, clearSearchButton;
    private int totalEntries;
    private Mode mode = Mode.DOSSIERS;
    private int panelX, panelY, panelW, panelH;
    private int listX, listY, listW, detailX, detailY, detailW, detailH;
    private int listOffset, detailOffset;
    private boolean compact;

    public SiegeThreatBoardScreen(Screen parent) {
        super(Component.literal("SIEGE // THREAT BOARD"));
        this.parent = parent;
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
                "Regresa a la pantalla anterior; el tablero es solo de consulta.",
                "Return to the previous screen; this board is read-only."))));

        int tabX = panelX + 10, tabY = panelY + 40, gap = 4;
        int tabW = Math.max(44, (panelW - 20 - gap * 3) / 4);
        Mode[] values = Mode.values();
        for (int i = 0; i < values.length; i++) {
            Mode next = values[i];
            int x = tabX + i * (tabW + gap);
            int w = i == values.length - 1 ? panelX + panelW - 10 - x : tabW;
            SiegeButton button = new SiegeButton(x, tabY, w, 19,
                    Component.literal(tabLabel(next, w)), b -> switchMode(next), modeAccent(next))
                    .setCompactCenter(true).setSelected(next == mode);
            button.setTooltip(Tooltip.create(Component.literal(modeDescription(next))));
            addRenderableWidget(button);
        }

        search = new EditBox(font, panelX + 10, tabY + 25, panelW - 50, 20,
                Component.literal(label("Buscar amenaza", "Search threat")));
        search.setHint(Component.literal(label(
                "Unidad, código, Executor, boss, raid o evento…",
                "Unit, code, Executor, boss, raid or event…")));
        search.setTooltip(Tooltip.create(Component.literal(label(
                "Busca en nombres, códigos, subtítulos y contenido de la amenaza.",
                "Search threat names, codes, subtitles and article text."))));
        clearSearchButton = addRenderableWidget(new SiegeButton(panelX + panelW - 32, tabY + 25, 22, 20,
                Component.literal("×"), b -> { search.setValue(""); setFocused(search); SiegeUiSounds.click(); },
                SiegeTheme.RED).setCompactCenter(true));
        clearSearchButton.setTooltip(Tooltip.create(Component.literal(label(
                "Borra el filtro y recupera todas las amenazas de esta pestaña.",
                "Clear the filter and restore all threats in this tab."))));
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
            listX = panelX + 10; listY = bodyTop; listW = panelW - 20;
            detailX = listX; detailY = bodyTop + compactRows * 22 + 7; detailW = listW;
            detailH = Math.max(1, panelY + panelH - detailY - 10);
        } else {
            listX = panelX + 10; listY = bodyTop;
            listW = Math.max(220, Math.min(360, panelW * 38 / 100));
            detailX = listX + listW + 10; detailY = bodyTop;
            detailW = panelX + panelW - 10 - detailX;
            detailH = Math.max(90, panelY + panelH - detailY - 10);
        }

        int rowCount = compact ? compactRows : 8;
        for (int i = 0; i < rowCount; i++) {
            int slot = i;
            SiegeButton row = new SiegeButton(listX, listY + i * 22, listW, 19,
                    Component.empty(), b -> select(slot), SiegeTheme.RED).withIcon("intel");
            row.visible = false; row.active = false;
            rows.add(addRenderableWidget(row));
        }

        openButton = new SiegeButton(detailX + Math.max(0, detailW - (compact ? 108 : 144)),
                detailY + Math.max(0, detailH - 22), Math.min(compact ? 108 : 144, detailW), 18,
                Component.literal(label("VER INFORMACIÓN", "OPEN INFO")), b -> openSelected(), SiegeTheme.RED)
                .withIcon("intel").setCompactCenter(true);
        openButton.visible = false;
        openButton.setTooltip(Tooltip.create(Component.literal(label(
                "Abre la ficha completa seleccionada en su biblioteca de origen.",
                "Open the selected full entry in its source library."))));
        addRenderableWidget(openButton);
        refresh();
    }

    private void switchMode(Mode next) {
        if (next == mode) return;
        mode = next; listOffset = 0; detailOffset = 0; selected = null;
        SiegeUiSounds.category(); rebuildWidgets();
    }

    private void refresh() {
        String q = search == null ? "" : SiegeOperationsIndex.normalize(search.getValue());
        List<ThreatRef> all = buildRefs();
        totalEntries = all.size();
        if (!q.isBlank()) {
            all = all.stream().filter(ref -> SiegeOperationsIndex.normalize(
                    ref.id() + " " + ref.title() + " " + ref.subtitle() + " " + ref.body()).contains(q)).toList();
        }
        visible = all;
        int max = Math.max(0, visible.size() - rows.size());
        listOffset = Math.max(0, Math.min(max, listOffset));
        if (selected == null || visible.stream().noneMatch(e -> e.id().equals(selected.id()))) {
            selected = visible.isEmpty() ? null : visible.get(0); detailOffset = 0;
        }
        refreshRows();
    }

    private List<ThreatRef> buildRefs() {
        List<ThreatRef> out = new ArrayList<>();
        if (mode == Mode.DOSSIERS) {
            for (IntelEntry intel : IntelCatalog.files()) {
                IntelEntry.IntelText text = intel.text(spanish());
                out.add(new ThreatRef("intel:" + intel.code(), intel.name(),
                        intel.code() + " · " + intel.category() + " · HP " + intel.hp(),
                        text.description() + "\n\n" + text.advisory(), accentForCategory(intel.category()), intel, null));
            }
            out.sort(Comparator.comparing(ThreatRef::title));
            return out;
        }
        SiegeKnowledgeData.Domain domain = switch (mode) {
            case EXECUTORS -> SiegeKnowledgeData.Domain.EXECUTORS;
            case BOSSES -> SiegeKnowledgeData.Domain.BOSSES;
            case EVENTS -> SiegeKnowledgeData.Domain.RAIDS_EVENTS;
            case DOSSIERS -> throw new IllegalStateException();
        };
        for (SiegeKnowledgeData.Entry entry : SiegeKnowledgeRegistry.entries()) {
            if (entry.domain() != domain) continue;
            String state = entry.zone() == SiegeKnowledgeData.Zone.HISTORY
                    ? label("PUEDE HABER CAMBIADO", "MAY HAVE CHANGED") : entry.domain().label(spanish());
            out.add(new ThreatRef("knowledge:" + entry.id(), entry.title(spanish()), state,
                    entry.summary(spanish()) + "\n\n" + entry.body(spanish()),
                    entry.zone() == SiegeKnowledgeData.Zone.HISTORY ? SiegeTheme.ORANGE : modeAccent(mode), null, entry));
        }
        out.sort(Comparator.comparing(ThreatRef::title));
        return out;
    }

    private void refreshRows() {
        for (int i = 0; i < rows.size(); i++) {
            SiegeButton button = rows.get(i);
            int index = listOffset + i;
            boolean present = index >= 0 && index < visible.size();
            button.visible = present; button.active = present;
            if (!present) continue;
            ThreatRef ref = visible.get(index);
            button.setMessage(Component.literal(fit(ref.title() + "  //  " + ref.subtitle(), Math.max(20, listW - 28))));
            button.setTooltip(Tooltip.create(Component.literal(ref.title() + "\n" + ref.subtitle()
                    + "\n\n" + tooltipPreview(ref.body()))));
            button.setSelected(selected != null && selected.id().equals(ref.id()));
            // Igual que en el resto de los indices: la fila dice si el texto
            // buscado nombra la amenaza o solo aparece en su descripcion.
            button.withBadge(matchBadge(ref));
        }
        if (openButton != null) { openButton.visible = selected != null; openButton.active = selected != null; }
    }

    /** A short, readable preview so a hover never expands into a full article. */
    private String tooltipPreview(String body) {
        String preview = body.replace('\n', ' ').replaceAll("\\s+", " ").strip();
        return preview.length() <= 200 ? preview : preview.substring(0, 197) + "...";
    }

    /** Campo donde coincide la busqueda dentro de una amenaza. */
    private String matchBadge(ThreatRef ref) {
        if (search == null) return "";
        String q = SiegeOperationsIndex.normalize(search.getValue());
        if (q.isBlank()) return "";
        boolean inTitle = SiegeOperationsIndex.normalize(ref.title() + " " + ref.subtitle()).contains(q);
        boolean inBody = SiegeOperationsIndex.normalize(ref.body()).contains(q);
        if (inTitle && inBody) return label("T+T", "T+T");
        if (inTitle) return label("T", "T");
        return inBody ? label("TXT", "TXT") : "";
    }

    private void select(int slot) {
        int index = listOffset + slot;
        if (index < 0 || index >= visible.size()) return;
        selected = visible.get(index); detailOffset = 0; SiegeUiSounds.selection(); refreshRows();
    }

    private void openSelected() {
        if (selected == null) return;
        SiegeUiSounds.confirm();
        if (selected.intel() != null) minecraft.setScreen(new IntelScreenV3(this, selected.intel()));
        else if (selected.knowledge() != null) minecraft.setScreen(new SiegeKnowledgeFileScreen(this, selected.knowledge()));
    }

    /**
     * Teclado: flechas para elegir, AvPag/RePag para mover la lista, Enter para abrir.
     *
     * Las filas se pueden bajar con la rueda pero no se podian elegir sin el
     * mouse; ahora el tablero se recorre entero desde el teclado.
     */
    /** Teclas de la ficha, declaradas una sola vez (5.70). */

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
            selectRelative(action == SiegeListKeys.Action.NEXT ? 1 : -1);
            return true;
        }
        if (action == SiegeListKeys.Action.FIRST || action == SiegeListKeys.Action.LAST) {
            // 5.70: Inicio/Fin llevan la seleccion al extremo y la dejan a la
            // vista; antes solo movian la ventana de la lista.
            if (visible.isEmpty()) return true;
            int target = action == SiegeListKeys.Action.FIRST ? 0 : visible.size() - 1;
            listOffset = SiegeListKeys.reveal(listOffset, target, rows.size());
            select(target - listOffset);
            return true;
        }
        if (visible.isEmpty()) return true;
        int current = Math.max(0, visible.indexOf(selected));
        int target = SiegeListKeys.apply(current, visible.size() - 1, action, rows.size());
        listOffset = SiegeListKeys.reveal(listOffset, target, rows.size());
        select(target - listOffset);
        return true;
    }

    /** Mueve la seleccion una fila y la mantiene a la vista. */
    private void selectRelative(int delta) {
        if (visible.isEmpty()) return;
        int current = Math.max(0, visible.indexOf(selected));
        int next = Math.max(0, Math.min(visible.size() - 1, current + delta));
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
            refreshRows(); return true;
        }
        if (mouseX >= detailX && mouseX < detailX + detailW && mouseY >= detailY && mouseY < detailY + detailH) {
            detailOffset = Math.max(0, detailOffset - (int)Math.signum(delta) * 2); return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying(); SiegeBackgrounds.render(g, width, height, System.currentTimeMillis());
        g.fill(0, 0, width, height, SiegeConfig.highContrast ? 0xC8000000 : 0x99000000);
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, modeAccent(mode));
        int x = panelX + 12;
        g.drawString(font, fit(label("TABLERO DE AMENAZAS", "THREAT BOARD"), panelW - 24),
                x, panelY + 9, SiegeTheme.INK, false);
        g.drawString(font, fit(label("Registro de unidades, amenazas y sucesos documentados.",
                "A record of documented units, threats and incidents."), panelW - 24),
                x, panelY + 21, SiegeTheme.MUTED, false);
        g.drawString(font, fit(modeDescription(mode) + " · " + visible.size() + "/" + totalEntries
                + " " + label("resultados", "results"), panelW - 24), x, panelY + 32, modeAccent(mode), false);
        SiegeTheme.panel(g, listX - 3, listY - 3, listW + 6, rows.size() * 22 + 6, SiegeTheme.RED);
        SiegeTheme.panel(g, detailX - 3, detailY - 3, detailW + 6, detailH + 6, modeAccent(mode));
        if (visible.isEmpty()) g.drawString(font, fit(label("Sin coincidencias en este tablero.", "No matches on this board."), Math.max(0, listW - 14)),
                listX + 7, listY + 7, SiegeTheme.MUTED, false);
        renderDetail(g);
        if (search != null) SiegeTheme.frame(g, search.getX() - 1, search.getY() - 1,
                search.getWidth() + 2, search.getHeight() + 2, search.isFocused() ? SiegeTheme.FOCUS : modeAccent(mode));
        super.render(g, mouseX, mouseY, partialTick);
        SiegeUiSounds.updateHover(children()); SiegeScreenChrome.renderOverlay(this, g);

    }

    private void renderDetail(GuiGraphics g) {
        if (selected == null) { g.drawString(font, fit(label("Seleccione una amenaza.", "Select a threat."), Math.max(0, detailW - 16)),
                detailX + 8, detailY + 8, SiegeTheme.MUTED, false); return; }
        int x = detailX + 8, y = detailY + 7, textW = Math.max(40, detailW - 16);
        g.drawString(font, fit(selected.title(), textW), x, y, SiegeTheme.INK, false);
        if (detailH >= 80) {
            g.drawString(font, fit(selected.subtitle(), textW), x, y + 12, selected.accent(), false);
            SiegeTheme.divider(g, x, y + 24, textW, selected.accent());
        }
        List<FormattedCharSequence> lines = new ArrayList<>();
        FormattedCharSequence blank = Component.empty().getVisualOrderText();
        for (String paragraph : selected.body().split("\\n", -1)) {
            if (paragraph.isEmpty()) lines.add(blank); else lines.addAll(font.split(Component.literal(paragraph), textW));
        }
        int maxY = detailY + detailH - (openButton != null && openButton.visible ? 28 : 8);
        int yy = detailY + (detailH < 80 ? 20 : 38);
        int visibleLines = Math.max(1, 1 + Math.floorDiv(maxY - yy - font.lineHeight, font.lineHeight + 2));
        detailOffset = SiegeUiLayout.clampScroll(detailOffset, lines.size() - visibleLines);
        int first = detailOffset;
        if (yy >= maxY) return;
        g.enableScissor(detailX, yy - 1, detailX + detailW, maxY);
        for (int i = first; i < lines.size() && yy + font.lineHeight <= maxY; i++) {
            g.drawString(font, lines.get(i), x, yy, SiegeTheme.INK, false); yy += font.lineHeight + 2;
        }
        g.disableScissor();
    }

    private String tabLabel(Mode value, int width) {
        String full = modeLabel(value);
        if (font.width(full) <= Math.max(8, width - 12)) return full;
        return switch (value) {
            case DOSSIERS -> "INTEL";
            case EXECUTORS -> label("EJEC.", "EXEC.");
            case BOSSES -> "BOSS";
            case EVENTS -> label("EVENT.", "EVENTS");
        };
    }
    private String modeLabel(Mode value) { return switch (value) {
        case DOSSIERS -> "DOSSIERS"; case EXECUTORS -> label("EJECUTORES", "EXECUTORS");
        case BOSSES -> "BOSSES"; case EVENTS -> label("EVENTOS", "EVENTS"); }; }
    private String modeDescription(Mode value) { return switch (value) {
        case DOSSIERS -> label("Unidades clasificadas por Intel", "Units classified by Intel");
        case EXECUTORS -> label("Ejecutores y sus capacidades conocidas", "Executors and their known capabilities");
        case BOSSES -> label("Amenazas mayores y formas de adaptación", "Major threats and ways to adapt");
        case EVENTS -> label("Raids, hordas y riesgos de área", "Raids, hordes and area risks"); }; }
    private int modeAccent(Mode value) { return switch (value) {
        case DOSSIERS -> SiegeTheme.GOLD; case EXECUTORS -> SiegeTheme.RED;
        case BOSSES -> SiegeTheme.ORANGE; case EVENTS -> SiegeTheme.CYAN; }; }
    private int accentForCategory(String category) {
        if (category == null) return SiegeTheme.MUTED;
        return switch (category) { case "BOSS", "SUPER-UNIT" -> SiegeTheme.RED; case "TANK", "ELITE" -> SiegeTheme.ORANGE;
            case "ADVANCED" -> SiegeTheme.GOLD; case "UNKNOWN" -> SiegeTheme.MUTED; default -> SiegeTheme.CYAN; };
    }
    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }
    @Override public void onClose() { minecraft.setScreen(parent); }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
