package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Dedicated race browser with complete rarity ladder and readable full details. */
public final class SiegeRaceAtlasScreen extends Screen {
    private final Screen parent;
    private final List<SiegeButton> rows = new ArrayList<>();
    private EditBox search;
    private String query = "";
    private List<SiegeRaceAtlasData.Race> visible = List.of();
    private SiegeRaceAtlasData.Race selected;
    private int offset;
    private int detailOffset;
    private int panelX, panelY, panelW, panelH, listX, listY, listW, detailX, detailY, detailW, detailH;
    private int rarityY, rarityRows, searchY;
    private int totalRaces;
    private SiegeButton clearSearchButton;
    private boolean compact;

    public SiegeRaceAtlasScreen(Screen parent) {
        super(Component.literal("SIEGE // RACE ATLAS"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        rows.clear();
        compact = width < 660 || height < 390;
        int margin = compact ? 7 : Math.max(12, width / 80);
        panelX = margin;
        panelY = compact ? 31 : 38;
        panelW = Math.max(1, width - margin * 2);
        panelH = Math.max(1, height - panelY - (compact ? 18 : 24));

        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, compact ? 62 : 88, 19,
                Component.literal(label("VOLVER", "BACK")), b -> onClose(), SiegeTheme.RED).withShortcut("Esc")
                .withIcon("back").setCompactCenter(true));
        back.setTooltip(Tooltip.create(Component.literal(label(
                "Regresa al Atlas de Razas anterior.", "Return to the previous Race Atlas screen."))));
        int progressionW = compact ? 88 : 126;
        SiegeButton progression = addRenderableWidget(new SiegeButton(Math.max(8, width - progressionW - 8), 7,
                progressionW, 19, Component.literal(compact ? label("PROGRES.", "PROGRESS") : label("PROGRESIÓN", "PROGRESSION")),
                b -> minecraft.setScreen(new SiegeProgressionMapScreen(this)), SiegeTheme.GOLD)
                .withIcon("overview").setCompactCenter(true));
        progression.setTooltip(Tooltip.create(Component.literal(label(
                "Compara etapas de desarrollo y requisitos conocidos.",
                "Compare development stages and known requirements."))));

        rarityY = panelY + 34;
        rarityRows = rarityRows(panelW - 24);
        searchY = rarityY + rarityRows * 11 + 6;
        search = new EditBox(font, panelX + 10, searchY, panelW - 50, 20,
                Component.literal(label("Buscar raza", "Search race")));
        search.setHint(Component.literal(label("Human, Hacker, Saiyan, Obsainan, Cyborg…",
                "Human, Hacker, Saiyan, Obsainan, Cyborg…")));
        search.setTooltip(Tooltip.create(Component.literal(label(
                "Filtra por nombre, descripción y atributos de las razas.",
                "Filter races by name, description and traits."))));
        clearSearchButton = addRenderableWidget(new SiegeButton(panelX + panelW - 32, searchY, 22, 20,
                Component.literal("×"), b -> { search.setValue(""); setFocused(search); SiegeUiSounds.click(); },
                SiegeTheme.RED).setCompactCenter(true));
        clearSearchButton.setTooltip(Tooltip.create(Component.literal(label(
                "Borra el filtro para recuperar todas las razas.", "Clear the filter to restore all races."))));
        search.setValue(query);
        clearSearchButton.visible = clearSearchButton.active = !query.isBlank();
        search.setResponder(v -> {
            query = v;
            offset = 0; detailOffset = 0;
            if (clearSearchButton != null) clearSearchButton.visible = clearSearchButton.active = !v.isBlank();
            refresh();
        });
        addRenderableWidget(search);

        int bodyTop = searchY + 27;
        int compactRows = SiegeUiLayout.compactListRows(bodyTop, panelY + panelH - 10, 22, 8, 46, 3);
        if (compact) {
            listX = panelX + 10;
            listY = bodyTop;
            listW = panelW - 20;
            detailX = listX;
            detailY = bodyTop + compactRows * 22 + 8;
            detailW = listW;
            detailH = Math.max(1, panelY + panelH - detailY - 10);
        } else {
            listX = panelX + 10;
            listY = bodyTop;
            listW = Math.max(215, Math.min(340, panelW * 38 / 100));
            detailX = listX + listW + 10;
            detailY = bodyTop;
            detailW = panelX + panelW - 10 - detailX;
            detailH = Math.max(90, panelY + panelH - detailY - 10);
        }

        int count = compact ? compactRows : Math.max(4, Math.min(9, (detailH - 2) / 22));
        for (int i = 0; i < count; i++) {
            int slot = i;
            SiegeButton row = new SiegeButton(listX, listY + i * 22, listW, 19, Component.empty(),
                    b -> choose(slot), SiegeTheme.CYAN).withIcon("intel");
            row.visible = false;
            row.active = false;
            rows.add(addRenderableWidget(row));
        }
        refresh();
    }

