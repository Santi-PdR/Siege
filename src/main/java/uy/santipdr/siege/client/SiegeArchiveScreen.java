package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Intel field manual for missions, casualty states and operational protocols. */
public final class SiegeArchiveScreen extends Screen {
    private final Screen parent;
    private SiegeArchiveData.Category category = SiegeArchiveData.Category.MISSIONS;
    private SiegeArchiveData.Entry entry;
    private List<SiegeArchiveData.Entry> entries = List.of();
    private final List<SiegeButton> rows = new ArrayList<>();
    private final List<SiegeButton> tabs = new ArrayList<>();
    private final List<Line> lines = new ArrayList<>();
    private final Map<String, Integer> positions = new HashMap<>();
    private SiegeGuideLayout layout;
    private EditBox search;
    private SiegeButton prevPage, nextPage, up, down;
    private int page, scroll, maxScroll, contentHeight, thumbY, thumbHeight, grab;
    private int totalEntries;
    private boolean dragging;
    private double wheelRemainder;
    private String query = "";

    /** Un renglón de la página: cuerpo, o epígrafe de apartado con su aire. */
    private record Line(int y, FormattedCharSequence text, String plain, int color, int spacing,
                        boolean heading) { }

    public SiegeArchiveScreen(Screen parent) {
        super(Component.literal("SIEGE // FIELD MANUAL"));
        this.parent = parent;
    }

    private boolean spanish() { return SiegeUiText.spanish(); }

