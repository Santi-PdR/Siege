package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** SIEGE 4.00 threat board: units, Executors, bosses and events in one clear view. */
public final class SiegeThreatBoardScreen extends Screen {
    private enum Mode { DOSSIERS, EXECUTORS, BOSSES, EVENTS }
    private record ThreatRef(String id, String title, String subtitle, String body,
                             int accent, IntelEntry intel, SiegeKnowledgeData.Entry knowledge) {
        /**
         * Grado del parte. Solo las fichas de Intel declaran uno; los registros de
         * conocimiento no lo traen y se rotulan como «sin grado» en lugar de
         * inventarles una amenaza.
         */
        SiegeThreatScale.Level level() { return SiegeThreatScale.of(intel); }

        /** Tinta del parte: el grado manda sobre el color del tablero. */
        int ink() { return intel != null && intel.threat() > 0 ? level().accent() : accent; }

        String gradeNote(boolean useSpanish) {
            return intel != null ? SiegeThreatScale.note(intel, useSpanish)
                    : (useSpanish ? "SIN GRADO ASIGNADO" : "NO GRADE ASSIGNED");
        }

        /**
         * Filas de la cédula del parte: concepto y dato.
         *
         * La ficha de Intel trae fuerza, origen, armamento y variantes; el registro
         * de conocimiento trae dominio, zona, fuentes y vínculos. El parte enseña
         * lo que cada uno tiene en vez de reducirlo a un párrafo.
         */
        List<String[]> rows(boolean useSpanish) {
            List<String[]> out = new ArrayList<>();
            if (intel != null) {
                IntelEntry.IntelText text = intel.text(useSpanish);
                String threat = intel.threat() > 0 ? level().marks() + "  " + level().label(useSpanish)
                        : (useSpanish ? "SIN DATOS" : "NO DATA");
                String force = "HP " + IntelPresentation.hpLabel(intel.hp(), useSpanish)
                        + ("N/D".equals(intel.defense()) ? "" : "  ·  DEF " + intel.defense());
                out.add(new String[]{useSpanish ? "AMENAZA" : "THREAT", threat});
                out.add(new String[]{useSpanish ? "FUERZA" : "STRENGTH", force});
                out.add(new String[]{useSpanish ? "ORIGEN" : "ORIGIN", text.origin()});
                out.add(new String[]{useSpanish ? "ESTADO" : "STATUS", text.status()});
                out.add(new String[]{useSpanish ? "ARMAMENTO" : "ARMAMENT", text.armament()});
                out.add(new String[]{useSpanish ? "VARIANTES" : "VARIANTS", text.variants()});
                out.add(new String[]{useSpanish ? "COBERTURA" : "COVERAGE",
                        IntelPresentation.coverageGrade(intel, text) + " · "
                                + IntelPresentation.completeness(intel, text) + "%"});
                return out;
            }
            if (knowledge != null) {
                out.add(new String[]{useSpanish ? "DOMINIO" : "DOMAIN", knowledge.domain().label(useSpanish)});
                out.add(new String[]{useSpanish ? "ZONA" : "ZONE", knowledge.zone() == SiegeKnowledgeData.Zone.HISTORY
                        ? (useSpanish ? "histórico" : "historical") : (useSpanish ? "servidor" : "server")});
                out.add(new String[]{useSpanish ? "PRIORIDAD" : "PRIORITY", knowledge.critical()
                        ? (useSpanish ? "crítica" : "critical") : (useSpanish ? "estándar" : "standard")});
                out.add(new String[]{useSpanish ? "FUENTES" : "SOURCES", Integer.toString(knowledge.sources().size())});
                out.add(new String[]{useSpanish ? "VÍNCULOS" : "LINKS", Integer.toString(knowledge.related().size())});
                return out;
            }
            return out;
        }

        /** Texto del parte: descripción y advertencia con sus epígrafes. */
        String narrative(boolean useSpanish) {
            if (intel != null) {
                IntelEntry.IntelText text = intel.text(useSpanish);
                return (useSpanish ? "PERFIL OPERATIVO\n" : "OPERATIONAL PROFILE\n") + text.description()
                        + "\n\n" + (useSpanish ? "ADVERTENCIA TÁCTICA\n" : "TACTICAL ADVISORY\n") + text.advisory();
            }
            if (knowledge != null) {
                return (useSpanish ? "RESUMEN\n" : "SUMMARY\n") + knowledge.summary(useSpanish)
                        + "\n\n" + (useSpanish ? "REGISTRO\n" : "RECORD\n") + knowledge.body(useSpanish);
            }
            return body;
        }
    }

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
    // Tira de negativos: qué expediente ocupa cada copia y dónde cayó.
    private final int[] stripIndex = new int[3];
    private final int[] stripTop = new int[3];
    private final int[] stripHeight = new int[3];
    private int stripCount, stripX, stripW;
    private boolean compact;
    private final SiegeSheet sheet = new SiegeSheet();

