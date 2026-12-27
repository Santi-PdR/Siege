package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Visual progression map linked to the server encyclopedia. */
public final class SiegeProgressionMapScreen extends Screen {
    private final Screen parent;
    private final List<SiegeButton> nodeButtons = new ArrayList<>();
    private SiegeProgressionData.Track track = SiegeProgressionData.tracks().get(0);
    private SiegeProgressionData.Node selected;
    private int panelX, panelY, panelW, panelH, mapX, mapY, mapW, detailX, detailY, detailW, detailH;
    private boolean compact;
    private final SiegeSheet sheet = new SiegeSheet();
    private int detailOffset;
    private int compactColumns = 1, compactStep = 24;
    private int wideStep = 23, laneGutter = 20;
    private String folioKey = "", folioText = "";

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
        panelY = SiegeUiLayout.panelTop(compact);
        panelW = Math.max(1, width - margin * 2);
        panelH = Math.max(1, height - panelY - (compact ? 17 : 23));

        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, compact ? 62 : 86, 19,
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

        int tabY = panelY + 22;
        int gap = 3;
        int tabX = panelX + 10;
        int tabW = panelW - 20;
        int count = SiegeProgressionData.tracks().size();
        int[] names = new int[count];
        for (int i = 0; i < count; i++) names[i] = font.width(SiegeProgressionData.tracks().get(i).title(spanish()));
        int[] cells = SiegeUiLayout.tabWidths(names, tabW, gap);
        int x = tabX;
        for (int i = 0; i < count; i++) {
            SiegeProgressionData.Track t = SiegeProgressionData.tracks().get(i);
            int w = cells[i];
            SiegeButton tab = new SiegeButton(x, tabY, w, 19,
                    Component.literal(trackButtonLabel(t, w)), b -> selectTrack(t), SiegeTheme.GOLD)
                    .setCompactCenter(true).setSelected(t.id().equals(track.id()));
            tab.setTooltip(Tooltip.create(Component.literal(t.description(spanish()))));
            addRenderableWidget(tab);
            x += w + gap;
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
                        Component.literal((i + 1) + ". " + fit(node.title(spanish()), Math.max(20, compactColumns > 1 ? buttonWidth - 32 : buttonWidth - 70))),
                        b -> choose(node), node.status().accent());
                button.setSelected(selected != null && selected.id().equals(node.id()));
                // A dos columnas el estado dejaba el nombre en tres letras: pasa a la ficha.
                if (compactColumns == 1) button.withBadge(node.status().label(spanish()));
                button.setTooltip(Tooltip.create(Component.literal(node.summary(spanish()) + " · "
                        + node.status().label(spanish()))));
                nodeButtons.add(addRenderableWidget(button));
            }
        } else {
            int count = Math.max(1, nodes.size());
            // Los pasos bajan en columna: puestos en fila, el nombre quedaba en
            // tres letras junto al estado y el resto de la hoja, vacio.
            wideStep = Math.max(18, Math.min(46, (detailH - 8) / count));
            int buttonHeight = Math.min(h, wideStep - 3);
            // Carril de estaciones: el número de paso sale del botón y pasa al
            // itinerario, así el nombre del hito gana el ancho de la cifra y la
            // hoja deja de leerse como una lista numerada de niveles.
            laneGutter = wideStep >= 26 ? 20 : 16;
            int w = mapW - 8;
            w = Math.max(60, w - laneGutter);
            for (int i = 0; i < nodes.size(); i++) {
                SiegeProgressionData.Node node = nodes.get(i);
                SiegeButton button = new SiegeButton(mapX + 4 + laneGutter, mapY + 4 + i * wideStep, w, buttonHeight,
                        Component.literal(fit(node.title(spanish()), Math.max(20, w - 40 - font.width(node.status().label(spanish()))))),
                        b -> choose(node), node.status().accent()).withIcon("overview");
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
        if (SiegeListKeys.confirm(keyCode)) SiegeButton.releaseSpent(this);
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
        if (selected == null || !selected.id().equals(node.id())) detailOffset = 0;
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
        SiegeScreenChrome.renderDesk(g, width, height, this);
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, SiegeTheme.GOLD);
        SiegeScreenChrome.renderLetterhead(g, this, width, compact ? 78 : 104, width - (compact ? 82 : 114) - 18,
                label("MAPA DE PROGRESIÓN", "PROGRESSION MAP"),
                SiegeDocument.folio(SiegeNavigationModel.Section.PROGRESSION,
                        SiegeProgressionData.tracks().indexOf(track) + 1, SiegeProgressionData.tracks().size())
                        + " · " + track.nodes().size() + " " + label("PASOS", "STEPS"), SiegeTheme.GOLD);
        g.drawString(font, SiegeTextFit.sentences(track.description(spanish()), panelW - 24), panelX + 12, panelY + 8,
                SiegeTheme.MUTED, false);

        SiegeTheme.panel(g, mapX - 3, mapY - 3, mapW + 6,
                compact ? ((nodeButtons.size() + compactColumns - 1) / compactColumns) * compactStep + 4
                        : Math.max(90, detailH), SiegeTheme.CYAN);
        if (!compact) { renderConnectors(g); renderLaneLegend(g); }
        SiegeDocument.sheet(g, detailX - 3, detailY - 3, detailW + 6, detailH + 6,
                SiegeNavigationModel.Section.PROGRESSION,
                selected == null ? SiegeTheme.CYAN : selected.status().accent());
        renderDetail(g, mouseX, mouseY);

        super.render(g, mouseX, mouseY, partialTick);
        SiegeUiSounds.updateHover(children());
        SiegeScreenChrome.renderOverlay(this, g);

    }

    /**
     * Itinerario de la vía.
     *
     * Antes eran botones numerados con unas rayitas entre medias: una pantalla de
     * niveles. Ahora la hoja lleva un carril de estaciones —número, marca y
     * trazo— y el trazo cambia de factura según lo bien documentado que esté el
     * hito al que lleva: continuo si está confirmado, a trazos si es incompleto y
     * punteado si depende de la raza. Es la certeza del archivo, no un progreso
     * inventado, lo que se dibuja.
     */
    private void renderConnectors(GuiGraphics g) {
        if (wideStep >= 38) for (int i = 0; i < nodeButtons.size() && i < track.nodes().size(); i++) {
            SiegeButton step = nodeButtons.get(i);
            g.drawString(font, fit(track.nodes().get(i).summary(spanish()), step.getWidth() - 32),
                    step.getX() + 24, step.getY() + step.getHeight() + 5, SiegeTheme.MUTED, false);
        }
        if (nodeButtons.isEmpty()) return;
        int lane = mapX + 4 + laneGutter / 2 - 1;
        for (int i = 0; i + 1 < nodeButtons.size() && i + 1 < track.nodes().size(); i++) {
            SiegeButton a = nodeButtons.get(i), b = nodeButtons.get(i + 1);
            int from = a.getY() + a.getHeight() / 2 + 4;
            int to = b.getY() + b.getHeight() / 2 - 4;
            if (to - from < 3) continue;
            int ink = 0xCC766F65;
            switch (track.nodes().get(i + 1).status()) {
                case CONFIRMED -> g.fill(lane, from, lane + 1, to, ink);
                case PARTIAL -> {
                    for (int y = from; y < to; y += 6) g.fill(lane, y, lane + 1, Math.min(to, y + 3), ink);
                }
                case VARIABLE -> {
                    for (int y = from; y < to; y += 4) g.fill(lane, y, lane + 1, Math.min(to, y + 1), 0xAA766F65);
                }
            }
        }
        for (int i = 0; i < nodeButtons.size() && i < track.nodes().size(); i++) {
            SiegeButton step = nodeButtons.get(i);
            SiegeProgressionData.Node node = track.nodes().get(i);
            int cy = step.getY() + step.getHeight() / 2;
            int accent = node.status().accent();
            boolean here = selected != null && selected.id().equals(node.id());
            // La estación: cuadro hueco en el papel, relleno con la tinta del estado.
            g.fill(lane - 2, cy - 3, lane + 3, cy + 3, 0xFF2A251E);
            g.fill(lane - 1, cy - 2, lane + 2, cy + 2, accent);
            if (here) {
                g.fill(lane - 4, cy - 5, lane + 5, cy - 4, SiegeTheme.FOCUS);
                g.fill(lane - 4, cy + 4, lane + 5, cy + 5, SiegeTheme.FOCUS);
            }
            String number = Integer.toString(i + 1);
            g.drawString(font, number, mapX + 4 + laneGutter / 2 - 5 - font.width(number), cy - 4,
                    here ? SiegeTheme.FOCUS : SiegeTheme.MUTED, false);
        }
    }

    /**
     * Clave del itinerario.
     *
     * El carril dibuja el estado documental de cada tramo; sin clave, el trazo a
     * trozos se lee como un adorno. La clave ocupa el hueco que dejaban los pasos
     * al terminar y convierte la hoja de ruta en un documento que se explica solo.
     */
    private void renderLaneLegend(GuiGraphics g) {
        int bottom = mapY + Math.max(90, detailH) - 6;
        int top = bottom - 40;
        if (top < mapY + 4 + nodeButtons.size() * wideStep + 10) return;
        int x = mapX + 6;
        g.drawString(font, label("CLAVE DEL ITINERARIO", "ITINERARY KEY"), x, top, SiegeTheme.MUTED, false);
        SiegeProgressionData.Status[] keys = SiegeProgressionData.Status.values();
        for (int i = 0; i < keys.length; i++) {
            int y = top + 14 + i * 10;
            int lane = x + 1;
            switch (keys[i]) {
                case CONFIRMED -> g.fill(lane, y, lane + 14, y + 1, 0xDD8C857A);
                case PARTIAL -> {
                    for (int dot = 0; dot < 14; dot += 5) g.fill(lane + dot, y, lane + dot + 3, y + 1, 0xDD8C857A);
                }
                case VARIABLE -> {
                    for (int dot = 0; dot < 14; dot += 4) g.fill(lane + dot, y, lane + dot + 1, y + 1, 0xCC8C857A);
                }
            }
            g.fill(x + 17, y - 3, x + 20, y + 2, keys[i].accent());
            g.drawString(font, keys[i].label(spanish()), x + 26, y - 4, SiegeTheme.MUTED, false);
        }
    }

    /**
     * Ficha del archivo a la que apunta el hito, con su folio de carpeta: el mapa
     * de progresión remite al legajo concreto en vez de ofrecer un botón suelto.
     */
    private String fichaFolio() {
        if (selected == null) return "";
        if (selected.knowledgeId().equals(folioKey)) return folioText;
        List<SiegeKnowledgeData.Entry> all = SiegeKnowledgeRegistry.entries();
        String out = "";
        for (int i = 0; i < all.size(); i++) {
            if (!all.get(i).id().equals(selected.knowledgeId())) continue;
            out = SiegeDocument.folio(SiegeNavigationModel.Section.KNOWLEDGE, i + 1, all.size());
            break;
        }
        folioKey = selected.knowledgeId();
        folioText = out;
        return out;
    }

    private void renderDetail(GuiGraphics g, int mouseX, int mouseY) {
        if (selected == null) {
            // Sin nodo elegido el panel dice como empezar en vez de quedar vacio.
            g.drawString(font, fit(label("Ningún paso seleccionado.", "No step selected."),
                    Math.max(20, detailW - 16)), detailX + 8, detailY + 10, SiegePaper.muted(), false);
            g.drawString(font, fit(label("Las flechas recorren la vía; Enter abre la ficha.",
                            "The arrows walk the track; Enter opens the record."),
                    Math.max(20, detailW - 16)), detailX + 8, detailY + 26, SiegePaper.muted(), false);
            return;
        }
        int x = detailX + 8;
        int w = Math.max(40, detailW - 16);
        int accent = selected.status().accent();
        int top;
        if (detailH < 90) {
            // Sin alto para el titulo grande: nombre y estado comparten renglon.
            String state = selected.status().label(spanish());
            int stateW = font.width(state);
            boolean both = font.width(selected.title(spanish())) + stateW + 10 <= w;
            g.drawString(font, fit(selected.title(spanish()), w), x, detailY + 8, SiegePaper.ink(), false);
            if (both) g.drawString(font, state, x + w - stateW, detailY + 8, SiegePaper.tint(accent), false);
            top = detailY + 20;
        } else {
            SiegePaper.title(g, x, detailY + 7, w, selected.title(spanish()),
                    selected.status().label(spanish()), accent);
            top = detailY + 41;
        }
        int by = detailY + detailH - 21;
        boolean available = SiegeKnowledgeRegistry.get(selected.knowledgeId()) != null;
        String folio = fichaFolio();
        String head = label("HOJA ", "SHEET ")
                + SiegeDocument.folio(SiegeNavigationModel.Section.PROGRESSION,
                SiegeProgressionData.tracks().indexOf(track) + 1, SiegeProgressionData.tracks().size())
                + " · " + label("PASO ", "STEP ") + (indexOf(track.nodes(), selected.id()) + 1) + "/" + track.nodes().size();
        String record = folio.isEmpty()
                ? label("FICHA SIN VÍNCULO EN EL ARCHIVO", "NO LINKED RECORD IN THE ARCHIVE")
                : label("FICHA ", "RECORD ") + folio
                + (available ? label(" · EN ARCHIVO", " · IN ARCHIVE") : label(" · NO DISPONIBLE", " · UNAVAILABLE"));
        detailOffset = sheet.set(font, head + "\n" + record + "\n\n" + selected.summary(spanish()), w)
                .render(g, font, x, top, w, by - 3, detailOffset, accent);
        boolean hot = available && mouseX >= x && mouseX < x + w && mouseY >= by && mouseY < by + 16;
        String action = available ? label("VER INFORMACIÓN · ENTER", "OPEN INFO · ENTER")
                : label("FICHA NO DISPONIBLE", "RECORD UNAVAILABLE");
        SiegePaper.stamp(g, x, by, w, 16, action, available ? accent : SiegeTheme.MUTED, hot);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (Double.isFinite(delta) && delta != 0.0D && mouseX >= detailX && mouseX < detailX + detailW
                && mouseY >= detailY && mouseY < detailY + detailH) {
            detailOffset = Math.max(0, detailOffset - (int)Math.signum(delta) * 2);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    private String trackButtonLabel(SiegeProgressionData.Track value, int width) {
        String full = value.title(spanish());
        if (font.width(full) <= Math.max(8, width - 12)) return full;
        return switch (value.id()) {
            case "core" -> label("GENERAL", "GENERAL");
            case "v1v4" -> "V1→V4";
            case "special" -> label("ESPECIAL", "SPECIAL");
            case "advanced" -> label("AVANZADO", "ADVANCED");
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