    private int rarityRows(int available) {
        String prefix = label("RAREZAS: ", "RARITIES: ");
        int cursor = font.width(prefix);
        int rowsNeeded = 1;
        for (SiegeRaceAtlasData.Rarity rarity : SiegeRaceAtlasData.rarityOrder()) {
            int item = font.width(rarity.label(spanish())) + font.width(" > ");
            if (cursor + item > available && cursor > font.width(prefix)) {
                rowsNeeded++;
                cursor = 0;
            }
            cursor += item;
        }
        return Math.max(1, Math.min(3, rowsNeeded));
    }

    private void refresh() {
        String q = search == null ? "" : search.getValue();
        totalRaces = SiegeRaceAtlasData.all().size();
        visible = SiegeRaceAtlasData.search(q, 64);
        int max = Math.max(0, visible.size() - rows.size());
        offset = Math.max(0, Math.min(max, offset));
        if (selected == null || visible.stream().noneMatch(r -> r.id().equals(selected.id()))) {
            selected = visible.isEmpty() ? null : visible.get(0);
            detailOffset = 0;
        }
        for (int i = 0; i < rows.size(); i++) {
            SiegeButton button = rows.get(i);
            int index = offset + i;
            boolean present = index < visible.size();
            button.visible = present;
            button.active = present;
            if (!present) continue;
            SiegeRaceAtlasData.Race race = visible.get(index);
            String text = race.name() + "  //  " + race.rarity().label(spanish());
            button.setMessage(Component.literal(fit(text, Math.max(20, listW - 28))));
            button.setTooltip(Tooltip.create(Component.literal(race.name() + " · "
                    + race.rarity().label(spanish()) + " · " + race.progression().label(spanish())
                    + "\n\n" + race.summary(spanish()))));
            button.setSelected(selected != null && selected.id().equals(race.id()));
            // La marca dice si la busqueda pego en el nombre, en el resumen o en
            // las etiquetas de la raza: son tres formas distintas de encontrarla.
            button.withBadge(matchBadge(race));
        }
    }

    /** Campo donde coincide la busqueda de razas, o vacio sin busqueda. */
    private String matchBadge(SiegeRaceAtlasData.Race race) {
        if (search == null) return "";
        String q = SiegeOperationsIndex.normalize(search.getValue());
        if (q.isBlank()) return "";
        boolean inName = SiegeOperationsIndex.normalize(race.name()).contains(q);
        boolean inSummary = SiegeOperationsIndex.normalize(race.summary(spanish())).contains(q);
        boolean inTags = SiegeOperationsIndex.normalize(String.join(" ", race.tags())).contains(q);
        if (inName && (inSummary || inTags)) return label("N+T", "N+T");
        if (inName) return label("NOMBRE", "NAME");
        if (inSummary) return label("TXT", "TXT");
        return inTags ? label("ETIQ", "TAG") : "";
    }

