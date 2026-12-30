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
    private static final int ROW_H = 21;
    private static final int ROW_STEP = 24;

    private final Screen parent;
    private final String requestedId;
    private final List<SiegeButton> entryButtons = new ArrayList<>();
    private List<SiegeKnowledgeData.Entry> visibleEntries = List.of();
    /** La pestaña mezcla dominios: cada fila dice el suyo bajo el título. */
    private boolean mixedDomains;
    /** Expedientes que cita el elegido: se consultan desde el mismo indice. */
    private List<SiegeKnowledgeData.Entry> detailRefs = List.of();
    private String refsFor = "";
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
    /** Ilustración de la ficha seleccionada, si tiene una montada. */
    private SiegeArticleArt.Art art;
    private String artFor = "";
    /** Raza del atlas que ilustra la ficha seleccionada, si la hay. */
    private String raceId, raceName, raceFor = "";
    private final SiegeSheet sheet = new SiegeSheet();
    /** Puertas a las otras consultas cuando la búsqueda no encuentra nada. */
    private final SiegeQueryDoors.Panel doors = new SiegeQueryDoors.Panel();
    /** Otra pestaña de la enciclopedia donde sí hay resultados, y cuántos. */
    private Mode altMode;
    private int altCount;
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
        boolean stacked = width < 400;
        int margin = compact ? 7 : Math.max(12, width / 80);
        panelX = margin;
        panelY = SiegeUiLayout.panelTop(compact);
        panelW = Math.max(1, width - margin * 2);
        panelH = Math.max(1, height - panelY - (compact ? 17 : 23));

        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, compact ? 62 : 86, 19,
                Component.literal(label("VOLVER", "BACK")), b -> onClose(), SiegeTheme.RED).withShortcut("Esc")
                .withIcon("back").setCompactCenter(true));
        back.setTooltip(Tooltip.create(Component.literal(label(
                "Vuelve al menú anterior; no cambia información del servidor.",
                "Return to the previous menu; no server information is changed."))));

        int modeX = panelX + 10;
        int modeY = panelY + 22;
        int gap = 3;
        int[] names = new int[Mode.values().length];
        for (int i = 0; i < names.length; i++) names[i] = font.width(modeLabel(Mode.values()[i]));
        int[] tabWidths = SiegeUiLayout.tabWidths(names, panelW - 20, gap);
        int x = modeX;
        for (int i = 0; i < Mode.values().length; i++) {
            Mode value = Mode.values()[i];
            int w = tabWidths[i];
            SiegeButton button = new SiegeButton(x, modeY, w, 19,
                    Component.literal(modeButtonLabel(value, w)), b -> switchMode(value), modeAccent(value))
                    .setCompactCenter(true).setSelected(value == mode);
            button.setTooltip(Tooltip.create(Component.literal(modeDescription(value))));
            addRenderableWidget(button);
            x += w + gap;
        }

        search = new SiegeField(font, panelX + 10, modeY + 25, panelW - 50, 20,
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
        // Una consulta que llega de otra sección entra escrita en el buscador.
        String carried = SiegeQueryDoors.take(SiegeQueryDoors.Section.KNOWLEDGE);
        if (!carried.isBlank()) {
            // Aterrizar en la pestaña donde la consulta tiene más registros evita
            // abrir una sección vacía y tener que adivinar cuál era la buena.
            int best = 0;
            for (Mode candidate : Mode.values()) {
                int found = 0;
                for (SiegeKnowledgeData.Entry entry : SiegeKnowledgeRegistry.search(carried, spanish(), 128))
                    if (belongs(candidate, entry)) found++;
                if (found > best) {
                    best = found;
                    mode = candidate;
                }
            }
            search.setValue(carried);
        }
        addRenderableWidget(search);

        int bodyTop = modeY + 53;
        int compactRows = SiegeUiLayout.compactListRows(bodyTop, panelY + panelH - 10, ROW_STEP, 8, 46, 3);
        if (stacked) {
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
            listW = Math.max(150, Math.min(340, panelW * 37 / 100));
            detailX = listX + listW + 10;
            detailY = bodyTop;
            detailW = panelX + panelW - 10 - detailX;
            detailH = Math.max(1, panelY + panelH - detailY - 10);
        }

        int rowCount = stacked ? compactRows : Math.max(1, (panelY + panelH - 10 - bodyTop) / ROW_STEP);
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

        // Si el texto no está en esta pestaña pero sí en otra, se dice cuál: es la
        // misma consulta, sin volver a escribirla ni salir de la enciclopedia.
        altMode = null;
        altCount = 0;
        if (!query.isBlank() && visibleEntries.isEmpty()) {
            for (Mode candidate : Mode.values()) {
                if (candidate == mode) continue;
                int found = (int) searched.stream().filter(entry -> belongs(candidate, entry)).count();
                if (found > altCount) {
                    altCount = found;
                    altMode = candidate;
                }
            }
        }

        // En una pestaña que mezcla dominios —Sistemas reúne ocho— el renglón de
        // cada fila dice a cuál pertenece el expediente.
        mixedDomains = visibleEntries.stream().map(SiegeKnowledgeData.Entry::domain).distinct().count() > 1;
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



    /** Misma pertenencia, para preguntar por otra pestaña sin cambiar de pestaña. */
    private boolean belongs(Mode mode, SiegeKnowledgeData.Entry entry) {
        if (entry == null || mode == null) return false;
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
            button.withSubLabel(mixedDomains ? entry.domain().label(spanish()) : "");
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
            SiegeButton.releaseSpent(this);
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

    /** El pie de referencias se pulsa como un enlace, sin boton intermedio. */
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && altMode != null && visibleEntries.isEmpty()
                && mouseX >= listX + 4 && mouseX < listX + listW - 4
                && mouseY >= listY + 16 && mouseY < listY + 30) {
            switchMode(altMode);
            return true;
        }
        if (button == 0 && SiegeQueryDoors.openFrom(this, doors, mouseX, mouseY, query)) return true;
        if (button == 0 && openRaceLink(mouseX, mouseY)) return true;
        int reference = button == 0 ? referenceAt(mouseX, mouseY) : -1;
        if (reference >= 0 && minecraft != null) {
            SiegeUiSounds.confirm();
            minecraft.setScreen(new SiegeKnowledgeFileScreen(this, detailRefs.get(reference)));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying();
        SiegeScreenChrome.renderDesk(g, width, height, this);
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, modeAccent(mode));

        SiegeScreenChrome.renderLetterhead(g, this, width, compact ? 78 : 104, width - 10,
                label("ENCICLOPEDIA", "ENCYCLOPEDIA"),
                visibleEntries.size() + "/" + totalEntries + " " + label("REGISTROS", "RECORDS"), modeAccent(mode));
        g.drawString(font, SiegeTextFit.sentences(modeDescription(mode), panelW - 24), panelX + 12, panelY + 8, SiegeTheme.MUTED, false);

        SiegeTheme.panel(g, listX - 3, listY - 3, listW + 6, listViewportHeight() + 6, SiegeTheme.GOLD);
        SiegeDocument.sheet(g, detailX - 3, detailY - 3, detailW + 6, detailH + 6,
                SiegeNavigationModel.Section.KNOWLEDGE, modeAccent(mode));
        if (visibleEntries.isEmpty()) {
            g.drawString(font, fit(label("Nada con ese texto en esta sección.",
                            "Nothing with that text in this section."), Math.max(20, listW - 14)),
                    listX + 7, listY + 7, SiegeTheme.MUTED, false);
            if (altMode != null) {
                String alt = "\u2192 " + SiegeTextFit.cut(label(
                        altCount + " EN LA PESTAÑA " + modeLabel(altMode),
                        altCount + " IN THE " + modeLabel(altMode) + " TAB"), Math.max(20, listW - 14));
                boolean hot = mouseX >= listX + 7 && mouseX < listX + 7 + font.width(alt)
                        && mouseY >= listY + 18 && mouseY < listY + 28;
                g.drawString(font, alt, listX + 7, listY + 18, hot ? SiegeTheme.GOLD : SiegeTheme.CYAN, false);
                if (hot) g.fill(listX + 7, listY + 28, listX + 7 + font.width(alt), listY + 29, SiegeTheme.GOLD);
            }
            doors.render(g, font, listX + 7, listY + (altMode != null ? 32 : 22), listW - 14, query,
                    SiegeQueryDoors.Section.KNOWLEDGE, false, mouseX, mouseY);
        }

        SiegeScreenChrome.renderScroll(g, listX + listW + 1, listY, listViewportHeight(),
                listOffset, entryButtons.size(), visibleEntries.size(), SiegeTheme.GOLD);
        renderDetail(g, mouseX, mouseY);
        super.render(g, mouseX, mouseY, partialTick);

        SiegeUiSounds.updateHover(children());
        SiegeScreenChrome.renderOverlay(this, g);
    }

    /** Filas de «consultar tambien» que caben bajo el texto del indice. */
    private int refLines() {
        if (detailRefs.isEmpty() || selected == null) return 0;
        int room = detailH >= 200 ? 3 : detailH >= 170 ? 2 : 0;
        return Math.min(room, detailRefs.size());
    }

    /** Alto reservado al pie de referencias para que el texto no lo pise. */
    private int refsBlock() {
        int lines = refLines();
        return lines == 0 ? 0 : 14 + lines * 10;
    }

    /**
     * Enlace a la lámina dibujada de la misma raza.
     *
     * La consulta escrita era un callejón: para ver rareza, escalera y ruta había
     * que salir y buscar la raza otra vez en el atlas. El enlace aparece solo en
     * las fichas que el atlas conoce y cuando hay alto para una línea más.
     */
    private boolean raceLinkVisible() {
        return selected != null && raceId != null && detailH >= 150;
    }

    private int footBlock() {
        return refsBlock() + (raceLinkVisible() ? 12 : 0);
    }

    /** Primera línea del pie: el enlace al atlas, o el rótulo de referencias. */
    private int refsTop() {
        return detailY + detailH - footBlock() + 2 + (raceLinkVisible() ? 12 : 0);
    }

    /** Renglón del enlace al atlas dentro del pie. */
    private int raceLinkY() { return detailY + detailH - footBlock() + 2; }

    /** Zona del enlace: todo el ancho del pie, no solo el texto, para acertar. */
    private boolean overRaceLink(double mouseX, double mouseY) {
        return mouseX >= detailX + 4 && mouseX < detailX + detailW - 4
                && mouseY >= raceLinkY() - 2 && mouseY < raceLinkY() + 11;
    }

    /** Enlace a la lámina de la raza; subrayado cuando el puntero está encima. */
    private void renderRaceLink(GuiGraphics g, int mouseX, int mouseY) {
        if (!raceLinkVisible()) return;
        int x = detailX + 8;
        int y = raceLinkY();
        int accent = modeAccent(mode);
        String text = SiegeTextFit.cut("\u2192 " + label("ATLAS DE RAZAS · ", "RACE ATLAS · ") + raceName,
                Math.max(24, detailW - 16));
        boolean hot = overRaceLink(mouseX, mouseY);
        g.drawString(font, text, x, y, SiegePaper.tint(hot ? SiegeTheme.GOLD : accent), false);
        if (hot) g.fill(x, y + 9, x + font.width(text), y + 10, SiegePaper.tint(SiegeTheme.GOLD));
    }

    /** Enlace del pie pulsado: abre la lámina de la raza con esa raza ya elegida. */
    private boolean openRaceLink(double mouseX, double mouseY) {
        if (!raceLinkVisible() || !overRaceLink(mouseX, mouseY)) return false;
        SiegeUiSounds.confirm();
        minecraft.setScreen(new SiegeRaceAtlasScreen(this, raceId));
        return true;
    }

    /** Pie del indice: los expedientes citados, abiertos sin salir de la consulta. */
    private void renderDetailRefs(GuiGraphics g, int mouseX, int mouseY, int accent) {
        int lines = refLines();
        if (lines == 0) return;
        int x = detailX + 8;
        int textW = Math.max(40, detailW - 16);
        int top = refsTop();
        g.fill(x, top, x + textW, top + 1, SiegePaper.rule());
        g.drawString(font, label("CONSULTAR TAMBIÉN", "RELATED RECORDS"), x, top + 3, SiegePaper.tint(accent), false);
        for (int i = 0; i < lines; i++) {
            String text = "↗ " + SiegeTextFit.cut(detailRefs.get(i).title(spanish()), Math.max(12, textW - 4));
            int lineY = top + 14 + i * 10;
            boolean hot = mouseX >= x && mouseX < x + font.width(text) && mouseY >= lineY - 1 && mouseY < lineY + 9;
            g.drawString(font, text, x, lineY, SiegePaper.tint(hot ? SiegeTheme.GOLD : SiegeTheme.CYAN), false);
            if (hot) g.fill(x, lineY + 9, x + font.width(text), lineY + 10, SiegePaper.tint(SiegeTheme.GOLD));
        }
    }

    /** Referencia pulsada en el pie del indice, o -1. */
    private int referenceAt(double mouseX, double mouseY) {
        int lines = refLines();
        if (lines == 0) return -1;
        int x = detailX + 8;
        int top = refsTop();
        for (int i = 0; i < lines; i++) {
            int lineY = top + 14 + i * 10;
            if (mouseX >= x && mouseX < detailX + detailW - 8 && mouseY >= lineY - 1 && mouseY < lineY + 9) return i;
        }
        return -1;
    }

    /**
     * Ancho de la ilustración de la ficha elegida.
     *
     * El índice es también escaparate: ver la lámina mientras se recorre la lista
     * ahorra abrir artículos solo para reconocerlos. Solo aparece cuando el hueco
     * de lectura es de verdad amplio; si no, el texto recupera todo el ancho.
     */
    private int artWidth() {
        if (art == null || detailH < 120) return 0;
        int room = detailY + detailH - 6 - footBlock() - (detailY + 41);
        if (detailW < 420 || room < 110) return 0;
        int width = Math.min(196, Math.max(104, detailW * 30 / 100));
        return width * 9 / 16 + 11 <= room ? width : 0;
    }

    private void renderArt(GuiGraphics g, int x, int y, int width) {
        int height = width * 9 / 16 + 11;
        if (art.scene() >= 0) SiegePlate.scene(g, x, y, width, height, art.scene(), art.caption(spanish()), SiegeTheme.CYAN);
        else SiegePlate.picture(g, x, y, width, height, art.texture(), art.sourceW(), art.sourceH(),
                art.caption(spanish()), art.source(spanish()), SiegeTheme.CYAN);
    }

    private void renderDetail(GuiGraphics g, int mouseX, int mouseY) {
        if (selected == null) {
            g.drawString(font, fit(label("Ningún tema seleccionado.", "No topic selected."), Math.max(0, detailW - 16)),
                    detailX + 8, detailY + 8, SiegePaper.muted(), false);
            return;
        }

        int x = detailX + 8;
        int y = detailY + 7;
        int textW = Math.max(40, detailW - 16);
        int accent = modeAccent(mode);
        int top = detailY + (detailH < 70 ? 20 : 41);
        if (detailH >= 70) {
            // La referencia de la ficha lleva su folio: el mismo numero que usa el
            // membrete al abrirla, para poder citarla en voz alta.
            int folio = SiegeKnowledgeRegistry.entries().indexOf(selected) + 1;
            String reference = SiegeDocument.folio(SiegeNavigationModel.Section.KNOWLEDGE, folio,
                    SiegeKnowledgeRegistry.entries().size()) + " · " + selected.domain().label(spanish());
            SiegePaper.title(g, x, y, textW, selected.title(spanish()), reference, accent);
        } else {
            g.drawString(font, fit(selected.title(spanish()), textW), x, y, SiegePaper.ink(), false);
        }
        if (!selected.id().equals(refsFor)) {
            // Dos referencias bastan en el índice: el pie no debe competir con el
            // texto, y la ficha abierta ya ofrece sus propios enlaces.
            detailRefs = SiegeKnowledgeRegistry.relatedTo(selected, 2);
            refsFor = selected.id();
        }
        if (!selected.id().equals(artFor)) {
            art = SiegeArticleArt.forEntry(selected.id());
            artFor = selected.id();
        }
        if (!selected.id().equals(raceFor)) {
            var race = SiegeRaceAtlasData.forKnowledge(selected.id());
            raceId = race == null ? null : race.id();
            raceName = race == null ? "" : race.name();
            raceFor = selected.id();
        }
        int artW = artWidth();
        int columnW = Math.max(60, textW - (artW > 0 ? artW + 10 : 0));
        if (artW > 0) renderArt(g, detailX + detailW - 8 - artW, top, artW);
        // Entrada del artículo: el sumario en tinta suave con su marca al margen,
        // y el cuerpo debajo. Así el índice ya distingue título, entrada y texto.
        int bodyTop = top;
        if (detailH >= 100) {
            List<FormattedCharSequence> lede = font.split(Component.literal(selected.summary(spanish())),
                    Math.max(30, columnW));
            int lines = Math.min(2, lede.size());
            for (int i = 0; i < lines; i++)
                g.drawString(font, lede.get(i), x, bodyTop + i * 10, SiegePaper.muted(), false);
            // La marca va en el margen de la hoja: la entrada queda alineada con el
            // cuerpo y aun así se distingue de él.
            if (lines > 0) g.fill(x - 4, bodyTop, x - 2, bodyTop + lines * 10 - 1, SiegePaper.tint(accent));
            bodyTop += lines * 10 + 7;
        }
        if (bodyTop < detailY + detailH - 6 - footBlock())
            detailOffset = sheet.set(font, selected.body(spanish()), columnW)
                    .render(g, font, x, bodyTop, columnW, detailY + detailH - 6 - footBlock(), detailOffset, accent);
        renderRaceLink(g, mouseX, mouseY);
        renderDetailRefs(g, mouseX, mouseY, accent);
    }

    private String modeButtonLabel(Mode value, int width) {
        String full = modeLabel(value);
        int usable = Math.max(8, width - 11);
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
            case START -> label("INICIO", "START");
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

    @Override public void onClose() { SiegeUiSounds.back(); if (minecraft != null) minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }

        private boolean belongsToMode(SiegeKnowledgeData.Entry entry) {
        return belongs(mode, entry);
    }
}
