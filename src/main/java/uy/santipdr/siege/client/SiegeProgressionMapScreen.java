package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Visual progression map linked to the server encyclopedia. */
public final class SiegeProgressionMapScreen extends Screen {
    private final Screen parent;
    private final List<SiegeButton> nodeButtons = new ArrayList<>();
    private SiegeProgressionData.Track track = SiegeProgressionData.tracks().get(0);
    private SiegeProgressionData.Node selected;
    private int panelX, panelY, panelW, panelH, mapX, mapY, mapW, detailX, detailY, detailW, detailH;
    private boolean compact;
    private int compactColumns = 1, compactStep = 24;

    public SiegeProgressionMapScreen(Screen parent) {
        super(Component.literal("SIEGE // PROGRESSION MAP"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        nodeButtons.clear();
        compact = width < 680 || height < 390;
        int margin = compact ? 7 : Math.max(12, width / 80);
        panelX = margin;
        panelY = compact ? 31 : 38;
        panelW = Math.max(1, width - margin * 2);
        panelH = Math.max(1, height - panelY - (compact ? 18 : 24));

        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, compact ? 62 : 88, 19,
                Component.literal(label("VOLVER", "BACK")), b -> onClose(), SiegeTheme.RED).withShortcut("Esc")
                .withIcon("back").setCompactCenter(true));
        back.setTooltip(Tooltip.create(Component.literal(label(
                "Vuelve a la pantalla anterior sin alterar la progresión del servidor.",
                "Return to the previous screen; server progression is not changed."))));
        SiegeButton races = addRenderableWidget(new SiegeButton(Math.max(8, width - (compact ? 82 : 114) - 8), 7,
                compact ? 82 : 114, 19, Component.literal(label("RAZAS", "RACES")),
                b -> minecraft.setScreen(new SiegeRaceAtlasScreen(this)), SiegeTheme.CYAN)
                .withIcon("intel").setCompactCenter(true));
        races.setTooltip(Tooltip.create(Component.literal(label(
                "Abre el atlas de razas para consultar rarezas y variantes.",
                "Open the Race Atlas to browse rarities and variants."))));

        int tabY = panelY + 42;
        int gap = 3;
        int tabX = panelX + 10;
        int tabW = panelW - 20;
        int count = SiegeProgressionData.tracks().size();
        int cellW = Math.max(38, (tabW - gap * (count - 1)) / count);
        for (int i = 0; i < count; i++) {
            SiegeProgressionData.Track t = SiegeProgressionData.tracks().get(i);
            int x = tabX + i * (cellW + gap);
            int w = i == count - 1 ? panelX + panelW - 10 - x : cellW;
            SiegeButton tab = new SiegeButton(x, tabY, w, 19,
                    Component.literal(trackButtonLabel(t, w)), b -> selectTrack(t), SiegeTheme.GOLD)
                    .setCompactCenter(true).setSelected(t.id().equals(track.id()));
            tab.setTooltip(Tooltip.create(Component.literal(t.description(spanish()))));
            addRenderableWidget(tab);
        }

        int bodyTop = tabY + 29;
        if (compact) {
            mapX = panelX + 10;
            mapY = bodyTop;
            mapW = panelW - 20;
            int nodeCount = track.nodes().size();
            boolean tight = bodyTop + nodeCount * 24 + 70 > panelY + panelH;
            compactColumns = tight ? 2 : 1;
            compactStep = tight ? 19 : 24;
            int rows = (nodeCount + compactColumns - 1) / compactColumns;
            detailX = mapX;
            detailY = bodyTop + rows * compactStep + (tight ? 4 : 10);
            detailW = mapW;
            detailH = Math.max(55, panelY + panelH - detailY - 10);
        } else {
            mapX = panelX + 10;
            mapY = bodyTop;
            mapW = Math.max(300, panelW * 58 / 100);
            detailX = mapX + mapW + 10;
            detailY = bodyTop;
            detailW = panelX + panelW - 10 - detailX;
            detailH = Math.max(90, panelY + panelH - detailY - 10);
        }
        buildNodes();
    }

    private void selectTrack(SiegeProgressionData.Track next) {
        track = next;
        selected = null;
        SiegeUiSounds.category();
        rebuildWidgets();
    }

