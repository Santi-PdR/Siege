package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Small browser for races whose progression branches into named variants/evolutions. */
public final class SiegeRaceVariantsScreen extends Screen {
    private final Screen parent;
    private final String raceId;
    private int panelX, panelY, panelW, panelH;
    /** Rutas visibles y su ventana: con muchas variantes los botones se salian del panel. */
    private final List<SiegeKnowledgeData.Entry> paths = new ArrayList<>();
    private final List<SiegeButton> buttons = new ArrayList<>();
    private int offset;
    private String selectedEntryId;
    private int rowsVisible = 1;
    private int previewTop;
    // Esquema de ramas: carril, eje y paso entre filas.
    private int branchGutter, branchX, branchTop, branchStep = 27;
    private final SiegeSheet sheet = new SiegeSheet();

    public SiegeRaceVariantsScreen(Screen parent, String raceId) {
        super(Component.literal("SIEGE // RACE PATHS"));
        this.parent = parent;
        this.raceId = raceId == null ? "" : raceId;
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        int margin = width < 520 ? 8 : Math.max(14, width / 70);
        panelX = margin;
        // Misma banda superior que el resto de las hojas.
        panelY = SiegeUiLayout.panelTop(SiegeUiLayout.density(width, height) == SiegeUiLayout.Density.ULTRA_COMPACT
                || SiegeUiLayout.density(width, height) == SiegeUiLayout.Density.COMPACT);
        panelW = Math.max(1, width - margin * 2);
        panelH = Math.max(1, height - panelY - 24);

        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, 82, 19, Component.literal(label("VOLVER", "BACK")),
                b -> onClose(), SiegeTheme.RED).withShortcut("Esc").withIcon("back").setCompactCenter(true));
        back.setTooltip(Tooltip.create(Component.literal(label(
                "Vuelve al Atlas de Razas; el personaje no se altera.",
                "Return to the Race Atlas; the character is not altered."))));

        paths.clear();
        buttons.clear();
        for (String id : entries()) {
            SiegeKnowledgeData.Entry entry = SiegeKnowledgeRegistry.get(id);
            if (entry != null) paths.add(entry);
        }
        int listTop = panelY + 28;
        int listBottom = panelY + panelH - 10 - (panelH >= 190 ? 104 : 0);
        int step = 27;
        // Antes se apilaban todos los botones: con una ventana baja el ultimo
        // quedaba fuera del panel y del area visible. Ahora se calcula cuantos
        // caben y el resto se alcanza con la ventana.
        rowsVisible = Math.min(paths.size(), Math.max(1, (listBottom - listTop) / step));
        previewTop = listTop + rowsVisible * step + 8;
        // Las variantes cuelgan de la raíz: el carril de la izquierda lleva el
        // tronco y cada fila su rama, como el esquema de una familia de razas.
        branchGutter = panelW >= 300 ? 18 : 0;
        for (int i = 0; i < rowsVisible; i++) {
            int slot = i;
            SiegeButton button = new SiegeButton(panelX + 12 + branchGutter, listTop + i * step,
                    panelW - 24 - branchGutter, 22,
                    Component.empty(), b -> open(paths.get(Math.min(paths.size() - 1, offset + slot))),
                    SiegeTheme.GOLD).withIcon("intel");
            buttons.add(addRenderableWidget(button));
        }
        branchX = panelX + 12 + Math.max(0, branchGutter / 2 - 1);
        branchTop = listTop;
        branchStep = step;
        offset = Math.max(0, Math.min(maxOffset(), offset));
        int selected = -1;
        for (int i = 0; i < paths.size(); i++) {
            if (paths.get(i).id().equals(selectedEntryId)) { selected = i; break; }
        }
        if (selected >= 0) offset = SiegeListKeys.reveal(offset, selected, buttons.size());
        refreshRows();
        if (!buttons.isEmpty()) {
            setFocused(buttons.get(selected >= 0 ? selected - offset : 0));
            refreshRows();
        }
    }

    private void open(SiegeKnowledgeData.Entry entry) {
        if (entry == null) return;
        selectedEntryId = entry.id();
        SiegeUiSounds.confirm();
        minecraft.setScreen(new SiegeKnowledgeFileScreen(this, entry));
    }

    private int maxOffset() {
        return Math.max(0, paths.size() - buttons.size());
    }

    private int focusedSlot() {
        for (int i = 0; i < buttons.size(); i++) if (buttons.get(i).isFocused()) return i;
        return -1;
    }

    private void refreshRows() {
        offset = Math.max(0, Math.min(maxOffset(), offset));
        for (int i = 0; i < buttons.size(); i++) {
            int index = offset + i;
            SiegeButton button = buttons.get(i);
            boolean present = index < paths.size();
            button.visible = present;
            button.active = present;
            if (!present) continue;
            SiegeKnowledgeData.Entry entry = paths.get(index);
            button.setMessage(Component.literal(SiegeTextFit.cut(entry.title(spanish()), Math.max(24, panelW - 60))));
            button.setTooltip(Tooltip.create(Component.literal(entry.title(spanish()) + "\n\n"
                    + entry.summary(spanish()))));
            button.setSelected(button.isFocused());
        }
    }

    /**
     * Teclado para elegir una ruta.
     *
     * La pantalla solo tenia botones: el mouse era el unico camino y ademas no
     * habia forma de pasar a una variante que no entrara en el panel. Flechas,
     * AvPag/RePag, Inicio/Fin y Enter cubren lo mismo que la rueda.
     */
    /** Teclas de la ficha, declaradas una sola vez (5.70). */

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {

        SiegeListKeys.Action action = SiegeListKeys.action(keyCode, modifiers);
        if (SiegeListKeys.confirm(keyCode)) {
            int slot = focusedSlot();
            if (slot >= 0 && offset + slot < paths.size()) {
                open(paths.get(offset + slot));
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        if (action == SiegeListKeys.Action.NONE) return super.keyPressed(keyCode, scanCode, modifiers);
        if (paths.isEmpty()) return true;
        int current = offset + Math.max(0, focusedSlot());
        int next = SiegeListKeys.apply(current, paths.size() - 1, action, buttons.size());
        selectedEntryId = paths.get(next).id();
        offset = SiegeListKeys.reveal(offset, next, buttons.size());
        refreshRows();
        if (!buttons.isEmpty()) setFocused(buttons.get(Math.max(0, next - offset)));
        refreshRows();
        SiegeUiSounds.selection();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!Double.isFinite(delta) || delta == 0.0D) return false;
        if (maxOffset() > 0 && mouseX >= panelX && mouseX < panelX + panelW
                && mouseY >= panelY && mouseY < panelY + panelH) {
            int nextOffset = Math.max(0, Math.min(maxOffset(), offset - (int) Math.signum(delta)));
            if (nextOffset != offset && focusedSlot() >= 0) setFocused(null);
            offset = nextOffset;
            refreshRows();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    /**
     * Fichas que documentan las rutas de una raza.
     *
     * El esquema de ramas ya existía, pero solo se llegaba a él desde tres fichas
     * de la enciclopedia. El atlas pregunta por la misma tabla para ofrecer el
     * camino desde la lámina de la raza, sin duplicar la lista.
     */
    static List<String> pathsOf(String raceId) {
        String id = raceId == null ? "" : raceId;
        return switch (id) {
            case "subhuman" -> List.of(
                    "subhuman-adamantium-human",
                    "subhuman-sorcerer",
                    "subhuman-evil-morty",
                    "subhuman-rick-sanchez");
            case "saiyan" -> List.of("saiyan-transformations");
            case "ghoul" -> List.of("ghoul-progression");
            default -> List.of();
        };
    }

    /** True cuando la raza tiene un esquema de rutas que valga la pena abrir. */
    static boolean hasPaths(String raceId) { return !pathsOf(raceId).isEmpty(); }

    private List<String> entries() { return pathsOf(raceId); }

    private String title() {
        return switch (raceId) {
            case "subhuman" -> label("VARIANTES SUBHUMAN", "SUBHUMAN VARIANTS");
            case "saiyan" -> label("TRANSFORMACIONES SAIYAN", "SAIYAN TRANSFORMATIONS");
            case "ghoul" -> label("EVOLUCIONES GHOUL", "GHOUL EVOLUTIONS");
            default -> label("RUTAS DE RAZA", "RACE PATHS");
        };
    }

    private String description() {
        return switch (raceId) {
            case "subhuman" -> label(
                    "Subhuman es una familia. Cada variante conocida tiene su propia ficha y no se mezcla con Human normal.",
                    "Subhuman is a family. Each known variant has its own entry and is not mixed with normal Human.");
            case "saiyan" -> label(
                    "Saiyan progresa mediante entrenamiento y transformaciones conocidas, no con una única receta V1→V4.",
                    "Saiyan progresses through training and known transformations rather than one V1→V4 recipe.");
            case "ghoul" -> label(
                    "Ghoul combina progreso por carne con evoluciones separadas como V2 y Super Ghoul.",
                    "Ghoul combines meat-based progression with separate evolutions such as V2 and Super Ghoul.");
            default -> label("No hay rutas separadas conocidas para mostrar.", "No separate known paths to show.");
        };
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying();
        SiegeScreenChrome.renderDesk(g, width, height, this);
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, SiegeTheme.GOLD);
        SiegeScreenChrome.renderLetterhead(g, this, width, 100, width - 10, title(),
                paths.size() + " " + label(paths.size() == 1 ? "REGISTRO" : "REGISTROS",
                        paths.size() == 1 ? "RECORD" : "RECORDS"), SiegeTheme.GOLD);
        g.drawString(font, SiegeTextFit.sentences(description(), panelW - 24), panelX + 12, panelY + 9, SiegeTheme.MUTED, false);
        if (paths.isEmpty()) {
            g.drawString(font, label("Sin rutas conocidas para esta raza.", "No known paths for this race."),
                    panelX + 12, panelY + 32, SiegeTheme.MUTED, false);
        } else if (maxOffset() > 0) {
            String pages = (offset + 1) + "-" + (offset + buttons.size()) + "/" + paths.size();
            g.drawString(font, pages, panelX + panelW - 12 - font.width(pages), panelY + 9,
                    SiegeTheme.MUTED, false);
        }
        renderBranches(g);
        renderPreview(g);
        super.render(g, mouseX, mouseY, partialTick);
        SiegeUiSounds.updateHover(children());
        SiegeScreenChrome.renderOverlay(this, g);

    }

    /**
     * Esquema de la familia: tronco, ramas y nodos.
     *
     * La pantalla era una lista de botones sin decir que todas las rutas salen de
     * la misma raíz. El trazo lo dice sin una sola palabra más: un tronco que baja
     * del nodo raíz y una rama por variante, con el nodo relleno en la elegida.
     */
    private void renderBranches(GuiGraphics g) {
        if (branchGutter <= 0 || buttons.isEmpty()) return;
        int ink = 0xCC8C7D64;
        int last = -1;
        for (int i = 0; i < buttons.size(); i++) if (buttons.get(i).visible) last = i;
        if (last < 0) return;
        int firstY = branchTop + 11;
        int lastY = branchTop + last * branchStep + 11;
        g.fill(branchX, firstY - 6, branchX + 1, lastY, ink);
        g.fill(branchX - 2, firstY - 8, branchX + 3, firstY - 5, SiegeTheme.GOLD);
        g.drawString(font, label("RAÍZ", "ROOT"), branchX + 5, firstY - 15, SiegeTheme.MUTED, false);
        int focused = Math.max(0, focusedSlot());
        for (int i = 0; i <= last; i++) {
            int y = branchTop + i * branchStep + 11;
            g.fill(branchX, y, branchX + branchGutter / 2 + 2, y + 1, ink);
            int node = i == focused ? SiegeTheme.GOLD : 0xFF8C7D64;
            g.fill(branchX + branchGutter / 2, y - 2, branchX + branchGutter / 2 + 3, y + 3, node);
        }
    }

    /** Extracto del registro senalado, para decidir sin abrir cada ficha. */
    private void renderPreview(GuiGraphics g) {
        if (paths.isEmpty() || panelY + panelH - previewTop < 60) return;
        int slot = Math.max(0, focusedSlot());
        for (int i = 0; i < buttons.size(); i++) if (buttons.get(i).visible && buttons.get(i).isHovered()) slot = i;
        SiegeKnowledgeData.Entry entry = paths.get(Math.min(paths.size() - 1, offset + slot));
        int top = previewTop;
        SiegePaper.sheet(g, panelX + 10, top - 8, panelW - 20, panelY + panelH - top - 1, SiegeTheme.GOLD);
        // El escudo de la raza abre el extracto: la misma marca que el índice del
        // atlas, para que el esquema de ramas se lea como parte del mismo registro.
        SiegeRaceAtlasData.Race race = SiegeRaceAtlasData.byId(raceId);
        int seal = race != null && panelW >= 260 && panelY + panelH - top >= 96 ? 24 : 0;
        if (seal > 0) SiegeRaceSeal.draw(g, panelX + 22, top, seal, race, SiegeTheme.GOLD, false);
        int x = panelX + 22 + (seal > 0 ? seal + 8 : 0);
        int w = panelW - 44 - (seal > 0 ? seal + 8 : 0);
        SiegePaper.title(g, x, top, w, entry.title(spanish()), entry.domain().label(spanish()), SiegeTheme.GOLD);
        sheet.set(font, entry.summary(spanish()) + "\n\n" + entry.body(spanish()), w)
                .render(g, font, x, top + 34, w, panelY + panelH - 14, 0, SiegeTheme.GOLD);
    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }
    @Override public void onClose() { SiegeUiSounds.back(); if (minecraft != null) minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
