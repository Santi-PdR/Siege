package uy.santipdr.siege.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;
import uy.santipdr.siege.SiegeMod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Third-generation responsive Intel database. */
public final class IntelScreenV3 extends Screen {
    private static final int BOSS_FRAME_COUNT = 6;
    private static final List<String> CATEGORIES = List.of(
            "UNIT", "ADVANCED", "TANK", "BOSS", "ELITE", "SUPER-UNIT", "UNKNOWN"
    );
    private static String rememberedCategory = "UNIT";
    private static String rememberedCode;
    private static String rememberedQuery = "";
    private static final java.util.Map<String, Integer> READING_POSITIONS = new java.util.HashMap<>();
    private static final java.util.Map<String, String> CATEGORY_SELECTIONS = new java.util.HashMap<>();

    private final Screen parent;
    private final String requestedCategory;
    private final String requestedCode;
    private final List<SiegeButton> categoryButtons = new ArrayList<>();
    private final List<SiegeButton> entryButtons = new ArrayList<>();
    private final List<SiegeButton> navigationButtons = new ArrayList<>();
    private EditBox search;
    private Component contextualHint;
    private String query = rememberedQuery;
    private SiegeButton clearSearch, readingButton, inspectButton;
    private boolean readingMode = SiegeConfig.intelReadingMode;
    private String lastReadingCode;
    private SiegeButton readStart, readEnd;
    private List<IntelEntry> cachedFiles;
    private String cachedQuery, cachedCategory;
    private boolean cachedSpanish;
    private int thumbTop, thumbHeight, scrollGrab;
    private int pointerX, pointerY;
    private String bodyCacheKey, summaryCacheKey;
    private List<DetailLine> bodyCache = List.of();
    private List<FormattedCharSequence> summaryCache = List.of();
    private int summaryScroll, summaryMax, summaryX, summaryTop, summaryRight, summaryBottom;
    private int summaryThumbTop, summaryThumbHeight, summaryGrab;
    private boolean draggingSummary;
    private SiegeButton summaryUp, summaryDown;
    private int portraitX, portraitY, portraitW, portraitH;
    private int bodyLeft, bodyRight, bodyBottom;
    private boolean draggingScroll;
    private long entryChangedAt;

    private String category = "UNIT";
    private int selected;
    private int listOffset;
    private int detailScroll;
    private int maxDetailScroll;
    private int detailBodyTop;
    /** Renglones de «consultar también» y a dónde lleva cada uno. */
    private final Map<Integer, IntelRelated.Link> relatedLines = new HashMap<>();
    private int detailLineHeight = 12;
    /** Filas de la tira de su clase, para poder pulsarlas. */
    private final List<StripRow> stripRows = new ArrayList<>();

    private SiegeIntelLayout layout;
    private boolean wide;
    private boolean ultraCompact;
    private int sidebarWidth;
    private int categoryTop;
    private int listTop;
    private int listBottom;
    private int contentTop;
    private boolean requestedEntryApplied;

    public IntelScreenV3(Screen parent) {
        this(parent, null);
    }

    public IntelScreenV3(Screen parent, IntelEntry requestedEntry) {
        super(Component.translatable("siege.intel.title"));
        this.parent = parent;
        this.requestedCategory = requestedEntry == null ? null : requestedEntry.category();
        this.requestedCode = requestedEntry == null ? null : requestedEntry.code();
        if (requestedEntry != null) query = "";
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        bodyCacheKey = summaryCacheKey = null;
        draggingScroll = draggingSummary = false;
        portraitW = summaryMax = maxDetailScroll = 0;
        categoryButtons.clear();
        entryButtons.clear();
        navigationButtons.clear();

        layout = SiegeIntelLayout.of(width, height, CATEGORIES.size());
        wide = layout.wide();
        ultraCompact = layout.ultraCompact();
        if (entryChangedAt == 0L) entryChangedAt = System.currentTimeMillis();
        applyInitialEntry();
        // La consulta puede venir de otra sección del archivo: se abre con el
        // texto escrito y en la categoría donde ese texto tiene más registros.
        String carried = SiegeQueryDoors.take(SiegeQueryDoors.Section.INTEL);
        if (!carried.isBlank()) {
            query = rememberedQuery = carried;
            selected = listOffset = detailScroll = 0;
            int best = -1;
            for (String value : CATEGORIES) {
                int found = 0;
                for (IntelEntry entry : IntelCatalog.filtered(value))
                    if (IntelSearch.matches(carried, searchable(entry, spanish()))) found++;
                if (found > best) {
                    best = found;
                    category = value;
                }
            }
        }
        if (wide) initWide(); else initCompact();
        initTools();
        initReadingActions();
        refreshCategoryButtons();
        rebuildEntryNavigator();
    }

    private void applyInitialEntry() {
        if (requestedEntryApplied) return;
        requestedEntryApplied = true;
        String targetCategory = requestedCategory != null ? requestedCategory : rememberedCategory;
        String targetCode = requestedCode != null ? requestedCode : rememberedCode;
        if (!CATEGORIES.contains(targetCategory)) return;
        category = targetCategory;
        if (targetCode == null) return;
        List<IntelEntry> files = filtered();
        for (int i = 0; i < files.size(); i++) {
            if (targetCode.equals(files.get(i).code())) {
                selected = i;
                listOffset = 0;
                detailScroll = 0;
                return;
            }
        }
    }

    private void initWide() {
        sidebarWidth = layout.sidebarWidth();
        int margin = 10;
        int buttonHeight = layout.categoryHeight();
        int gap = ultraCompact ? 2 : 3;

        addRenderableWidget(new SiegeButton(margin, 6, sidebarWidth - margin * 2, 19,
                Component.translatable("siege.intel.return"),
                b -> onClose(), SiegeTheme.RED).setCompactCenter(true));

        categoryTop = layout.categoryTop();
        int y = categoryTop;
        for (String value : CATEGORIES) {
            SiegeButton button = new SiegeButton(margin, y, sidebarWidth - margin * 2, buttonHeight,
                    Component.literal(categoryLabel(value)), b -> setCategory(value), categoryAccent(value));
            categoryButtons.add(button);
            addRenderableWidget(button);
            y += buttonHeight + gap;
        }

        listTop = layout.listTop();
        listBottom = layout.listBottom();
        contentTop = layout.contentTop();
    }

    private void initCompact() {
        sidebarWidth = 0;
        addRenderableWidget(new SiegeButton(6, 5, Math.min(72, Math.max(54, width / 5)), ultraCompact ? 16 : 18,
                Component.literal("< ").append(Component.translatable("siege.intel.return")),
                b -> onClose(), 0xFFD64B4B));

        int margin = 5;
        int gap = 2;
        int columns = layout.columns();
        int buttonHeight = layout.categoryHeight();
        int buttonWidth = Math.max(38, (width - margin * 2 - gap * (columns - 1)) / columns);
        int rows = (CATEGORIES.size() + columns - 1) / columns;
        categoryTop = layout.categoryTop();

        for (int i = 0; i < CATEGORIES.size(); i++) {
            String value = CATEGORIES.get(i);
            int row = i / columns;
            int col = i % columns;
            int x = margin + col * (buttonWidth + gap);
            int y = categoryTop + row * (buttonHeight + 2);
            SiegeButton button = new SiegeButton(x, y, buttonWidth, buttonHeight,
                    Component.literal(categoryLabel(value)), b -> setCategory(value), categoryAccent(value));
            categoryButtons.add(button);
            addRenderableWidget(button);
        }

        listTop = layout.listTop();
        listBottom = layout.listBottom();
        contentTop = layout.contentTop();
    }

