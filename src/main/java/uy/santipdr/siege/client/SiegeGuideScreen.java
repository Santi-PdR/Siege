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

/**
 * Biblioteca de referencia: un solo lugar para todo lo que no es un expediente.
 *
 * Hasta 5.66 esto eran tres puertas del menu (ARCHIVO, ARSENAL y BRIEFING) con
 * tres navegaciones distintas para el mismo tipo de material: texto del mundo,
 * equipo y el recorrido de entrada. En 5.67 se juntan en una sola pantalla con
 * seis secciones arriba: ENTRADA (el antiguo briefing, ahora resuelto contra el
 * conocimiento actual), ARCHIVO, DIFICULTAD, CRÓNICAS e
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
    /** Seccion donde quedo la guia la ultima vez: reabrir no deberia devolver a la portada. */
    private static SiegeGuideData.Category lastSection;
    /** Seccion que si tiene coincidencias cuando la abierta no tiene ninguna. */
    private SiegeGuideData.Category suggestion;
    /** El aviso de seccion no se apaga solo: acompana a la consulta que lo provoco. */
    private boolean stickyNotice;
    /** MANUAL es una seccion de esta pantalla, no una categoria de datos. */
    private boolean manual;
    /** Ultima seccion del manual abierta, para que reabrir caiga donde estaba. */
    private static SiegeArchiveData.Category lastManual;
    private SiegeArchiveData.Category manualCategory =
            lastManual == null ? SiegeArchiveData.Category.MISSIONS : lastManual;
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
    private SiegeButton prevPage, nextPage, up, down, pictures, copyEntry, reveal, bookmarkEntryButton, favoritesOnlyButton;
    /** Hasta cuándo se muestra el aviso de "copiado" sobre la hoja. */
    private long copyNoticeUntil;
    private String notice = "";
    private boolean approximate;
    private boolean favoritesOnly;
    private boolean previousManual;
    private SiegeGuideData.Category previousCategory = SiegeGuideData.Category.BRIEFING;
    private SiegeArchiveData.Category previousManualCategory = SiegeArchiveData.Category.MISSIONS;
    private int page, scroll, maxScroll, contentHeight, thumbY, thumbHeight, grab;
    private boolean dragging;
    private double wheelRemainder;
    private record Block(int y, int h, FormattedCharSequence line, int color, SiegeGuideData.Art art, String head) { }

    /**
     * Una dificultad del servidor, ya separada en sus tres datos: nombre, presión
     * y descripción. Antes era un párrafo corrido con el nombre en dorado y el
     * resto en tinta, sin nada que separara un nivel del siguiente.
     */
    private static final class Level {
        private int y;
        private int height;
        private final String name;
        private final int percent;
        private final java.util.List<FormattedCharSequence> note;
        private final int accent;

        private Level(int y, String name, int percent, java.util.List<FormattedCharSequence> note, int accent) {
            this.y = y;
            this.name = name;
            this.percent = percent;
            this.note = note;
            this.accent = accent;
        }
    }

    private final List<Level> levels = new ArrayList<>();

    public SiegeGuideScreen(Screen parent) { this(parent, SiegeGuideData.Category.BRIEFING); }

    /** Abre la biblioteca directamente en el Manual de Campo. */
    public SiegeGuideScreen(Screen parent, boolean fieldManual) {
        this(parent, SiegeGuideData.Category.BRIEFING);
        this.manual = fieldManual;
    }

    public SiegeGuideScreen(Screen parent, SiegeGuideData.Category section) {
        super(Component.literal("SIEGE"));
        this.parent = parent;
        this.mode = Mode.LIBRARY;
        this.category = section == null
                ? lastSection == null ? SiegeGuideData.Category.BRIEFING : lastSection
                : section;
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
                SiegeGuideData.Category.DIFFICULTY,
                SiegeGuideData.Category.CHRONICLES, SiegeGuideData.Category.INSPIRATIONS,
                SiegeGuideData.Category.ITEMS);
    }

    /** Ayuda breve de cada familia del catálogo, bilingüe y distinta del rótulo. */
    private String categoryDescription(SiegeGuideData.Category value) {
        return switch (value) {
            case BRIEFING -> label("Recorrido recomendado y conceptos de entrada.",
                    "Recommended route and introductory concepts.");
            case LORE -> label("Mundo, facciones y contexto de SIEGE.",
                    "SIEGE world, factions and background.");
            case DIFFICULTY -> label("Reglas, modificadores y lectura de dificultad.",
                    "Rules, modifiers and difficulty guidance.");
            case CHRONICLES -> label("Desenlaces históricos registrados por campaña.",
                    "Historical outcomes recorded by campaign.");
            case INSPIRATIONS -> label("Referencias declaradas y su influencia visual o narrativa.",
                    "Declared references and their visual or narrative influence.");
            case ITEMS -> label("Armas, objetos y funciones conocidas.",
                    "Known weapons, items and their functions.");
        };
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

    /** En pestanas estrechas el bloque activo pasa al aviso y al titulo de la ficha. */
    private String manualTab() {
        String full = manualTitle();
        return font.width(full) <= layout.tabWidth() - 24 ? full : label("MANUAL", "MANUAL");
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
        entryButtons.clear(); tabButtons.clear(); dragging = false;
        bookmarkEntryButton = null; favoritesOnlyButton = null;
        // Siete pestanas: las seis familias de datos mas el Manual de Campo, que
        // era una ventana aparte hasta 5.67.
        layout = SiegeGuideLayout.of(width, height, sections());
        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, 64, 19, text("VOLVER", "BACK"), b -> onClose(), SiegeTheme.RED)
                .withShortcut("Esc").setCompactCenter(true));
        back.setTooltip(Tooltip.create(text("Vuelve a la pantalla anterior; conserva la lectura de esta sesión.",
                "Return to the previous screen; this session's reading position is preserved.")));

        int i = 0;
        List<SiegeGuideData.Category> available = categories();
        for (var value : available) {
            int slot = i++;
            SiegeButton tab = new SiegeButton(8 + slot % layout.columns() * (layout.tabWidth() + 4),
                    layout.tabY(slot), layout.tabWidth(), layout.tabHeight(), Component.literal(value.title(spanish())), b -> {
                if (value == category && !manual && !favoritesOnly) return;
                remember(); favoritesOnly = false; manual = false; category = value; entry = null; page = scroll = 0; query = "";
                search.setValue(""); refreshEntries(); SiegeUiSounds.category();
            }, value == SiegeGuideData.Category.CHRONICLES ? SiegeTheme.GOLD : SiegeTheme.RED).setSelected(value == category && !manual);
            tab.setTooltip(Tooltip.create(Component.literal(value.title(spanish()) + " · " + categoryDescription(value))));
            tabButtons.add(addRenderableWidget(tab));
        }
        {
            int slot = i;
            SiegeButton tab = new SiegeButton(8 + slot % layout.columns() * (layout.tabWidth() + 4),
                    layout.tabY(slot), layout.tabWidth(), layout.tabHeight(),
                    Component.literal(manualTab()), b -> {
                if (manual && !favoritesOnly) return;
                remember(); favoritesOnly = false; manual = true; entry = null; page = scroll = 0; query = "";
                search.setValue(""); refreshEntries(); SiegeUiSounds.category();
            }, SiegeTheme.GOLD).setSelected(manual);
            tab.setTooltip(Tooltip.create(text(
                    "Misiones, estados de trauma y protocolos operativos. M cambia el bloque.",
                    "Missions, trauma states and operational protocols. M changes the block.")));
            tabButtons.add(addRenderableWidget(tab));
        }

        search = new SiegeField(font, 8, layout.searchY(), width - 80, 18,
                text("Buscar en la biblioteca", "Search the library"));
        search.setHint(text("Buscar en esta sección…", "Search this section…"));
        search.setMaxLength(80); search.setValue(query);
        search.setTooltip(Tooltip.create(text(
                "Filtra esta sección; la búsqueda incluye títulos y contenido.",
                "Filter this section; search includes titles and article text.")));
        search.setResponder(value -> { remember(); query = value; page = 0; refreshEntries(); });
        addRenderableWidget(search);
        favoritesOnlyButton = addRenderableWidget(new SiegeButton(width - 64, layout.searchY(), 24, 18,
                Component.literal("★"), b -> {
                    if (!favoritesOnly) {
                        previousManual = manual;
                        previousCategory = category;
                        previousManualCategory = manualCategory;
                        favoritesOnly = true;
                        manual = false;
                    } else {
                        favoritesOnly = false;
                        manual = previousManual;
                        category = previousCategory;
                        manualCategory = previousManualCategory;
                    }
                    entry = null; page = scroll = 0;
                    refreshEntries();
                    SiegeUiSounds.category();
                }, SiegeTheme.GOLD).setCompactCenter(true).setSelected(favoritesOnly));
        favoritesOnlyButton.setTooltip(Tooltip.create(text(
                "Muestra los guardados de toda la biblioteca. Vuelve a pulsar para regresar a la sección anterior.",
                "Show bookmarks from the entire library. Toggle again to return to the previous section.")));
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

        int bookmarkW = 24;
        int bookmarkX = a.x() + a.w() - bookmarkW;
        int mediaX = a.x() + 56;
        // Keep a usable hit target instead of shrinking the media control to a
        // one-pixel sliver on very narrow logical viewports.
        // La copia ocupa un tercio del hueco y las imágenes el resto: la ficha
        // entera se puede pegar en un chat sin transcribirla a mano.
        int copyW = Math.max(24, Math.min(64, (bookmarkX - mediaX - 8) / 3));
        int imageW = Math.max(24, Math.min(104, bookmarkX - mediaX - 8 - copyW - 4));
        pictures = addRenderableWidget(new SiegeButton(mediaX, layout.footerY(), imageW, 18,
                text("IMÁGENES", "IMAGES"), b -> openImage(0), SiegeTheme.GOLD).setCompactCenter(true));
        copyEntry = addRenderableWidget(new SiegeButton(mediaX + imageW + 4, layout.footerY(), copyW, 18,
                text("COPIAR", "COPY"), b -> copyEntry(), SiegeTheme.GOLD).setCompactCenter(true));
        copyEntry.setTooltip(Tooltip.create(text(
                "Copia esta ficha entera al portapapeles", "Copy this whole entry to the clipboard")));
        pictures.setTooltip(Tooltip.create(text("Abrir las fotografías a tamaño completo", "Open the photographs at full size")));
        bookmarkEntryButton = addRenderableWidget(new SiegeButton(bookmarkX, layout.footerY(), bookmarkW, 18,
                Component.literal("★"), b -> toggleBookmark(), SiegeTheme.GOLD).withShortcut("B")
                .setCompactCenter(true));
        refreshBookmarkButton();

        reveal = addRenderableWidget(new SiegeButton(a.x() + 6, a.y() + Math.min(21, a.h() - 20), Math.max(1, a.w() - 20), 18,
                text("MOSTRAR SPOILERS", "SHOW SPOILERS"), b -> {
            if (entry == null) return;
            revealed.add(entry.id()); scroll = 0; buildArticle(); SiegeUiSounds.confirm();
        }, SiegeTheme.GOLD).setCompactCenter(true));
        reveal.setTooltip(Tooltip.create(text(
                "Muestra el contenido oculto de esta entrada; se revela solo para esta sesión.",
                "Show this entry's hidden content; it is revealed for this session only.")));
        refreshEntries();
    }

    /**
     * Copia la ficha entera al portapapeles.
     *
     * Título, sección y cuerpo en texto plano: es lo que se pega en un chat o en
     * una nota, sin arrastrar formato ni el índice de secciones de la hoja.
     */
    private void copyEntry() {
        if (entry == null) return;
        String body = entry.body(spanish()).replace("\r", "");
        StringBuilder out = new StringBuilder();
        out.append(entry.title(spanish()));
        out.append(" · ").append(entry.category().title(spanish()));
        out.append('\n');
        if (!body.isBlank()) out.append(body.trim()).append('\n');
        if (!entry.images().isEmpty()) {
            out.append('\n');
            for (SiegeGuideData.Art art : entry.images())
                out.append("· ").append(art.caption(spanish())).append('\n');
        }
        out.append("SIEGE · BIBLIOTECA DE REFERENCIA");
        minecraft.keyboardHandler.setClipboard(out.toString());
        notice = text("FICHA COPIADA", "ENTRY COPIED").getString();
        copyNoticeUntil = System.currentTimeMillis() + 2_500L;
        SiegeUiSounds.confirm();
    }

    private void toggleBookmark() {
        if (entry == null) return;
        String id = entry.id();
        if (!SiegeConfig.toggleGuideBookmark(id)) {
            SiegeUiSounds.warning();
            return;
        }
        SiegeUiSounds.confirm();
        refreshEntries();
    }

    private void refreshBookmarkButton() {
        if (bookmarkEntryButton == null) return;
        boolean available = entry != null;
        boolean bookmarked = available && SiegeConfig.isGuideBookmarked(entry.id());
        bookmarkEntryButton.visible = available;
        bookmarkEntryButton.active = available;
        bookmarkEntryButton.setSelected(bookmarked);
        bookmarkEntryButton.setTooltip(Tooltip.create(text(
                bookmarked ? "Quitar de guardados · B" : "Guardar esta entrada para encontrarla luego · B",
                bookmarked ? "Remove from bookmarks · B" : "Bookmark this entry for later · B")));
    }

    private String entryRowTitle(SiegeGuideData.Entry item) {
        String source = "";
        if (favoritesOnly) source = (item.id().startsWith("archive:")
                ? label("MANUAL", "MANUAL") : item.category().title(spanish())) + " · ";
        return (SiegeConfig.isGuideBookmarked(item.id()) ? "★ " : "") + source + item.title(spanish());
    }

    private boolean locked() {
        return entry != null && entry.spoiler() && !revealed.contains(entry.id()) && !SiegeConfig.revealSpoilers;
    }
    private void remember() {
        lastSection = category; lastManual = manualCategory;
        if (entry != null) positions.put(entry.id(), scroll); }

    /** Full reference index used by the saved-items view. */
    private List<SiegeGuideData.Entry> allGuideEntries() {
        List<SiegeGuideData.Entry> all = new ArrayList<>(briefingEntries());
        for (SiegeGuideData.Category value : categories()) {
            if (value == SiegeGuideData.Category.BRIEFING) continue;
            all.addAll(SiegeGuideSupplemental.entries(value, "", spanish()));
            all.addAll(SiegeGuideData.entries(value, "", spanish()));
        }
        for (SiegeArchiveData.Category value : SiegeArchiveData.Category.values()) {
            for (SiegeArchiveData.Entry item : SiegeArchiveData.entries(value, "", spanish())) {
                all.add(new SiegeGuideData.Entry("archive:" + item.id(), SiegeGuideData.Category.ITEMS,
                        item.title(spanish()), item.title(false),
                        item.source().label(spanish()) + "\n\n" + item.body(spanish()),
                        item.source().label(false) + "\n\n" + item.body(false), List.of(), false));
            }
        }
        return all;
    }

    /**
     * Qué queda de la búsqueda cuando la exacta no devolvió nada.
     *
     * Acepta un error de tipeo por palabra larga, así «artillro» o «nucleoo»
     * siguen llevando a la ficha. El resultado se avisa como aproximado.
     */
    private List<SiegeGuideData.Entry> entriesNear(String query) {
        if (manual) return List.of();
        if (category == SiegeGuideData.Category.BRIEFING) {
            List<SiegeGuideData.Entry> near = new ArrayList<>();
            for (SiegeGuideData.Entry item : briefingEntries())
                if (IntelSearch.matchesLoose(query, item.title(spanish()) + " " + item.body(spanish())))
                    near.add(item);
            return near;
        }
        List<SiegeGuideData.Entry> near = new ArrayList<>(SiegeGuideData.entriesLoose(category, query, spanish()));
        for (SiegeGuideData.Entry item : SiegeGuideSupplemental.entries(category, "", spanish())) {
            if (near.contains(item)) continue;
            if (IntelSearch.matchesLoose(query, item.title(spanish()) + " " + item.body(spanish()))) near.add(item);
        }
        return near;
    }

    /** Aviso corto en el pie de la hoja. */
    private void announce(String message) {
        notice = message;
        copyNoticeUntil = System.currentTimeMillis() + 2_500L;
    }

    private void refreshEntries() {
        List<SiegeGuideData.Entry> merged;
        if (favoritesOnly) {
            merged = allGuideEntries();
            String normalizedQuery = SiegeOperationsIndex.normalize(query);
            if (!normalizedQuery.isBlank()) merged.removeIf(item -> !SiegeOperationsIndex.normalize(
                    item.title(spanish()) + " " + item.body(spanish())).contains(normalizedQuery));
        } else if (manual) {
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
        approximate = false;
        stickyNotice = false;
        if (!favoritesOnly && merged.isEmpty() && !query.isBlank()) {
            merged = entriesNear(query);
            approximate = !merged.isEmpty();
            if (approximate) announce(text("BÚSQUEDA APROXIMADA", "APPROXIMATE SEARCH").getString());
        }
        if (favoritesOnly) merged.removeIf(item -> !SiegeConfig.isGuideBookmarked(item.id()));
        if (favoritesOnlyButton != null) favoritesOnlyButton.setSelected(favoritesOnly);
        // Sin resultados en la seccion abierta, decir en cual si los hay: el dato
        // puede estar a una pestana de distancia y el aviso evita buscarlo a ciegas.
        if (merged.isEmpty() && !query.isBlank() && !favoritesOnly) {
            StringBuilder where = new StringBuilder();
            for (SiegeGuideData.Category other : categories()) {
                if (other == category || !sectionHas(other, query)) continue;
                if (where.length() > 0) where.append(" · ");
                where.append(other.name());
            }
            suggestion = null;
            for (SiegeGuideData.Category other : categories()) {
                if (other != category && sectionHas(other, query)) {
                    suggestion = other;
                    break;
                }
            }
            if (where.length() > 0) { announce((spanish() ? "ESTÁ EN " : "FOUND IN ") + where); stickyNotice = true; }
        }
        if (!merged.isEmpty()) suggestion = null;
        entries = List.copyOf(merged);
        if (entry == null || !entries.contains(entry)) entry = entries.isEmpty() ? null : entries.get(0);
        if (entry != null) page = entries.indexOf(entry) / layout.capacity();
        scroll = entry == null ? 0 : positions.getOrDefault(entry.id(), 0);
        List<SiegeGuideData.Category> available = categories();
        for (int i = 0; i < tabButtons.size(); i++) {
            boolean last = i == tabButtons.size() - 1;
            tabButtons.get(i).setSelected(!favoritesOnly && (last ? manual
                    : !manual && i < available.size() && available.get(i) == category));
        }
        if (manual) tabButtons.get(tabButtons.size() - 1).setMessage(Component.literal(manualTab()));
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
            String rowLabel = entryRowTitle(item);
            SiegeButton button = new SiegeButton(layout.list().x(), layout.list().y() + (i % layout.capacity()) * 26,
                    layout.list().w(), 22, Component.literal(rowLabel), b -> {
                remember(); entry = item; scroll = positions.getOrDefault(item.id(), 0); buildArticle();
                for (SiegeButton row : entryButtons) row.setSelected(row == b);
                SiegeUiSounds.selection();
            }, item.category() == SiegeGuideData.Category.ITEMS ? SiegeTheme.GOLD : SiegeTheme.RED)
                    .setSelected(item == entry)
                    // La marca de coincidencia comparte la fila: se aparta a la
                    // derecha para que el titulo no se corte a mitad de palabra.
                    .withBadge(query.isBlank() ? "" : matchBadge(item)).setTwoLine(true);
            // La fila ya no monta una miniatura: en una lista de 22 px se comía
            // las primeras letras del título. Las imágenes se ven en la hoja y en
            // la galería, que es donde se miran.
            button.setTooltip(Tooltip.create(Component.literal(item.title(spanish()) + " · "
                    + (SiegeConfig.isGuideBookmarked(item.id())
                            ? label("Guardado · B quita", "Bookmarked · B removes")
                            : label("B guarda", "B bookmarks"))
)));
            entryButtons.add(addRenderableWidget(button));
        }
        prevPage.active = page > 0;
        nextPage.active = (page + 1) * layout.capacity() < entries.size();
        if ((!prevPage.active && getFocused() == prevPage) || (!nextPage.active && getFocused() == nextPage))
            setFocused(null);
    }

    /**
     * Epigrafe de apartado con el mismo trato que el manual: marca al margen y
     * filete hasta el canto. En la ficha se dibujaba como un renglon dorado mas.
     */
    /**
     * Si una seccion tiene coincidencias para la consulta.
     *
     * El aviso de la 5.77.12 miraba solo una de las dos fuentes de la guia; el
     * suplemento (textos de apoyo) quedaba fuera y una seccion con resultados
     * podia figurar como vacia.
     */
    private boolean sectionHas(SiegeGuideData.Category target, String query) {
        if (!SiegeGuideSupplemental.entries(target, query, spanish()).isEmpty()) return true;
        return !SiegeGuideData.entries(target, query, spanish()).isEmpty();
    }

    private void heading(String value) {
        if (value == null || value.isBlank()) return;
        contentHeight += 6;
        blocks.add(new Block(contentHeight, 15, null, SiegeTheme.GOLD, null,
                value.toUpperCase(java.util.Locale.ROOT)));
        contentHeight += 15;
    }

    private void lines(String value, int color) {
        for (var line : font.split(Component.literal(value), Math.max(1, layout.article().w() - 26))) {
            blocks.add(new Block(contentHeight, 12, line, color, null, null)); contentHeight += 12;
        }
    }

    /** Titulo grande con la seccion debajo, como en las demas fichas. */
    private static final int TITLE_H = 36;
    private boolean titled;
    private int textTop;

    private boolean titleFits() {
        return entry != null && font.width(entry.title(spanish())) <= layout.article().w() - 26;
    }

    private String entrySection() {
        return entry.id().startsWith("archive:") ? label("MANUAL DE CAMPO", "FIELD MANUAL")
                : entry.category().title(spanish());
    }

    private void buildArticle() {
        titled = false;
        blocks.clear(); levels.clear(); contentHeight = 0; wheelRemainder = 0; dragging = false;
        reveal.visible = locked();
        // El manual no trae evidencia visual propia: su bloque de imagenes queda
        // apagado en vez de mostrar un boton que no hace nada.
        pictures.visible = !manual && entry != null && !entry.images().isEmpty()
                && layout.article().w() >= 120;
        refreshBookmarkButton();
        // Las teclas 1–9 no deben saltar a secciones de la lectura anterior.
        if (entry == null || locked()) { sectionAnchors.clear(); sectionNames.clear(); }
        if (entry == null) {
            // Sin resultados el articulo no queda en blanco: dice que se busco y
            // a donde volver. Antes solo se apagaba la lista y el resto parecia
            // un fallo de dibujo.
            maxScroll = scroll = 0;
            String q = query.isBlank() ? "" : query.strip();
            if (favoritesOnly) {
                lines(label(q.isEmpty() ? "No hay entradas guardadas en la biblioteca."
                                : "No hay entradas guardadas que coincidan con esta búsqueda.",
                        q.isEmpty() ? "No bookmarked entries in the library."
                                : "No bookmarked entries match this search."), SiegeTheme.MUTED);
                contentHeight += 10;
            } else if (!q.isEmpty()) {
                lines(label("Sin coincidencias en esta sección.", "No matches in this section."), SiegeTheme.MUTED);
                contentHeight += 10;
                lines(label("Consulta: " + q, "Query: " + q), SiegeTheme.INK);
                contentHeight += 10;
                lines(label("Borrar la búsqueda con × devuelve el índice completo.",
                        "Clearing the search with × brings the full index back."), SiegeTheme.MUTED);
                contentHeight += 10;
                if (suggestion != null) {
                    String target = suggestion.title(spanish());
                    lines(label("Intro abre " + target + ".", "Enter opens " + target + "."), SiegeTheme.GOLD);
                    contentHeight += 10;
                }
            } else {
                lines(label("Sección sin entradas.", "Section has no entries."), SiegeTheme.MUTED);
            }
            return;
        }
        if (locked()) { maxScroll = scroll = 0; return; }
        // Lo importante primero: el titulo y, cuando aporta algo nuevo, el
        // resumen como entradilla en tono bajo. Si el resumen ya abre el cuerpo
        // no se repite: es el mismo texto dos veces en la misma pantalla.
        titled = titleFits();
        if (titled) contentHeight = TITLE_H;
        else {
            lines(entry.title(spanish()), SiegeTheme.GOLD);
            blocks.add(new Block(contentHeight + 2, 1, null, SiegeTheme.RULE, null, null)); contentHeight += 12;
        }
        textTop = contentHeight;
        addIndex(indexOfSections());
        // La copia abre el expediente: antes quedaba al final del texto y, con
        // cuerpos de miles de píxeles, no se veía sin recorrerlo entero.
        addImages();
        // Las dificultades se leen como una tabla de niveles, no como un cuerpo
        // corrido: cada una lleva su sello de presión, su barra y su descripción.
        boolean levelTable = entry.category() == SiegeGuideData.Category.DIFFICULTY && addLevels();
        sectionAnchors.clear();
        sectionNames.clear();
        for (String paragraph : entry.body(spanish()).split("\n\n")) {
            if (levelTable && levelOf(paragraph) >= 0) continue;
            int split = paragraph.indexOf('\n');
            if (split >= 0) {
                String head = paragraph.substring(0, split).strip();
                if (isSectionHead(head)) {
                    sectionAnchors.add(contentHeight);
                    sectionNames.add(head);
                }
                if (isSectionHead(head)) heading(head);
                else lines(head, SiegeTheme.GOLD);
                lines(paragraph.substring(split + 1), SiegeTheme.INK);
            } else lines(paragraph, SiegeTheme.INK);
            contentHeight += 12;
        }
        maxScroll = Math.max(0, contentHeight - Math.max(1, layout.article().h() - 16));
        scroll = SiegeUiLayout.clampScroll(scroll, maxScroll);
    }

    /**
     * Convierte los párrafos "NOMBRE · 50%" y su descripción en una tabla.
     *
     * Devuelve false si el cuerpo no trae ningún nivel reconocible, para no
     * romper una ficha que solo hable de dificultad en prosa.
     */
    private boolean addLevels() {
        for (String paragraph : entry.body(spanish()).split("\n\n")) {
            if (levelOf(paragraph) < 0) continue;
            String[] parts = paragraph.split("\n", 2);
            String head = parts[0].strip();
            String note = parts.length > 1 ? parts[1].strip() : "";
            int percent = percentOf(head);
            String name = head;
            int separator = head.indexOf('·');
            if (separator > 0) name = head.substring(0, separator).strip();
            name = name.replace("/", " / ");
            while (name.contains("  ")) name = name.replace("  ", " ");
            // La descripción completa, repartida al ancho: un nivel no se entiende
            // si su texto queda cortado a media frase.
            java.util.List<FormattedCharSequence> reading = note.isEmpty()
                    ? java.util.List.of()
                    : java.util.List.copyOf(font.split(Component.literal(note), Math.max(20, layout.article().w() - 34)));
            int height = 14 + 10 + reading.size() * 10 + 7;
            levels.add(new Level(contentHeight, name, percent, reading, levelAccent(percent)));
            contentHeight += height + 6;
        }
        return !levels.isEmpty();
    }

    /** Índice del nivel que representa el párrafo, o -1 si no es una dificultad. */
    private static int levelOf(String paragraph) {
        if (paragraph == null || paragraph.isBlank()) return -1;
        String head = paragraph.split("\n", 2)[0];
        return percentOf(head) > 0 && head.contains("·") ? 0 : -1;
    }

    private static int percentOf(String head) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("(\\d{1,3})\\s*%").matcher(head);
        return matcher.find() ? Math.max(1, Math.min(400, Integer.parseInt(matcher.group(1)))) : 0;
    }

    /** Un tono por tramo de presión: verde, azul, ámbar, naranja y rojo. */
    private static int levelAccent(int percent) {
        if (percent <= 60) return 0xFF5E9B6A;
        if (percent <= 80) return 0xFF4F86A8;
        if (percent <= 120) return 0xFFC9A227;
        if (percent <= 220) return 0xFFD07A2E;
        return 0xFFC0433A;
    }

    /** Tabla de niveles: nombre, sello de presión, barra y descripción legible. */
    private void renderLevels(GuiGraphics g, SiegeGuideLayout.Rect a) {
        for (Level level : levels) {
            int y = a.y() + 21 + level.y - scroll;
            if (y + level.height < a.y() || y > a.bottom()) continue;
            int x = a.x() + 8;
            int width = a.w() - 26;
            int accent = SiegePaper.tint(level.accent);
            g.fill(x, y, x + width, y + level.height, SiegePaper.dark() ? 0x33F0E6D2 : 0x14000000);
            g.fill(x, y, x + 3, y + level.height, accent);
            g.drawString(font, SiegeTextFit.cut(font, level.name, Math.max(20, width - 60)),
                    x + 8, y + 4, accent, false);
            String stamp = level.percent + "%";
            g.drawString(font, stamp, x + width - 6 - font.width(stamp), y + 4, SiegePaper.tint(SiegeTheme.INK), false);
            // Barra de presión: la misma escala para todas (300% = ancho completo).
            int barY = y + 15;
            int barWidth = Math.max(10, width - 16);
            int fill = Math.max(2, Math.min(barWidth, Math.round(barWidth * level.percent / 300.0F)));
            g.fill(x + 8, barY, x + 8 + barWidth, barY + 2, SiegePaper.rule());
            g.fill(x + 8, barY, x + 8 + fill, barY + 2, accent);
            int noteY = barY + 6;
            for (FormattedCharSequence line : level.note) {
                g.drawString(font, line, x + 8, noteY, SiegePaper.tint(SiegeTheme.INK), false);
                noteY += 10;
            }
        }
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
        blocks.add(new Block(contentHeight, 1, null, 0xFF2A3035, null, null));
        contentHeight += 6;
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

    private void addImages() {
        for (var art : entry.images()) {
            int imageH = Math.max(38, Math.min(220, layout.article().h() * 2 / 3));
            // El alto se completa hasta el renglon siguiente para no torcer el rayado.
            blocks.add(new Block(contentHeight, imageH, null, 0, art, null)); contentHeight += (imageH + 5 + 11) / 12 * 12;
            lines(art.caption(spanish()), SiegeTheme.MUTED); contentHeight += 12;
        }
    }

    private ResourceLocation texture(SiegeGuideData.Art art) {
        return textures.computeIfAbsent(art.file(), file -> SiegeTextures.texture("gui/guide/" + file));
    }

    private SiegeGuideLayout.Rect imageBox(Block block) {
        var a = layout.article();
        return SiegeGuideLayout.fit(new SiegeGuideLayout.Rect(a.x() + 8, a.y() + 8 + block.y() - scroll, a.w() - 26, block.h()), block.art().width(), block.art().height());
    }

    private void openImage(int index) {
        if (entry == null || entry.images().isEmpty() || locked()) return;
        remember(); SiegeUiSounds.dossier(); minecraft.setScreen(new SiegeGuideImageScreen(this, entry.images(), index));
    }

    private void move(int amount) { scroll = SiegeUiLayout.clampScroll(scroll + amount, maxScroll); remember(); }
    @Override public void tick() { search.tick(); }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying(); SiegeScreenChrome.renderDesk(g, width, height, this);
        // El manual es una seccion de la biblioteca, no una ventana: el titulo lo
        // dice sin cambiar de identidad.
        String title = manual ? label("BIBLIOTECA SIEGE · MANUAL DE CAMPO", "SIEGE LIBRARY · FIELD MANUAL")
                : label("BIBLIOTECA SIEGE", "SIEGE LIBRARY");
        int accent = manual || category == SiegeGuideData.Category.ITEMS ? SiegeTheme.GOLD : SiegeTheme.RED;
        int pages = Math.max(1, (entries.size() + layout.capacity() - 1) / layout.capacity());
        String count = entries.size() + " " + label(entries.size() == 1 ? "REGISTRO" : "REGISTROS",
                entries.size() == 1 ? "RECORD" : "RECORDS") + (pages > 1 ? " · " + label("HOJA ", "SHEET ") + (page + 1) + "/" + pages : "");
        SiegeScreenChrome.renderLetterhead(g, this, width, 80, width - 10, title, count, accent);
        var a = layout.article();
        SiegeDocument.sheet(g, a.x(), a.y(), a.w(), a.h(), SiegeNavigationModel.Section.REFERENCE, accent);
        // La franja del boletin queda fija: se sigue sabiendo que se consulta y en
        // que hoja, aunque el articulo se haya desplazado.
        SiegeDocument.banner(g, a.x() + 8, a.y() + 7, a.w() - 16,
                SiegeDocument.of(SiegeNavigationModel.Section.REFERENCE).kind(),
                entry == null ? "" : SiegeDocument.folio(SiegeNavigationModel.Section.REFERENCE,
                        entries.indexOf(entry) + 1, entries.size()),
                label("HOJA " + (page + 1), "SHEET " + (page + 1)), accent);
        g.enableScissor(a.x() + 2, a.y() + 21, a.right() - 2, a.bottom() - 2);
        if (entry == null) {
            g.drawString(font, SiegeTextFit.cutPlain(label("SIN RESULTADOS", "NO RESULTS"), a.w() - 16),
                    a.x() + 8, a.y() + 23, SiegePaper.tint(accent), false);
            renderEmptyNote(g, a);
        } else if (locked()) {
            g.drawString(font, SiegeTextFit.cutPlain(label("DESENLACE · SPOILERS", "OUTCOME · SPOILERS"), a.w() - 16),
                    a.x() + 8, a.y() + 23, SiegePaper.tint(SiegeTheme.GOLD), false);
        } else {
            int first = a.y() + 21 + textTop - scroll;
            if (first < a.y()) first += (a.y() - first + 11) / 12 * 12 - 12;
            SiegePaper.ruled(g, a.x() + 8, first, a.w() - 26, a.bottom() - 2, 12);
            if (titled && scroll < TITLE_H) SiegePaper.title(g, a.x() + 8, a.y() + 21 - scroll, a.w() - 26,
                    entry.title(spanish()), entrySection(), accent);
            for (Block block : blocks) {
                int y = a.y() + 21 + block.y() - scroll;
                if (y + block.h() < a.y() || y >= a.bottom()) continue;
                if (block.art() != null) {
                    // La imagen va primero: su bloque tambien trae linea nula, asi
                    // que antes caia en la rama del divisor y la foto nunca se
                    // dibujaba: solo quedaba el hueco con una raya arriba.
                    var box = imageBox(block);
                    var art = block.art();
                    ResourceLocation photo = texture(art);
                    if (box.w() > 2 && box.h() > 2) {
                        if (SiegeTextures.drawable(photo)) {
                            g.blit(photo, box.x(), box.y(), box.w(), box.h(), 0, 0,
                                    art.width(), art.height(), art.width(), art.height());
                            SiegeTheme.frame(g, box.x(), box.y(), box.w(), box.h(), SiegePaper.rule());
                            if (a.contains(mouseX, mouseY) && box.contains(mouseX, mouseY))
                                SiegeTheme.frame(g, box.x(), box.y(), box.w(), box.h(), SiegeTheme.GOLD);
                        } else {
                            // Ni un hueco mudo: se dice que la copia no se pudo montar.
                            g.drawString(font, SiegeTextFit.cutPlain(
                                            label("IMAGEN NO DISPONIBLE", "IMAGE UNAVAILABLE"), box.w() - 8),
                                    box.x() + 4, box.y() + 4, SiegePaper.muted(), false);
                        }
                    }
                } else if (block.head() != null) {
                    SiegePaper.subhead(g, a.x() + 8, y, a.w() - 26, block.head(), accent);
                } else if (block.line() == null) {
                    // Divisor del indice: no hay texto, solo una linea de color.
                    g.fill(a.x() + 8, y, a.right() - 8, y + Math.max(1, block.h()), SiegePaper.rule());
                } else {
                    g.drawString(font, block.line(), a.x() + 8, y, SiegePaper.tint(block.color()), false);
                }
            }
            renderLevels(g, a);
        }
        g.disableScissor();
        // La busqueda aproximada no se avisa con temporizador: mientras los
        // resultados sean aproximados, el aviso tiene que seguir a la vista.
        if ((approximate || stickyNotice || System.currentTimeMillis() < copyNoticeUntil) && !notice.isBlank()) {
            String copied = notice;
            int noticeX = a.right() - 10 - font.width(copied);
            g.fill(noticeX - 4, a.y() + 8, a.right() - 6, a.y() + 22, 0xCC171410);
            g.drawString(font, copied, noticeX, a.y() + 11, SiegePaper.tint(SiegeTheme.GOLD), false);
        }
        up.active = scroll > 0; down.active = scroll < maxScroll;
        reveal.visible = locked();
        if (maxScroll > 0) {
            int track = Math.max(1, a.h() - 8);
            thumbHeight = SiegeUiLayout.scrollThumb(track, contentHeight);
            thumbY = a.y() + 4 + (track - thumbHeight) * scroll / maxScroll;
            g.fill(a.right() - 6, a.y() + 4, a.right() - 5, a.bottom() - 4, SiegePaper.rule());
            g.fill(a.right() - 7, thumbY, a.right() - 4, thumbY + thumbHeight, dragging ? SiegePaper.ink() : SiegePaper.tint(accent));
        }
        super.render(g, mouseX, mouseY, partialTick);

        SiegeUiSounds.updateHover(children());
    }

    /** Que se busco y como volver al indice, bajo el rotulo de hoja vacia. */
    private void renderEmptyNote(GuiGraphics g, SiegeGuideLayout.Rect a) {
        for (Block note : blocks) if (note.line() != null)
            g.drawString(font, note.line(), a.x() + 8, a.y() + 40 + note.y(), SiegePaper.tint(note.color()), false);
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
            // Con la busqueda puesta y la seccion vacia, Intro lleva a la que si
            // tiene coincidencias: el aviso de la 5.77.12 deja de ser solo texto.
            // Con resultados en pantalla, Intro suelta la busqueda: las flechas pasan
            // a recorrer la ficha, que es lo unico que puede hacer el jugador despues.
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER && !entries.isEmpty()) {
                setFocused(null);
                return true;
            }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER && entries.isEmpty() && suggestion != null) {
                // Se conserva la consulta: el jugador quiere ver esos resultados, no
                // empezar de cero en otra pestana.
                remember(); favoritesOnly = false; manual = false; category = suggestion;
                entry = null; page = scroll = 0; refreshEntries(); SiegeUiSounds.category();
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_B && entry != null) {
            toggleBookmark();
            return true;
        }
        // El expediente se recorre con el teclado como cualquier otra lista: sin
        // esto, leer un articulo largo obligaba a volver al raton. El indice se
        // mueve fila a fila y el texto, una pagina por vez.
        SiegeListKeys.Action action = SiegeListKeys.action(keyCode, modifiers);
        if (action != SiegeListKeys.Action.NONE) {
            // Un solo par de teclas: la rueda del raton decide donde mira el
            // jugador, pero el teclado tiene que servir sin mover el raton. Con
            // el indice a la vista mueve filas; sobre el articulo, renglones.
            if (overArticle()) {
                int step = Math.max(1, font.lineHeight + 3);
                int visibleRows = Math.max(1, (layout.article().h() - 16) / step);
                SiegeSettingsScroll.Command command = switch (action) {
                    case PREVIOUS -> SiegeSettingsScroll.Command.PREVIOUS;
                    case NEXT -> SiegeSettingsScroll.Command.NEXT;
                    case PAGE_UP -> SiegeSettingsScroll.Command.PAGE_UP;
                    case PAGE_DOWN -> SiegeSettingsScroll.Command.PAGE_DOWN;
                    case FIRST -> SiegeSettingsScroll.Command.FIRST;
                    case LAST -> SiegeSettingsScroll.Command.LAST;
                    case NONE -> SiegeSettingsScroll.Command.NONE;
                };
                scroll = SiegeSettingsScroll.apply(scroll, maxScroll, visibleRows, step, command);
                remember();
            } else if (!entries.isEmpty()) {
                int current = Math.max(0, entries.indexOf(entry));
                int next = SiegeListKeys.apply(current, entries.size() - 1, action, layout.capacity());
                if (next != current || entry == null) {
                    remember();
                    entry = entries.get(next);
                    page = next / layout.capacity();
                    scroll = positions.getOrDefault(entry.id(), 0);
                    buildList();
                    buildArticle();
                    SiegeUiSounds.selection();
                }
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
