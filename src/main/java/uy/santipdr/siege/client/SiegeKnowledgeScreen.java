package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Current player-facing SIEGE encyclopedia. Old/editorial records stay outside the normal UI. */
public final class SiegeKnowledgeScreen extends Screen {
    private enum Mode { START, RACES, PROGRESSION, SYSTEMS, ITEMS }
    private static final int ROWS = 7;
    private static final int ROW_H = 21;
    private static final int ROW_STEP = 24;

    private final Screen parent;
    private final String requestedId;
    private final List<SiegeButton> entryButtons = new ArrayList<>();
    private List<SiegeKnowledgeData.Entry> visibleEntries = List.of();
    private SiegeKnowledgeData.Entry selected;
    private EditBox search;
    private String query = "";
    private SiegeButton clearSearchButton;
    private int totalEntries;
    private Mode mode = Mode.START;
    private int listOffset;
    private int detailOffset;
    private int panelX, panelY, panelW, panelH;
    private int listX, listY, listW, detailX, detailY, detailW, detailH;
    private boolean compact;
    private boolean requestedApplied;

    public SiegeKnowledgeScreen(Screen parent) { this(parent, null); }

    public SiegeKnowledgeScreen(Screen parent, String requestedId) {
        super(Component.literal("SIEGE // ENCYCLOPEDIA"));
        this.parent = parent;
        this.requestedId = requestedId;
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        entryButtons.clear();
        compact = width < 650 || height < 380;
        int margin = compact ? 7 : Math.max(12, width / 80);
        panelX = margin;
        panelY = compact ? 31 : 36;
        panelW = Math.max(1, width - margin * 2);
        panelH = Math.max(1, height - panelY - (compact ? 17 : 23));

        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, compact ? 62 : 86, 19,
                Component.literal(label("VOLVER", "BACK")), b -> onClose(), SiegeTheme.RED).withShortcut("Esc")
                .withIcon("back").setCompactCenter(true));
        back.setTooltip(Tooltip.create(Component.literal(label(
                "Vuelve al menú anterior; no cambia información del servidor.",
                "Return to the previous menu; no server information is changed."))));

        int modeX = panelX + 10;
        int modeY = panelY + 35;
        int gap = 3;
        int modeW = Math.max(38, (panelW - 20 - gap * 4) / 5);
        for (int i = 0; i < Mode.values().length; i++) {
            Mode value = Mode.values()[i];
            int x = modeX + i * (modeW + gap);
            int w = i == Mode.values().length - 1 ? panelX + panelW - 10 - x : modeW;
            SiegeButton button = new SiegeButton(x, modeY, w, 19,
                    Component.literal(modeButtonLabel(value, w)), b -> switchMode(value), modeAccent(value))
                    .setCompactCenter(true).setSelected(value == mode);
            button.setTooltip(Tooltip.create(Component.literal(modeDescription(value))));
            addRenderableWidget(button);
        }

        search = new EditBox(font, panelX + 10, modeY + 25, panelW - 50, 20,
                Component.literal(label("Buscar", "Search")));
        search.setHint(Component.literal(label(
                "Raza, Trial, Executor, reliquia, desfibrilador, Geography Table…",
                "Race, Trial, Executor, relic, defibrillator, Geography Table…")));
        search.setTooltip(Tooltip.create(Component.literal(label(
                "Filtra por título, resumen y contenido dentro de la sección actual.",
                "Filter titles, summaries and article text in the current section."))));
        clearSearchButton = addRenderableWidget(new SiegeButton(panelX + panelW - 32, modeY + 25, 22, 20,
                Component.literal("×"), b -> { search.setValue(""); setFocused(search); SiegeUiSounds.click(); },
                SiegeTheme.RED).setCompactCenter(true));
        clearSearchButton.setTooltip(Tooltip.create(Component.literal(label(
                "Borra el filtro y recupera los temas de esta sección.",
                "Clear the filter and restore topics in this section."))));
        search.setValue(query);
        clearSearchButton.visible = clearSearchButton.active = !query.isBlank();
        search.setResponder(value -> {
            query = value;
            listOffset = 0; detailOffset = 0;
            if (clearSearchButton != null) clearSearchButton.visible = clearSearchButton.active = !value.isBlank();
            refresh();
        });
        addRenderableWidget(search);

        int bodyTop = modeY + 51;
        int compactRows = SiegeUiLayout.compactListRows(bodyTop, panelY + panelH - 10, ROW_STEP, 8, 46, 3);
        if (compact) {
            listX = panelX + 10;
            listY = bodyTop;
            listW = panelW - 20;
            detailX = listX;
            detailY = bodyTop + compactRows * ROW_STEP + 8;
            detailW = listW;
            detailH = Math.max(1, panelY + panelH - detailY - 10);
        } else {
            listX = panelX + 10;
            listY = bodyTop;
            listW = Math.max(200, Math.min(330, panelW * 37 / 100));
            detailX = listX + listW + 10;
            detailY = bodyTop;
            detailW = panelX + panelW - 10 - detailX;
            detailH = Math.max(80, panelY + panelH - detailY - 10);
        }

        int rowCount = compact ? compactRows : ROWS;
        for (int i = 0; i < rowCount; i++) {
            int slot = i;
            // 5.68: 24 px de paso y 21 de alto; con 22/19 las siete filas se
            // tocaban y la lista parecia una sola caja rayada.
            SiegeButton row = new SiegeButton(listX, listY + i * ROW_STEP, listW, ROW_H,
                    Component.empty(), b -> selectVisible(slot), SiegeTheme.GOLD).withIcon("overview");
            row.visible = false;
            row.active = false;
            entryButtons.add(addRenderableWidget(row));
        }

        refresh();
        if (!requestedApplied && requestedId != null) {
            requestedApplied = true;
            selectById(requestedId);
        }
    }

    private void switchMode(Mode next) {
        if (next == mode) return;
        mode = next;
        listOffset = 0;
        detailOffset = 0;
        selected = null;
        SiegeUiSounds.category();
        rebuildWidgets();
    }

    private void refresh() {
        String query = search == null ? "" : search.getValue();
        totalEntries = (int)SiegeKnowledgeRegistry.entries().stream().filter(this::belongsToMode).count();
        List<SiegeKnowledgeData.Entry> searched = SiegeKnowledgeRegistry.search(query, spanish(), 128);
        visibleEntries = searched.stream().filter(this::belongsToMode).toList();

        int maxOffset = Math.max(0, visibleEntries.size() - entryButtons.size());
        listOffset = Math.max(0, Math.min(maxOffset, listOffset));
        if (selected == null || visibleEntries.stream().noneMatch(e -> e.id().equals(selected.id()))) {
            selected = visibleEntries.isEmpty() ? null : visibleEntries.get(0);
            detailOffset = 0;
        }
        refreshButtons();
    }

    /**
     * Campo donde coincide la busqueda, o vacio si no hay busqueda activa.
     *
     * Mismo criterio que el indice de la biblioteca (5.67): T es titulo, TXT es
     * cuerpo y las fuentes van aparte porque no son texto de lectura.
     */
    private String matchBadge(SiegeKnowledgeData.Entry entry) {
        if (search == null) return "";
        String q = SiegeOperationsIndex.normalize(search.getValue());
        if (q.isBlank()) return "";
        boolean inTitle = SiegeOperationsIndex.normalize(entry.title(spanish())).contains(q);
        boolean inBody = SiegeOperationsIndex.normalize(entry.summary(spanish()) + " " + entry.body(spanish())).contains(q);
        if (inTitle && inBody) return label("T+T", "T+T");
        if (inTitle) return label("T", "T");
        return inBody ? label("TXT", "TXT") : "";
    }

    private boolean belongsToMode(SiegeKnowledgeData.Entry entry) {
        if (entry == null) return false;
        return switch (mode) {
            case START -> isBeginnerEntry(entry);
            case RACES -> entry.domain() == SiegeKnowledgeData.Domain.RACES;
            case PROGRESSION -> entry.domain() == SiegeKnowledgeData.Domain.PROGRESSION
                    || entry.domain() == SiegeKnowledgeData.Domain.TRIALS
                    || entry.domain() == SiegeKnowledgeData.Domain.ABILITIES
                    || entry.domain() == SiegeKnowledgeData.Domain.MEDITATION;
            case SYSTEMS -> entry.domain() == SiegeKnowledgeData.Domain.EXECUTORS
                    || entry.domain() == SiegeKnowledgeData.Domain.BOSSES
                    || entry.domain() == SiegeKnowledgeData.Domain.DEATH_REVIVE
                    || entry.domain() == SiegeKnowledgeData.Domain.STRUCTURES
                    || entry.domain() == SiegeKnowledgeData.Domain.MISSIONS
                    || entry.domain() == SiegeKnowledgeData.Domain.RAIDS_EVENTS
                    || entry.domain() == SiegeKnowledgeData.Domain.FACTIONS
                    || entry.domain() == SiegeKnowledgeData.Domain.DIMENSIONS;
            case ITEMS -> entry.domain() == SiegeKnowledgeData.Domain.ITEMS
                    || entry.domain() == SiegeKnowledgeData.Domain.RELICS
                    || entry.domain() == SiegeKnowledgeData.Domain.ASSEMBLING
                    || entry.domain() == SiegeKnowledgeData.Domain.ECONOMY;
        };
    }

    private boolean isBeginnerEntry(SiegeKnowledgeData.Entry entry) {
        return switch (entry.id()) {
            case "server-overview", "newcomer-operational-rule", "race-system", "abilities-experience",
                 "progression-v1-v4", "trials-basics", "executors-basics", "bosses-basics",
                 "death-revive-current" -> true;
            default -> false;
        };
    }

    private void refreshButtons() {
        for (int i = 0; i < entryButtons.size(); i++) {
            SiegeButton button = entryButtons.get(i);
            int index = listOffset + i;
            boolean present = index >= 0 && index < visibleEntries.size();
            button.visible = present;
            button.active = present;
            if (!present) continue;
            SiegeKnowledgeData.Entry entry = visibleEntries.get(index);
            button.setMessage(Component.literal(fit(entry.title(spanish()), Math.max(20, listW - 28))));
            button.setTooltip(Tooltip.create(Component.literal(entry.title(spanish()) + " · "
                    + entry.domain().label(spanish()) + "\n\n" + entry.summary(spanish()))));
            button.setSelected(selected != null && selected.id().equals(entry.id()));
            // La marca dice en que campo pego la busqueda: abrir fichas para
            // descubrir que solo nombraban el tema de pasada costaba tiempo.
            button.withBadge(matchBadge(entry));
        }
    }

    private void selectVisible(int slot) {
        int index = listOffset + slot;
        if (index < 0 || index >= visibleEntries.size()) return;
        selected = visibleEntries.get(index);
        detailOffset = 0;
        SiegeUiSounds.selection();
        refreshButtons();
    }

    private void selectById(String id) {
        SiegeKnowledgeData.Entry entry = SiegeKnowledgeRegistry.get(id);
        if (entry == null) return;
        mode = preferredMode(entry);
        selected = entry;
        if (search != null && !search.getValue().isBlank()) search.setValue("");
        refresh();
        for (int i = 0; i < visibleEntries.size(); i++) {
            if (visibleEntries.get(i).id().equals(id)) {
                int maxOffset = Math.max(0, visibleEntries.size() - entryButtons.size());
                listOffset = Math.max(0, Math.min(maxOffset, i - 1));
                break;
            }
        }
        refreshButtons();
    }

    private Mode preferredMode(SiegeKnowledgeData.Entry entry) {
        if (isBeginnerEntry(entry)) return Mode.START;
        if (entry.domain() == SiegeKnowledgeData.Domain.RACES) return Mode.RACES;
        if (entry.domain() == SiegeKnowledgeData.Domain.PROGRESSION
                || entry.domain() == SiegeKnowledgeData.Domain.TRIALS
                || entry.domain() == SiegeKnowledgeData.Domain.ABILITIES
                || entry.domain() == SiegeKnowledgeData.Domain.MEDITATION) return Mode.PROGRESSION;
        if (entry.domain() == SiegeKnowledgeData.Domain.ITEMS
                || entry.domain() == SiegeKnowledgeData.Domain.RELICS
                || entry.domain() == SiegeKnowledgeData.Domain.ASSEMBLING
                || entry.domain() == SiegeKnowledgeData.Domain.ECONOMY) return Mode.ITEMS;
        return Mode.SYSTEMS;
    }

    /**
     * Teclado: flechas para recorrer temas, AvPag/RePag para mover la lista,
     * Enter para abrir el tema completo.
     *
     * Con el buscador escribiendo, las teclas siguen siendo del texto.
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
            if (selected != null) {
                SiegeUiSounds.confirm();
                minecraft.setScreen(new SiegeKnowledgeFileScreen(this, selected));
            }
            return true;
        }
        SiegeListKeys.Action action = SiegeListKeys.action(keyCode, modifiers);
        if (action == SiegeListKeys.Action.NONE) return super.keyPressed(keyCode, scanCode, modifiers);
        setFocused(null);
        if (action == SiegeListKeys.Action.PREVIOUS || action == SiegeListKeys.Action.NEXT) {
            if (visibleEntries.isEmpty()) return true;
            int current = Math.max(0, visibleEntries.indexOf(selected));
            int next = Math.max(0, Math.min(visibleEntries.size() - 1, current + (action == SiegeListKeys.Action.NEXT ? 1 : -1)));
            listOffset = SiegeListKeys.reveal(listOffset, next, entryButtons.size());
            selectVisible(next - listOffset);
            return true;
        }
        if (action == SiegeListKeys.Action.FIRST || action == SiegeListKeys.Action.LAST) {
            // 5.70: Inicio/Fin llevan la seleccion al extremo y la dejan a la
            // vista, en vez de solo mover la ventana de la lista.
            if (visibleEntries.isEmpty()) return true;
            int target = action == SiegeListKeys.Action.FIRST ? 0 : visibleEntries.size() - 1;
            listOffset = SiegeListKeys.reveal(listOffset, target, entryButtons.size());
            selectVisible(target - listOffset);
            return true;
        }
        if (visibleEntries.isEmpty()) return true;
        int current = Math.max(0, visibleEntries.indexOf(selected));
        int target = SiegeListKeys.apply(current, visibleEntries.size() - 1, action, entryButtons.size());
        listOffset = SiegeListKeys.reveal(listOffset, target, entryButtons.size());
        selectVisible(target - listOffset);
        return true;
    }

    private int listViewportHeight() {
        return entryButtons.isEmpty() ? 0 : (entryButtons.size() - 1) * ROW_STEP + ROW_H;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!Double.isFinite(delta) || delta == 0.0D) return false;
        if (mouseX >= listX && mouseX < listX + listW
                && mouseY >= listY && mouseY < listY + listViewportHeight()) {
            int max = Math.max(0, visibleEntries.size() - entryButtons.size());
            int nextOffset = Math.max(0, Math.min(max, listOffset - (int)Math.signum(delta)));
            // Row widgets are recycled for different entries after scrolling.
            // Do not let Enter activate a newly assigned row under stale focus.
            if (nextOffset != listOffset && entryButtons.contains(getFocused())) setFocused(null);
            listOffset = nextOffset;
            int chosen = visibleEntries.indexOf(selected);
            if (!visibleEntries.isEmpty() && (chosen < listOffset || chosen >= listOffset + entryButtons.size())) {
                selected = visibleEntries.get(chosen < listOffset ? listOffset : Math.min(visibleEntries.size() - 1, listOffset + entryButtons.size() - 1));
                detailOffset = 0;
            }
            refreshButtons();
            return true;
        }
        if (mouseX >= detailX && mouseX < detailX + detailW
                && mouseY >= detailY && mouseY < detailY + detailH) {
            detailOffset = Math.max(0, detailOffset - (int)Math.signum(delta) * 2);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying();
        SiegeBackgrounds.render(g, width, height, System.currentTimeMillis());
        g.fill(0, 0, width, height, SiegeConfig.highContrast ? 0xC2000000 : 0x96000000);
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, modeAccent(mode));

        String title = label("ENCICLOPEDIA", "ENCYCLOPEDIA");
        g.drawString(font, fit(title, panelW - 24), panelX + 12, panelY + 9, SiegeTheme.INK, false);
        String summary = label(
                "Información actual del servidor, separada por tema y escrita para entenderla jugando.",
                "Current server information, separated by topic and written to make sense while playing.")
                + " · " + visibleEntries.size() + "/" + totalEntries + " " + label("TEMAS", "TOPICS");
        g.drawString(font, fit(summary, panelW - 24), panelX + 12, panelY + 21, SiegeTheme.MUTED, false);

        SiegeTheme.panel(g, listX - 3, listY - 3, listW + 6, listViewportHeight() + 6, SiegeTheme.GOLD);
        SiegeTheme.panel(g, detailX - 3, detailY - 3, detailW + 6, detailH + 6, modeAccent(mode));
        if (visibleEntries.isEmpty()) {
            g.drawString(font, fit(label("Nada con ese texto en esta sección.",
                            "Nothing with that text in this section."), Math.max(20, listW - 14)),
                    listX + 7, listY + 7, SiegeTheme.MUTED, false);
        }

        renderDetail(g);
        super.render(g, mouseX, mouseY, partialTick);

        SiegeUiSounds.updateHover(children());
        SiegeScreenChrome.renderOverlay(this, g);
    }

    private void renderDetail(GuiGraphics g) {
        if (selected == null) {
            g.drawString(font, fit(label("Ningún tema seleccionado.", "No topic selected."), Math.max(0, detailW - 16)),
                    detailX + 8, detailY + 8, SiegeTheme.MUTED, false);
            return;
        }

        int x = detailX + 8;
        int y = detailY + 7;
        int textW = Math.max(40, detailW - 16);
        int accent = modeAccent(mode);
        g.drawString(font, fit(selected.title(spanish()), textW), x, y, SiegeTheme.INK, false);
        if (detailH >= 70) {
            g.drawString(font, fit(selected.domain().label(spanish()), textW), x, y + 12, accent, false);
            SiegeTheme.divider(g, x, y + 24, textW, accent);
        }

        List<FormattedCharSequence> lines = new ArrayList<>();
        FormattedCharSequence blank = Component.empty().getVisualOrderText();
        lines.addAll(font.split(Component.literal(selected.summary(spanish())), textW));
        lines.add(blank);
        for (String paragraph : selected.body(spanish()).split("\\n", -1)) {
            if (paragraph.isEmpty()) lines.add(blank);
            else lines.addAll(font.split(Component.literal(paragraph), textW));
        }

        int yy = detailY + (detailH < 70 ? 20 : 38);
        int maxY = detailY + detailH - 8;
        int visibleLines = Math.max(1, (maxY - yy) / (font.lineHeight + 2));
        int maxOffset = Math.max(0, lines.size() - visibleLines);
        detailOffset = Math.max(0, Math.min(detailOffset, maxOffset));
        if (yy >= maxY) return;
        g.enableScissor(detailX, yy - 1, detailX + detailW, maxY);
        for (int i = detailOffset; i < lines.size() && yy + font.lineHeight <= maxY; i++) {
            g.drawString(font, lines.get(i), x, yy, SiegeTheme.INK, false);
            yy += font.lineHeight + 2;
        }
        g.disableScissor();
    }

    private String modeButtonLabel(Mode value, int width) {
        String full = modeLabel(value);
        int usable = Math.max(8, width - 14);
        if (font.width(full) <= usable) return full;
        return switch (value) {
            case START -> label("INICIO", "START");
            case RACES -> label("RAZAS", "RACES");
            case PROGRESSION -> label("PROG.", "PROG.");
            case SYSTEMS -> label("SIST.", "SYSTEMS");
            case ITEMS -> label("OBJ.", "ITEMS");
        };
    }

    private String modeLabel(Mode value) {
        return switch (value) {
            case START -> label("EMPEZAR", "START");
            case RACES -> label("RAZAS", "RACES");
            case PROGRESSION -> label("PROGRESIÓN", "PROGRESSION");
            case SYSTEMS -> label("SISTEMAS", "SYSTEMS");
            case ITEMS -> label("OBJETOS", "ITEMS");
        };
    }

    private String modeDescription(Mode value) {
        return switch (value) {
            case START -> label("Primeras referencias para orientarse en el archivo.", "Initial references for finding your way through the archive.");
            case RACES -> label("Razas y variantes conocidas.", "Known races and variants.");
            case PROGRESSION -> label("V1→V4, transformaciones, habilidades, meditación y Trials.", "V1→V4, transformations, abilities, meditation and Trials.");
            case SYSTEMS -> label("Executores, unidades, heridas, reanimación, estructuras y eventos.", "Executors, units, injuries, revival, structures and events.");
            case ITEMS -> label("Objetos, reliquias, herramientas de investigación y Assembling.", "Items, relics, research tools and Assembling.");
        };
    }

    private int modeAccent(Mode value) {
        return switch (value) {
            case START -> SiegeTheme.CYAN;
            case RACES -> SiegeTheme.GREEN;
            case PROGRESSION -> SiegeTheme.GOLD;
            case SYSTEMS -> SiegeTheme.RED;
            case ITEMS -> SiegeTheme.BLUE;
        };
    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }

    @Override public void onClose() { if (minecraft != null) minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