    private void initTools() {
        int x = wide ? sidebarWidth + 15 : 6;
        int y = wide ? 50 : listTop - 24;
        int space = wide ? width - sidebarWidth - 30 : width - 12;
        int small = 22;
        boolean twoRows = space < 340;
        int modeW = twoRows ? (space - 8) / 3 : Math.min(90, space / 5);
        int inspectW = twoRows ? (space - 8) / 3 : Math.min(88, space / 5);
        int guideW = twoRows ? space - modeW - inspectW - 8 : Math.min(66, space / 6);
        int searchW = twoRows ? space - small - 4 : space - small - modeW - inspectW - guideW - 16;
        search = new SiegeField(font, x, y, searchW, 18, Component.literal(label("Buscar expediente", "Search dossiers")));
        search.setMaxLength(80);
        search.setHint(Component.literal(label("Buscar...", "Search...")));
        search.setTooltip(Tooltip.create(Component.literal(label(
                "Texto libre; las comillas buscan una frase y !palabra la excluye",
                "Search text, quote phrases and use !word to exclude"))));
        search.setValue(query);
        search.setResponder(value -> {
            List<IntelEntry> before = filtered();
            String keep = before.isEmpty() ? null : before.get(Math.min(selected, before.size() - 1)).code();
            query = value;
            rememberedQuery = value;
            selected = listOffset = detailScroll = 0;
            List<IntelEntry> after = filtered();
            for (int i = 0; i < after.size(); i++) if (after.get(i).code().equals(keep)) selected = i;
            refreshCategoryButtons();
            rebuildEntryNavigator();
        });
        addRenderableWidget(search);
        clearSearch = addRenderableWidget(new SiegeButton(x + searchW + 4, y, small, 18,
                Component.literal("×"), b -> { search.setValue(""); setFocused(search); SiegeUiSounds.click(); }, 0xFFD85A4A));
        clearSearch.setTooltip(Tooltip.create(Component.literal(label("Limpiar búsqueda", "Clear search"))));
        readingButton = addRenderableWidget(new SiegeButton(twoRows ? x : x + searchW + small + 8, twoRows ? y + 22 : y, modeW, 18,
                Component.literal(readingLabel(modeW)), b -> {
                    readingMode = !readingMode;
                    SiegeConfig.intelReadingMode = readingMode; SiegeConfig.save();
                    lastReadingCode = null;
                    readingButton.setMessage(Component.literal(readingLabel(modeW)));
                    readingButton.setSelected(readingMode);
                    SiegeUiSounds.click();
                }, 0xFFD6A94B).setSelected(readingMode).setCompactCenter(modeW < 76));
        readingButton.setTooltip(Tooltip.create(Component.literal(label("Alternar entre texto e imagen del expediente", "Switch between text and dossier image"))));
        inspectButton = addRenderableWidget(new SiegeButton(x + space - inspectW - guideW - 4, twoRows ? y + 22 : y, inspectW, 18,
                Component.literal(inspectW < 60 ? label("FOTO", "PHOTO") : label("AMPLIAR", "INSPECT")), b -> {
                    List<IntelEntry> files = filtered();
                    if (!files.isEmpty()) {
                        SiegeUiSounds.click();
                        minecraft.setScreen(new IntelPortraitScreen(this, files, selected));
                    }
                }, 0xFF93B7B0).setCompactCenter(inspectW < 76));
        inspectButton.setTooltip(Tooltip.create(Component.literal(label("Ver el documento completo con zoom", "View the complete document with zoom"))));
        addRenderableWidget(new SiegeButton(x + space - guideW, twoRows ? y + 22 : y, guideW, 18,
                Component.literal(label("GUÍA", "GUIDE")), b -> {
            rememberSelection();
            SiegeUiSounds.click(); minecraft.setScreen(new SiegeGuideScreen(this));
        }, SiegeTheme.GOLD).setCompactCenter(true)).setTooltip(Tooltip.create(Component.literal(label(
                "Objetos, lore, dificultades, crónicas e inspiraciones", "Items, lore, difficulties, chronicles and inspirations"))));
    }

    private void initReadingActions() {
        summaryUp = addRenderableWidget(new SiegeButton(0, 0, 24, 16, Component.literal("↑"), b -> {
            summaryScroll = Math.max(0, summaryScroll - 1); SiegeUiSounds.click();
        }, 0xFF93B7B0));
        summaryDown = addRenderableWidget(new SiegeButton(0, 0, 24, 16, Component.literal("↓"), b -> {
            summaryScroll = Math.min(summaryMax, summaryScroll + 1); SiegeUiSounds.click();
        }, 0xFF93B7B0));
        summaryUp.setTooltip(Tooltip.create(Component.literal(label("Subir ficha táctica", "Scroll tactical brief up"))));
        summaryDown.setTooltip(Tooltip.create(Component.literal(label("Bajar ficha táctica", "Scroll tactical brief down"))));
        summaryUp.visible = summaryDown.visible = false;
        readStart = addRenderableWidget(new SiegeButton(6, height - 26, 24, 16, Component.literal("↑"), b -> {
            detailScroll = 0; SiegeUiSounds.click();
        }, 0xFF93B7B0));
        readEnd = addRenderableWidget(new SiegeButton(34, height - 26, 24, 16, Component.literal("↓"), b -> {
            detailScroll = maxDetailScroll; SiegeUiSounds.click();
        }, 0xFF93B7B0));
        readStart.setTooltip(Tooltip.create(Component.literal(label("Inicio del texto", "Start of text"))));
        readEnd.setTooltip(Tooltip.create(Component.literal(label("Final del texto", "End of text"))));
        readStart.visible = readEnd.visible = false;
    }

    @Override
    public void tick() { if (search != null) search.tick(); }

    private void setCategory(String value) {
        if (category.equals(value)) return;
        entryChangedAt = System.currentTimeMillis();
        SiegeUiSounds.category();
        rememberSelection();
        category = value;
        selected = 0;
        List<IntelEntry> nextCategory = filtered();
        String keep = CATEGORY_SELECTIONS.get(value);
        for (int i = 0; i < nextCategory.size(); i++) if (nextCategory.get(i).code().equals(keep)) selected = i;
        listOffset = 0;
        detailScroll = 0;
        refreshCategoryButtons();
        rebuildEntryNavigator();
        rememberSelection();
    }

    private void refreshCategoryButtons() {
        for (int i = 0; i < categoryButtons.size(); i++) {
            String value = CATEGORIES.get(i);
            SiegeButton button = categoryButtons.get(i);
            button.setMessage(Component.literal(categoryLabel(value)));
            int matches = query.isBlank() ? IntelCatalog.count(value) : (int)IntelCatalog.filtered(value).stream()
                    .filter(e -> IntelSearch.matches(query, searchable(e, spanish()))).count();
            if (!query.isBlank()) button.setMessage(Component.literal(categoryLabel(value, matches + "/" + IntelCatalog.count(value))));
            button.setTooltip(Tooltip.create(Component.literal(categoryFullName(value) + " · " + matches + "/" + IntelCatalog.count(value)
                    + label(" expedientes", " dossiers"))));
            button.setSelected(value.equals(category));
            button.active = IntelCatalog.count(value) > 0;
        }
    }

    private void rebuildEntryNavigator() {
        for (SiegeButton button : entryButtons) {
            if (getFocused() == button) setFocused(null);
            removeWidget(button);
        }
        for (SiegeButton button : navigationButtons) {
            if (getFocused() == button) setFocused(null);
            removeWidget(button);
        }
        entryButtons.clear();
        navigationButtons.clear();
        draggingScroll = false;
        draggingSummary = false;
        maxDetailScroll = 0;
        List<IntelEntry> files = filtered();
        if (inspectButton != null) inspectButton.active = !files.isEmpty();
        if (readingButton != null) readingButton.active = !files.isEmpty();
        if (files.isEmpty()) {
            lastReadingCode = null; bodyCacheKey = summaryCacheKey = null;
            selected = 0;
            listOffset = 0;
            return;
        }
        selected = Math.max(0, Math.min(selected, files.size() - 1));

        if (!wide) {
            int arrowWidth = Math.min(40, Math.max(28, width / 11));
            int navHeight = ultraCompact ? 16 : 18;
            SiegeButton previous = new SiegeButton(6, listTop, arrowWidth, navHeight, Component.literal("←"),
                    b -> stepEntry(-1), categoryAccent(category));
            SiegeButton next = new SiegeButton(width - arrowWidth - 6, listTop, arrowWidth, navHeight, Component.literal("→"),
                    b -> stepEntry(1), categoryAccent(category));
            navigationButtons.add(previous);
            navigationButtons.add(next);
            addRenderableWidget(previous);
            addRenderableWidget(next);
            previous.active = next.active = files.size() > 1;
            previous.setTooltip(Tooltip.create(Component.literal(label("Expediente anterior", "Previous dossier"))));
            next.setTooltip(Tooltip.create(Component.literal(label("Expediente siguiente", "Next dossier"))));
            return;
        }

        // Las dos flechas comparten renglon: apiladas ocupaban el sitio de los
        // expedientes y en ventanas bajas la lista quedaba sin ninguna fila.
        int arrowWidth = (sidebarWidth - 24) / 2;
        SiegeButton previous = new SiegeButton(10, listTop, arrowWidth, 18,
                Component.literal("←"),
                b -> stepEntry(-1), categoryAccent(category)).setCompactCenter(true);
        SiegeButton next = new SiegeButton(sidebarWidth - 10 - arrowWidth, listTop, arrowWidth, 18,
                Component.literal("→"),
                b -> stepEntry(1), categoryAccent(category)).setCompactCenter(true);
        previous.active = next.active = files.size() > 1;
        previous.setTooltip(Tooltip.create(Component.literal(label("Expediente anterior", "Previous dossier"))));
        next.setTooltip(Tooltip.create(Component.literal(label("Expediente siguiente", "Next dossier"))));
        navigationButtons.add(previous);
        navigationButtons.add(next);
        addRenderableWidget(previous);
        addRenderableWidget(next);

        int visible = visibleEntries();
        ensureSelectedVisible(visible, files.size());
        int y = listTop + 22;
        for (int i = listOffset; i < files.size() && i < listOffset + visible; i++) {
            int index = i;
            IntelEntry entry = files.get(i);
            String row = entry.code() + " · " + entry.name() + " · " + IntelPresentation.compactHp(entry.hp());
            SiegeButton button = new SiegeButton(10, y, sidebarWidth - 20, 19,
                    Component.literal(row),
                    b -> selectEntry(index), categoryAccent(entry.category())).setTwoLine(true);
            button.setTooltip(Tooltip.create(Component.literal(entry.code() + " · " + entry.name() + " · HP " + IntelPresentation.hpLabel(entry.hp(), spanish())
                    + " · " + entry.text(spanish()).status())));
            button.setSelected(i == selected);
            entryButtons.add(button);
            addRenderableWidget(button);
            y += 22;
        }
        refreshEntrySelection();
    }

