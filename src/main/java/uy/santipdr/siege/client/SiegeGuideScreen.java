package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import uy.santipdr.siege.SiegeMod;

/**
 * Biblioteca de referencia: un solo lugar para todo lo que no es un expediente.
 *
 * Hasta 5.66 esto eran tres puertas del menu (ARCHIVO, ARSENAL y BRIEFING) con
 * tres navegaciones distintas para el mismo tipo de material: texto del mundo,
 * equipo y el recorrido de entrada. En 5.67 se juntan en una sola pantalla con
 * seis secciones arriba: ENTRADA (el antiguo briefing, ahora resuelto contra el
 * conocimiento actual), ARCHIVO, OPERACIONES, DIFICULTAD, CRÓNICAS e
 * INSPIRACIÓN, más OBJETOS para el antiguo arsenal. Los expedientes de unidades
 * siguen en IntelScreenV3: ahí el material es una ficha por amenaza y no un
 * artículo de referencia. El Manual de Campo (misiones, estados y protocolos)
 * deja de ser una ventana aparte en 5.67: entra como última sección de esta
 * misma biblioteca, que era su lugar natural.
 */
public final class SiegeGuideScreen extends Screen {
    public enum Mode { LIBRARY }

    private static final String BRIEFING_PREFIX = "briefing:";
    private final Screen parent;
    private final Mode mode;
    private SiegeGuideData.Category category;
    /** MANUAL es una seccion de esta pantalla, no una categoria de datos. */
    private boolean manual;
    private SiegeArchiveData.Category manualCategory = SiegeArchiveData.Category.MISSIONS;
    private SiegeGuideData.Entry entry;
    private List<SiegeGuideData.Entry> entries = List.of();
    private final List<SiegeButton> entryButtons = new ArrayList<>();
    private final List<SiegeButton> tabButtons = new ArrayList<>();
    private final List<Block> blocks = new ArrayList<>();
    private final Map<String, Integer> positions = new HashMap<>();
    /** Posiciones de los bloques del expediente, en orden de lectura. */
    private final List<Integer> sectionAnchors = new ArrayList<>();
    private final List<String> sectionNames = new ArrayList<>();
    private final Set<String> revealed = new HashSet<>();
    private final Map<String, ResourceLocation> textures = new HashMap<>();
    private EditBox search;
    private String query = "";
    private SiegeGuideLayout layout;
    private SiegeButton prevPage, nextPage, up, down, pictures, reel, reveal;
    private int page, scroll, maxScroll, contentHeight, thumbY, thumbHeight, grab;
    private boolean dragging;
    private double wheelRemainder;
    private record Block(int y, int h, FormattedCharSequence line, int color, SiegeGuideData.Art art) { }

    public SiegeGuideScreen(Screen parent) { this(parent, SiegeGuideData.Category.BRIEFING); }

    /** Abre la biblioteca directamente en el Manual de Campo. */
    public SiegeGuideScreen(Screen parent, boolean fieldManual) {
        this(parent, SiegeGuideData.Category.BRIEFING);
        this.manual = fieldManual;
    }

    /** Abre la biblioteca directamente en una seccion. */
    public SiegeGuideScreen(Screen parent, SiegeGuideData.Category section) {
        super(Component.literal("SIEGE"));
        this.parent = parent;
        this.mode = Mode.LIBRARY;
        this.category = section == null ? SiegeGuideData.Category.BRIEFING : section;
        this.manual = false;
    }



    /**
     * Una sola lista de secciones para la biblioteca.
     *
     * ENTRADA no es una categoría de datos: se arma con el recorrido de
     * SiegeBriefingScreen resuelto contra el conocimiento actual, así que lo que
     * se lee aquí es siempre la misma fuente que usa el resto del cliente.
     */
    private List<SiegeGuideData.Category> categories() {
        return List.of(SiegeGuideData.Category.BRIEFING, SiegeGuideData.Category.LORE,
                SiegeGuideData.Category.OPERATIONS, SiegeGuideData.Category.DIFFICULTY,
                SiegeGuideData.Category.CHRONICLES, SiegeGuideData.Category.INSPIRATIONS,
                SiegeGuideData.Category.ITEMS);
    }