    public SiegeThreatBoardScreen(Screen parent) {
        super(Component.literal("SIEGE // THREAT BOARD"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        rows.clear();
        compact = width < 690 || height < 390;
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
                "Regresa a la pantalla anterior; el tablero es solo de consulta.",
                "Return to the previous screen; this board is read-only."))));

        int tabX = panelX + 10, tabY = panelY + 22, gap = 4;
        Mode[] values = Mode.values();
        int[] names = new int[values.length];
        for (int i = 0; i < names.length; i++) names[i] = font.width(modeLabel(values[i]));
        int[] tabWidths = SiegeUiLayout.tabWidths(names, panelW - 20, gap);
        int x = tabX;
        for (int i = 0; i < values.length; i++) {
            Mode next = values[i];
            int w = tabWidths[i];
            SiegeButton button = new SiegeButton(x, tabY, w, 19,
                    Component.literal(tabLabel(next, w)), b -> switchMode(next), modeAccent(next))
                    .setCompactCenter(true).setSelected(next == mode);
            button.setTooltip(Tooltip.create(Component.literal(modeDescription(next))));
            addRenderableWidget(button);
            x += w + gap;
        }

        search = new SiegeField(font, panelX + 10, tabY + 25, panelW - 50, 20,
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

        int bodyTop = tabY + 53;
        int compactRows = SiegeUiLayout.compactListRows(bodyTop, panelY + panelH - 10, 22, 7, 52, 3);
        if (stacked) {
            listX = panelX + 10; listY = bodyTop; listW = panelW - 20;
            detailX = listX; detailY = bodyTop + compactRows * 22 + 7; detailW = listW;
            detailH = Math.max(1, panelY + panelH - detailY - 10);
        } else {
            listX = panelX + 10; listY = bodyTop;
            listW = Math.max(150, Math.min(380, panelW * 42 / 100));
            detailX = listX + listW + 10; detailY = bodyTop;
            detailW = panelX + panelW - 10 - detailX;
            detailH = Math.max(1, panelY + panelH - detailY - 10);
        }

        int rowCount = stacked ? compactRows : Math.max(1, (panelY + panelH - 10 - bodyTop) / 22);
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
                        intel.code() + " · " + IntelPresentation.categoryName(intel.category(), spanish())
                                + " · HP " + IntelPresentation.hpLabel(intel.hp(), spanish()),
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
            button.setMessage(Component.literal(SiegeTextFit.records(ref.title() + " · " + ref.subtitle(), Math.max(20, listW - 44))));
            button.setTooltip(Tooltip.create(Component.literal(ref.title() + "\n" + ref.subtitle()
                    + "\n" + (ref.intel() != null && ref.intel().threat() > 0
                    ? ref.gradeNote(spanish()) + "  " + ref.level().marks() : ref.gradeNote(spanish()))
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
            SiegeButton.releaseSpent(this);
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
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // La tira también se recorre con el mouse: elegir un vecino no obliga a
        // volver a la lista de la izquierda.
        if (button == 0 && stripCount > 0 && mouseX >= stripX && mouseX < stripX + stripW) {
            for (int i = 0; i < stripCount; i++) {
                if (mouseY < stripTop[i] || mouseY >= stripTop[i] + stripHeight[i]) continue;
                int target = stripIndex[i];
                if (target < 0 || target >= visible.size() || visible.get(target) == selected) return true;
                selected = visible.get(target);
                detailOffset = 0;
                SiegeUiSounds.selection();
                refreshRows();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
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
        SiegeMusic.ensurePlaying(); SiegeScreenChrome.renderDesk(g, width, height, this);
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, modeAccent(mode));
        SiegeScreenChrome.renderLetterhead(g, this, width, compact ? 78 : 104, width - 10,
                label("TABLERO DE AMENAZAS", "THREAT BOARD"),
                visible.size() + "/" + totalEntries + " " + label("REGISTROS", "RECORDS"), modeAccent(mode));
        g.drawString(font, fit(modeDescription(mode), panelW - 24), panelX + 12, panelY + 8, SiegeTheme.MUTED, false);
        SiegeTheme.panel(g, listX - 3, listY - 3, listW + 6, rows.size() * 22 + 6, SiegeTheme.RED);
        SiegeDocument.sheet(g, detailX - 3, detailY - 3, detailW + 6, detailH + 6,
                SiegeNavigationModel.Section.THREATS, selected != null ? selected.ink() : modeAccent(mode));
        if (visible.isEmpty()) g.drawString(font, fit(label("Sin coincidencias en este tablero.", "No matches on this board."), Math.max(0, listW - 14)),
                listX + 7, listY + 7, SiegeTheme.MUTED, false);
        SiegeScreenChrome.renderScroll(g, listX + listW + 1, listY, rows.size() * 22 - 3,
                listOffset, rows.size(), visible.size(), SiegeTheme.RED);
        renderDetail(g);
        if (search != null) SiegeTheme.frame(g, search.getX() - 1, search.getY() - 1,
                search.getWidth() + 2, search.getHeight() + 2, search.isFocused() ? SiegeTheme.FOCUS : modeAccent(mode));
        super.render(g, mouseX, mouseY, partialTick);
        SiegeUiSounds.updateHover(children()); SiegeScreenChrome.renderOverlay(this, g);

    }

    /** Con alto suficiente, el parte abre con su franja de identificacion. */
    private boolean detailBanner() { return detailH >= 112 && detailW >= 130; }

    private void renderDetail(GuiGraphics g) {
        if (selected == null) { g.drawString(font, fit(label("Elegir una amenaza.", "Select a threat."), Math.max(0, detailW - 16)),
                detailX + 8, detailY + 8, SiegePaper.muted(), false); return; }
        int x = detailX + 8, y = detailY + 7, textW = Math.max(40, detailW - 16);
        if (detailBanner()) {
            // El parte lleva numero de registro y prioridad, como cualquier parte
            // de novedades: dice que es y cuanto pesa antes de nombrar la amenaza.
            SiegeDocument.banner(g, x, y, textW,
                    SiegeDocument.of(SiegeNavigationModel.Section.THREATS).kind(),
                    SiegeDocument.folio(SiegeNavigationModel.Section.THREATS,
                            visible.indexOf(selected) + 1, visible.size()),
                    selected.gradeNote(spanish()), selected.ink());
        }
        int titleY = detailBanner() ? y + 13 : y;
        if (detailH >= 80) SiegePaper.title(g, x, titleY, textW, selected.title(), gradedSubtitle(), selected.ink());
        else g.drawString(font, fit(selected.title(), textW), x, titleY, SiegePaper.ink(), false);
        int plateW = 0;
        int plateBottom = detailTextTop();
        stripCount = 0;
        if (selected.intel() != null && detailW >= 500 && detailH >= 300) {
            // Con hoja alta, la copia suelta pasa a tira de negativos: el expediente
            // en consulta y sus vecinos, para comparar sin salir del parte.
            plateW = Math.min(176, detailW / 4);
            plateBottom = renderStrip(g, x + textW - plateW, detailTextTop(), plateW);
        } else if (selected.intel() != null && detailW >= 430 && detailH >= 210) {
            plateW = Math.min(198, detailW / 3);
            int plateH = plateW * 9 / 16;
            mountPlate(g, selected.intel(), x + textW - plateW, detailTextTop() - 2, plateW, plateH);
            plateBottom = detailTextTop() - 2 + plateH + 6;
        }
        // Con la tira al margen, el texto no baja debajo de las copias: se compone
        // en la columna que queda libre y la hoja se lee al lado de los negativos.
        int textColumn = plateW > 0 ? textW - plateW - 12 : textW;
        int bodyTop = renderRecord(g, x, detailTextTop(), textColumn);
        if (plateW == 0) bodyTop = Math.max(bodyTop, plateBottom);
        detailOffset = sheet.set(font, selected.narrative(spanish()), textColumn).render(g, font, x, bodyTop, textColumn,
                detailTextBottom(), detailOffset, selected.ink());
    }

    /**
     * Tira de negativos del tablero.
     *
     * Tres copias seguidas —el expediente en consulta y sus vecinos con material
     * gráfico— montadas como negativos sobre la mesa. El parte gana la comparación
     * que antes exigía volver a la lista, y los vecinos se eligen desde la propia
     * tira. Sin copia no hay negativo: los registros de solo texto no rellenan.
     */
    private int renderStrip(GuiGraphics g, int x, int y, int width) {
        int index = visible.indexOf(selected);
        if (index < 0) return y;
        int plateH = Math.min(88, Math.max(54, width * 9 / 16 + 11));
        int first = Math.max(0, index - 1);
        int cursor = y;
        int shown = 0;
        for (int i = first; i < visible.size() && shown < 3; i++) {
            ThreatRef ref = visible.get(i);
            if (ref.intel() == null) continue;
            // Sin copia recuperada no hay negativo que enseñar: la placa vacía del
            // archivo se queda en su expediente y no ocupa la tira.
            net.minecraft.resources.ResourceLocation copy = SiegePortraits.resolve(ref.intel().image());
            if (SiegePortraits.isPlaceholder(copy)) continue;
            int row = shown;
            stripIndex[row] = i;
            stripTop[row] = cursor;
            stripHeight[row] = plateH;
            if (i == index) {
                g.drawString(font, SiegeTextFit.cutPlain(label("EN CONSULTA", "IN REVIEW"), width), x, cursor - 10, selected.ink(), false);
            }
            SiegePlate.portrait(g, x, cursor, width, plateH, copy, ref.title(),
                    i == index ? selected.ink() : SiegeTheme.MUTED);
            if (i == index) {
                g.fill(x - 2, cursor - 1, x, cursor + plateH + 1, selected.ink());
                g.fill(x + width, cursor - 1, x + width + 2, cursor + plateH + 1, selected.ink());
            }
            shown++;
            cursor += plateH + 11;
        }
        stripCount = shown;
        stripX = x;
        stripW = width;
        return shown == 0 ? y : cursor - 11;
    }

    /**
     * Placa visual del parte.
     *
     * Las fichas de Intel traen su registro gráfico; el tablero lo enseñaba solo
     * como texto. Montada en la esquina del parte, la imagen entra en la consulta
     * como una prueba más del expediente, con su pie y su marco.
     */
    private void mountPlate(GuiGraphics g, IntelEntry entry, int x, int y, int w, int h) {
        if (w < 40 || h < 24) return;
        g.fill(x + 3, y + 3, x + w + 3, y + h + 3, 0x55000000);
        g.fill(x, y, x + w, y + h, 0xFFF8F2E8);
        g.blit(SiegePortraits.resolve(entry.image()), x + 3, y + 3, w - 6, h - 6, 0, 0, 640, 360, 640, 360);
        SiegeTheme.frame(g, x + 2, y + 2, w - 4, h - 4, 0x66544F48);
        g.fill(x + 3, y + h - 14, x + w - 3, y + h - 3, 0xC2100D0A);
        String caption = SiegeTextFit.cutPlain(label("REGISTRO VISUAL", "VISUAL RECORD") + " · " + entry.code(),
                Math.max(12, w - 14));
        g.drawString(font, caption, x + 6, y + h - 11, 0xFFE7DBC6, false);
    }

    /**
     * Cédula del parte: concepto a la izquierda, dato a la derecha.
     *
     * El tablero enseñaba solo el párrafo descriptivo, así que la mitad de la hoja
     * quedaba vacía y el peso de la amenaza vivía en una franja diminuta. Ahora el
     * parte abre con sus datos —grado, fuerza, origen, armamento— y las filas que
     * no caben se retiran sin dejar hueco: la hoja se llena de información real.
     */
    private int renderRecord(GuiGraphics g, int x, int y, int width) {
        if (selected == null) return y;
        List<String[]> rows = selected.rows(spanish());
        int limit = detailTextBottom() - 46;
        int concept = 64;
        int cursor = y;
        for (String[] row : rows) {
            List<net.minecraft.util.FormattedCharSequence> value =
                    font.split(Component.literal(row[1]), Math.max(24, width - concept - 4));
            int height = value.size() * 10 + 2;
            if (cursor + height > limit) break;
            g.drawString(font, SiegeTextFit.cutPlain(row[0], concept - 4), x, cursor, SiegePaper.muted(), false);
            for (int i = 0; i < value.size(); i++)
                g.drawString(font, value.get(i), x + concept, cursor + i * 10, SiegePaper.ink(), false);
            cursor += height;
        }
        if (cursor == y) return y;
        g.fill(x, cursor, x + width, cursor + 1, 0x66413B32);
        return cursor + 5;
    }

    /**
     * El subtítulo del parte termina en las marcas de grado cuando la ficha las
     * declara: el peso de la amenaza se lee en la misma línea que su procedencia.
     */
    private String gradedSubtitle() {
        if (selected == null) return "";
        if (selected.intel() != null && selected.intel().threat() > 0)
            return selected.subtitle() + " · " + selected.level().marks();
        return selected.subtitle();
    }

    private int detailTextTop() {
        return detailY + (detailBanner() ? 54 : detailH < 80 ? 20 : 41);
    }
    private int detailTextBottom() { return detailY + detailH - (openButton != null && openButton.visible ? 28 : 6); }

    private String tabLabel(Mode value, int width) {
        String full = modeLabel(value);
        if (font.width(full) <= Math.max(8, width - 12)) return full;
        return switch (value) {
            case DOSSIERS -> label("UNID.", "UNITS");
            case EXECUTORS -> label("EJEC.", "EXEC.");
            case BOSSES -> label("JEFES", "BOSS");
            case EVENTS -> label("EVENT.", "EVENTS");
        };
    }
    private String modeLabel(Mode value) { return switch (value) {
        case DOSSIERS -> label("UNIDADES", "UNITS"); case EXECUTORS -> label("EJECUTORES", "EXECUTORS");
        case BOSSES -> label("JEFES", "BOSSES"); case EVENTS -> label("EVENTOS", "EVENTS"); }; }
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
    @Override public void onClose() { SiegeUiSounds.back(); minecraft.setScreen(parent); }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