    private void selectEntry(int index) {
        if (index == selected) return;
        SiegeUiSounds.selection();
        selected = index;
        entryChangedAt = System.currentTimeMillis();
        detailScroll = 0;
        refreshEntrySelection();
        rememberSelection();
    }

    private void stepEntry(int direction) {
        List<IntelEntry> files = filtered();
        if (files.size() < 2) return;
        SiegeUiSounds.selection();
        selected = Math.floorMod(selected + direction, files.size());
        entryChangedAt = System.currentTimeMillis();
        detailScroll = 0;
        if (wide) {
            ensureSelectedVisible(visibleEntries(), files.size());
            rebuildEntryNavigator();
        }
        rememberSelection();
    }

    private void scrollEntry(int direction) {
        List<IntelEntry> files = filtered();
        if (files.isEmpty()) return;
        int next = Math.max(0, Math.min(files.size() - 1, selected + direction));
        if (next == selected) return;
        selectEntry(next);
        if (wide) {
            ensureSelectedVisible(visibleEntries(), files.size());
            rebuildEntryNavigator();
        }
    }

    private void ensureSelectedVisible(int visible, int size) {
        if (visible <= 0) { listOffset = 0; return; }
        if (selected < listOffset) listOffset = selected;
        if (selected >= listOffset + visible) listOffset = selected - visible + 1;
        listOffset = Math.max(0, Math.min(listOffset, Math.max(0, size - visible)));
    }

    private void refreshEntrySelection() {
        if (wide) {
            for (int i = 0; i < entryButtons.size(); i++) {
                entryButtons.get(i).setSelected(listOffset + i == selected);
            }
        }
    }

    private int visibleEntries() {
        return Math.max(0, (listBottom - (listTop + 22)) / 22);
    }

    private List<IntelEntry> filtered() {
        boolean es = spanish();
        if (cachedFiles != null && query.equals(cachedQuery) && category.equals(cachedCategory) && es == cachedSpanish) return cachedFiles;
        cachedQuery = query; cachedCategory = category; cachedSpanish = es;
        List<IntelEntry> source = IntelCatalog.filtered(category);
        var matcher = IntelSearch.compile(query);
        cachedFiles = query.isBlank() ? source : source.stream().filter(entry -> matcher.test(searchable(entry, es))).toList();
        return cachedFiles;
    }

    private String searchable(IntelEntry entry, boolean es) {
        // Misma definición que las puertas de consulta del resto del archivo.
        return IntelPresentation.searchable(entry, es) + " " + categoryFullName(entry.category());
    }

    private void rememberSelection() {
        rememberedCategory = category;
        rememberedQuery = query;
        List<IntelEntry> files = filtered();
        rememberedCode = files.isEmpty() ? null : files.get(Math.max(0, Math.min(selected, files.size() - 1))).code();
        if (rememberedCode != null) CATEGORY_SELECTIONS.put(category, rememberedCode);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!Double.isFinite(delta) || delta == 0.0D) return false;
        int direction = delta < 0 ? 1 : -1;
        if (summaryMax > 0 && mouseX >= summaryX && mouseX < summaryRight && mouseY >= summaryTop && mouseY < summaryBottom) {
            summaryScroll = Math.max(0, Math.min(summaryMax, summaryScroll + direction * 2)); return true;
        }

        if (wide && mouseX >= 10 && mouseX < sidebarWidth - 10 && mouseY >= listTop && mouseY < listBottom) {
            scrollEntry(direction);
            return true;
        }
        if (!wide && mouseY >= listTop && mouseY < contentTop) {
            scrollEntry(direction);
            return true;
        }
        if (mouseY >= detailBodyTop && mouseY < bodyBottom && mouseX >= bodyLeft && mouseX < bodyRight && maxDetailScroll > 0) {
            detailScroll = Math.max(0, Math.min(maxDetailScroll, detailScroll + direction * 2));
            return true;
        }