    /**
     * Cambia el bloque del manual (Misiones, Estados, Protocolos).
     *
     * El manual son tres listas distintas y en la biblioteca comparten una sola
     * pestana: la tecla M las recorre sin salir de la pantalla ni recuperar la
     * ventana que se elimino. El titulo de la pestana muestra cual esta activa.
     */
    private void cycleManual() {
        if (!manual) return;
        SiegeArchiveData.Category[] values = SiegeArchiveData.Category.values();
        int next = (manualCategory.ordinal() + 1) % values.length;
        remember();
        manualCategory = values[next];
        entry = null;
        page = scroll = 0;
        refreshEntries();
        SiegeUiSounds.category();
    }

    /** Secciones dibujadas como pestañas: las siete familias mas el manual. */
    private static int sections() { return SiegeGuideData.Category.values().length + 1; }

    /** Nombre de la pestaña del manual, con su categoria dentro. */
    private String manualTitle() {
        return label("MANUAL", "MANUAL") + " · " + manualCategory.title(spanish());
    }

    /** Entradas sintéticas del recorrido de entrada. */
    private List<SiegeGuideData.Entry> briefingEntries() {
        List<SiegeGuideData.Entry> out = new ArrayList<>();
        List<String> steps = SiegeBriefingScreen.steps();
        for (int i = 0; i < steps.size(); i++) {
            SiegeKnowledgeData.Entry entry = SiegeKnowledgeRegistry.get(steps.get(i));
            if (entry == null) continue;
            String number = String.format("%02d", i + 1);
            out.add(new SiegeGuideData.Entry(BRIEFING_PREFIX + steps.get(i), SiegeGuideData.Category.BRIEFING,
                    number + " · " + entry.title(true), number + " · " + entry.title(false),
                    entry.summary(true) + "\n\n" + entry.body(true),
                    entry.summary(false) + "\n\n" + entry.body(false), List.of(), false));
        }
        return out;
    }

    private boolean spanish() { return SiegeUiText.spanish(); }

    private String label(String spanish, String english) { return spanish() ? spanish : english; }
    private Component text(String spanish, String english) { return Component.literal(label(spanish, english)); }

