package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Paleta de acciones Ctrl+K: un indice, un filtro y Enter.
 *
 * Sin texto muestra los destinos en el orden de uso. Escribir filtra por titulo,
 * detalle o palabra clave. Enter abre el destino elegido o invierte el
 * interruptor; Esc cierra la paleta y deja la pantalla donde estaba.
 */
public final class SiegeCommandPaletteScreen extends Screen {
    private static final int ROWS = 8;

    private final Screen parent;
    private final List<SiegeButton> rows = new ArrayList<>();
    private final List<SiegeCommandPalette.Command> visible = new ArrayList<>();
    private EditBox search;
    private SiegePaletteLayout layout;
    private SiegeCommandPalette.Command selected;
    private int offset;

    public SiegeCommandPaletteScreen(Screen parent) {
        super(Component.literal("SIEGE // PALETA"));
        this.parent = parent;
    }

    /** Ctrl+K en el teclado fisico: la unica combinacion que abre la paleta. */
    public static boolean opensPalette(int keyCode, int modifiers) {
        return keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_K
                && (modifiers & org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL) != 0;
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        rows.clear();
        layout = SiegePaletteLayout.of(width, height, SiegeCommandPalette.all().size());

        search = new EditBox(font, layout.x + 10, layout.searchY, layout.width - 20,
                SiegePaletteLayout.SEARCH_HEIGHT,
                Component.literal(label("Buscar acción", "Search action")));
        search.setHint(Component.literal(label(
                "Escriba una acción o un destino…", "Type an action or destination…")));
        search.setResponder(value -> {
            offset = 0;
            // Cada consulta empieza por su mejor coincidencia, nunca por una
            // selección heredada y quizá fuera de la ventana visible.
            selected = null;
            refresh();
        });
        addRenderableWidget(search);
        setInitialFocus(search);

        SiegeButton close = addRenderableWidget(new SiegeButton(layout.x + layout.width - 62, 7, 54, 18,
                Component.literal(label("CERRAR", "CLOSE")), b -> onClose(), SiegeTheme.RED)
                .withIcon("back").setCompactCenter(true).withShortcut("Esc"));
        close.setTooltip(Tooltip.create(Component.literal(label(
                "Cierra la paleta sin ejecutar la acción seleccionada.",
                "Close the palette without running the selected action."))));

        for (int i = 0; i < ROWS; i++) {
            int slot = i;
            SiegeButton row = new SiegeButton(layout.x + 8, 0, Math.max(40, layout.width - 16),
                    SiegePaletteLayout.ROW_HEIGHT, Component.empty(), b -> activate(slot),
                    SiegeTheme.CYAN);
            row.visible = false;
            row.active = false;
            rows.add(addRenderableWidget(row));
        }
        refresh();
    }

    private void refresh() {
        if (search == null) return;
        // Conserva todas las coincidencias: el desplazamiento y el teclado
        // ya gestionan la lista completa; recortar aquí ocultaba acciones sin aviso.
        int cap = SiegeCommandPalette.all().size();
        visible.clear();
        visible.addAll(SiegeCommandPalette.search(search.getValue(), spanish(), cap));
        if (selected == null || visible.stream().noneMatch(c -> c.id().equals(selected.id()))) {
            selected = visible.isEmpty() ? null : visible.get(0);
        }
        refreshRows();
    }

    private void refreshRows() {
        int slots = layout == null ? ROWS : Math.min(rows.size(), Math.max(1, layout.visibleRows));
        offset = Math.max(0, Math.min(offset, Math.max(0, visible.size() - slots)));
        for (int i = 0; i < rows.size(); i++) {
            SiegeButton row = rows.get(i);
            int index = offset + i;
            boolean present = i < slots && index < visible.size();
            row.visible = present;
            row.active = present;
            if (!present) continue;
            SiegeCommandPalette.Command command = visible.get(index);
            row.setY(layout.rowY(i));
            row.setX(layout.x + 8);
            row.setWidth(Math.max(40, layout.width - 16));
            row.setMessage(Component.literal(fit(
                    command.title(spanish()) + "  ·  " + command.group().label(spanish()),
                    layout.width - 34)));
            row.setSelected(selected != null && selected.id().equals(command.id()));
            row.withBadge(command.kind() == SiegeCommandPalette.Kind.TOGGLE
                    ? toggleBadge(command.id()) : "");
            // El detalle sigue visible para la selección; el tooltip permite
            // inspeccionar otras coincidencias sin cambiar el foco ni ejecutar.
            row.setTooltip(Tooltip.create(Component.literal(command.detail(spanish()))));
        }
        rows.stream().filter(row -> row.visible).findFirst().ifPresent(row -> {
            if (children().contains(search)) setInitialFocus(search);
        });
    }