        return super.mouseScrolled(mouseX, mouseY, delta);
    }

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
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                setFocused(null);
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        if (keyCode == GLFW.GLFW_KEY_LEFT) {
            stepEntry(-1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT) {
            stepEntry(1);
            return true;
        }
        // 5.70: sin esto, dentro de una ficha solo se podia cambiar de expediente
        // con las flechas horizontales, que ademas chocan con mover el texto.
        SiegeListKeys.Action action = SiegeListKeys.action(keyCode, modifiers);
        if (action == SiegeListKeys.Action.PREVIOUS || action == SiegeListKeys.Action.NEXT) {
            stepEntry(action == SiegeListKeys.Action.NEXT ? 1 : -1);
            return true;
        }
        if (action != SiegeListKeys.Action.NONE) {
            int visibleLines = Math.max(1, (bodyBottom - detailBodyTop) /
                    (SiegeConfig.comfortableReading ? 15 : 12));
            detailScroll = SiegeListKeys.applyLines(detailScroll, maxDetailScroll, action, visibleLines);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying();
        pointerX = mouseX; pointerY = mouseY;
        contextualHint = null;
        clearSearch.active = !query.isEmpty();
        clearSearch.visible = !query.isEmpty();
        readStart.visible = readEnd.visible = false;
        portraitW = 0;
        summaryMax = 0; summaryUp.visible = summaryDown.visible = false;
        bodyBottom = detailBodyTop = maxDetailScroll = 0;
        SiegeBackgrounds.render(g, width, height, System.currentTimeMillis());
        int accent = categoryAccent(category);
        g.fill(0, 0, width, height, 0xA0090807);

        if (wide) renderWideChrome(g, accent); else renderCompactChrome(g, accent);

        List<IntelEntry> files = filtered();
        if (files.isEmpty()) {
            int centerX = wide ? (sidebarWidth + width) / 2 : width / 2;
            if (height / 2 - 26 > contentTop) SiegeTheme.icon(g, centerX - 4, height / 2 - 26, "search", accent);
            g.drawCenteredString(font, SiegeTextFit.cutPlain(label("SIN RESULTADOS", "NO RESULTS"), wide ? width - sidebarWidth - 30 : width - 20),
                    centerX, height / 2 - 5, 0xFF978E82);
            String empty = !query.isBlank() ? label("Los contadores de categorías indican qué queda; la búsqueda se cancela con ×.", "Check category counts or clear the search with ×.")
                    : label("La base de datos todavía no contiene registros.", "The database does not contain records yet.");
            g.drawCenteredString(font, SiegeTextFit.cutPlain(empty, wide ? width - sidebarWidth - 30 : width - 20),
                    centerX, height / 2 + 10, 0xFF756E65);
            if (!query.isBlank()) {
                String searched = label("BÚSQUEDA: ", "QUERY: ") + query;
                g.drawCenteredString(font, SiegeTextFit.cutPlain(searched, wide ? width - sidebarWidth - 50 : width - 40),
                        centerX, height / 2 + 24, accent);
            }
        } else {
            selected = Math.max(0, Math.min(selected, files.size() - 1));
            IntelEntry entry = files.get(selected);
            if (!wide) {
                renderFile(g, entry, 6, contentTop, width - 12, true);
            } else {
                renderFile(g, entry, sidebarWidth + 15, contentTop, width - sidebarWidth - 30, false);
            }
        }

        super.render(g, mouseX, mouseY, partialTick);

        if (contextualHint != null) g.renderTooltip(font, contextualHint, mouseX, mouseY);
        SiegeUiSounds.updateHover(children());
    }

    private void renderWideChrome(GuiGraphics g, int accent) {
        g.fill(0, 29, sidebarWidth, height, 0xF2110F0C);
        g.fill(sidebarWidth, 29, width, height, 0x700B0A08);
        g.fill(sidebarWidth - 1, 29, sidebarWidth, height, SiegeTheme.RULE);
        if (!ultraCompact) g.drawString(font, label("CATEGORÍAS", "CATEGORIES"), 12, 51, 0xFF9A9084, false);

        int filesBandTop = listTop - (ultraCompact ? 18 : 28);
        int filesBandBottom = listTop - 4;
        g.fill(0, filesBandTop, sidebarWidth, filesBandBottom, 0xFF110F0C);
        g.fill(10, filesBandBottom - 2, sidebarWidth - 10, filesBandBottom - 1, 0xFF342E25);

        String heading = label("EXPEDIENTES DE INTEL", "INTEL DOSSIERS");
        SiegeScreenChrome.renderLetterhead(g, this, width, sidebarWidth + 15, width - 14, heading,
                categoryFullName(category), accent);
        List<IntelEntry> files = filtered();
        int visible = visibleEntries();
        int from = files.isEmpty() ? 0 : listOffset + 1;
        int to = Math.min(files.size(), listOffset + visible);
        String range = files.size() > visible && visible > 0 ? "  " + from + "–" + to + "/" + files.size() : " [" + files.size() + "]";
        // Un total recortado se lee como otro numero; antes se omite el rotulo.
        String filesHeading = label("ARCHIVOS", "FILES") + range;
        if (font.width(filesHeading) > sidebarWidth - 24) filesHeading = range.trim();
        g.drawString(font, SiegeTextFit.cutPlain(filesHeading, sidebarWidth - 24),
                12, filesBandTop + (ultraCompact ? 2 : 7), 0xFF9A9084, false);
    }

    private void renderCompactChrome(GuiGraphics g, int accent) {
        g.fill(0, 0, width, 26, 0xF20A0907);
        g.fill(0, 25, width, 27, accent);
        String heading = SiegeTextFit.cutPlain(label("EXPEDIENTES DE INTEL", "INTEL DOSSIERS"), Math.max(40, width - 180));
        g.drawCenteredString(font, heading, width / 2, 8, 0xFFFAEAD6);
        g.fill(0, contentTop - 3, width, contentTop - 2, 0x4C504B44);
    }

    private void renderFile(GuiGraphics g, IntelEntry entry, int x, int y, int availableWidth, boolean compactMode) {
        IntelEntry.IntelText text = entry.text(spanish());
        boolean dark = SiegeConfig.darkIntelPaper;
        int paper = dark ? 0xFF29241D : switch (entry.category()) {
            case "ADVANCED" -> 0xFFF1E2CE;
            case "TANK" -> 0xFFE2DDD0;
            case "BOSS" -> 0xFFE1D8D3;
            case "ELITE" -> 0xFFE8DAC7;
            case "SUPER-UNIT" -> 0xFFE4DDC8;
            case "UNKNOWN" -> 0xFFE6D8C5;
            default -> 0xFFE7D8C6;
        };
        int ink = dark ? 0xFFF1E2CF : entry.category().equals("ADVANCED") ? 0xFF231F19 : 0xFF2B261F;
        int muted = dark ? 0xFFBEB3A3 : entry.category().equals("ADVANCED") ? 0xFF655F56 : 0xFF6B6454;
        if (SiegeConfig.highContrast) { ink = SiegePaper.ink(); muted = SiegePaper.muted(); }
        int accent = dark ? categoryAccent(entry.category()) : accentInk(entry.category());
        int warning = dark ? 0xFFFFA99B : 0xFF8A2E27;
        int bottom = height - 7;
        int pad = compactMode ? 6 : 12;
        int inner = availableWidth - pad * 2;
        g.fill(x + 3, y + 3, x + availableWidth + 3, bottom + 3, 0x66000000);
        g.fill(x, y, x + availableWidth, bottom, paper);
        SiegeTheme.paper(g, x, y, availableWidth, bottom - y, dark);
        g.fill(x, y + 2, x + 1, bottom, 0x40544F48);
        g.fill(x + availableWidth - 1, y + 2, x + availableWidth, bottom, 0x40544F48);
        g.fill(x, y, x + availableWidth, y + 2, categoryAccent(entry.category()));
        if (entry.category().equals("SUPER-UNIT")) {
            g.fill(x, y + 3, x + availableWidth, y + 4, 0x887A5B21);
            g.fill(x + 3, y + 5, x + 4, bottom - 3, 0x557A5B21);
            g.fill(x + availableWidth - 4, y + 5, x + availableWidth - 3, bottom - 3, 0x557A5B21);
        }
        String ref = entry.code() + "  ·  " + (selected + 1) + "/" + filtered().size();
        ref = SiegeTextFit.cutPlain(ref, Math.max(24, inner));
        g.drawString(font, ref, x + pad, y + 6, muted, false);
        int classificationWidth = inner - font.width(ref) - 12;
        if (classificationWidth >= 24) {
            String classification = SiegeTextFit.cutPlain(categoryFullName(entry.category()), classificationWidth);
            g.drawString(font, classification, x + availableWidth - pad - font.width(classification), y + 6, accent, false);
        }

        if (!compactMode && font.width(entry.name()) * 3 / 2 <= inner) {
            g.pose().pushPose();
            g.pose().translate(x + pad, y + 18, 0);
            g.pose().scale(1.5F, 1.5F, 1.0F);
            g.drawString(font, entry.name(), 0, 0, ink, false);
            g.pose().popPose();
        } else {
            g.drawString(font, SiegeTextFit.cutPlain(entry.name(), inner), x + pad, y + 18, ink, false);
        }
        if (font.width(entry.name()) > inner && pointerX >= x + pad && pointerX < x + availableWidth - pad && pointerY >= y + 18 && pointerY < y + 29)
            contextualHint = Component.literal(entry.name());
        bodyLeft = x + pad;
        bodyRight = x + availableWidth - pad;
        detailBodyTop = y + 38;
        bodyBottom = bottom - 25;
        // At compact scales, metadata belongs to the scroll area; it cannot push it off-screen.
        if (!readingMode && !compactMode && availableWidth >= 420 && bodyBottom - detailBodyTop >= 150) {
            int imageW = SiegeIntelLayout.portraitWidth(inner, bodyBottom - detailBodyTop);
            int imageH = imageW * 9 / 16;
            int imageY = y + 37;
            portraitX = bodyRight - imageW; portraitY = imageY; portraitW = imageW; portraitH = imageH;
            mountedPortrait(g, entry, portraitX, imageY, imageW, imageH, accent, ink, muted);
            g.fill(portraitX, imageY, portraitX + imageW, imageY + 1, accent);
            g.fill(portraitX, imageY + imageH - 1, portraitX + imageW, imageY + imageH, accent);
            g.fill(portraitX, imageY, portraitX + 1, imageY + imageH, accent);
            g.fill(portraitX + imageW - 1, imageY, portraitX + imageW, imageY + imageH, accent);
            // Pie de foto: el registro visual se rotula como cualquier otra prueba
            // del expediente, con su código sobre banda oscura y sin tapar el marco.
            if (imageW >= 130) {
                // El pie nombra lo que la imagen enseña: el código y, si cabe, la
                // variante registrada. Así el retrato identifica en lugar de decorar.
                String variants = text.variants() == null ? "" : text.variants().strip();
                boolean showVariants = imageW >= 210 && !IntelPresentation.unknown(variants);
                String caption = label("REGISTRO VISUAL", "VISUAL RECORD") + " · " + entry.code()
                        + (showVariants ? " · " + variants : "");
                caption = SiegeTextFit.cutPlain(caption, imageW - 12);
                g.fill(portraitX + 1, imageY + imageH - 12, portraitX + imageW - 1, imageY + imageH - 1, 0xC2100D0A);
                g.drawString(font, caption, portraitX + 5, imageY + imageH - 10, 0xFFE7DBC6, false);
            }
            // La columna del retrato solía acabar en blanco bajo la advertencia: ahí
            // entra su clase, con las otras unidades del mismo tipo en pequeño, para
            // reconocerlas por la imagen antes de abrir su ficha.
            int columnTop = imageY + imageH + 8;
            int stripCount = Math.max(0, Math.min(3, (bodyBottom - columnTop - 66) / STRIP_ROW));
            int stripHeight = stripCount >= 2 ? 13 + stripCount * STRIP_ROW : 0;
            renderTacticalSummary(g, entry, portraitX, columnTop, imageW,
                    bodyBottom - stripHeight, ink, muted, accent);
            if (stripHeight > 0)
                renderClassStrip(g, portraitX, bodyBottom - stripHeight, imageW, stripHeight, stripCount,
                        accent, ink, muted);
            bodyRight = portraitX - 18;
        } else if (!readingMode && bodyBottom - detailBodyTop >= 140) {
            int imageH = Math.min(80, (bodyBottom - detailBodyTop) / 3);
            int imageW = Math.min(inner, imageH * 16 / 9);
            imageH = imageW * 9 / 16;
            portraitX = bodyLeft + (inner - imageW) / 2; portraitY = detailBodyTop; portraitW = imageW; portraitH = imageH;
            mountedPortrait(g, entry, portraitX, detailBodyTop, imageW, imageH, accent, ink, muted);
            g.fill(portraitX, portraitY, portraitX + portraitW, portraitY + 1, accent);
            g.fill(portraitX, portraitY + portraitH - 1, portraitX + portraitW, portraitY + portraitH, accent);
            detailBodyTop += imageH + 8;
        }
        if (portraitW > 0 && pointerX >= portraitX && pointerX < portraitX + portraitW && pointerY >= portraitY && pointerY < portraitY + portraitH) {
            g.fill(portraitX + portraitW - 18, portraitY + 2, portraitX + portraitW - 2, portraitY + 18, 0xB80B0908);
            g.drawCenteredString(font, "↗", portraitX + portraitW - 10, portraitY + 6, accent);
            g.fill(portraitX, portraitY, portraitX + portraitW, portraitY + 1, accent);
            g.fill(portraitX, portraitY + portraitH - 1, portraitX + portraitW, portraitY + portraitH, accent);
        }
        // Modo lectura: una línea de mil píxeles cansa aunque el papel sobre. La
        // columna se corta en una medida de documento y el resto queda de margen.
        if (readingMode) bodyRight = bodyLeft + Math.min(bodyRight - bodyLeft - 8, 660) + 8;
        int bodyWidth = Math.max(24, bodyRight - bodyLeft - 8);
        String cacheKey = entry.code() + ":" + bodyWidth + ":" + spanish() + ":" + dark + ":" + readingMode;
        if (!cacheKey.equals(bodyCacheKey)) {
            DetailLine anchor = bodyCache.isEmpty() ? null : bodyCache.get(Math.min(detailScroll, bodyCache.size() - 1));
            boolean sameEntry = lastReadingCode != null && lastReadingCode.startsWith(entry.code() + ":");
            List<DetailLine> lines = new ArrayList<>();
            SiegeThreatScale.Level level = SiegeThreatScale.of(entry);
            int threatInk = dark ? level.accent() : level.paper();
            appendWrapped(lines, label("CÉDULA CONTROLADA", "CONTROLLED RECORD") + "  ·  "
                    + IntelPresentation.knownFields(entry, text) + "/6 " + label("CAMPOS", "FIELDS"), bodyWidth, accent);
            lines.add(blankLine());
            appendLedger(lines, label("AMENAZA", "THREAT"),
                    entry.threat() > 0 ? stars(entry.threat()) + "  " + level.label(spanish())
                            : label("SIN DATOS", "NO DATA"), bodyWidth, threatInk, muted);
            String hp = entry.hp();
            String compactHp = IntelPresentation.compactHp(hp);
            appendLedger(lines, label("FUERZA", "STRENGTH"), "HP " + IntelPresentation.hpLabel(hp, spanish())
                    + (IntelPresentation.unknown(hp) || compactHp.equals(hp) ? "" : "  [" + compactHp + "]")
                    + ("N/D".equals(entry.defense()) ? "" : "  DEF " + entry.defense()), bodyWidth, ink, muted);
            appendLedger(lines, label("ORIGEN", "ORIGIN"), text.origin(), bodyWidth, ink, muted);
            appendLedger(lines, label("ESTADO", "STATUS"), text.status(), bodyWidth, ink, muted);
            appendLedger(lines, label("ARMAMENTO", "ARMAMENT"), text.armament(), bodyWidth, ink, muted);
            appendLedger(lines, label("VARIANTES", "VARIANTS"), text.variants(), bodyWidth, ink, muted);
            appendLedger(lines, label("COBERTURA", "COVERAGE"),
                    IntelPresentation.coverageGrade(entry, text) + " · " + IntelPresentation.completeness(entry, text) + "%",
                    bodyWidth, ink, muted);
            lines.add(blankLine());
            appendWrapped(lines, label("NOTA DE REGISTRO", "RECORD NOTE"), bodyWidth, accent);
            appendWrapped(lines, registerNote(entry, text), bodyWidth, muted);
            lines.add(blankLine());
            appendWrapped(lines, label("PERFIL OPERATIVO", "OPERATIONAL PROFILE"), bodyWidth, accent);
            if (AgreementReport.applies(entry)) {
                for (String paragraph : text.description().split("\\n\\n")) {
                    int newline = paragraph.indexOf('\n');
                    if (newline >= 0) {
                        appendWrapped(lines, paragraph.substring(0, newline), bodyWidth, accent);
                        appendWrapped(lines, paragraph.substring(newline + 1), bodyWidth, ink);
                    } else appendWrapped(lines, paragraph, bodyWidth, ink);
                    lines.add(blankLine());
                }
            } else appendWrapped(lines, text.description(), bodyWidth, ink);
            relatedLines.clear();
            List<IntelRelated.Link> links = IntelRelated.of(entry, spanish());
            if (!links.isEmpty()) {
                lines.add(blankLine());
                appendWrapped(lines, label("CONSULTAR TAMBIÉN", "ALSO CONSULT"), bodyWidth, accent);
                for (IntelRelated.Link link : links) {
                    String linkText = SiegeTextFit.cutPlain("\u2192 " + link.label(), bodyWidth);
                    relatedLines.put(lines.size(), link);
                    lines.add(new DetailLine(FormattedCharSequence.forward(linkText,
                            net.minecraft.network.chat.Style.EMPTY), accent, linkText, 0));
                }
            }
            if (sameEntry && anchor != null) {
                for (int i = 0; i < lines.size(); i++) {
                    DetailLine line = lines.get(i);
                    if (line.source().equals(anchor.source()) && line.offset() <= anchor.offset()) detailScroll = i;
                }
            }
            bodyCache = List.copyOf(lines); bodyCacheKey = cacheKey;
        }
        List<DetailLine> lines = bodyCache;
        int lineHeight = SiegeConfig.comfortableReading ? 15 : 12;
        detailLineHeight = lineHeight;
        int visible = Math.max(1, (bodyBottom - detailBodyTop) / lineHeight);
        String readingKey = entry.code() + ":" + readingMode + ":" + spanish();
        if (!readingKey.equals(lastReadingCode)) {
            lastReadingCode = readingKey;
            detailScroll = READING_POSITIONS.getOrDefault(readingKey, 0);
        }
        maxDetailScroll = Math.max(0, lines.size() - visible);
        detailScroll = Math.max(0, Math.min(detailScroll, maxDetailScroll));
        g.enableScissor(bodyLeft, detailBodyTop, bodyRight - 6, bodyBottom);
        for (int i = detailScroll; i < Math.min(lines.size(), detailScroll + visible); i++) {
            DetailLine line = lines.get(i);
            int lineY = detailBodyTop + (i - detailScroll) * lineHeight;
            if (line.source().isEmpty()) g.fill(bodyLeft, lineY + lineHeight / 2, bodyLeft + Math.min(36, bodyWidth), lineY + lineHeight / 2 + 1, dark ? 0xFF625C54 : 0xFFB0A38E);
            // El concepto y los puntos de guía van en tinta suave; el dato sigue
            // justo después, en tinta firme y sin pisar el texto anterior.
            int textX = bodyLeft;
            if (!line.head().isEmpty()) {
                g.drawString(font, line.head(), textX, lineY, line.headColor(), false);
                textX += font.width(line.head());
            }
            g.drawString(font, line.value(), textX, lineY, line.color(), false);
            // Una referencia se subraya al pasar por encima: se ve que lleva a algún
            // sitio antes de pulsarla, sin añadir un botón en mitad del texto.
            IntelRelated.Link link = relatedLines.get(i);
            if (link != null && pointerX >= bodyLeft && pointerX < bodyRight - 6
                    && pointerY >= lineY && pointerY < lineY + lineHeight) {
                g.fill(textX, lineY + 9, bodyRight - 8, lineY + 10, accent);
                contextualHint = Component.literal(link.kind() == IntelRelated.Kind.BOARD
                        ? label("Abrir el tablero de amenazas", "Open the threat board")
                        : label("Llevar esta búsqueda a la otra sección", "Carry this search to the other section"));
            }
        }
        g.disableScissor();
        if (maxDetailScroll > 0) {
            int trackH = bodyBottom - detailBodyTop;
            int thumbH = Math.min(trackH, Math.max(10, trackH * visible / lines.size()));
            int thumbY = detailBodyTop + (trackH - thumbH) * detailScroll / maxDetailScroll;
            thumbTop = thumbY; thumbHeight = thumbH;
            boolean scrollHot = pointerX >= bodyRight - 7 && pointerX <= bodyRight + 2 && pointerY >= detailBodyTop && pointerY < bodyBottom;
            int scrollWidth = scrollHot || draggingScroll ? 5 : 4;
            g.fill(bodyRight - scrollWidth, detailBodyTop, bodyRight, bodyBottom, scrollHot ? 0x55413B32 : 0x33413B32);
            g.fill(bodyRight - scrollWidth, thumbY, bodyRight, thumbY + thumbH, accent);
            if (bodyRight - bodyLeft >= 90) {
                String percent = Math.round(detailScroll * 100.0F / maxDetailScroll) + "%";
                g.drawString(font, percent, bodyRight - font.width(percent), detailBodyTop - 11, muted, false);
            }
        }
        READING_POSITIONS.put(readingKey, detailScroll);
        readStart.visible = readEnd.visible = maxDetailScroll > 0;
        readStart.setX(bodyLeft); readEnd.setX(bodyLeft + 28);
        readStart.active = detailScroll > 0; readEnd.active = detailScroll < maxDetailScroll;
        String progress = maxDetailScroll == 0 || detailScroll == maxDetailScroll ? label("FIN DEL TEXTO", "END OF TEXT") : (detailScroll + 1) + "–" + Math.min(lines.size(), detailScroll + visible) + " / " + lines.size();
        g.drawString(font, progress, bodyRight - font.width(progress), bottom - 11, muted, false);
        if (maxDetailScroll > 0) {
            int progressW = Math.max(1, (bodyRight - bodyLeft) * detailScroll / maxDetailScroll);
            g.fill(bodyLeft, bottom - 3, bodyLeft + progressW, bottom - 2, accent);
        }

        long age = System.currentTimeMillis() - entryChangedAt;
        if (age < 230 && SiegeConfig.menuEffects && !SiegeConfig.reducedMotion) {
            int reveal = Math.round(availableWidth * age / 230F);
            g.fill(x, y, x + reveal, y + 2, 0xFFF0D28A);
        }
    }

    /** Alto de cada fila de la tira de clase, con su placa y su rótulo. */
    private static final int STRIP_ROW = 38;

    /** Una fila pulsable de la tira: la placa de la unidad y su código. */
    private record StripRow(String code, int x, int y, int w, int h) { }

    /**
     * Las otras unidades de la clase, en pequeño y en orden de archivo.
     *
     * No es una galería: es la misma lámina del expediente reducida a placa de
     * contacto, para reconocer de un vistazo a quién se parece la unidad abierta
     * y saltar a su ficha sin volver a la lista.
     */
    private void renderClassStrip(GuiGraphics g, int x, int y, int w, int height, int rows,
                                  int accent, int ink, int muted) {
        stripRows.clear();
        List<IntelEntry> files = filtered();
        if (rows < 1 || files.size() < 2 || w < 120) return;
        g.fill(x, y, x + w, y + 1, accent);
        String title = label("SU CLASE", "ITS CLASS") + " · " + files.size();
        g.drawString(font, SiegeTextFit.cutPlain(title, w), x, y + 4, muted, false);
        List<IntelEntry> others = new ArrayList<>();
        for (int step = 1; step <= files.size() && others.size() < rows; step++) {
            IntelEntry other = files.get((selected + step) % files.size());
            if (other.code().equals(files.get(Math.min(selected, files.size() - 1)).code())) continue;
            others.add(other);
        }
        int rowY = y + 14;
        for (IntelEntry other : others) {
            int thumbW = Math.min(72, Math.max(40, w / 5));
            int thumbH = thumbW * 9 / 16;
            int top = rowY + (STRIP_ROW - thumbH) / 2 - 1;
            boolean hot = pointerX >= x && pointerX < x + w && pointerY >= rowY && pointerY < rowY + STRIP_ROW;
            if (hot) g.fill(x, rowY, x + w, rowY + STRIP_ROW, 0x14503C24);
            drawPortraitThumb(g, other, x, top, thumbW, thumbH);
            SiegeTheme.frame(g, x, top, thumbW, thumbH, hot ? accent : 0x66544F48);
            String code = SiegeTextFit.cutPlain(other.code(), Math.max(20, w - thumbW - 8));
            g.drawString(font, code, x + thumbW + 6, rowY + 3, hot ? accent : muted, false);
            String name = SiegeTextFit.cutPlain(other.name(), Math.max(20, w - thumbW - 8));
            g.drawString(font, name, x + thumbW + 6, rowY + 13, hot ? 0xFFF1E2CF : ink, false);
            String grade = SiegeThreatScale.of(other).marks();
            int gradeW = font.width(grade);
            if (w - thumbW - 8 - font.width(code) > gradeW + 6)
                g.drawString(font, grade, x + w - gradeW, rowY + 4, muted, false);
            stripRows.add(new StripRow(other.code(), x, rowY, w, STRIP_ROW));
            rowY += STRIP_ROW;
        }
    }

    private void renderTacticalSummary(GuiGraphics g, IntelEntry entry, int x, int y, int w, int bottom, int ink, int muted, int accent) {
        if (bottom - y < 52) return;
        g.fill(x, y, x + w, y + 1, accent);
        IntelEntry.IntelText text = entry.text(spanish());
        int completeness = IntelPresentation.completeness(entry, text);
        boolean reported = AgreementReport.applies(entry);
        // «GRADO B · 67%» dice lo mismo que la frase larga y deja sitio al rótulo.
        String data = reported ? label("DATOS PARCIALES", "PARTIAL DATA")
                : label("GRADO " + IntelPresentation.coverageGrade(entry, text) + " · ", "GRADE "
                        + IntelPresentation.coverageGrade(entry, text) + " · ") + completeness + "%";
        int titleWidth = Math.max(24, w - font.width(data) - 10);
        g.drawString(font, font.width(label("ADVERTENCIA TÁCTICA", "TACTICAL ADVISORY")) <= titleWidth
                ? label("ADVERTENCIA TÁCTICA", "TACTICAL ADVISORY")
                : SiegeTextFit.cutPlain(label("ADVERTENCIA", "ADVISORY"), titleWidth), x, y + 5, accent, false);
        g.drawString(font, data, x + w - font.width(data), y + 5, muted, false);
        if (pointerX >= x + w - font.width(data) && pointerX < x + w && pointerY >= y && pointerY < y + 19)
            contextualHint = Component.literal(reported
                    ? label("Información incompleta: algunos datos pueden cambiar.", "Incomplete information: some details may change.")
                    : label("Resumen del expediente disponible.", "Summary of the available dossier."));
        int dataWidth = Math.max(1, (w - 2) * completeness / 100);
        g.fill(x, y + 16, x + w, y + 17, 0x33413B32);
        if (!reported) g.fill(x, y + 16, x + dataWidth, y + 17, accent);
        else for (int dash = 0; dash < w; dash += 8) g.fill(x + dash, y + 16, x + Math.min(w, dash + 4), y + 17, accent);
        String key = entry.code() + ":" + w + ":" + spanish();
        if (!key.equals(summaryCacheKey)) {
            summaryCache = List.copyOf(font.split(Component.literal(entry.text(spanish()).advisory()), Math.max(1, w - 12)));
            if (summaryCacheKey == null || !summaryCacheKey.startsWith(entry.code() + ":")) summaryScroll = 0; summaryCacheKey = key;
        }
        int visible = Math.max(1, (bottom - y - 40) / 11);
        summaryMax = Math.max(0, summaryCache.size() - visible);
        summaryScroll = Math.max(0, Math.min(summaryMax, summaryScroll));
        summaryX = x; summaryTop = y + 22; summaryRight = x + w; summaryBottom = bottom;
        g.enableScissor(x, summaryTop, x + w, bottom - 20);
        for (int i = summaryScroll; i < Math.min(summaryCache.size(), summaryScroll + visible); i++)
            g.drawString(font, summaryCache.get(i), x + 4, summaryTop + (i - summaryScroll) * 11, ink, false);
        g.disableScissor();
        summaryUp.visible = summaryDown.visible = summaryMax > 0;
        summaryUp.setX(x); summaryDown.setX(x + 28);
        summaryUp.setY(bottom - 17); summaryDown.setY(bottom - 17);
        summaryUp.active = summaryScroll > 0; summaryDown.active = summaryScroll < summaryMax;
        if (summaryMax > 0) {
            int trackBottom = bottom - 20;
            int trackHeight = Math.max(1, trackBottom - summaryTop);
            summaryThumbHeight = Math.min(trackHeight, Math.max(8, trackHeight * visible / summaryCache.size()));
            summaryThumbTop = summaryTop + (trackHeight - summaryThumbHeight) * summaryScroll / summaryMax;
            boolean scrollHot = pointerX >= x + w - 7 && pointerX <= x + w + 2 && pointerY >= summaryTop && pointerY < trackBottom;
            int scrollWidth = scrollHot || draggingSummary ? 4 : 3;
            g.fill(x + w - scrollWidth, summaryTop, x + w, trackBottom, scrollHot ? 0x55413B32 : 0x33413B32);
            g.fill(x + w - scrollWidth, summaryThumbTop, x + w, summaryThumbTop + summaryThumbHeight, accent);
            String range = (summaryScroll + 1) + "–" + Math.min(summaryCache.size(), summaryScroll + visible) + "/" + summaryCache.size();
            g.drawString(font, range, x + w - font.width(range), bottom - 12, muted, false);
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 0) {
            for (StripRow row : stripRows) {
                if (x >= row.x() && x < row.x() + row.w() && y >= row.y() && y < row.y() + row.h()) {
                    List<IntelEntry> files = filtered();
                    for (int i = 0; i < files.size(); i++) {
                        if (files.get(i).code().equals(row.code())) {
                            selectEntry(i);
                            return true;
                        }
                    }
                }
            }
        }
        if (button == 0 && !relatedLines.isEmpty() && x >= bodyLeft && x < bodyRight - 6
                && y >= detailBodyTop && y < bodyBottom) {
            int row = detailScroll + (int)((y - detailBodyTop) / Math.max(1, detailLineHeight));
            IntelRelated.Link link = relatedLines.get(row);
            if (link != null) {
                openRelated(link);
                return true;
            }
        }
        if (button == 0 && portraitW > 0 && x >= portraitX && x < portraitX + portraitW && y >= portraitY && y < portraitY + portraitH) {
            List<IntelEntry> files = filtered();
            if (!files.isEmpty()) { SiegeUiSounds.click(); minecraft.setScreen(new IntelPortraitScreen(this, files, selected)); return true; }
        }
        if (button == 0 && summaryMax > 0 && x >= summaryRight - 7 && x < summaryRight + 2
                && y >= summaryTop && y < summaryBottom - 20) {
            draggingSummary = true;
            summaryGrab = y >= summaryThumbTop && y < summaryThumbTop + summaryThumbHeight
                    ? (int)y - summaryThumbTop : summaryThumbHeight / 2;
            scrollSummaryTo(y);
            return true;
        }
        if (button == 0 && maxDetailScroll > 0 && x >= bodyRight - 7 && x < bodyRight + 2 && y >= detailBodyTop && y < bodyBottom) {
            draggingScroll = true;
            scrollGrab = y >= thumbTop && y < thumbTop + thumbHeight ? (int)y - thumbTop : thumbHeight / 2;
            scrollTo(y);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    /** Lleva la referencia a su sección, conservando la ficha y la posición. */
    private void openRelated(IntelRelated.Link link) {
        rememberSelection();
        SiegeUiSounds.confirm();
        switch (link.kind()) {
            case BOARD -> minecraft.setScreen(new SiegeThreatBoardScreen(this));
            case ARCHIVE -> {
                SiegeQueryDoors.carry(SiegeQueryDoors.Section.ARCHIVE, link.payload());
                minecraft.setScreen(new SiegeArchiveScreen(this));
            }
            case KNOWLEDGE -> {
                SiegeQueryDoors.carry(SiegeQueryDoors.Section.KNOWLEDGE, link.payload());
                minecraft.setScreen(new SiegeKnowledgeScreen(this));
            }
        }
    }

    private void scrollTo(double y) {
        detailScroll = (int)Math.round(Math.max(0, Math.min(1, (y - detailBodyTop - scrollGrab) / Math.max(1, bodyBottom - detailBodyTop - thumbHeight))) * maxDetailScroll);
    }

    private void scrollSummaryTo(double y) {
        int trackBottom = summaryBottom - 20;
        double fraction = (y - summaryTop - summaryGrab) / Math.max(1, trackBottom - summaryTop - summaryThumbHeight);
        summaryScroll = (int)Math.round(Math.max(0, Math.min(1, fraction)) * summaryMax);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (draggingSummary && button == 0) { scrollSummaryTo(y); return true; }
        if (draggingScroll && button == 0) { scrollTo(y); return true; }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        boolean handled = button == 0 && (draggingScroll || draggingSummary);
        if (button == 0) { draggingScroll = false; draggingSummary = false; }
        return super.mouseReleased(x, y, button) || handled;
    }

    private void appendWrapped(List<DetailLine> target, String value, int width, int color) {
        int offset = 0;
        for (FormattedCharSequence line : font.split(Component.literal(value), Math.max(24, width))) {
            target.add(new DetailLine(line, color, value, offset));
            int[] count = {0};
            line.accept((index, style, codePoint) -> { count[0] += Character.charCount(codePoint); return true; });
            offset += count[0];
        }
    }

    private DetailLine blankLine() {
        return new DetailLine(FormattedCharSequence.forward(" ", net.minecraft.network.chat.Style.EMPTY), 0x00000000, "", 0);
    }

    /**
     * Renglón de cédula: concepto en versales, puntos de guía y dato.
     *
     * Los expedientes de Intel se leían como párrafos con etiquetas —«ORIGEN: …»—
     * y no como una ficha de registro. Con puntos de guía el dato queda separado del
     * concepto, se localiza de un vistazo y la ficha entera se ordena como una
     * cédula: si el dato no cabe en el renglón, el concepto cierra la línea con
     * puntos y el dato baja sangrado, como en un formulario mecanografiado.
     */
    private void appendLedger(List<DetailLine> target, String concept, String value, int width, int color, int quiet) {
        String mark = concept.strip().toUpperCase(java.util.Locale.ROOT) + " ";
        boolean missing = IntelPresentation.unknown(value);
        String shown = missing ? label("SIN REGISTRO CONFIRMADO", "NO CONFIRMED RECORD")
                : value.strip().replace('\n', ' ');
        int dataColor = missing ? quiet : color;
        int dot = Math.max(2, font.width("."));
        int dots = (width - font.width(mark) - font.width(shown)) / dot - 1;
        if (dots >= 4) {
            String head = mark + ".".repeat(dots) + " ";
            target.add(new DetailLine(FormattedCharSequence.forward(shown, net.minecraft.network.chat.Style.EMPTY),
                    dataColor, concept + shown, 0, head, quiet));
            return;
        }
        String head = mark + ".".repeat(Math.max(2, (width - font.width(mark)) / dot));
        target.add(new DetailLine(FormattedCharSequence.forward(" ", net.minecraft.network.chat.Style.EMPTY),
                quiet, concept, 0, head, quiet));
        appendWrapped(target, "   " + shown, width, dataColor);
    }

    /**
     * Nota de registro: qué es la ficha y qué significa lo que falta.
     *
     * Un expediente de inteligencia explica su propia notación; antes el lector
     * veía «SIN REGISTRO CONFIRMADO» sin saber si era un hueco del archivo o un
     * dato que nadie había podido confirmar.
     */
    private String registerNote(IntelEntry entry, IntelEntry.IntelText text) {
        int known = IntelPresentation.knownFields(entry, text);
        String head = label("Clasificación: ", "Classification: ")
                + categoryFullName(entry.category()).toLowerCase(java.util.Locale.ROOT) + ". ";
        java.util.List<String> missing = IntelPresentation.missingFields(entry, text, spanish());
        String fields = known + label(" de 6 campos confirmados.", " of 6 fields confirmed.");
        if (!missing.isEmpty()) {
            fields += label(" Sin registro: ", " No record: ") + String.join(" · ", missing) + ".";
        }
        String agreement = AgreementReport.applies(entry)
                ? label(" El informe de acuerdo no verifica el contenido de esta ficha.",
                " The agreement report does not verify the content of this file.") : "";
        return head + fields + agreement;
    }

    private int accentInk(String category) {
        return switch (category) {
            case "ADVANCED" -> 0xFF245F86;
            case "TANK" -> 0xFF8A571B;
            case "BOSS" -> 0xFF91253A;
            case "ELITE" -> 0xFF70428E;
            case "SUPER-UNIT" -> 0xFF8A691F;
            case "UNKNOWN" -> 0xFF676158;
            default -> 0xFF8C302B;
        };
    }

    private int bossFrame(IntelEntry entry) {
        if (!entry.category().equals("BOSS") || !SiegeConfig.animatedIntel || SiegeConfig.reducedMotion || SiegeConfig.reduceFlashes) return 0;
        return Math.floorMod((int) (Math.max(0, System.currentTimeMillis() - entryChangedAt) / 450L), BOSS_FRAME_COUNT);
    }

    /**
     * Dibuja el registro visual.
     *
     * Cuando la unidad no tiene imagen, antes se estiraba una placa de 320x180
     * con el texto ya incrustado (y en un solo idioma): al pasar a 640x360 se veia
     * borrosa y repetia en ingles lo que la ficha ya dice. Ahora la placa es de
     * 640x360 sin texto y lo escribe esta pantalla, en el idioma activo y con el
     * codigo real en lugar de una frase inventada.
     */
    /**
     * La placa se monta como una copia de archivo: margen de papel, sombra y un
     * filete fino alrededor de la imagen. Antes era un rectángulo a sangre que
     * parecía una captura pegada en la ficha; con el margen se lee como una
     * fotografía revelada y archivada.
     */
    private void mountedPortrait(GuiGraphics g, IntelEntry entry, int x, int y, int w, int h,
                                 int accent, int ink, int muted) {
        if (w < 12 || h < 12) return;
        int margin = Math.max(2, Math.min(4, w / 70));
        boolean dark = SiegeConfig.darkIntelPaper;
        g.fill(x + 3, y + 3, x + w + 3, y + h + 3, 0x55000000);
        g.fill(x, y, x + w, y + h, dark ? 0xFF1F1B16 : 0xFFF8F2E8);
        drawPortrait(g, entry, x + margin, y + margin, w - margin * 2, h - margin * 2, accent, ink, muted);
        SiegeTheme.frame(g, x + margin - 1, y + margin - 1, w - margin * 2 + 2, h - margin * 2 + 2, 0x66544F48);
    }

    private void drawPortrait(GuiGraphics g, IntelEntry entry, int x, int y, int w, int h,
                              int accent, int ink, int muted) {
        ResourceLocation texture = portraitTexture(entry, bossFrame(entry));
        g.blit(texture, x, y, w, h, 0, 0, 640, 360, 640, 360);
        if (!SiegePortraits.isPlaceholder(texture)) return;
        // La placa deja libre la banda superior y el pie; el resto es reticula.
        int pad = Math.max(4, w / 34);
        int top = y + Math.max(9, h * 26 / 360);
        String header = SiegeTextFit.cutPlain(spanish() ? "REGISTRO VISUAL NOP" : "NOP VISUAL RECORD",
                Math.max(20, w - pad * 2));
        g.drawString(font, header, x + pad, top, accent, false);
        String code = SiegeTextFit.cutPlain(entry.code(), Math.max(16, w - pad * 2));
        int codeX = x + w - pad - font.width(code);
        if (codeX > x + pad + font.width(header) + 6) g.drawString(font, code, codeX, top, muted, false);

        // La placa dibuja dos hojas de contacto arriba y abajo: el aviso va en la
        // franja central, que queda libre a cualquier tamano.
        int boxTop = y + h * 146 / 360;
        int boxBottom = y + h * 206 / 360;
        String line1 = SiegeTextFit.cutPlain(spanish() ? "SIN REGISTRO VISUAL" : "NO VISUAL RECORD",
                Math.max(20, w - pad * 2));
        String line2 = SiegeTextFit.cutPlain(spanish() ? "No se recuperó imagen de esta unidad."
                        : "No image was recovered for this unit.",
                Math.max(20, w - pad * 2));
        int baseY = boxTop + (boxBottom - boxTop) / 2 - 10;
        g.drawString(font, line1, x + (w - font.width(line1)) / 2, baseY, ink, false);
        g.drawString(font, line2, x + (w - font.width(line2)) / 2, baseY + 12, muted, false);
    }

    /**
     * Placa de contacto de la tira: el centro del registro, no la escena entera.
     *
     * A 72x40 la lámina completa deja la unidad en unos pocos píxeles y no sirve
     * para reconocer a nadie; recortando el centro del original (siempre 16:9) la
     * figura ocupa la placa y se distingue de un vistazo.
     */
    private void drawPortraitThumb(GuiGraphics g, IntelEntry entry, int x, int y, int w, int h) {
        if (w < 8 || h < 8) return;
        ResourceLocation texture = portraitTexture(entry, bossFrame(entry));
        if (SiegePortraits.isPlaceholder(texture)) {
            g.fill(x, y, x + w, y + h, 0xFF2A2520);
            for (int dash = 0; dash < w; dash += 6)
                g.fill(x + dash, y + h / 2, x + Math.min(w, dash + 3), y + h / 2 + 1, 0xFF6B6454);
            return;
        }
        g.blit(texture, x, y, w, h, 160, 45, 320, 180, 640, 360);
    }

    private ResourceLocation portraitTexture(IntelEntry entry, int frame) {
        String image = entry.image();
        if (entry.category().equals("BOSS") && image != null && image.matches(".*[0-9]{2}$")) {
            image = image.substring(0, image.length() - 2) + String.format("%02d", frame);
        }
        return SiegePortraits.resolve(image);
    }

    private String readingLabel(int buttonWidth) {
        if (buttonWidth < 60) return readingMode ? label("FICHA", "FILE") : label("LEER", "READ");
        // «CON IMAGEN» no cabía en el botón y se leía «CON TMA»: el rótulo corto
        // dice lo mismo y entra a cualquier ancho.
        return readingMode ? label("IMAGEN", "IMAGE") : label("LECTURA", "READING");
    }

    private String categoryFullName(String value) {
        return switch (value) {
            case "UNIT" -> label("UNIDADES", "UNITS");
            case "ADVANCED" -> label("AVANZADOS", "ADVANCED");
            case "TANK" -> label("TANQUES", "TANKS");
            case "BOSS" -> label("JEFES", "BOSSES");
            case "ELITE" -> label("ÉLITES", "ELITES");
            case "SUPER-UNIT" -> label("SUPERUNIDADES", "SUPER-UNITS");
            case "UNKNOWN" -> label("DESCONOCIDO", "UNKNOWN");
            default -> value;
        };
    }

    private String categoryLabel(String value) {
        int count = IntelCatalog.count(value);
        return categoryLabel(value, count > 0 ? Integer.toString(count) : "");
    }

    /** Nombre y recuento; si no caben los dos queda el nombre, y la sigla solo como ultimo recurso. */
    private String categoryLabel(String value, String count) {
        String name = categoryFullName(value);
        int room = SiegeControlLayout.of(sidebarWidth - 20, false, false, 0).labelWidth();
        String full = count.isEmpty() ? name : name + " · " + count;
        if (font.width(full) <= room) return full;
        if (query.isBlank() && font.width(name) <= room) return name;
        if (value.equals("SUPER-UNIT")) return "SÚPER · " + count;
        return IntelPresentation.categoryCode(value) + " " + count;
    }

    private int categoryAccent(String value) {
        return IntelPresentation.accent(value);
    }

    private String stars(int count) {
        return "★".repeat(Math.max(0, count)) + "☆".repeat(Math.max(0, 5 - count));
    }

    @Override
    public void onClose() {
        rememberSelection();
        SiegeUiSounds.back();
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /**
     * Un renglón de la ficha.
     *
     * {@code head} es el prefijo del propio texto que se vuelve a pintar encima en
     * {@code headColor}: así un renglón de cédula muestra el concepto y los puntos
     * de guía en tinta suave y el dato en tinta firme sin partir el texto ni medir
     * cada tramo al dibujar.
     */
    private record DetailLine(FormattedCharSequence value, int color, String source, int offset,
                              String head, int headColor) {
        DetailLine(FormattedCharSequence value, int color, String source, int offset) {
            this(value, color, source, offset, "", 0);
        }
    }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