    @Override protected void init() {
        SiegeUiSounds.resetHover();
        SiegeKeyHints.reset();
        entryButtons.clear(); tabButtons.clear(); dragging = false;
        // Ocho pestanas: las siete familias de datos mas el Manual de Campo, que
        // era una ventana aparte hasta 5.67.
        layout = SiegeGuideLayout.of(width, height, sections());
        addRenderableWidget(new SiegeButton(8, 7, 64, 19, text("VOLVER", "BACK"), b -> onClose(), SiegeTheme.RED).setCompactCenter(true));

        int i = 0;
        List<SiegeGuideData.Category> available = categories();
        for (var value : available) {
            int slot = i++;
            SiegeButton tab = new SiegeButton(8 + slot % layout.columns() * (layout.tabWidth() + 4),
                    layout.tabY(slot), layout.tabWidth(), layout.tabHeight(), Component.literal(value.title(spanish())), b -> {
                if (value == category && !manual) return;
                remember(); manual = false; category = value; entry = null; page = scroll = 0; query = "";
                search.setValue(""); refreshEntries(); SiegeUiSounds.category();
            }, value == SiegeGuideData.Category.CHRONICLES ? SiegeTheme.GOLD : SiegeTheme.RED).setSelected(value == category && !manual);
            tab.setTooltip(Tooltip.create(Component.literal(value.title(spanish()))));
            tabButtons.add(addRenderableWidget(tab));
        }
        {
            int slot = i;
            SiegeButton tab = new SiegeButton(8 + slot % layout.columns() * (layout.tabWidth() + 4),
                    layout.tabY(slot), layout.tabWidth(), layout.tabHeight(),
                    Component.literal(manualTitle()), b -> {
                if (manual) return;
                remember(); manual = true; entry = null; page = scroll = 0; query = "";
                search.setValue(""); refreshEntries(); SiegeUiSounds.category();
            }, SiegeTheme.GOLD).setSelected(manual);
            tab.setTooltip(Tooltip.create(text(
                    "Misiones, estados de trauma y protocolos operativos. M cambia el bloque.",
                    "Missions, trauma states and operational protocols. M changes the block.")));
            tabButtons.add(addRenderableWidget(tab));
        }

        search = new EditBox(font, 8, layout.searchY(), width - 48, 18,
                text("Buscar en la biblioteca", "Search the library"));
        search.setHint(text("Buscar en esta sección…", "Search this section…"));
        search.setMaxLength(80); search.setValue(query);
        search.setResponder(value -> { remember(); query = value; page = 0; refreshEntries(); });
        addRenderableWidget(search);
        addRenderableWidget(new SiegeButton(width - 34, layout.searchY(), 26, 18, Component.literal("×"), b -> {
            search.setValue(""); setFocused(search); SiegeUiSounds.click();
        }, SiegeTheme.RED).setCompactCenter(true)).setTooltip(Tooltip.create(text("Limpiar búsqueda", "Clear search")));

        int half = (layout.list().w() - 4) / 2;
        prevPage = addRenderableWidget(new SiegeButton(8, layout.footerY(), half, 18, Component.literal("←"), b -> turnPage(-1), SiegeTheme.RED).setCompactCenter(true));
        nextPage = addRenderableWidget(new SiegeButton(12 + half, layout.footerY(), layout.list().w() - half - 4, 18, Component.literal("→"), b -> turnPage(1), SiegeTheme.RED).setCompactCenter(true));
        prevPage.setTooltip(Tooltip.create(text("Página anterior · Inicio al principio", "Previous page · Home for the start")));
        nextPage.setTooltip(Tooltip.create(text("Página siguiente · Av Pág al final", "Next page · Page Down for the end")));

        var a = layout.article();
        up = addRenderableWidget(new SiegeButton(a.x(), layout.footerY(), 24, 18, Component.literal("↑"), b -> move(-Math.max(11, a.h() - 22)), SiegeTheme.GOLD).setCompactCenter(true));
        down = addRenderableWidget(new SiegeButton(a.x() + 28, layout.footerY(), 24, 18, Component.literal("↓"), b -> move(Math.max(11, a.h() - 22)), SiegeTheme.GOLD).setCompactCenter(true));
        up.setTooltip(Tooltip.create(text("Subir lectura · flechas o Re Pág", "Scroll reading up · arrows or Page Up")));
        down.setTooltip(Tooltip.create(text("Bajar lectura · flechas o Av Pág", "Scroll reading down · arrows or Page Down")));

        int mediaX = a.x() + 56;
        int availableMedia = Math.max(1, a.w() - 56);
        int imageW = Math.min(82, Math.max(48, availableMedia / 2 - 2));
        pictures = addRenderableWidget(new SiegeButton(mediaX, layout.footerY(), imageW, 18,
                text("IMÁGENES", "IMAGES"), b -> openImage(0), SiegeTheme.GOLD).setCompactCenter(true));
        pictures.setTooltip(Tooltip.create(text("Abrir evidencia visual a tamaño completo", "Open visual evidence at full size")));

        int reelX = mediaX + imageW + 4;
        int reelW = Math.max(1, Math.min(74, a.x() + a.w() - reelX));
        reel = addRenderableWidget(new SiegeButton(reelX, layout.footerY(), reelW, 18,
                text("REEL", "REEL"), b -> openReel(), SiegeTheme.CYAN).withIcon("image").setCompactCenter(true));
        reel.setTooltip(Tooltip.create(text(
                "Reproducir la secuencia de evidencia recuperada del video.",
                "Play the evidence sequence recovered from the supplied video.")));

        reveal = addRenderableWidget(new SiegeButton(a.x() + 6, a.y() + Math.min(21, a.h() - 20), Math.max(1, a.w() - 20), 18,
                text("MOSTRAR SPOILERS", "SHOW SPOILERS"), b -> {
            if (entry == null) return;
            revealed.add(entry.id()); scroll = 0; buildArticle(); SiegeUiSounds.confirm();
        }, SiegeTheme.GOLD).setCompactCenter(true));
        refreshEntries();
    }