    private String toggleBadge(String id) {
        boolean enabled = switch (id) {
            case "music-toggle" -> SiegeConfig.music;
            case "contrast-toggle" -> SiegeConfig.highContrast;
            case "auto-contrast-toggle" -> SiegeConfig.autoContrast;
            case "flashes-toggle" -> SiegeConfig.reduceFlashes;
            default -> false;
        };
        return label(enabled ? "SÍ" : "NO", enabled ? "ON" : "OFF");
    }

    private void select(int slot) {
        int index = offset + slot;
        if (index < 0 || index >= visible.size()) return;
        selected = visible.get(index);
        SiegeUiSounds.selection();
        refreshRows();
    }

    private void activate(int slot) {
        select(slot);
        run();
    }

    /** Ejecuta la accion elegida y cierra la paleta. */
    private void run() {
        if (selected == null || minecraft == null) return;
        SiegeUiSounds.confirm();
        if (selected.kind() == SiegeCommandPalette.Kind.TOGGLE) {
            switch (selected.id()) {
                case "music-toggle" -> {
                    SiegeConfig.music = !SiegeConfig.music;
                    SiegeConfig.save();
                }
                case "contrast-toggle" -> {
                    SiegeConfig.highContrast = !SiegeConfig.highContrast;
                    SiegeConfig.save();
                }
                case "auto-contrast-toggle" -> {
                    SiegeConfig.autoContrast = !SiegeConfig.autoContrast;
                    SiegeConfig.save();
                }
                case "flashes-toggle" -> {
                    SiegeConfig.reduceFlashes = !SiegeConfig.reduceFlashes;
                    SiegeConfig.save();
                }
                default -> { }
            }
            // Un interruptor no cambia de pantalla: la paleta se queda abierta
            // para poder encadenar otra accion.
            refresh();
            return;
        }
        if (parent != null) minecraft.setScreen(parent);
        openRoute(selected.id());
    }

