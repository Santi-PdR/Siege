package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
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
    private int rowsVisible = 1;

    public SiegeRaceVariantsScreen(Screen parent, String raceId) {
        super(Component.literal("SIEGE // RACE PATHS"));
        this.parent = parent;
        this.raceId = raceId == null ? "" : raceId;
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        SiegeKeyHints.reset();
        int margin = width < 520 ? 8 : Math.max(14, width / 70);
        panelX = margin;
        panelY = 36;
        panelW = Math.max(1, width - margin * 2);
        panelH = Math.max(1, height - panelY - 24);

        addRenderableWidget(new SiegeButton(8, 7, 82, 19, Component.literal(label("VOLVER", "BACK")),
                b -> onClose(), SiegeTheme.RED).withIcon("back").setCompactCenter(true));

        paths.clear();
        buttons.clear();
        for (String id : entries()) {
            SiegeKnowledgeData.Entry entry = SiegeKnowledgeRegistry.get(id);
            if (entry != null) paths.add(entry);
        }
        int listTop = panelY + 58;
        int listBottom = panelY + panelH - 10;
        int step = 27;
        // Antes se apilaban todos los botones: con una ventana baja el ultimo
        // quedaba fuera del panel y del area visible. Ahora se calcula cuantos
        // caben y el resto se alcanza con la ventana.
        rowsVisible = Math.max(1, Math.min(paths.size(), Math.max(1, (listBottom - listTop) / step)));
        for (int i = 0; i < rowsVisible; i++) {
            int slot = i;
            SiegeButton button = new SiegeButton(panelX + 12, listTop + i * step, panelW - 24, 22,
                    Component.empty(), b -> open(paths.get(Math.min(paths.size() - 1, offset + slot))),
                    SiegeTheme.GOLD).withIcon("intel");
            buttons.add(addRenderableWidget(button));
        }
        offset = 0;
        refreshRows();
        if (!buttons.isEmpty()) setFocused(buttons.get(0));
    }

    private void open(SiegeKnowledgeData.Entry entry) {
        if (entry == null) return;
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
    private SiegeKeyHints.Keys keys() {
        return new SiegeKeyHints.Keys()
                .add("↑ ↓ / J K", label("recorrer variantes", "move through variants"))
                .add("Re Pág / Av Pág", label("saltar de a una página", "jump a page at a time"))
                .add("Enter", label("abrir la variante", "open the variant"))
                .add("F1", label("ver esta ayuda", "show this help"));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (SiegeKeyHints.handle(keyCode)) return true;
        SiegeListKeys.Action action = SiegeListKeys.action(keyCode);
        if (SiegeListKeys.confirm(keyCode)) {
            int slot = Math.max(0, focusedSlot());
            if (!paths.isEmpty()) open(paths.get(Math.min(paths.size() - 1, offset + slot)));
            return true;
        }
        if (action == SiegeListKeys.Action.NONE) return super.keyPressed(keyCode, scanCode, modifiers);
        int current = offset + Math.max(0, focusedSlot());
        if (action == SiegeListKeys.Action.PREVIOUS || action == SiegeListKeys.Action.NEXT) {
            int next = Math.max(0, Math.min(paths.size() - 1,
                    current + (action == SiegeListKeys.Action.NEXT ? 1 : -1)));
            offset = SiegeListKeys.reveal(offset, next, buttons.size());
            refreshRows();
            if (!buttons.isEmpty()) setFocused(buttons.get(Math.max(0, next - offset)));
            SiegeUiSounds.selection();
            return true;
        }
        offset = SiegeListKeys.apply(offset, maxOffset(), action, buttons.size());
        refreshRows();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (maxOffset() > 0 && mouseY >= panelY && mouseY <= panelY + panelH) {
            offset = Math.max(0, Math.min(maxOffset(), offset - (int) Math.signum(delta)));
            refreshRows();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    private List<String> entries() {
        return switch (raceId) {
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
        SiegeBackgrounds.render(g, width, height, System.currentTimeMillis());
        g.fill(0, 0, width, height, SiegeConfig.highContrast ? 0xC7000000 : 0x9B000000);
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, SiegeTheme.GOLD);
        g.drawString(font, fit(title() + " // " + SiegeRuntimeStatus.version(), panelW - 24),
                panelX + 12, panelY + 10, SiegeTheme.INK, false);
        g.drawString(font, fit(description(), panelW - 24), panelX + 12, panelY + 25, SiegeTheme.MUTED, false);
        SiegeTheme.divider(g, panelX + 10, panelY + 46, panelW - 20, SiegeTheme.GOLD);
        if (paths.isEmpty()) {
            g.drawString(font, label("Sin rutas conocidas para esta raza.", "No known paths for this race."),
                    panelX + 12, panelY + 60, SiegeTheme.MUTED, false);
        } else if (maxOffset() > 0) {
            String pages = (offset + 1) + "-" + (offset + buttons.size()) + "/" + paths.size();
            g.drawString(font, pages, panelX + panelW - 12 - font.width(pages), panelY + panelH - 22,
                    SiegeTheme.MUTED, false);
        }
        super.render(g, mouseX, mouseY, partialTick);
        SiegeUiSounds.updateHover(children());
        SiegeScreenChrome.renderOverlay(this, g);
        SiegeKeyHints.markActive("Enter");
        SiegeKeyHints.renderScreen(this, g, keys(), true);
    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }
    @Override public void onClose() { if (minecraft != null) minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