    private boolean locked() { return entry != null && entry.spoiler() && !revealed.contains(entry.id()); }
    private void remember() { if (entry != null) positions.put(entry.id(), scroll); }

    private void refreshEntries() {
        List<SiegeGuideData.Entry> merged;
        if (manual) {
            merged = new ArrayList<>();
            for (SiegeArchiveData.Entry item : SiegeArchiveData.entries(manualCategory, query, spanish())) {
                merged.add(new SiegeGuideData.Entry("archive:" + item.id(), SiegeGuideData.Category.ITEMS,
                        item.title(spanish()), item.title(false),
                        item.source().label(spanish()) + "\n\n" + item.body(spanish()),
                        item.source().label(false) + "\n\n" + item.body(false), List.of(), false));
            }
        } else if (category == SiegeGuideData.Category.BRIEFING) {
            merged = new ArrayList<>();
            String q = SiegeOperationsIndex.normalize(query);
            for (SiegeGuideData.Entry item : briefingEntries()) {
                String haystack = SiegeOperationsIndex.normalize(item.title(spanish()) + " " + item.body(spanish()));
                if (q.isBlank() || haystack.contains(q)) merged.add(item);
            }
        } else {
            merged = new ArrayList<>(SiegeGuideSupplemental.entries(category, query, spanish()));
            merged.addAll(SiegeGuideData.entries(category, query, spanish()));
        }
        entries = List.copyOf(merged);
        if (entry == null || !entries.contains(entry)) entry = entries.isEmpty() ? null : entries.get(0);
        if (entry != null) page = entries.indexOf(entry) / layout.capacity();
        scroll = entry == null ? 0 : positions.getOrDefault(entry.id(), 0);
        List<SiegeGuideData.Category> available = categories();
        for (int i = 0; i < tabButtons.size(); i++) {
            boolean last = i == tabButtons.size() - 1;
            tabButtons.get(i).setSelected(last ? manual
                    : !manual && i < available.size() && available.get(i) == category);
        }
        if (manual) tabButtons.get(tabButtons.size() - 1).setMessage(Component.literal(manualTitle()));
        if (manual) pictures.active = false;
        buildList(); buildArticle();
    }

    /**
     * Donde coincide el texto buscado dentro de una entrada.
     *
     * Se informa el campo, no la posicion: lo que el jugador necesita saber es
     * si el expediente habla del tema desde el titulo o solo de pasada.
     */
    private String matchBadge(SiegeGuideData.Entry item) {
        String q = SiegeOperationsIndex.normalize(query);
        if (q.isBlank()) return "";
        boolean inTitle = SiegeOperationsIndex.normalize(item.title(spanish())).contains(q);
        boolean inBody = SiegeOperationsIndex.normalize(item.body(spanish())).contains(q);
        if (inTitle && inBody) return label("T+T", "T+T");
        if (inTitle) return label("T", "T");
        return label("TXT", "TXT");
    }

    private void turnPage(int step) {
        int next = Math.max(0, Math.min(Math.max(0, (entries.size() - 1) / layout.capacity()), page + step));
        if (next == page) return;
        page = next; buildList(); SiegeUiSounds.click();
    }