    private void buildNodes() {
        nodeButtons.clear();
        List<SiegeProgressionData.Node> nodes = track.nodes();
        if (selected == null || nodes.stream().noneMatch(node -> node.id().equals(selected.id())))
            selected = nodes.isEmpty() ? null : nodes.get(0);
        int gap = compact ? 5 : 8;
        int h = compact ? 19 : 23;
        if (compact) {
            for (int i = 0; i < nodes.size(); i++) {
                SiegeProgressionData.Node node = nodes.get(i);
                int column = i % compactColumns;
                int row = i / compactColumns;
                int columnGap = compactColumns == 1 ? 0 : 4;
                int buttonWidth = (mapW - columnGap * (compactColumns - 1)) / compactColumns;
                int x = mapX + column * (buttonWidth + columnGap);
                int y = mapY + row * compactStep;
                int buttonHeight = compactStep == 19 ? 16 : h;
                SiegeButton button = new SiegeButton(x, y, buttonWidth, buttonHeight,
                        Component.literal((i + 1) + " // " + fit(node.title(spanish()), Math.max(20, buttonWidth - 70))),
                        b -> choose(node), node.status().accent()).withIcon("overview");
                button.setSelected(selected != null && selected.id().equals(node.id()));
                button.withBadge(node.status().label(spanish()));
                button.setTooltip(Tooltip.create(Component.literal(node.summary(spanish()) + " · "
                        + node.status().label(spanish()))));
                nodeButtons.add(addRenderableWidget(button));
            }
        } else {
            int count = Math.max(1, nodes.size());
            // The five-node Trials track must fit the map at the wide-layout
            // threshold too; a fixed minimum width spilled into the detail pane.
            int w = Math.max(1, Math.min(190, (mapW - gap * Math.max(0, count - 1)) / count));
            int total = count * w + Math.max(0, count - 1) * gap;
            int x0 = mapX + Math.max(0, (mapW - total) / 2);
            int y = mapY + Math.max(22, detailH / 3);
            for (int i = 0; i < nodes.size(); i++) {
                SiegeProgressionData.Node node = nodes.get(i);
                int x = x0 + i * (w + gap);
                SiegeButton button = new SiegeButton(x, y, w, h,
                        Component.literal((i + 1) + " // " + fit(node.title(spanish()), Math.max(20, w - 38))),
                        b -> choose(node), node.status().accent()).withIcon("overview").setCompactCenter(true);
                button.setSelected(selected != null && selected.id().equals(node.id()));
                button.withBadge(node.status().label(spanish()));
                button.setTooltip(Tooltip.create(Component.literal(node.summary(spanish()) + " · "
                        + node.status().label(spanish()))));
                nodeButtons.add(addRenderableWidget(button));
            }
        }
    }