    private String label(String spanish, String english) { return spanish() ? spanish : english; }
    private Component text(String spanish, String english) { return Component.literal(label(spanish, english)); }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        rows.clear();
        tabs.clear();
        dragging = false;
        layout = SiegeGuideLayout.of(width, height, SiegeArchiveData.Category.values().length);

        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, 64, 19,
                text("VOLVER", "BACK"), b -> onClose(), SiegeTheme.RED)
                .withShortcut("Esc").setCompactCenter(true));
        back.setTooltip(Tooltip.create(text("Vuelve a la biblioteca principal.", "Return to the main library.")));

        int i = 0;
        for (var value : SiegeArchiveData.Category.values()) {
            int slot = i++;
            int color = switch (value) {
                case MISSIONS -> SiegeTheme.GOLD;
                case CONDITIONS -> SiegeTheme.GREEN;
                case PROTOCOLS -> SiegeTheme.CYAN;
            };
            SiegeButton tab = new SiegeButton(
                    8 + slot % layout.columns() * (layout.tabWidth() + 4),
                    34 + slot / layout.columns() * 22,
                    layout.tabWidth(), 18,
                    Component.literal(value.title(spanish())), b -> {
                        if (value == category) return;
                        remember();
                        category = value;
                        entry = null;
                        page = scroll = 0;
                        // Keep the query while switching categories: the search
                        // field is global to this manual, not a per-tab draft.
                        refresh();
                        SiegeUiSounds.click();
                    }, color).setSelected(value == category);
            tab.setTooltip(Tooltip.create(Component.literal(value.title(spanish()) + " · Ctrl+" + (slot + 1))));
            tabs.add(addRenderableWidget(tab));
        }

        int searchWidth = Math.max(50, width - 48);
        search = new SiegeField(font, 8, layout.searchY(), searchWidth, 18,
                text("Buscar Intel", "Search Intel"));
        search.setHint(text("Buscar misión, estado o protocolo…", "Search mission, condition or protocol…"));
        search.setMaxLength(100);
        search.setValue(query);
        search.setResponder(value -> {
            remember();
            query = value;
            page = 0;
            refresh();
        });
        // El texto que llega de otra consulta entra ya escrito.
        String carried = SiegeQueryDoors.take(SiegeQueryDoors.Section.ARCHIVE);
        if (!carried.isBlank()) search.setValue(carried);
        addRenderableWidget(search);
        addRenderableWidget(new SiegeButton(width - 34, layout.searchY(), 26, 18, Component.literal("×"), b -> {
            search.setValue("");
            setFocused(search);
            SiegeUiSounds.click();
        }, SiegeTheme.RED).setCompactCenter(true)).setTooltip(Tooltip.create(text("Limpiar búsqueda", "Clear search")));

        int half = (layout.list().w() - 4) / 2;
        prevPage = addRenderableWidget(new SiegeButton(8, layout.footerY(), half, 18,
                Component.literal("←"), b -> turnPage(-1), SiegeTheme.RED).setCompactCenter(true));
        nextPage = addRenderableWidget(new SiegeButton(12 + half, layout.footerY(), layout.list().w() - half - 4, 18,
                Component.literal("→"), b -> turnPage(1), SiegeTheme.RED).setCompactCenter(true));
        prevPage.setTooltip(Tooltip.create(text("Página anterior", "Previous page")));
        nextPage.setTooltip(Tooltip.create(text("Página siguiente", "Next page")));

        var article = layout.article();
        up = addRenderableWidget(new SiegeButton(article.x(), layout.footerY(), 32, 18,
                Component.literal("↑"), b -> move(-Math.max(24, article.h() - 30)), SiegeTheme.GOLD).setCompactCenter(true));
        down = addRenderableWidget(new SiegeButton(article.x() + 36, layout.footerY(), 32, 18,
                Component.literal("↓"), b -> move(Math.max(24, article.h() - 30)), SiegeTheme.GOLD).setCompactCenter(true));
        up.setTooltip(Tooltip.create(text("Sube la lectura de la hoja · RePág salta al principio",
                "Scroll the sheet up · PgUp jumps to the top")));
        down.setTooltip(Tooltip.create(text("Baja la lectura de la hoja · AvPág salta al final",
                "Scroll the sheet down · PgDn jumps to the end")));

        refresh();
    }

    private void refresh() {
        totalEntries = SiegeArchiveData.entries(category, "", spanish()).size();
        entries = SiegeArchiveData.entries(category, query, spanish());
        if (entry == null || !entries.contains(entry)) entry = entries.isEmpty() ? null : entries.get(0);
        if (entry != null) page = Math.max(0, entries.indexOf(entry)) / layout.capacity();
        scroll = entry == null ? 0 : positions.getOrDefault(entry.id(), 0);
        int index = 0;
        for (SiegeButton tab : tabs) tab.setSelected(SiegeArchiveData.Category.values()[index++] == category);
        buildRows();
        buildArticle();
    }

    private void buildRows() {
        for (SiegeButton row : rows) {
            if (getFocused() == row) setFocused(null);
            removeWidget(row);
        }
        rows.clear();
        int start = page * layout.capacity();
        int end = Math.min(entries.size(), start + layout.capacity());
        for (int i = start; i < end; i++) {
            var item = entries.get(i);
            SiegeButton row = new SiegeButton(layout.list().x(), layout.list().y() + (i - start) * 24,
                    layout.list().w(), 20, Component.literal(item.title(spanish())), b -> {
                remember();
                entry = item;
                scroll = positions.getOrDefault(item.id(), 0);
                buildArticle();
                for (SiegeButton candidate : rows)
                    candidate.setSelected(candidate.getMessage().getString().equals(item.title(spanish())));
                SiegeUiSounds.click();
            }, sourceColor(item.source())).setSelected(item == entry).setTwoLine(true);
            row.setTooltip(Tooltip.create(Component.literal(item.source().label(spanish()) + " · " + item.title(spanish()))));
            rows.add(addRenderableWidget(row));
        }
        prevPage.active = page > 0;
        nextPage.active = end < entries.size();
    }

    private int sourceColor(SiegeArchiveData.Source source) {
        return switch (source) {
            case SIEGE -> SiegeTheme.GOLD;
            case DVN_REFERENCE -> SiegeTheme.GREEN;
            case MEDICAL -> SiegeTheme.CYAN;
        };
    }

    /** Plano del archivo: una ficha por entrada, agrupada por categoría. */
    private final List<int[]> planCells = new ArrayList<>();
    private int planCard = -1;
    private String planTip = "";
    /** Puertas a las otras consultas cuando la búsqueda no encuentra nada. */
    private final SiegeQueryDoors.Panel doors = new SiegeQueryDoors.Panel();
    private boolean titled;
    private int textTop;

    private void buildArticle() {
        lines.clear();
        contentHeight = 0;
        wheelRemainder = 0;
        dragging = false;
        if (entry == null) {
            maxScroll = scroll = 0;
            return;
        }

        titled = font.width(entry.title(spanish())) <= layout.article().w() - 28;
        if (titled) contentHeight = 36;
        else {
            addLine(entry.title(spanish()), SiegeTheme.GOLD, 12);
            addLine(entry.source().label(spanish()), sourceColor(entry.source()), 24);
        }
        textTop = contentHeight;

        // Los cuerpos del manual vienen escritos como un documento: un epígrafe en
        // mayúsculas y su párrafo. El epígrafe se compone como epígrafe —marca al
        // margen, filete y aire— y el párrafo queda como cuerpo.
        for (String paragraph : entry.body(spanish()).split("\n\n")) {
            if (paragraph.isBlank()) continue;
            int split = paragraph.indexOf('\n');
            if (split >= 0) {
                addHeading(paragraph.substring(0, split));
                addLine(paragraph.substring(split + 1), bodyInk(), 20);
            } else {
                addLine(paragraph, bodyInk(), 20);
            }
        }

        maxScroll = Math.max(0, contentHeight - Math.max(1, layout.article().h() - 16 - footH()));
        scroll = SiegeUiLayout.clampScroll(scroll, maxScroll);
    }

    private int bodyInk() { return SiegeConfig.highContrast ? 0xFFFFFFFF : SiegeTheme.INK; }

    /** Una pantalla de lectura, alineada al renglón para no cortar frases a medias. */
    private int readerStep() {
        int step = 12;
        return Math.max(step, Math.max(1, (layout.article().h() - 24) / step - 1) * step);
    }

    /**
     * Pie de página del documento: alto reservado para la procedencia.
     *
     * Un manual impreso no termina en la última línea del texto: lleva su fuente y
     * su hoja al pie. Se reserva el renglón para que el cuerpo no lo pise.
     */
    private int footH() {
        return entry != null && layout.article().h() >= 110 ? 13 : 0;
    }

    /** Procedencia al pie: de dónde sale la ficha y en qué hoja del fondo está. */
    private String footLine() {
        if (entry == null) return "";
        return label("FUENTE · ", "SOURCE · ") + entry.source().label(spanish())
                + " · " + entry.category().title(spanish())
                + " · " + label("HOJA ", "SHEET ") + (page + 1);
    }

    private void addLine(String value, int color, int after) {
        int wrap = Math.max(1, layout.article().w() - 28);
        for (var line : font.split(Component.literal(value), wrap)) {
            lines.add(new Line(contentHeight, line, value, color, 12, false));
            contentHeight += 12;
        }
        contentHeight += Math.max(0, after - 12);
    }

    /** Epígrafe de apartado: aire antes, el renglón y un poco de aire después. */
    private void addHeading(String value) {
        String clean = value.strip();
        if (clean.isEmpty()) return;
        contentHeight += 6;
        lines.add(new Line(contentHeight, Component.literal(clean).getVisualOrderText(), clean,
                sourceColor(entry.source()), 12, true));
        contentHeight += 11 + 5;
    }

    private void remember() {
        if (entry != null) positions.put(entry.id(), scroll);
    }

    /** Ultima pagina de la lista, con la capacidad real de la grilla. */
    private int lastPage() {
        return Math.max(0, (entries.size() - 1) / Math.max(1, layout.capacity()));
    }

    private void turnPage(int step) {
        int maxPage = lastPage();
        int next = Math.max(0, Math.min(maxPage, page + step));
        if (next == page) return;
        page = next;
        buildRows();
        SiegeUiSounds.click();
    }

    private void move(int amount) {
        scroll = SiegeUiLayout.clampScroll(scroll + amount, maxScroll);
        remember();
    }

    @Override
    public void tick() { if (search != null) search.tick(); }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying();
        SiegeScreenChrome.renderDesk(g, width, height);

        String rawTitle = label("MANUAL DE CAMPO", "FIELD MANUAL");
        String count = entries.size() + "/" + totalEntries + " " + label("REGISTROS", "RECORDS");

        var article = layout.article();
        int accent = entry == null ? SiegeTheme.GOLD : sourceColor(entry.source());
        SiegeScreenChrome.renderLetterhead(g, this, width, 80, width - 10, rawTitle, count, accent);
        SiegeDocument.sheet(g, article.x(), article.y(), article.w(), article.h(),
                SiegeNavigationModel.Section.FIELD_MANUAL, accent);
        // La franja del manual queda fija arriba: mientras se recorre el articulo
        // se sigue sabiendo que documento se esta leyendo y en que lugar del fondo.
        SiegeDocument.banner(g, article.x() + 8, article.y() + 7, article.w() - 16,
                SiegeDocument.of(SiegeNavigationModel.Section.FIELD_MANUAL).kind(),
                entry == null ? "" : SiegeDocument.folio(SiegeNavigationModel.Section.FIELD_MANUAL,
                        entries.indexOf(entry) + 1, entries.size()),
                entry == null ? "" : label("HOJA " + (page + 1), "SHEET " + (page + 1)), accent);
        int bodyFloor = article.bottom() - 2 - footH();
        g.enableScissor(article.x() + 2, article.y() + 21, article.right() - 2, bodyFloor);
        if (entry == null) {
            String empty = label("SIN COINCIDENCIAS · Prueba otra palabra o categoría",
                    "NO MATCHES · Try another word or category");
            g.drawString(font, SiegeTextFit.cutPlain(empty, article.w() - 16),
                    article.x() + 8, article.y() + 22, SiegePaper.muted(), false);
            doors.render(g, font, article.x() + 8, article.y() + 38, article.w() - 16, query,
                    SiegeQueryDoors.Section.ARCHIVE, true, mouseX, mouseY);
        } else {
            int first = article.y() + 21 + textTop - scroll;
            if (first < article.y()) first += (article.y() - first + 11) / 12 * 12 - 12;
            SiegePaper.ruled(g, article.x() + 8, first, article.w() - 28, bodyFloor, 12);
            if (titled && scroll < 36) SiegePaper.title(g, article.x() + 8, article.y() + 21 - scroll, article.w() - 28,
                    entry.title(spanish()), entry.source().label(spanish()), accent);
            for (Line line : lines) {
                int y = article.y() + 21 + line.y() - scroll;
                if (y + 12 < article.y() || y >= bodyFloor) continue;
                if (line.heading()) {
                    SiegePaper.subhead(g, article.x() + 8, y, article.w() - 28, line.plain(), line.color());
                } else {
                    g.drawString(font, line.text(), article.x() + 8, y, SiegePaper.tint(line.color()), false);
                }
            }
        }
        g.disableScissor();
        if (footH() > 0) SiegePaper.provenance(g, article.x() + 8, article.bottom() - 12,
                article.w() - 28, footLine(), accent);

        up.active = scroll > 0;
        down.active = scroll < maxScroll;
        if (maxScroll > 0) {
            int track = Math.max(1, article.h() - 8);
            thumbHeight = SiegeUiLayout.scrollThumb(track, contentHeight);
            thumbY = article.y() + 4 + (track - thumbHeight) * scroll / maxScroll;
            g.fill(article.right() - 7, article.y() + 4, article.right() - 3, article.bottom() - 4, SiegePaper.rule());
            g.fill(article.right() - 7, thumbY, article.right() - 3, thumbY + thumbHeight, SiegePaper.tint(accent));
        }

        renderPlan(g, mouseX, mouseY);

        super.render(g, mouseX, mouseY, partialTick);
        if (planCard >= 0 && !planTip.isBlank())
            g.renderTooltip(font, Component.literal(planTip), mouseX, mouseY);

        SiegeUiSounds.updateHover(children());
    }

    /**
     * Plano del fondo: las ocho fichas del manual en su categoría.
     *
     * La lista de la izquierda solo enseña la página en curso y, con dos o tres
     * entradas por categoría, dejaba media columna vacía. El plano ocupa ese hueco
     * con el fondo entero —tres renglones, una casilla por ficha— y sirve para
     * saltar sin pasar por las pestañas ni por las flechas.
     */
    private void renderPlan(GuiGraphics g, int mouseX, int mouseY) {
        planCells.clear();
        planCard = -1;
        planTip = "";
        var list = layout.list();
        int top = list.y() + Math.min(layout.capacity(), Math.max(1, entries.size())) * 24 + 6;
        int room = list.bottom() - 6 - top;
        if (room < 46) return;
        int accent = SiegeTheme.GOLD;
        String planTitle = label("PLANO DEL FONDO", "FLOOR PLAN");
        if (2 + font.width(planTitle) + 10 + font.width("00 " + label("FICHAS", "CARDS")) > list.w())
            planTitle = label("PLANO", "PLAN");
        g.drawString(font, planTitle, list.x() + 2, top, SiegeTheme.MUTED, false);
        String total = SiegeArchiveData.total() + label(" FICHAS", " CARDS");
        // En una columna estrecha el recuento se omite: el rótulo manda.
        if (2 + font.width(planTitle) + 10 + font.width(total) <= list.w() - 2)
            g.drawString(font, total, list.x() + list.w() - 2 - font.width(total), top, SiegeTheme.MUTED, false);
        g.fill(list.x() + 2, top + 11, list.x() + list.w() - 2, top + 12, 0x66A99C86);
        int y = top + 16;
        int step = 13;
        int cellW = 7;
        for (SiegeArchiveData.Category value : SiegeArchiveData.Category.values()) {
            if (y + 10 > top + room) break;
            List<SiegeArchiveData.Entry> cards = SiegeArchiveData.entries(value, "", spanish());
            g.drawString(font, font.width(value.title(spanish())) > 62
                            ? SiegeTextFit.cut(value.title(spanish()), 62) : value.title(spanish()),
                    list.x() + 2, y, value == category ? SiegeTheme.INK : SiegeTheme.MUTED, false);
            int cx = list.x() + 70;
            for (int i = 0; i < cards.size(); i++) {
                if (cx + cellW > list.x() + list.w() - 4) break;
                var card = cards.get(i);
                boolean here = card == entry;
                boolean hot = mouseX >= cx - 2 && mouseX < cx + cellW + 2 && mouseY >= y - 3 && mouseY < y + 10;
                if (here) g.fill(cx - 2, y - 3, cx + cellW + 2, y + 10, SiegeTheme.INK);
                else if (hot) g.fill(cx - 2, y - 3, cx + cellW + 2, y + 10, 0x66A99C86);
                g.fill(cx, y, cx + cellW, y + 7, sourceColor(card.source()));
                planCells.add(new int[] {cx, y, value.ordinal(), i, here ? 1 : 0});
                if (hot) {
                    planCard = planCells.size() - 1;
                    planTip = card.title(spanish()) + " · " + card.source().label(spanish());
                }
                cx += cellW + 4;
            }
            String more = cards.isEmpty() ? label("SIN FICHAS", "NO CARDS") : String.valueOf(cards.size());
            g.drawString(font, more, cx + 2, y, SiegeTheme.MUTED, false);
            y += step;
        }
    }

    /** Casilla del plano bajo el puntero, o -1. */
    private int planAt(double x, double y) {
        for (int i = 0; i < planCells.size(); i++) {
            int[] cell = planCells.get(i);
            if (x >= cell[0] - 2 && x < cell[0] + 9 && y >= cell[1] - 3 && y < cell[1] + 10) return i;
        }
        return -1;
    }

    /** Abre la ficha señalada en el plano, cambiando de categoría si hace falta. */
    private void openPlanCard(int cell) {
        int[] target = planCells.get(cell);
        SiegeArchiveData.Category next = SiegeArchiveData.Category.values()[target[2]];
        SiegeArchiveData.Entry card = SiegeArchiveData.entries(next, "", spanish()).get(target[3]);
        remember();
        if (next != category) {
            category = next;
            page = scroll = 0;
        }
        entry = card;
        scroll = positions.getOrDefault(card.id(), 0);
        refresh();
        SiegeUiSounds.click();
    }

    /**
     * Teclado: flechas para leer el articulo, AvPag/RePag para avanzar de pagina,
     * Inicio/Fin para los extremos.
     *
     * El manual ya tenia botones para todo esto; el teclado faltaba y es lo
     * primero que prueba cualquiera que lee un texto largo.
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
        if ((modifiers & org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL) != 0
                && keyCode >= org.lwjgl.glfw.GLFW.GLFW_KEY_1
                && keyCode < org.lwjgl.glfw.GLFW.GLFW_KEY_1 + SiegeArchiveData.Category.values().length) {
            SiegeArchiveData.Category next = SiegeArchiveData.Category.values()[keyCode - org.lwjgl.glfw.GLFW.GLFW_KEY_1];
            if (next != category) {
                remember();
                category = next;
                entry = null;
                page = scroll = 0;
                refresh();
                SiegeUiSounds.category();
            }
            return true;
        }
        SiegeListKeys.Action action = SiegeListKeys.action(keyCode, modifiers);
        if (action == SiegeListKeys.Action.NONE) return super.keyPressed(keyCode, scanCode, modifiers);
        // AvPág/RePág acompañan la lectura antes que cambiar de ficha: mientras
        // quede hoja por delante avanzan una pantalla de texto y solo al llegar
        // al extremo pasan la página del fondo. Inicio/Fin van a los extremos.
        if (action == SiegeListKeys.Action.PAGE_UP || action == SiegeListKeys.Action.FIRST) {
            if (scroll > 0) scroll = action == SiegeListKeys.Action.FIRST ? 0 : Math.max(0, scroll - readerStep());
            else if (page > 0) turnPage(-1);
            return true;
        }
        if (action == SiegeListKeys.Action.PAGE_DOWN || action == SiegeListKeys.Action.LAST) {
            if (scroll < maxScroll) scroll = action == SiegeListKeys.Action.LAST ? maxScroll
                    : Math.min(maxScroll, scroll + readerStep());
            else if (page < lastPage()) turnPage(1);
            return true;
        }
        int step = Math.max(12, font.lineHeight + 2);
        move(action == SiegeListKeys.Action.NEXT ? step : -step);
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        if (!Double.isFinite(delta) || delta == 0) return false;
        if (layout.list().contains(x, y)) {
            turnPage(delta > 0 ? -1 : 1);
            return true;
        }
        if (layout.article().contains(x, y) && maxScroll > 0) {
            wheelRemainder += Math.max(-5, Math.min(5, delta)) * 24;
            int amount = (int)wheelRemainder;
            wheelRemainder -= amount;
            move(-amount);
            return true;
        }
        return super.mouseScrolled(x, y, delta);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && SiegeQueryDoors.openFrom(this, doors, x, y, query)) return true;
        if (button == 0) {
            int cell = planAt(x, y);
            if (cell >= 0) {
                openPlanCard(cell);
                return true;
            }
        }
        var article = layout.article();
        if (button == 0 && maxScroll > 0 && x >= article.right() - 10 && x < article.right()
                && y >= article.y() + 4 && y < article.bottom() - 4) {
            dragging = true;
            grab = y >= thumbY && y < thumbY + thumbHeight ? (int)y - thumbY : thumbHeight / 2;
            drag(y);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    private void drag(double y) {
        if (!Double.isFinite(y)) return;
        var article = layout.article();
        double fraction = (y - article.y() - 4 - grab) / Math.max(1, article.h() - 8 - thumbHeight);
        scroll = (int)Math.round(Math.max(0, Math.min(1, fraction)) * maxScroll);
        remember();
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button == 0 && dragging) {
            drag(y);
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        boolean handled = button == 0 && dragging;
        if (button == 0) dragging = false;
        return handled || super.mouseReleased(x, y, button);
    }

    @Override
    public void onClose() {
        SiegeUiSounds.back();
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