    private void buildList() {
        for (SiegeButton button : entryButtons) {
            if (getFocused() == button) setFocused(null);
            removeWidget(button);
        }
        entryButtons.clear();
        for (int i = page * layout.capacity(); i < Math.min(entries.size(), (page + 1) * layout.capacity()); i++) {
            var item = entries.get(i);
            // Con una busqueda activa, cada fila dice donde coincide: un
            // expediente puede aparecer por su titulo o solo por su texto, y sin
            // la marca el jugador abre fichas a ciegas.
            String rowLabel = item.title(spanish());
            SiegeButton button = new SiegeButton(layout.list().x(), layout.list().y() + (i % layout.capacity()) * 24,
                    layout.list().w(), 20, Component.literal(rowLabel), b -> {
                remember(); entry = item; scroll = positions.getOrDefault(item.id(), 0); buildArticle();
                for (SiegeButton row : entryButtons) row.setSelected(row.getMessage().getString().equals(item.title(spanish())));
                SiegeUiSounds.selection();
            }, category == SiegeGuideData.Category.ITEMS ? SiegeTheme.GOLD : SiegeTheme.RED)
                    .setSelected(item == entry)
                    // La marca de coincidencia comparte la fila: se aparta a la
                    // derecha para que el titulo no se corte a mitad de palabra.
                    .withBadge(query.isBlank() ? "" : matchBadge(item));
            button.setTooltip(Tooltip.create(Component.literal(item.title(spanish()))));
            entryButtons.add(addRenderableWidget(button));
        }
        prevPage.active = page > 0;
        nextPage.active = (page + 1) * layout.capacity() < entries.size();
    }

    private void lines(String value, int color) {
        for (var line : font.split(Component.literal(value), Math.max(1, layout.article().w() - 26))) {
            blocks.add(new Block(contentHeight, 12, line, color, null)); contentHeight += 12;
        }
    }

    private void buildArticle() {
        blocks.clear(); contentHeight = 0; wheelRemainder = 0; dragging = false;
        reveal.visible = locked();
        // El manual no trae evidencia visual propia: su bloque de imagenes queda
        // apagado en vez de mostrar un boton que no hace nada.
        pictures.visible = !manual && entry != null && !entry.images().isEmpty();
        reel.visible = isReelEntry() && layout.article().w() >= 170;
        if (entry == null) {
            // Sin resultados el articulo no queda en blanco: dice que se busco y
            // a donde volver. Antes solo se apagaba la lista y el resto parecia
            // un fallo de dibujo.
            maxScroll = scroll = 0;
            String q = query.isBlank() ? "" : query.strip();
            if (!q.isEmpty()) {
                lines(label("Sin coincidencias en esta sección.", "No matches in this section."), SiegeTheme.MUTED);
                contentHeight += 10;
                lines(label("Consulta: " + q, "Query: " + q), SiegeTheme.INK);
                contentHeight += 10;
                lines(label("Borrar la búsqueda con × devuelve el índice completo.",
                        "Clearing the search with × brings the full index back."), SiegeTheme.MUTED);
            } else {
                lines(label("Sección sin entradas.", "Section has no entries."), SiegeTheme.MUTED);
            }
            return;
        }
        if (locked()) { maxScroll = scroll = 0; return; }
        // Lo importante primero: el titulo y, cuando aporta algo nuevo, el
        // resumen como entradilla en tono bajo. Si el resumen ya abre el cuerpo
        // no se repite: es el mismo texto dos veces en la misma pantalla.
        lines(entry.title(spanish()), SiegeTheme.GOLD); contentHeight += 10;
        addIndex(indexOfSections());
        if (entry.category() == SiegeGuideData.Category.INSPIRATIONS) addImages();
        sectionAnchors.clear();
        sectionNames.clear();
        for (String paragraph : entry.body(spanish()).split("\n\n")) {
            int split = paragraph.indexOf('\n');
            if (split >= 0) {
                String head = paragraph.substring(0, split).strip();
                if (isSectionHead(head)) {
                    sectionAnchors.add(contentHeight);
                    sectionNames.add(head);
                }
                lines(head, SiegeTheme.GOLD);
                lines(paragraph.substring(split + 1), SiegeTheme.INK);
            } else lines(paragraph, SiegeTheme.INK);
            contentHeight += 12;
        }
        if (entry.category() != SiegeGuideData.Category.INSPIRATIONS) addImages();
        maxScroll = Math.max(0, contentHeight - Math.max(1, layout.article().h() - 16));
        scroll = SiegeUiLayout.clampScroll(scroll, maxScroll);
    }