    /**
     * Teclado del mapa: las flechas cambian de nodo y Enter abre su ficha.
     *
     * Era la unica pantalla de lista que seguia exigiendo raton; con cinco o seis
     * nodos por via, recorrerlos a mano era el camino normal.
     */
    /** Teclas de la ficha, declaradas una sola vez (5.70). */

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {

        SiegeListKeys.Action action = SiegeListKeys.action(keyCode, modifiers);
        List<SiegeProgressionData.Node> nodes = track.nodes();
        if (action != SiegeListKeys.Action.NONE && !nodes.isEmpty()) {
            setFocused(null);
            int current = selected == null ? -1 : indexOf(nodes, selected.id());
            int next = SiegeListKeys.apply(Math.max(0, current), nodes.size() - 1, action, Math.max(1, nodes.size()));
            choose(nodes.get(next));
            return true;
        }
        if (SiegeListKeys.confirm(keyCode) && getFocused() instanceof SiegeButton)
            return super.keyPressed(keyCode, scanCode, modifiers);
        if (selected != null && (SiegeListKeys.confirm(keyCode))) {
            SiegeKnowledgeData.Entry info = SiegeKnowledgeRegistry.get(selected.knowledgeId());
            if (info != null) {
                SiegeUiSounds.confirm();
                minecraft.setScreen(new SiegeKnowledgeFileScreen(this, info));
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private static int indexOf(List<SiegeProgressionData.Node> nodes, String id) {
        for (int i = 0; i < nodes.size(); i++) if (nodes.get(i).id().equals(id)) return i;
        return 0;
    }

    private void choose(SiegeProgressionData.Node node) {
        selected = node;
        SiegeUiSounds.selection();
        for (int i = 0; i < nodeButtons.size(); i++)
            nodeButtons.get(i).setSelected(i < track.nodes().size() && track.nodes().get(i).id().equals(node.id()));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int actionX = detailX + 8;
        int actionY = detailY + detailH - 21;
        int actionW = Math.max(40, detailW - 16);
        if (button == 0 && selected != null && mouseX >= actionX && mouseX < actionX + actionW
                && mouseY >= actionY && mouseY < actionY + 16) {
            SiegeKnowledgeData.Entry info = SiegeKnowledgeRegistry.get(selected.knowledgeId());
            if (info != null) {
                SiegeUiSounds.confirm();
                minecraft.setScreen(new SiegeKnowledgeFileScreen(this, info));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying();
        SiegeBackgrounds.render(g, width, height, System.currentTimeMillis());
        g.fill(0, 0, width, height, SiegeConfig.highContrast ? 0xC9000000 : 0xA3000000);
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, SiegeTheme.GOLD);
        g.drawString(font, fit(label("MAPA DE PROGRESIÓN", "PROGRESSION MAP"), panelW - 24),
                panelX + 12, panelY + 9, SiegeTheme.INK, false);
        g.drawString(font, fit(track.description(spanish()), panelW - 24), panelX + 12, panelY + 22,
                SiegeTheme.MUTED, false);

        SiegeTheme.panel(g, mapX - 3, mapY - 3, mapW + 6,
                compact ? ((nodeButtons.size() + compactColumns - 1) / compactColumns) * compactStep + 4
                        : Math.max(90, detailH), SiegeTheme.CYAN);
        if (!compact) renderConnectors(g);
        SiegeTheme.panel(g, detailX - 3, detailY - 3, detailW + 6, detailH + 6,
                selected == null ? SiegeTheme.CYAN : selected.status().accent());
        renderDetail(g, mouseX, mouseY);

        super.render(g, mouseX, mouseY, partialTick);
        SiegeUiSounds.updateHover(children());
        SiegeScreenChrome.renderOverlay(this, g);

    }

    private void renderConnectors(GuiGraphics g) {
        for (int i = 0; i + 1 < nodeButtons.size(); i++) {
            SiegeButton a = nodeButtons.get(i), b = nodeButtons.get(i + 1);
            int x1 = a.getX() + a.getWidth();
            int y = a.getY() + a.getHeight() / 2;
            int x2 = b.getX();
            g.fill(x1 + 2, y, Math.max(x1 + 3, x2 - 2), y + 1, 0xAA66747C);
            g.fill(Math.max(x1 + 2, x2 - 5), y - 2, x2 - 2, y + 3, 0xAA66747C);
        }
    }

    private void renderDetail(GuiGraphics g, int mouseX, int mouseY) {
        if (selected == null) {
            // Sin nodo elegido el panel dice como empezar en vez de quedar vacio.
            g.drawString(font, fit(label("Ningún paso seleccionado.", "No step selected."),
                    Math.max(20, detailW - 16)), detailX + 8, detailY + 10, SiegeTheme.MUTED, false);
            g.drawString(font, fit(label("Las flechas recorren la vía; Enter abre la ficha.",
                            "The arrows walk the track; Enter opens the record."),
                    Math.max(20, detailW - 16)), detailX + 8, detailY + 26, SiegeTheme.MUTED, false);
            return;
        }
        int x = detailX + 8;
        int y = detailY + 8;
        int w = Math.max(40, detailW - 16);
        int accent = selected.status().accent();
        if (detailH < 90) {
            // A separate status row and divider left no room for even one line
            // of summary in the compact layout. The node badge still shows it.
            g.drawString(font, fit(selected.title(spanish()), w), x, y, accent, false);
            y += font.lineHeight + 3;
        } else {
            g.drawString(font, fit(selected.title(spanish()), w), x, y, SiegeTheme.INK, false);
            y += 13;
            g.drawString(font, selected.status().label(spanish()), x, y, accent, false);
            y += 13;
            SiegeTheme.divider(g, x, y, w, accent);
            y += 7;
        }
        int by = detailY + detailH - 21;
        for (FormattedCharSequence line : font.split(Component.literal(selected.summary(spanish())), w)) {
            if (y + font.lineHeight > by - 3) break;
            g.drawString(font, line, x, y, SiegeTheme.INK, false);
            y += font.lineHeight + 2;
        }
        boolean available = SiegeKnowledgeRegistry.get(selected.knowledgeId()) != null;
        boolean hot = available && mouseX >= x && mouseX < x + w && mouseY >= by && mouseY < by + 16;
        g.fill(x, by, x + w, by + 16, hot ? 0xCC314B59 : 0xB51A252B);
        g.fill(x, by, x + 2, by + 16, accent);
        String action = available ? label("VER INFORMACIÓN · ENTER", "OPEN INFO · ENTER")
                : label("FICHA NO DISPONIBLE", "RECORD UNAVAILABLE");
        g.drawCenteredString(font, fit(action, w - 8), x + w / 2, by + 4,
                hot ? SiegeTheme.INK : SiegeTheme.MUTED);
    }

    private String trackButtonLabel(SiegeProgressionData.Track value, int width) {
        String full = value.title(spanish());
        if (font.width(full) <= Math.max(8, width - 12)) return full;
        return switch (value.id()) {
            case "core" -> label("GENERAL", "GENERAL");
            case "v1v4" -> "V1→V4";
            case "special" -> label("ESPECIAL", "SPECIAL");
            case "advanced" -> label("AVANZ.", "ADVANCED");
            default -> fit(full, Math.max(8, width - 12));
        };
    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }
    @Override public void onClose() { SiegeUiSounds.back(); minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
