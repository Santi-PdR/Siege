package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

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
    /** Fila del índice: alto y paso. Dos renglones y un escudo necesitan más aire. */
    private static final int ROW_H = 26, ROW_STEP = 28;
    private SiegeButton variantsButton;
    /** Entrada de la lámina: el escudo se dibuja al cambiar de raza, no de golpe. */
    private String drawnRaceId = "";
    private long selectionAt;
    /** Cuántas razas del catálogo hay en cada peldaño: la tira es una leyenda real. */
    private final java.util.Map<SiegeRaceAtlasData.Rarity, Integer> rarityCounts =
            new java.util.EnumMap<>(SiegeRaceAtlasData.Rarity.class);
    private boolean compact;
    private final SiegeSheet sheet = new SiegeSheet();
    /** Puertas a las otras consultas cuando la búsqueda no encuentra razas. */
    private final SiegeQueryDoors.Panel doors = new SiegeQueryDoors.Panel();

    /** Raza que debe quedar abierta al entrar desde otra sección. */
    private final String initialRace;

    public SiegeRaceAtlasScreen(Screen parent) {
        this(parent, null);
    }

    /** Entra con una raza ya abierta: la consulta escrita enlaza a su lámina. */
    public SiegeRaceAtlasScreen(Screen parent, String raceId) {
        super(Component.literal("SIEGE // RACE ATLAS"));
        this.parent = parent;
        this.initialRace = raceId;
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        rows.clear();
        compact = width < 660 || height < 390;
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
                "Vuelve al registro anterior.", "Return to the previous record."))));
        int progressionW = compact ? 88 : 126;
        SiegeButton progression = addRenderableWidget(new SiegeButton(Math.max(8, width - progressionW - 8), 7,
                progressionW, 19, Component.literal(label("PROGRESIÓN", "PROGRESSION")),
                b -> minecraft.setScreen(new SiegeProgressionMapScreen(this)), SiegeTheme.GOLD)
                .withIcon("overview").setCompactCenter(true));
        progression.setTooltip(Tooltip.create(Component.literal(label(
                "Compara etapas de desarrollo y requisitos conocidos.",
                "Compare development stages and known requirements."))));

        rarityCounts.clear();
        for (SiegeRaceAtlasData.Race race : SiegeRaceAtlasData.all())
            rarityCounts.merge(race.rarity(), 1, Integer::sum);
        rarityY = panelY + 9;
        rarityRows = rarityRows(panelW - 24);
        searchY = rarityY + rarityRows * 11 + 4;
        search = new SiegeField(font, panelX + 10, searchY, panelW - 50, 20,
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
        // El texto que llega de otra consulta entra ya escrito.
        String carried = SiegeQueryDoors.take(SiegeQueryDoors.Section.RACES);
        if (!carried.isBlank()) {
            query = carried;
            search.setValue(carried);
        }
        search.setResponder(v -> {
            query = v;
            offset = 0; detailOffset = 0;
            if (clearSearchButton != null) clearSearchButton.visible = clearSearchButton.active = !v.isBlank();
            refresh();
        });
        addRenderableWidget(search);

        int bodyTop = searchY + 28;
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
            // Con escudo y segundo renglón la columna pide algo más de ancho; en
            // ventanas angostas vuelve a su tercio para no comerse la lámina.
            listW = Math.max(150, Math.min(392, panelW * (panelW >= 560 ? 42 : 37) / 100));
            detailX = listX + listW + 10;
            detailY = bodyTop;
            detailW = panelX + panelW - 10 - detailX;
            detailH = Math.max(1, panelY + panelH - detailY - 10);
        }

        // La lámina de una raza con rutas propias ofrece el esquema de ramas en el
        // pie: el atlas y la enciclopedia abren el mismo documento.
        variantsButton = addRenderableWidget(new SiegeButton(detailX + 9, detailY + detailH - 24,
                Math.max(70, Math.min(150, (detailW - 18) / 2 - 6)), 18,
                Component.literal(label("VER RUTAS", "VIEW PATHS")), b -> openVariants(), SiegeTheme.GOLD)
                .setCompactCenter(true));
        variantsButton.setTooltip(Tooltip.create(Component.literal(label(
                "Abre el esquema de variantes y evoluciones de esta raza.",
                "Open this race's variants and evolutions diagram."))));
        variantsButton.visible = false;
        variantsButton.active = false;

        int count = stacked ? compactRows : Math.max(1, (panelY + panelH - 10 - bodyTop) / ROW_STEP);
        for (int i = 0; i < count; i++) {
            int slot = i;
            SiegeButton row = new SiegeButton(listX, listY + i * ROW_STEP, listW, ROW_H, Component.empty(),
                    b -> choose(slot), SiegeTheme.CYAN);
            // El escudo se dibuja con la raza que ocupa el renglón en ese momento:
            // la fila es un control reciclado, no una raza fija.
            row.withEmblem((gfx, ex, ey, side, accent, hot) ->
                    drawRowSeal(gfx, ex, ey, side, accent, hot, slot));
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
            int item = font.width(rarityItem(rarity)) + font.width(" > ");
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
        if (initialRace != null && selected == null) {
            for (SiegeRaceAtlasData.Race race : visible) {
                if (race.id().equalsIgnoreCase(initialRace)) {
                    selected = race;
                    detailOffset = 0;
                    offset = Math.max(0, Math.min(Math.max(0, visible.size() - rows.size()),
                            visible.indexOf(race) - rows.size() / 2));
                    break;
                }
            }
        }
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
            // La fila dice la raza y, debajo, su clase y su ruta: el nombre no
            // arrastra la rareza entre puntos y cada renglón se lee entero.
            button.setMessage(Component.literal(fit(race.name(), Math.max(20, listW - 30))));
            button.withSubLabel(fit(race.rarity().scaleLabel(spanish()) + " · "
                    + race.progression().label(spanish()), Math.max(20, listW - 34)));
            button.setTooltip(Tooltip.create(Component.literal(race.name() + " · "
                    + race.rarity().scaleLabel(spanish()) + " · " + race.progression().label(spanish())
                    + "\n\n" + race.summary(spanish()))));
            button.setSelected(selected != null && selected.id().equals(race.id()));
            // Cada raza lleva el acento de su rareza: el indice deja de ser una
            // columna uniforme y la clase de la raza se lee antes que su nombre.
            button.setAccent(race.rarity() == SiegeRaceAtlasData.Rarity.UNKNOWN
                    ? SiegeTheme.CYAN : race.rarity().accent());
            // La marca dice si la busqueda pego en el nombre, en el resumen o en
            // las etiquetas de la raza: son tres formas distintas de encontrarla.
            button.withBadge(matchBadge(race));
        }
        if (variantsButton != null) {
            boolean routes = selected != null && detailH >= 90 && detailW >= 220
                    && SiegeRaceVariantsScreen.hasPaths(selected.id());
            variantsButton.visible = routes;
            variantsButton.active = routes;
            if (routes) {
                int paths = SiegeRaceVariantsScreen.pathsOf(selected.id()).size();
                variantsButton.setMessage(Component.literal(label("RUTAS · " + paths, "PATHS · " + paths)));
            }
        }
    }

    /** Rótulo de un peldaño: la rareza y cuántas razas del catálogo la tienen. */
    private String rarityItem(SiegeRaceAtlasData.Rarity rarity) {
        int count = countOf(rarity);
        // El puesto delante, igual que en la ficha («5 · ÉPICO»): así el número que
        // se lee al abrir una raza se puede buscar en la escalera.
        String base = rarity.tier() > 0 ? rarity.tier() + " · " + rarity.label(spanish())
                : rarity.label(spanish());
        return count > 0 ? base + " " + count : base;
    }

    private int countOf(SiegeRaceAtlasData.Rarity rarity) {
        return rarityCounts.getOrDefault(rarity, 0);
    }

    /** Escudo de la fila: la raza que ocupa ese renglón ahora mismo. */
    private void drawRowSeal(GuiGraphics g, int x, int y, int side, int accent, boolean hot, int slot) {
        int index = offset + slot;
        SiegeRaceAtlasData.Race race = index >= 0 && index < visible.size() ? visible.get(index) : null;
        SiegeRaceSeal.draw(g, x, y, side, race, accent, hot);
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
        if (mouseX >= listX && mouseX < listX + listW && mouseY >= listY && mouseY < listY + rows.size() * ROW_STEP) {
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
        if (button == 0 && SiegeQueryDoors.openFrom(this, doors, mouseX, mouseY, query)) return true;
        if (selected != null && button == 0 && mouseX >= detailX && mouseX <= detailX + detailW
                && mouseY >= detailY && mouseY <= detailY + detailH) {
            // Mismas medidas que el dibujo del sello, ya descontado el botón de rutas.
            int buttonY = stampY();
            int right = detailX + 9 + Math.max(40, detailW - 18);
            int stamp = Math.max(60, stampWidth(Math.max(40, detailW - 18)) - routesReserve());
            if (mouseY >= buttonY && mouseY < buttonY + (detailH < 90 ? 14 : 18)
                    && mouseX >= right - stamp && mouseX < right
                    && !selected.knowledgeId().isBlank()) {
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
        SiegeScreenChrome.renderDesk(g, width, height, this);
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, SiegeTheme.GOLD);
        SiegeScreenChrome.renderLetterhead(g, this, width, compact ? 78 : 104, width - (compact ? 88 : 126) - 18,
                label("ATLAS DE RAZAS", "RACE ATLAS"),
                visible.size() + "/" + totalRaces + " " + label("REGISTROS", "RECORDS"), SiegeTheme.GOLD);
        renderRarityStrip(g);

        SiegeTheme.panel(g, listX - 3, listY - 3, listW + 6, rows.size() * ROW_STEP + 6, SiegeTheme.CYAN);
        SiegeDocument.sheet(g, detailX - 3, detailY - 3, detailW + 6, detailH + 6,
                SiegeNavigationModel.Section.RACES,
                selected == null ? SiegeTheme.CYAN : selected.rarity().accent());
        if (visible.isEmpty()) {
            g.drawString(font, SiegeTextFit.cut(label("Ninguna raza con ese texto.", "No race with that text."),
                            Math.max(20, listW - 14)),
                    listX + 7, listY + 5, SiegeTheme.MUTED, false);
            doors.render(g, font, listX + 7, listY + 20, listW - 14, query,
                    SiegeQueryDoors.Section.RACES, false, mouseX, mouseY);
        }
        SiegeScreenChrome.renderScroll(g, listX + listW + 1, listY, rows.size() * ROW_STEP - 3,
                offset, rows.size(), visible.size(), SiegeTheme.CYAN);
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
            String text = rarityItem(rarity);
            int itemWidth = font.width(text) + (i + 1 < order.size() ? font.width(" > ") : 0);
            if (cursor + itemWidth > right && usedRows < rarityRows) {
                usedRows++;
                y += 11;
                cursor = left;
            }
            // Un peldaño con material se lee en su color; uno vacío queda en gris,
            // para que la leyenda diga dónde hay razas y dónde no.
            int tone = countOf(rarity) > 0 ? rarity.accent() : SiegeTheme.MUTED;
            if (cursor + itemWidth > right) {
                String fitted = fit(text, Math.max(8, right - cursor));
                g.drawString(font, fitted, cursor, y, tone, false);
                continue;
            }
            g.drawString(font, text, cursor, y, tone, false);
            cursor += font.width(text);
            if (i + 1 < order.size()) {
                g.drawString(font, " > ", cursor, y, SiegeTheme.MUTED, false);
                cursor += font.width(" > ");
            }
        }
    }

    private void renderDetail(GuiGraphics g, int mouseX, int mouseY) {
        if (selected == null) {
            // Sin raza elegida la lámina muestra la única imagen real de razas que
            // tiene el archivo —la captura del manual—, no un hueco vacío.
            int textY = detailY + 8;
            int plateRoom = detailH - 8 - 30;
            if (manualPlate() && detailW >= 240 && plateRoom >= 60) {
                // La copia nunca empuja el texto fuera de la hoja: manda el alto.
                int w = Math.max(110, Math.min(Math.min(320, detailW - 20), (plateRoom - 11) * 16 / 9));
                int h = Math.min(plateRoom, Math.max(60, w * 9 / 16 + 11));
                SiegePlate.picture(g, detailX + 9, detailY + 8, w, h, MANUAL_PLATE, 1360, 768,
                        label("Selección de raza", "Race selection"), label("MANUAL", "MANUAL"),
                        SiegeTheme.CYAN);
                textY = detailY + 8 + h + 7;
            }
            g.drawString(font, fit(label("Ninguna raza seleccionada en el índice.",
                            "No race selected in the index."), Math.max(20, detailW - 18)),
                    detailX + 9, textY, SiegePaper.muted(), false);
            g.drawString(font, fit(label("Recorre el índice con ↑ ↓ o la rueda para abrir una lámina.",
                            "Walk the index with ↑ ↓ or the wheel to open a sheet."), Math.max(20, detailW - 18)),
                    detailX + 9, textY + 11, SiegePaper.muted(), false);
            return;
        }
        int x = detailX + 9;
        int w = Math.max(40, detailW - 18);
        int accent = selected.rarity().accent();
        if (detailH >= 90) {
            // La lamina abre con su franja: clase de pieza, numero en el atlas y
            // rareza. La raza deja de ser una ficha suelta y pasa a ser la 03 de 58.
            int shift = detailH >= 112 ? 13 : 0;
            if (shift > 0) SiegeDocument.banner(g, x, detailY + 7, w,
                    SiegeDocument.of(SiegeNavigationModel.Section.RACES).kind(),
                    SiegeDocument.folio(SiegeNavigationModel.Section.RACES, visible.indexOf(selected) + 1, visible.size()),
                    label("RAREZA: ", "RARITY: ") + selected.rarity().label(spanish()), accent);
            // El escudo de la raza abre la lámina, como la heráldica de un registro:
            // la misma marca que la fila del índice, ahora con sitio para leerla.
            int seal = headerSeal();
            // La lámina entra: la raza cambia y su escudo completa la banda en un
            // instante, para que la consulta se sienta como pasar una ficha nueva.
            String id = selected.id();
            if (!id.equals(drawnRaceId)) {
                drawnRaceId = id;
                selectionAt = System.currentTimeMillis();
            }
            float enter = SiegeConfig.reducedMotion || !SiegeConfig.menuEffects ? 1F
                    : Math.min(1F, (System.currentTimeMillis() - selectionAt) / 170F);
            if (seal > 0) SiegeRaceSeal.draw(g, x - Math.round((1F - enter) * 3F), headerTop(),
                    seal, selected, accent, false, enter);
            int textX = x + (seal > 0 ? seal + 10 : 0);
            int textW = Math.max(40, w - (seal > 0 ? seal + 10 : 0));
            SiegePaper.title(g, textX, headerTop(), textW, selected.name(),
                    label("RAREZA: ", "RARITY: ") + selected.rarity().label(spanish()) + " · "
                            + label("PROGRESIÓN: ", "PROGRESSION: ") + selected.progression().label(spanish()), accent);
            if (selected.mayHaveChanged()) {
                g.drawString(font, fit(label("ALGUNOS PASOS PUEDEN HABER CAMBIADO", "SOME STEPS MAY HAVE CHANGED"), textW),
                        textX, headerTop() + 33, SiegePaper.tint(SiegeTheme.ORANGE), false);
            }
        } else {
            g.drawString(font, fit(selected.name(), Math.max(20, w - (hasRecord() ? stampWidth(w) + 6 : 0))),
                    x, detailY + 8, SiegePaper.ink(), false);
        }
        renderSpeciesBand(g, x, detailTextTop() - speciesBand() - 2, w, accent);
        detailOffset = sheet.set(font, detailText(), w)
                .render(g, font, x, detailTextTop(), w, detailTextBottom(), detailOffset, accent);

        if (hasRecord()) {
            int buttonY = stampY();
            int stampW = Math.max(60, stampWidth(w) - routesReserve());
            int stampX = x + w - stampW;
            int stampH = detailH < 90 ? 14 : 18;
            boolean hot = mouseX >= stampX && mouseX < stampX + stampW && mouseY >= buttonY && mouseY < buttonY + stampH;
            SiegePaper.stamp(g, stampX, buttonY, stampW, stampH, detailH < 90 ? label("ABRIR · ENTER", "OPEN · ENTER")
                    : label("ABRIR EXPEDIENTE · ENTER", "OPEN RECORD · ENTER"), accent, hot);
        }
    }

    /**
     * Cuadro de la especie: tres celdas dibujadas, no una lista de datos.
     *
     * A la izquierda la escalera de rarezas con la raza marcada; en el centro el
     * glifo de su forma de progresar (versiones, transformaciones, bloques de
     * Assembling, Trials, ruta propia o desconocida); a la derecha, si cabe, los
     * rasgos que el catálogo declara. Todo sale de los datos de la raza.
     */
    private void renderSpeciesBand(GuiGraphics g, int x, int y, int w, int accent) {
        if (speciesBand() <= 0) return;
        int rule = SiegePaper.rule();
        g.fill(x, y, x + w, y + 1, rule);
        int ladderW = Math.min(112, Math.max(64, w * 30 / 100));
        int glyphW = Math.min(104, Math.max(60, w * 26 / 100));
        int traitsX = x + ladderW + glyphW + 14;
        int place = SiegeRaceAtlasData.rarityOrder().indexOf(selected.rarity());
        g.drawString(font, label("ESCALA", "SCALE") + " " + (place >= 0 ? (place + 1) + "/"
                + SiegeRaceAtlasData.rarityOrder().size() : "—"), x, y + 4, SiegePaper.muted(), false);
        drawRarityLadder(g, x, y + 16, ladderW, accent);
        int gx = x + ladderW + 8;
        g.fill(gx - 4, y + 4, gx - 3, y + 31, rule);
        g.drawString(font, label("PROGRESIÓN", "PROGRESSION"), gx, y + 4, SiegePaper.muted(), false);
        drawProgressionGlyph(g, gx, y + 17, glyphW - 8, accent);
        if (traitsX + 60 > x + w) return;
        g.fill(traitsX - 4, y + 4, traitsX - 3, y + 31, rule);
        g.drawString(font, label("RASGOS", "TRAITS"), traitsX, y + 4, SiegePaper.muted(), false);
        String traits = selected.tags().isEmpty()
                ? label("SIN RASGOS DECLARADOS", "NO TRAITS DECLARED") : String.join(" · ", selected.tags());
        g.drawString(font, fit(traits, x + w - traitsX), traitsX, y + 17, SiegePaper.ink(), false);
    }

    /** Escalera de la rareza: diez peldaños y la raza en el suyo. */
    private void drawRarityLadder(GuiGraphics g, int x, int y, int w, int accent) {
        List<SiegeRaceAtlasData.Rarity> order = SiegeRaceAtlasData.rarityOrder();
        int current = order.indexOf(selected.rarity());
        int step = Math.max(3, Math.min(8, (w - order.size()) / Math.max(1, order.size())));
        int base = y + 13;
        for (int i = 0; i < order.size(); i++) {
            int height = 3 + i * 11 / Math.max(1, order.size() - 1);
            int sx = x + i * (step + 1);
            int ink = i == current ? accent
                    : current > 0 && i < current ? (SiegePaper.tint(accent) & 0x00FFFFFF) | 0x77000000
                    : SiegePaper.muted() & 0x00FFFFFF | 0x66000000;
            g.fill(sx, base - height, sx + step, base, ink);
        }
        if (current < 0) {
            int sx = x + order.size() * (step + 1) + 1;
            g.drawString(font, "?", sx, base - 9, SiegePaper.muted(), false);
        }
    }

    /** Glifo de la forma de progresar de la raza, distinto por tipo de ruta. */
    private void drawProgressionGlyph(GuiGraphics g, int x, int y, int w, int accent) {
        int base = y + 12;
        int edge = SiegePaper.rule();
        switch (selected.progression()) {
            case VERSIONED -> {
                int box = Math.max(7, Math.min(11, (w - 12) / 4));
                for (int i = 0; i < 4; i++) {
                    int bx = x + i * (box + 4);
                    g.fill(bx, base - box, bx + box, base, i == 0 ? accent : edge);
                    if (i < 3) g.fill(bx + box + 1, base - box / 2, bx + box + 3, base - box / 2 + 1, edge);
                }
            }
            case TRANSFORMATIONS -> {
                for (int i = 0; i < 3; i++) {
                    int h = 6 + i * 4;
                    int bx = x + i * 12;
                    for (int row = 0; row < h; row++) {
                        int half = row * 4 / Math.max(1, h);
                        g.fill(bx + 4 - half, base - h + row, bx + 4 + half + 1, base - h + row + 1,
                                i == 2 ? accent : edge);
                    }
                }
            }
            case ASSEMBLING -> {
                for (int i = 0; i < 3; i++)
                    g.fill(x + i * 13, base - 4 - i * 4, x + i * 13 + 10, base - i * 4, i == 2 ? accent : edge);
            }
            case STEPS_TRIALS -> {
                g.fill(x, base - 10, x + 8, base - 9, edge);
                g.fill(x, base - 10, x + 1, base, edge);
                g.fill(x + 7, base - 10, x + 8, base, edge);
                g.fill(x + 14, base - 2, x + 22, base - 1, accent);
                g.fill(x + 17, base - 9, x + 19, base - 2, accent);
            }
            case SPECIAL -> {
                for (int row = 0; row < 6; row++)
                    g.fill(x + 6 - row, base - 12 + row, x + 7 + row, base - 12 + row + 1, accent);
                for (int row = 0; row < 6; row++)
                    g.fill(x + 6 - (5 - row), base - 1 - row, x + 7 + (5 - row), base - row, accent);
            }
            case UNKNOWN -> {
                for (int i = 0; i < 4; i++) g.fill(x + i * 8, base - 6, x + i * 8 + 4, base - 5, edge);
                g.drawString(font, "?", x + 36, base - 10, SiegePaper.muted(), false);
            }
        }
    }

    /** Ancho que ocupa el botón de rutas en el pie de la lámina, si está visible. */
    private int routesReserve() {
        return variantsButton != null && variantsButton.visible && detailH >= 90
                ? variantsButton.getWidth() + 6 : 0;
    }

    /** Abre el esquema de ramas de la raza elegida, si el archivo las documenta. */
    private void openVariants() {
        if (selected == null || !SiegeRaceVariantsScreen.hasPaths(selected.id())) return;
        SiegeUiSounds.confirm();
        minecraft.setScreen(new SiegeRaceVariantsScreen(this, selected.id()));
    }

    /** En una hoja baja el sello comparte renglon con el nombre y deja libre el texto. */
    private int stampY() { return detailH < 90 ? detailY + 4 : detailY + detailH - 24; }
    private int stampWidth(int available) { return detailH < 90 ? Math.min(available, 88) : available; }

    private boolean hasRecord() {
        return selected != null && !selected.knowledgeId().isBlank()
                && SiegeKnowledgeRegistry.get(selected.knowledgeId()) != null;
    }

    /** Captura del manual sobre la selección de raza, si el paquete la trae. */
    private static final net.minecraft.resources.ResourceLocation MANUAL_PLATE =
            SiegeTextures.texture("gui/guide/race_reroll");

    private boolean manualPlate() { return SiegeTextures.exists(MANUAL_PLATE); }

    /** Tope de la cabecera de la lámina: debajo del membrete, si lo hay. */
    private int headerTop() { return detailY + 7 + (detailH >= 112 ? 13 : 0); }

    /**
     * Alto del escudo de la lámina.
     *
     * La heráldica compite con el nombre: solo se dibuja cuando hay ancho y alto
     * para que el título siga entrando completo en su columna.
     */
    private int headerSeal() {
        if (selected == null || detailW < 250) return 0;
        return detailH >= 190 ? 52 : detailH >= 170 ? 40 : 0;
    }

    /** Cabecera completa: el escudo manda el alto cuando es más alto que el título. */
    private int headerHeight() {
        int title = 33;
        if (selected != null && selected.mayHaveChanged()) title += 12;
        return Math.max(title, headerSeal());
    }

    private int detailTextTop() {
        if (detailH < 90) return detailY + 21;
        return headerTop() + headerHeight() + 6 + speciesBand();
    }

    /**
     * Banda de la especie: alto que ocupa el cuadro de rasgos sobre el texto.
     *
     * La lámina tenía título y párrafo, nada más. Con sitio, entre los dos entra un
     * cuadro dibujado —escalera de rarezas, glifo de progresión y rasgos— para que
     * la raza se lea de un vistazo antes de empezar el texto.
     */
    private int speciesBand() {
        // La banda pide alto para no dejar el texto sin renglones: con ventanas
        // bajas se omite y el nombre y el resumen siguen enteros.
        if (selected == null || detailH < 150 || detailW < 280) return 0;
        return 34;
    }
    private int detailTextBottom() { return detailY + detailH - (hasRecord() && detailH >= 90 ? 28 : 6); }

    /** Texto completo del detalle: el dibujo y el teclado miden exactamente lo mismo. */
    private String detailText() {
        SiegeKnowledgeData.Entry knowledge = hasRecord() ? SiegeKnowledgeRegistry.get(selected.knowledgeId()) : null;
        return selected.summary(spanish()) + (knowledge == null ? ""
                : "\n\n" + label("LO IMPORTANTE", "WHAT TO KNOW") + "\n" + knowledge.body(spanish()));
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
            SiegeButton.releaseSpent(this);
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
        int visibleLines = SiegeSheet.visibleLines(font, detailTextTop(), detailTextBottom());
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

    private int detailLines() {
        return selected == null ? 0 : sheet.set(font, detailText(), Math.max(40, detailW - 18)).size();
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