    private void choose(int slot) {
        int index = offset + slot;
        if (index < 0 || index >= visible.size()) return;
        selected = visible.get(index);
        detailOffset = 0;
        SiegeUiSounds.selection();
        refresh();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!Double.isFinite(delta) || delta == 0.0D) return false;
        if (mouseX >= listX && mouseX < listX + listW && mouseY >= listY && mouseY < listY + rows.size() * 22) {
            int max = Math.max(0, visible.size() - rows.size());
            int nextOffset = Math.max(0, Math.min(max, offset - (int)Math.signum(delta)));
            // Row widgets are recycled for different entries after scrolling.
            // Do not let Enter activate a newly assigned row under stale focus.
            if (nextOffset != offset && rows.contains(getFocused())) setFocused(null);
            offset = nextOffset;
            int chosen = visible.indexOf(selected);
            if (!visible.isEmpty() && (chosen < offset || chosen >= offset + rows.size())) {
                selected = visible.get(chosen < offset ? offset : Math.min(visible.size() - 1, offset + rows.size() - 1));
                detailOffset = 0;
            }
            refresh();
            return true;
        }
        if (mouseX >= detailX && mouseX < detailX + detailW && mouseY >= detailY && mouseY < detailY + detailH) {
            detailOffset = Math.max(0, detailOffset - (int)Math.signum(delta) * 2);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (selected != null && button == 0 && mouseX >= detailX && mouseX <= detailX + detailW
                && mouseY >= detailY && mouseY <= detailY + detailH) {
            int buttonY = detailY + detailH - 24;
            if (mouseY >= buttonY && !selected.knowledgeId().isBlank()) {
                SiegeKnowledgeData.Entry entry = SiegeKnowledgeRegistry.get(selected.knowledgeId());
                if (entry != null) {
                    SiegeUiSounds.confirm();
                    minecraft.setScreen(new SiegeKnowledgeFileScreen(this, entry));
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying();
        SiegeBackgrounds.render(g, width, height, System.currentTimeMillis());
        g.fill(0, 0, width, height, SiegeConfig.highContrast ? 0xC8000000 : 0xA6000000);
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, SiegeTheme.GOLD);
        g.drawString(font, fit(label("ATLAS DE RAZAS", "RACE ATLAS"), panelW - 24),
                panelX + 12, panelY + 9, SiegeTheme.INK, false);
        String resultSummary = label(
                "Seleccione una raza para consultar rareza, progresión y los datos esenciales de su ficha.",
                "Choose a race to see its rarity, progression and the important things to know.")
                + " · " + visible.size() + "/" + totalRaces + " " + label("RAZAS", "RACES");
        g.drawString(font, fit(resultSummary, panelW - 24), panelX + 12, panelY + 21, SiegeTheme.MUTED, false);
        renderRarityStrip(g);

        SiegeTheme.panel(g, listX - 3, listY - 3, listW + 6, rows.size() * 22 + 6, SiegeTheme.CYAN);
        SiegeTheme.panel(g, detailX - 3, detailY - 3, detailW + 6, detailH + 6,
                selected == null ? SiegeTheme.CYAN : selected.rarity().accent());
        renderDetail(g, mouseX, mouseY);
        super.render(g, mouseX, mouseY, partialTick);
        SiegeUiSounds.updateHover(children());
        SiegeScreenChrome.renderOverlay(this, g);

    }

    private void renderRarityStrip(GuiGraphics g) {
        List<SiegeRaceAtlasData.Rarity> order = SiegeRaceAtlasData.rarityOrder();
        int left = panelX + 12;
        int right = panelX + panelW - 12;
        int y = rarityY;
        String prefix = label("RAREZAS: ", "RARITIES: ");
        int cursor = left;
        g.drawString(font, prefix, cursor, y, SiegeTheme.MUTED, false);
        cursor += font.width(prefix);
        int usedRows = 1;
        for (int i = 0; i < order.size(); i++) {
            SiegeRaceAtlasData.Rarity rarity = order.get(i);
            String text = rarity.label(spanish());
            int itemWidth = font.width(text) + (i + 1 < order.size() ? font.width(" > ") : 0);
            if (cursor + itemWidth > right && usedRows < rarityRows) {
                usedRows++;
                y += 11;
                cursor = left;
            }
            if (cursor + itemWidth > right) {
                String fitted = fit(text, Math.max(8, right - cursor));
                g.drawString(font, fitted, cursor, y, rarity.accent(), false);
                continue;
            }
            g.drawString(font, text, cursor, y, rarity.accent(), false);
            cursor += font.width(text);
            if (i + 1 < order.size()) {
                g.drawString(font, " > ", cursor, y, SiegeTheme.MUTED, false);
                cursor += font.width(" > ");
            }
        }
    }

    private void renderDetail(GuiGraphics g, int mouseX, int mouseY) {
        if (selected == null) {
            g.drawString(font, label("Ninguna raza seleccionada en el índice.", "No race selected in the index."), detailX + 8, detailY + 8,
                    SiegeTheme.MUTED, false);
            return;
        }
        int x = detailX + 9;
        int y = detailY + 8;
        int w = Math.max(40, detailW - 18);
        int accent = selected.rarity().accent();
        g.drawString(font, fit(selected.name(), w), x, y, SiegeTheme.INK, false);
        y += 13;
        if (detailH >= 90) {
            g.drawString(font, fit(label("RAREZA: ", "RARITY: ") + selected.rarity().label(spanish()), w), x, y, accent, false);
            y += 11;
            g.drawString(font, fit(label("PROGRESIÓN: ", "PROGRESSION: ") + selected.progression().label(spanish()), w), x, y,
                    SiegeTheme.CYAN, false);
            y += 12;
            if (selected.mayHaveChanged()) {
                g.drawString(font, fit(label("ALGUNOS PASOS PUEDEN HABER CAMBIADO", "SOME STEPS MAY HAVE CHANGED"), w), x, y,
                        SiegeTheme.ORANGE, false);
                y += 13;
            }
            SiegeTheme.divider(g, x, y, w, accent);
            y += 7;
        }

        SiegeKnowledgeData.Entry knowledge = selected.knowledgeId().isBlank() ? null : SiegeKnowledgeRegistry.get(selected.knowledgeId());
        List<FormattedCharSequence> lines = new ArrayList<>();
        FormattedCharSequence blank = Component.empty().getVisualOrderText();
        lines.addAll(font.split(Component.literal(label("RESUMEN — ", "SUMMARY — ") + selected.summary(spanish())), w));
        if (knowledge != null) {
            lines.add(blank);
            lines.addAll(font.split(Component.literal(label("LO IMPORTANTE", "WHAT TO KNOW")), w));
            for (String paragraph : knowledge.body(spanish()).split("\\n", -1)) {
                if (paragraph.isEmpty()) lines.add(blank);
                else lines.addAll(font.split(Component.literal(paragraph), w));
            }
        }

        int buttonY = detailY + detailH - 24;
        int maxY = buttonY - 5;
        int yy = y;
        int visibleLines = Math.max(1, 1 + Math.floorDiv(maxY - yy - font.lineHeight, font.lineHeight + 2));
        detailOffset = SiegeUiLayout.clampScroll(detailOffset, lines.size() - visibleLines);
        int first = detailOffset;
        if (yy < maxY) {
            g.enableScissor(detailX, yy - 1, detailX + detailW, maxY);
            for (int i = first; i < lines.size() && yy + font.lineHeight <= maxY; i++) {
                g.drawString(font, lines.get(i), x, yy, SiegeTheme.INK, false);
                yy += font.lineHeight + 2;
            }
            g.disableScissor();
        }

        if (knowledge != null) {
            boolean hot = mouseX >= x && mouseX < x + w && mouseY >= buttonY && mouseY < buttonY + 18;
            g.fill(x, buttonY, x + w, buttonY + 18, hot ? 0xCC314B59 : 0xB51A252B);
            g.fill(x, buttonY, x + 2, buttonY + 18, accent);
            String open = label("VER INFORMACIÓN COMPLETA", "OPEN FULL INFO");
            g.drawCenteredString(font, fit(open, w - 8), x + w / 2, buttonY + 5,
                    hot ? SiegeTheme.INK : SiegeTheme.MUTED);
        }
    }

    /**
     * Teclado del Atlas de Razas: flechas para cambiar de raza, AvPag/RePag para
     * leer el detalle y Enter para abrir la ficha completa.
     *
     * Es el mismo atlas que el resto de la app, pero se recorre solo con el mouse
     * y la lista puede tener veinte razas. Ahora comparte la regla de teclado de
     * todas las pantallas de lista.
     */
    /** Teclas de la ficha, declaradas una sola vez (5.70). */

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
            openSelectedKnowledge();
            return true;
        }
        SiegeListKeys.Action action = SiegeListKeys.action(keyCode, modifiers);
        if (action == SiegeListKeys.Action.NONE) return super.keyPressed(keyCode, scanCode, modifiers);
        setFocused(null);
        if (action == SiegeListKeys.Action.PREVIOUS || action == SiegeListKeys.Action.NEXT) {
            stepRace(action == SiegeListKeys.Action.NEXT ? 1 : -1);
            return true;
        }
        if (action == SiegeListKeys.Action.FIRST || action == SiegeListKeys.Action.LAST) {
            if (visible.isEmpty()) return true;
            int target = action == SiegeListKeys.Action.FIRST ? 0 : visible.size() - 1;
            offset = SiegeListKeys.reveal(offset, target, rows.size());
            if (selected != visible.get(target)) {
                selected = visible.get(target);
                detailOffset = 0;
                SiegeUiSounds.selection();
            }
            refresh();
            return true;
        }
        int visibleLines = Math.max(1, (detailH - 54) / (font.lineHeight + 2));
        detailOffset = SiegeListKeys.applyLines(detailOffset, Math.max(0, detailLines() - visibleLines),
                action, visibleLines);
        return true;
    }