    /**
     * Indice de secciones del expediente.
     *
     * Muchos cuerpos tienen cinco o seis bloques con su encabezado en mayusculas
     * y el lector solo veia el primero. El indice no agrega texto: usa los
     * encabezados que ya estan en el cuerpo y las teclas 1-9 saltan a uno.
     */
    private void addIndex(List<String> sections) {
        if (sections.size() < 2) return;
        // El indice se dibuja en dos renglones fijos con numeracion pegada al
        // encabezado: en una sola linea, siete bloques no entran en la columna
        // de lectura de una ventana chica.
        StringBuilder line = new StringBuilder(label("SECCIONES", "SECTIONS"));
        int drawn = 0;
        for (int i = 0; i < sections.size() && i < 9; i++) {
            String entryText = (drawn == 0 ? "   " : "  ·  ") + (i + 1) + " " + sections.get(i);
            if (drawn > 0 && line.length() + entryText.length() > 62) {
                lines(line.toString(), SiegeTheme.MUTED);
                line = new StringBuilder(" ");
                entryText = "  " + (i + 1) + " " + sections.get(i);
            }
            line.append(entryText);
            drawn++;
        }
        if (drawn > 0) lines(line.toString(), SiegeTheme.MUTED);
        contentHeight += 6;
        // Un divisor de un pixel: solo color, sin texto. Se dibuja aparte para
        // no pasarle una linea nula a drawString (crash de 5.68.0).
        blocks.add(new Block(contentHeight, 1, null, 0xFF2A3035, null));
        contentHeight += 10;
    }

    /** Encabezado de bloque: linea corta, en mayusculas y sin punto final. */
    private static boolean isSectionHead(String value) {
        return value != null && !value.isBlank() && value.length() <= 28
                && !value.endsWith(".")
                && value.equals(value.toUpperCase(java.util.Locale.ROOT));
    }

    /** Encabezados del cuerpo, en orden, sin construir el texto. */
    private List<String> indexOfSections() {
        List<String> out = new ArrayList<>();
        if (entry == null || locked()) return out;
        for (String paragraph : entry.body(spanish()).split("\n\n")) {
            int split = paragraph.indexOf('\n');
            if (split <= 0) continue;
            String head = paragraph.substring(0, split).strip();
            if (isSectionHead(head)) out.add(head);
        }
        sectionNames.clear();
        sectionNames.addAll(out);
        return out;
    }

    /** Salta al bloque {@code index} del indice, que empieza en 1. */
    private void jumpToSection(int index) {
        if (index < 1 || index > sectionAnchors.size()) return;
        scroll = SiegeUiLayout.clampScroll(sectionAnchors.get(index - 1) - 4, maxScroll);
        remember();
        SiegeUiSounds.selection();
    }

    private boolean isReelEntry() {
        return entry != null && entry.id().equals("third-justice") && entry.images().size() >= 3;
    }

    private void addImages() {
        for (var art : entry.images()) {
            int imageH = Math.max(38, Math.min(220, layout.article().h() * 2 / 3));
            blocks.add(new Block(contentHeight, imageH, null, 0, art)); contentHeight += imageH + 5;
            lines(art.caption(spanish()), SiegeTheme.MUTED); contentHeight += 12;
        }
    }

    private ResourceLocation texture(SiegeGuideData.Art art) {
        return textures.computeIfAbsent(art.file(), file -> new ResourceLocation(SiegeMod.MOD_ID, "textures/gui/guide/" + file));
    }

    private SiegeGuideLayout.Rect imageBox(Block block) {
        var a = layout.article();
        return SiegeGuideLayout.fit(new SiegeGuideLayout.Rect(a.x() + 8, a.y() + 8 + block.y() - scroll, a.w() - 26, block.h()), block.art().width(), block.art().height());
    }

    private void openImage(int index) {
        if (entry == null || entry.images().isEmpty() || locked()) return;
        remember(); SiegeUiSounds.dossier(); minecraft.setScreen(new SiegeGuideImageScreen(this, entry.images(), index));
    }