    private void openRoute(String id) {
        if (minecraft == null) return;
        Screen target = switch (id) {
            case "deployment" -> new SiegeMultiplayerScreen(parent);
            case "intel" -> new IntelScreenV3(parent);
            case "threats" -> new SiegeThreatBoardScreen(parent);
            case "library" -> new SiegeGuideScreen(parent);
            case "atlas" -> new SiegeAtlasScreen(parent);
            case "races" -> new SiegeRaceAtlasScreen(parent);
            case "progression" -> new SiegeProgressionMapScreen(parent);
            case "manual" -> new SiegeGuideScreen(parent, true);
            case "media" -> new SiegeMediaRoomScreen(parent);
            case "references" -> new SiegeGuideScreen(parent, SiegeGuideData.Category.INSPIRATIONS);
            case "copypaste" -> new SiegeCopyPasteScreen(parent);
            case "settings" -> new SiegeSettingsScreen(parent);
            case "diagnostics" -> new SiegeDiagnosticsScreen(parent);
            case "command" -> new SiegeSystemScreen(parent, SiegeSystemScreen.Area.ACTIONS);
            default -> null;
        };
        if (target != null) minecraft.setScreen(target);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // Un clic fuera de la caja cierra la paleta: es lo que se espera de una
        // ventana superpuesta y evita quedar atrapado si el buscador no enfoca.
        if (layout != null && (mouseX < layout.x || mouseX > layout.x + layout.width
                || mouseY < layout.y || mouseY > layout.y + layout.height)) {
            onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (layout == null || mouseX < layout.x || mouseX >= layout.x + layout.width
                || mouseY < layout.y || mouseY >= layout.y + layout.height) {
            return super.mouseScrolled(mouseX, mouseY, delta);
        }
        int slots = Math.max(1, layout.visibleRows);
        int max = Math.max(0, visible.size() - slots);
        offset = Math.max(0, Math.min(max, offset - (int) Math.signum(delta)));
        refreshRows();
        return true;
    }

    /**
     * Teclado: flechas mueven la seleccion, AvPag/RePag la pagina, Enter ejecuta
     * y Esc cierra. Con el buscador enfocado las letras siguen siendo del texto.
     */
        /** Teclas de la ficha, declaradas una sola vez (5.70). */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {

        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        int slots = layout == null ? ROWS : Math.max(1, layout.visibleRows);
        SiegeListKeys.Action action = SiegeListKeys.action(keyCode);
        if (action != SiegeListKeys.Action.NONE && !visible.isEmpty()) {
            int index = selected == null ? 0 : visible.indexOf(selected);
            int next = switch (action) {
                case PREVIOUS -> index - 1;
                case NEXT -> index + 1;
                case PAGE_UP -> index - Math.max(1, slots - 1);
                case PAGE_DOWN -> index + Math.max(1, slots - 1);
                case FIRST -> 0;
                case LAST -> visible.size() - 1;
                default -> index;
            };
            next = Math.max(0, Math.min(visible.size() - 1, next));
            selected = visible.get(next);
            offset = SiegeListKeys.reveal(offset, next, slots);
            SiegeUiSounds.selection();
            refreshRows();
            return true;
        }
        if (SiegeListKeys.confirm(keyCode)) {
            run();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeBackgrounds.render(g, width, height, System.currentTimeMillis());
        g.fill(0, 0, width, height, SiegeConfig.highContrast ? 0xD9000000 : 0xA6000000);
        if (layout == null) return;
        SiegeTheme.panel(g, layout.x, layout.y, layout.width, layout.height, SiegeTheme.CYAN);

        String title = label("PALETA DE ACCIONES", "ACTION PALETTE");
        g.drawString(font, fit(title, layout.width - 90), layout.x + 10, layout.y + 8,
                SiegeTheme.INK, false);
        String hint = label("Ctrl+K", "Ctrl+K");
        g.drawString(font, hint, layout.x + layout.width - font.width(hint) - 10, layout.y + 8,
                SiegeTheme.CYAN, false);

        int metaY = layout.searchY + SiegePaletteLayout.SEARCH_HEIGHT + 1;
        String resultRange = visible.isEmpty() ? "0 / 0"
                : (offset + 1) + "–" + Math.min(visible.size(), offset + layout.visibleRows)
                        + " / " + visible.size();
        int rangeX = layout.x + layout.width - 10 - font.width(resultRange);
        String sectionLabel = label("ACCIONES", "ACTIONS");
        g.drawString(font, fit(sectionLabel, Math.max(1, rangeX - (layout.x + 10) - 8)),
                layout.x + 10, metaY, SiegeTheme.MUTED, false);
        g.drawString(font, resultRange, rangeX, metaY, SiegeTheme.CYAN, false);
        if (!visible.isEmpty() && selected != null) {
            g.drawString(font, fit(selected.detail(spanish()), layout.width - 20),
                    layout.x + 10, layout.rowsTop - 11, SiegeTheme.CYAN, false);
        }
        if (visible.isEmpty()) {
            g.drawString(font, fit(label("Sin acciones que coincidan. Ajuste el término.",
                            "No matching actions. Adjust the term."), layout.width - 20),
                    layout.x + 10, layout.rowsTop + 2, SiegeTheme.MUTED, false);
        }
        super.render(g, mouseX, mouseY, partialTick);

        g.drawString(font, fit(label(
                        "↑↓ elegir · Re/Av Pág o rueda mover · Enter ejecutar · Esc cerrar",
                        "↑↓ select · PgUp/PgDn or wheel scroll · Enter run · Esc close"), layout.width - 20),
                layout.x + 10, layout.y + layout.height - 12, SiegeTheme.MUTED, false);
        SiegeUiSounds.updateHover(children());
        SiegeScreenChrome.renderOverlay(this, g);
    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }

    @Override
    public void onClose() { if (minecraft != null) minecraft.setScreen(parent); }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