    /** Cambia de raza y la deja a la vista, sin tocar el detalle leido. */
    private void stepRace(int delta) {
        if (visible.isEmpty()) return;
        int current = Math.max(0, visible.indexOf(selected));
        int next = Math.max(0, Math.min(visible.size() - 1, current + delta));
        if (next == current && selected != null) return;
        // El desplazamiento vive en 'offset' y la lista se rearma en refresh().
        offset = SiegeListKeys.reveal(offset, next, rows.size());
        selected = visible.get(next);
        detailOffset = 0;
        SiegeUiSounds.selection();
        refresh();
    }

    /**
     * Lineas del detalle con el mismo corte que el dibujo.
     *
     * {@code renderDetail} arma esta lista cada cuadro; aca se repite el calculo
     * para saber donde termina sin guardar estado entre cuadros.
     */
    private int detailLines() {
        if (selected == null) return 0;
        int w = Math.max(40, detailW - 18);
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.addAll(font.split(Component.literal(label("RESUMEN — ", "SUMMARY — ") + selected.summary(spanish())), w));
        SiegeKnowledgeData.Entry knowledge = selected.knowledgeId().isBlank()
                ? null : SiegeKnowledgeRegistry.get(selected.knowledgeId());
        if (knowledge != null) {
            lines.add(Component.empty().getVisualOrderText());
            for (String paragraph : knowledge.body(spanish()).split("\\n", -1)) {
                if (paragraph.isEmpty()) lines.add(Component.empty().getVisualOrderText());
                else lines.addAll(font.split(Component.literal(paragraph), w));
            }
        }
        return lines.size();
    }

    /** Enter sobre la raza elegida: abre su ficha si tiene una. */
    private void openSelectedKnowledge() {
        if (selected == null || selected.knowledgeId().isBlank()) return;
        SiegeKnowledgeData.Entry entry = SiegeKnowledgeRegistry.get(selected.knowledgeId());
        if (entry == null) return;
        SiegeUiSounds.confirm();
        minecraft.setScreen(new SiegeKnowledgeFileScreen(this, entry));
    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }
    @Override public void onClose() { SiegeUiSounds.back(); minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