    private void openReel() {
        if (!isReelEntry() || locked()) return;
        remember(); SiegeUiSounds.confirm(); minecraft.setScreen(new SiegeEvidenceReelScreen(this, entry.images()));
    }

    private void move(int amount) { scroll = SiegeUiLayout.clampScroll(scroll + amount, maxScroll); remember(); }
    @Override public void tick() { search.tick(); }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying(); SiegeBackgrounds.render(g, width, height, System.currentTimeMillis());
        g.fill(0, 0, width, height, 0xD00D0C0E);
        // El manual es una seccion de la biblioteca, no una ventana: el titulo lo
        // dice sin cambiar de identidad.
        String title = manual ? label("BIBLIOTECA SIEGE // MANUAL DE CAMPO", "SIEGE LIBRARY // FIELD MANUAL")
                : label("BIBLIOTECA SIEGE", "SIEGE LIBRARY");
        g.drawCenteredString(font, title, (80 + width - 8) / 2, 12, SiegeTheme.INK);
        var a = layout.article();
        SiegeTheme.panel(g, a.x(), a.y(), a.w(), a.h(),
                category == SiegeGuideData.Category.ITEMS ? SiegeTheme.GOLD : SiegeTheme.RED);
        g.enableScissor(a.x() + 2, a.y() + 2, a.right() - 2, a.bottom() - 2);
        if (entry == null) {
            g.drawString(font, SiegeTextFit.cutPlain(label("SIN RESULTADOS", "NO RESULTS"), a.w() - 16), a.x() + 8, a.y() + 8, SiegeTheme.MUTED, false);
        } else if (locked()) {
            g.drawString(font, SiegeTextFit.cutPlain(label("DESENLACE · SPOILERS", "OUTCOME · SPOILERS"), a.w() - 16), a.x() + 8, a.y() + 6, SiegeTheme.GOLD, false);
        } else {
            for (Block block : blocks) {
                int y = a.y() + 8 + block.y() - scroll;
                if (y + block.h() < a.y() || y >= a.bottom()) continue;
                if (block.line() == null) {
                    // Divisor del indice: no hay texto, solo una linea de color.
                    g.fill(a.x() + 8, y, a.right() - 8, y + Math.max(1, block.h()), block.color());
                } else if (block.art() == null) {
                    g.drawString(font, block.line(), a.x() + 8, y, block.color(), false);
                }
                else {
                    var box = imageBox(block);
                    var art = block.art();
                    g.blit(texture(art), box.x(), box.y(), box.w(), box.h(), 0, 0, art.width(), art.height(), art.width(), art.height());
                    if (a.contains(mouseX, mouseY) && box.contains(mouseX, mouseY)) SiegeTheme.frame(g, box.x(), box.y(), box.w(), box.h(), SiegeTheme.GOLD);
                }
            }
        }
        g.disableScissor();
        up.active = scroll > 0; down.active = scroll < maxScroll;
        reveal.visible = locked();
        if (maxScroll > 0) {
            int track = Math.max(1, a.h() - 8);
            thumbHeight = SiegeUiLayout.scrollThumb(track, contentHeight);
            thumbY = a.y() + 4 + (track - thumbHeight) * scroll / maxScroll;
            g.fill(a.right() - 7, a.y() + 4, a.right() - 3, a.bottom() - 4, 0xFF4B4046);
            g.fill(a.right() - 7, thumbY, a.right() - 3, thumbY + thumbHeight, SiegeTheme.GOLD);
        }
        super.render(g, mouseX, mouseY, partialTick);
        SiegeKeyHints.renderScreen(this, g, keys(), false);
        SiegeUiSounds.updateHover(children());
    }

    /** Ultima posicion conocida del raton: decide si las teclas mueven indice o texto. */
    private int lastMouseX = -1, lastMouseY = -1;

    private boolean overArticle() { return layout.article().contains(lastMouseX, lastMouseY); }

    // En 1.20.1 GuiEventListener.mouseMoved devuelve void: no es una accion que
    // se consuma, solo informa la posicion.
    @Override public void mouseMoved(double x, double y) {
        lastMouseX = (int)x; lastMouseY = (int)y;
        super.mouseMoved(x, y);
    }

    @Override public boolean mouseScrolled(double x, double y, double delta) {
        lastMouseX = (int)x; lastMouseY = (int)y;
        if (!Double.isFinite(delta) || delta == 0) return false;
        if (layout.list().contains(x, y)) { turnPage(delta > 0 ? -1 : 1); return true; }
        if (layout.article().contains(x, y) && maxScroll > 0) {
            wheelRemainder += Math.max(-5, Math.min(5, delta)) * 24;
            int amount = (int)wheelRemainder; wheelRemainder -= amount; move(-amount); return true;
        }
        return super.mouseScrolled(x, y, delta);
    }

    /**
     * Con el manual abierto, M pasa al bloque siguiente y el manual se anuncia
     * en el pie: la tecla no se adivina.
     */
        /** Teclas de la ficha, declaradas una sola vez (5.70). */
    private SiegeKeyHints.Keys keys() {
        return new SiegeKeyHints.Keys()
                .add("↑ ↓ / J K", label("recorrer y desplazar", "move and scroll"))
                .add("1–9", label("saltar de párrafo", "jump between paragraphs"))
                .add("M", label("marcar como leído", "mark as read"))
                .add("Esc", label("volver al índice", "back to the index"))
                .add("F1", label("ver esta ayuda", "show this help"));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (SiegeKeyHints.handle(keyCode)) return true;
        if (search != null && search.isFocused()) return super.keyPressed(keyCode, scanCode, modifiers);
        // El expediente se recorre con el teclado como cualquier otra lista: sin
        // esto, leer un articulo largo obligaba a volver al raton. El indice se
        // mueve fila a fila y el texto, una pagina por vez.
        SiegeListKeys.Action action = SiegeListKeys.action(keyCode);
        if (action != SiegeListKeys.Action.NONE) {
            // Un solo par de teclas: la rueda del raton decide donde mira el
            // jugador, pero el teclado tiene que servir sin mover el raton. Con
            // el indice a la vista mueve filas; sobre el articulo, renglones.
            if (overArticle()) {
                scroll = SiegeListKeys.applyLines(scroll, maxScroll, action, Math.max(1, layout.article().h() / font.lineHeight));
            } else {
                page = SiegeListKeys.apply(page, Math.max(0, (entries.size() - 1) / layout.capacity()), action, layout.capacity());
                buildList(); SiegeUiSounds.click();
            }
            return true;
        }
        if (manual && keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_M) {
            cycleManual();
            return true;
        }
        // Las teclas 1-9 saltan al bloque numerado del indice del expediente.
        int digit = keyCode - org.lwjgl.glfw.GLFW.GLFW_KEY_1;
        if (digit >= 0 && digit < 9) {
            jumpToSection(digit + 1);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        var a = layout.article();
        if (button == 0 && maxScroll > 0 && x >= a.right() - 10 && x < a.right() && y >= a.y() + 4 && y < a.bottom() - 4) {
            dragging = true; grab = y >= thumbY && y < thumbY + thumbHeight ? (int)y - thumbY : thumbHeight / 2;
            drag(y); return true;
        }
        if (button == 0 && !locked() && a.contains(x, y)) for (Block block : blocks)
            if (block.art() != null && imageBox(block).contains(x, y)) { openImage(entry.images().indexOf(block.art())); return true; }
        return super.mouseClicked(x, y, button);
    }

    private void drag(double y) {
        if (!Double.isFinite(y)) return;
        double fraction = (y - layout.article().y() - 4 - grab) / Math.max(1, layout.article().h() - 8 - thumbHeight);
        scroll = (int)Math.round(Math.max(0, Math.min(1, fraction)) * maxScroll); remember();
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button == 0 && dragging) { drag(y); return true; }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        boolean handled = button == 0 && dragging;
        if (button == 0) dragging = false;
        return super.mouseReleased(x, y, button) || handled;
    }

    @Override public void onClose() { remember(); SiegeUiSounds.back(); minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
