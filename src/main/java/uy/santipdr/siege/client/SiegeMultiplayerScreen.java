package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * SIEGE deployment console. Vanilla still owns server persistence, pings,
 * LAN discovery, entry input, confirmation dialogs and the connection lifecycle.
 */
public final class SiegeMultiplayerScreen extends JoinMultiplayerScreen {
    private static final int RED = SiegeTheme.RED;
    private static final String OFFICIAL_ADDRESS = "SiegeTercero.exaroton.me:18736";
    private final Screen parent;
    private final List<Control> controls = new ArrayList<>();
    private SiegeMultiplayerLayout layout;
    private List<Component> entryTooltip;
    private ServerSelectionList.Entry lastSelection;
    private ServerSelectionList.Entry tooltipSelection;
    private String restoreAddress;
    private double restoreScroll;
    private long refreshedAt;
    private boolean initialSync = true;

    public SiegeMultiplayerScreen(Screen parent) {
        super(parent);
        this.parent = parent;
    }

    @Override
    protected void init() {
        controls.clear();
        super.init();
        ensureOfficialServer();
        layout = SiegeMultiplayerLayout.of(width, height);
        serverSelectionList.updateSize(layout.listWidth(), height, layout.top(), layout.bottom());
        serverSelectionList.setLeftPos(layout.x());
        serverSelectionList.setRenderBackground(false);
        serverSelectionList.setRenderTopAndBottom(false);
        serverSelectionList.setScrollAmount(serverSelectionList.getScrollAmount());

        // Retain vanilla button objects for onSelectedChange and their original callbacks.
        // Only their registered visual/input widgets are replaced.
        for (var child : List.copyOf(children())) {
            if (!(child instanceof Button original)) continue;
            String key = original.getMessage().getContents() instanceof TranslatableContents tr ? tr.getKey() : "";
            int slot = switch (key) {
                case "selectServer.select" -> 0;
                case "selectServer.direct" -> 1;
                case "selectServer.add" -> 2;
                case "selectServer.edit" -> 3;
                case "selectServer.delete" -> 4;
                case "selectServer.refresh" -> 5;
                case "gui.back", "gui.cancel" -> 6;
                default -> -1;
            };
            if (slot < 0) continue;
            // VOLVER va arriba a la izquierda, como en todas las demas pantallas.
            int count = 3;
            int index = slot < 3 ? slot : slot - 3;
            Component message = Component.literal(switch (slot) {
                case 0 -> label("CONECTAR", "CONNECT");
                case 1 -> layout.buttonWidth(index, count) < 102 ? label("DIRECCIÓN IP", "BY ADDRESS")
                        : label("CONEXIÓN DIRECTA", "DIRECT CONNECTION");
                case 2 -> label("AGREGAR", "ADD");
                case 3 -> label("EDITAR", "EDIT");
                case 4 -> label("ELIMINAR", "DELETE");
                case 5 -> label("ACTUALIZAR", "REFRESH");
                default -> label("VOLVER", "BACK");
            });
            boolean back = slot == 6;
            SiegeButton button = new SiegeButton(back ? 8 : layout.buttonX(index, count),
                    back ? 7 : slot < 3 ? layout.firstRow() : layout.secondRow(),
                    back ? backWidth() : layout.buttonWidth(index, count), back ? 19 : 20, message, b -> {
                if (!original.active || (selectedServerIsOfficial() && (slot == 3 || slot == 4))) return;
                if (slot == 6) onClose();
                else {
                    SiegeUiSounds.click();
                    if (slot == 5) refresh();
                    else original.onPress();
                }
            }, actionAccent(slot))
                    .setCompactCenter(true)
                    .setFullHoverFrame(true)
                    .setTextOffsetY(back ? 0 : -1)
                    .withIcon(actionIcon(slot));
            if (back) button.withShortcut("Esc");
            button.active = original.active;
            button.setTooltip(Tooltip.create(Component.literal(switch (slot) {
                case 0 -> label("Conectar al servidor seleccionado.", "Connect to the selected server.");
                case 1 -> label("Desplegarse una vez sin guardar el destino.", "Deploy once without saving the destination.");
                case 2 -> label("Agregar un destino a la lista guardada.", "Add a destination to the saved list.");
                case 3 -> label("Editar el servidor seleccionado.", "Edit the selected server.");
                case 4 -> label("Eliminar el servidor seleccionado.", "Delete the selected server.");
                case 5 -> label("Volver a consultar los servidores manteniendo selección y desplazamiento. Atajo: F5.",
                        "Query servers again while preserving selection and scroll. Shortcut: F5.");
                default -> label("Regresa a la portada.", "Return to the title screen.");
            })));
            removeWidget(original);
            addRenderableWidget(button);
            controls.add(new Control(slot, original, button));
        }

        SiegeUiSounds.resetHover();
        for (var entry : serverSelectionList.children()) {
            if (entry instanceof ServerSelectionList.OnlineServerEntry online
                    && sameAddress(online.getServerData().ip, restoreAddress)) {
                serverSelectionList.setSelected(entry);
                break;
            }
        }
        if (restoreAddress != null) serverSelectionList.setScrollAmount(restoreScroll);
        // El jugador abre Despliegue para entrar: si nadie eligió nada, el destino
        // oficial queda señalado y la ficha ya dice qué se puede hacer.
        if (serverSelectionList.getSelected() == null) {
            for (var entry : serverSelectionList.children()) {
                if (entry instanceof ServerSelectionList.OnlineServerEntry online
                        && sameAddress(online.getServerData().ip, OFFICIAL_ADDRESS)) {
                    serverSelectionList.setSelected(entry);
                    syncControls();
                    break;
                }
            }
        }
        lastSelection = serverSelectionList.getSelected();
        initialSync = true;
        syncControls();
        setInitialFocus(serverSelectionList);
    }

    @Override
    protected void onSelectedChange() {
        // The LAN scanner is a status row, never a deployment destination.
        if (serverSelectionList.getSelected() instanceof ServerSelectionList.LANHeader) {
            serverSelectionList.setSelected(null);
            return;
        }
        super.onSelectedChange();
        syncControls();
    }

    private void syncControls() {
        if (controls == null) return;
        boolean locked = selectedServerIsOfficial();
        var selection = serverSelectionList.getSelected();
        boolean updateTips = initialSync || tooltipSelection != selection;
        tooltipSelection = selection;
        initialSync = false;

        for (Control control : controls) {
            boolean protectedAction = locked && (control.slot == 3 || control.slot == 4);
            control.view.active = control.original.active && !protectedAction;
            if (updateTips && (control.slot == 3 || control.slot == 4)) {
                String explanation = protectedAction
                        ? control.slot == 3
                            ? label("El servidor oficial está fijado y no se puede editar.",
                                    "The official server is pinned and cannot be edited.")
                            : label("El servidor oficial está fijado y no se puede eliminar.",
                                    "The official server is pinned and cannot be deleted.")
                        : control.slot == 3
                            ? label("Editar el servidor seleccionado.", "Edit the selected server.")
                            : label("Eliminar el servidor seleccionado.", "Delete the selected server.");
                control.view.setTooltip(Tooltip.create(Component.literal(explanation)));
            }
        }
    }

    private int backWidth() { return Math.min(88, Math.max(58, width / 7)); }

    /**
     * Peso de cada acción: conectar es la principal y se distingue del resto;
     * borrar avisa con su color. Las de consulta comparten el cian de la casa.
     */
    private int actionAccent(int slot) {
        return switch (slot) {
            case 0 -> SiegeTheme.GOLD;
            case 4 -> 0xFFCA7777;
            case 6 -> RED;
            case 3 -> SiegeTheme.MUTED;
            default -> SiegeTheme.CYAN;
        };
    }

    private String actionIcon(int slot) {
        return switch (slot) {
            case 0 -> "connect";
            case 1 -> "globe";
            case 2 -> "package";
            case 3 -> "settings";
            case 4 -> "warning";
            case 5 -> "search";
            default -> "";
        };
    }

    /** Qué puede hacer el jugador ahora, según el estado del destino. */
    private String nextStep(ServerData server) {
        return switch (SiegeDeploymentStatus.state(server)) {
            case ONLINE -> label("Doble clic o CONECTAR para entrar.", "Double-click or CONNECT to join.");
            case QUERYING -> label("Consultando el destino; el estado llega solo.",
                    "Querying the destination; its state arrives on its own.");
            case INCOMPATIBLE -> label("El cliente debe usar la misma versión del servidor.",
                    "This client must run the server's version.");
            case OFFLINE -> label("El servidor figura apagado; no admite entrada ahora.",
                    "The server is listed as off: you cannot join right now.");
            case NO_RESPONSE -> label("El servidor no contesta: cerrado o caído. Reintentar con ACTUALIZAR.",
                    "The server does not answer: closed or crashed. Try REFRESH.");
        };
    }

    private ServerData selectedServer() {
        var selected = serverSelectionList.getSelected();
        return selected instanceof ServerSelectionList.OnlineServerEntry online ? online.getServerData() : null;
    }

    private static boolean sameAddress(String a, String b) {
        return a != null && b != null && a.trim().equalsIgnoreCase(b.trim());
    }

    private void ensureOfficialServer() {
        String name = label("Servidor oficial de SIEGE", "SIEGE Official Server");
        ServerData official = null;
        boolean changed = false;
        for (int i = 0; i < getServers().size();) {
            ServerData data = getServers().get(i);
            if (sameAddress(data.ip, OFFICIAL_ADDRESS)) {
                if (official == null) official = data;
                else {
                    getServers().remove(data);
                    changed = true;
                    continue;
                }
            }
            i++;
        }
        if (official == null) {
            official = new ServerData(name, OFFICIAL_ADDRESS, false);
            getServers().add(official, false);
            changed = true;
        }
        if (!name.equals(official.name) || !OFFICIAL_ADDRESS.equals(official.ip)) {
            official.name = name;
            official.ip = OFFICIAL_ADDRESS;
            changed = true;
        }
        int found = 0;
        while (found < getServers().size() && getServers().get(found) != official) found++;
        // Adjacent moves preserve the user's relative order of all other servers.
        if (found > 0) changed = true;
        for (int i = found; i > 0; i--) getServers().swap(i, i - 1);
        if (changed) getServers().save();
        serverSelectionList.updateOnlineServers(getServers());
    }

    private boolean selectedServerIsOfficial() {
        ServerData selected = selectedServer();
        return selected != null && sameAddress(selected.ip, OFFICIAL_ADDRESS);
    }

    private void refresh() {
        long now = System.nanoTime() / 1_000_000L;
        if (now - refreshedAt < 750) return;
        SiegeMultiplayerScreen next = new SiegeMultiplayerScreen(parent);
        ServerData selected = selectedServer();
        if (selected != null) next.restoreAddress = selected.ip;
        next.restoreScroll = serverSelectionList.getScrollAmount();
        next.refreshedAt = now;
        minecraft.setScreen(next);
    }

    @Override
    public void tick() {
        super.tick();
        if (getServers().size() > 0 && !sameAddress(getServers().get(0).ip, OFFICIAL_ADDRESS)) ensureOfficialServer();
    }

    @Override
    public void onClose() {
        SiegeUiSounds.back();
        minecraft.setScreen(parent);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        // Preserve vanilla F5 without adding SIEGE-specific keyboard shortcuts.
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_F5) {
            SiegeUiSounds.click();
            refresh();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void setToolTip(List<Component> tooltip) { entryTooltip = tooltip; }

    @Override
    public void renderBackground(GuiGraphics g) {
        // Despliegue es una hoja más del archivo: mismo escritorio, mismo velo y
        // su propia lámina encuadrada, en vez de la cubierta en movimiento con un
        // velo distinto al del resto de las secciones.
        SiegeScreenChrome.renderDesk(g, width, height, this);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        syncControls();
        entryTooltip = null;
        int x = layout.x();
        int saved = getServers().size();
        ServerData selectedServer = selectedServer();
        String count = saved + " " + label(saved == 1 ? "SERVIDOR" : "SERVIDORES",
                saved == 1 ? "SERVER" : "SERVERS");
        String headerStatus = selectedServer == null
                ? count
                : SiegeDeploymentStatus.deploymentLabel(selectedServer, spanish());
        SiegeScreenChrome.renderLetterhead(g, this, width, backWidth() + 18, width - 10,
                label("CONTROL DE DESPLIEGUE", "DEPLOYMENT CONTROL"), count, RED);
        g.drawString(font, fit(selectedServer == null
                        ? label("Destinos autorizados y partidas de la red local.",
                                "Authorised destinations and local network games.") : headerStatus, layout.width() - 4),
                x + 2, layout.top() - 13,
                selectedServer == null ? 0xFFB9AE9F : SiegeDeploymentStatus.accent(selectedServer), false);

        SiegePaper.sheet(g, x, layout.top() - 3, layout.listWidth(), layout.bottom() - layout.top() + 6, 0xFF865055);
        for (var child : children()) if (child instanceof Renderable renderable)
            renderable.render(g, mouseX, mouseY, partialTick);

        g.enableScissor(layout.x(), layout.top(), layout.x() + layout.listWidth(), layout.bottom());
        renderRegister(g);
        g.disableScissor();
        renderEmptyState(g);

        if (layout.detailWidth() > 0)
            g.enableScissor(layout.detailX(), layout.top(), layout.detailX() + layout.detailWidth(), layout.bottom());
        renderSelectionSummary(g, mouseX, mouseY);
        if (layout.detailWidth() > 0) g.disableScissor();

        renderLockedActionTooltip(mouseX, mouseY);
        if (entryTooltip != null) g.renderComponentTooltip(font, entryTooltip, mouseX, mouseY);
        SiegeUiSounds.updateHover(children());

        var selected = serverSelectionList.getSelected();
        if (selected != lastSelection) {
            if (selected != null) SiegeUiSounds.click();
            lastSelection = selected;
        }
    }

    /**
     * El registro de destinos.
     *
     * La lista sigue siendo la de Minecraft: seleccion, doble clic, orden y
     * consulta son suyos. Lo que escribe en blanco y gris no se lee sobre papel,
     * asi que cada renglon se vuelve a escribir encima con sus mismos datos. El
     * icono del servidor y las flechas que aparecen sobre el quedan a la vista.
     */
    private void renderRegister(GuiGraphics g) {
        var entries = serverSelectionList.children();
        int left = serverSelectionList.getRowLeft() - 2;
        int right = left + serverSelectionList.getRowWidth();
        for (int i = 0; i < entries.size(); i++) {
            var entry = entries.get(i);
            int y = layout.top() + 4 + i * 36 - (int)serverSelectionList.getScrollAmount();
            if (y + 34 < layout.top() || y - 2 >= layout.bottom()) continue;
            if (entry instanceof ServerSelectionList.LANHeader) {
                registerPaper(g, Math.min(left, layout.x() + 8), y - 2, layout.x() + layout.listWidth() - 1, y + 34, false);
                String dots = SiegeConfig.reducedMotion ? "" : ".".repeat((int)(System.nanoTime() / 450_000_000L % 4L));
                g.drawString(font, label("RED LOCAL", "LOCAL NETWORK"), left + 8, y + 5, SiegePaper.tint(RED), false);
                g.drawString(font, fit(label("Buscando partidas abiertas en esta red", "Looking for open games on this network"),
                        right - left - 30) + dots, left + 8, y + 17, SiegePaper.muted(), false);
                g.fill(left + 4, y + 32, right - 4, y + 33, SiegePaper.rule());
                continue;
            }
            boolean chosen = entry == serverSelectionList.getSelected();
            if (entry instanceof ServerSelectionList.NetworkServerEntry local) {
                registerPaper(g, left, y - 2, right, y + 34, chosen);
                if (chosen) g.fill(left, y - 2, left + 3, y + 34, SiegePaper.tint(SiegeTheme.GREEN));
                String address = minecraft.options.hideServerAddress
                        ? label("Dirección oculta", "Address hidden") : local.getServerData().getAddress();
                g.drawString(font, label("PARTIDA EN LA RED LOCAL", "GAME ON THE LOCAL NETWORK"), left + 8, y + 1, SiegePaper.ink(), false);
                g.drawString(font, fit(SiegeDeploymentStatus.plain(local.getServerData().getMotd()), right - left - 16), left + 8, y + 12, SiegePaper.muted(), false);
                g.drawString(font, fit(address, right - left - 16), left + 8, y + 22, SiegePaper.muted(), false);
                g.fill(left + 4, y + 33, right - 4, y + 34, SiegePaper.rule());
                continue;
            }
            if (!(entry instanceof ServerSelectionList.OnlineServerEntry online)) continue;
            ServerData server = online.getServerData();
            int tone = SiegePaper.tint(SiegeDeploymentStatus.accent(server));
            // Todo el renglon menos el cuadro de 32 px del icono.
            registerPaper(g, left, y - 2, left + 2, y + 34, chosen);
            registerPaper(g, left + 2, y - 2, left + 34, y, chosen);
            registerPaper(g, left + 2, y + 32, left + 34, y + 34, chosen);
            registerPaper(g, left + 34, y - 2, right, y + 34, chosen);
            // El juego no recorta un nombre largo: se sale del renglon hasta el canto de la hoja.
            registerPaper(g, right, y - 2, layout.x() + layout.listWidth() - 1, y + 34, false);
            if (chosen) g.fill(left - 1, y - 2, left + 2, y + 34, tone);
            g.fill(left + 4, y + 33, right - 4, y + 34, SiegePaper.rule());

            int x = left + 40, w = right - x - 6;
            String players = SiegeDeploymentStatus.plain(server.status);
            boolean live = SiegeDeploymentStatus.state(server) == SiegeDeploymentStatus.State.ONLINE;
            if (live && !players.isEmpty()) players += label(" jugadores", " players");
            // El estado va en la propia fila: desde la lista no se sabía si el
            // servidor estaba abierto, y había que abrir la ficha de la derecha.
            String stateLabel = SiegeTextFit.cutPlain(SiegeDeploymentStatus.label(server, spanish()), Math.max(70, w / 2));
            String rightText = live && !players.isEmpty() ? stateLabel + " · " + players : stateLabel;
            if (font.width(rightText) > w / 2) rightText = font.width(stateLabel) <= w / 2 ? stateLabel : "";
            g.drawString(font, rightText, right - 6 - font.width(rightText), y + 1,
                    SiegePaper.tint(SiegeDeploymentStatus.accent(server)), false);
            g.drawString(font, fit(SiegeDeploymentStatus.plain(server.name), w - font.width(players) - 8), x, y + 1, SiegePaper.ink(), false);
            // Mientras consulta, el juego repite "Consultando" en ese renglon: la direccion dice mas.
            String motd = SiegeDeploymentStatus.state(server) != SiegeDeploymentStatus.State.QUERYING
                    ? SiegeDeploymentStatus.plain(server.motd) : minecraft.options.hideServerAddress ? "" : server.ip;
            g.drawString(font, fit(motd, w), x, y + 12, SiegePaper.muted(), false);
            // El destino que el registro fija en primer lugar se reconoce también
            // en el renglón, no solo al abrir su ficha.
            String state = sameAddress(server.ip, OFFICIAL_ADDRESS)
                    ? label("OFICIAL · ", "OFFICIAL · ") + SiegeDeploymentStatus.label(server, spanish())
                    : SiegeDeploymentStatus.label(server, spanish());
            g.drawString(font, fit(state, w - 24), x, y + 23, tone, false);
            signal(g, right - 21, y + 22, server, tone);
        }
        int content = entries.size() * 36 + 4, room = layout.bottom() - layout.top();
        if (content > room) SiegeScreenChrome.renderScroll(g, layout.x() + layout.listWidth() - 4, layout.top(), room,
                (int)serverSelectionList.getScrollAmount(), room, content, SiegePaper.tint(RED));
    }

    private static void registerPaper(GuiGraphics g, int left, int top, int right, int bottom, boolean chosen) {
        g.fill(left, top, right, bottom, !chosen ? SiegePaper.face() : SiegePaper.dark() ? 0xFF3A3329 : 0xFFD8C8B2);
    }

    /** Barras de senal con la misma escala que usa el juego. */
    private static void signal(GuiGraphics g, int x, int y, ServerData server, int tone) {
        boolean live = server.pinged && server.ping >= 0;
        int bars = !live ? 0 : server.ping < 150 ? 5 : server.ping < 300 ? 4 : server.ping < 600 ? 3 : server.ping < 1000 ? 2 : 1;
        for (int i = 0; i < 5; i++)
            g.fill(x + i * 3, y + 6 - i, x + i * 3 + 2, y + 8, i < bars ? tone : SiegePaper.rule());
    }

    private void renderEmptyState(GuiGraphics g) {
        if (getServers().size() != 0 || serverSelectionList.children().size() > 1) return;
        int center = layout.listCenterX();
        int start = layout.top() + 68;
        int available = layout.bottom() - start;
        if (available < 42) return;
        centered(g, label("SIN DESTINOS GUARDADOS", "NO SAVED DESTINATIONS"),
                center, start, SiegePaper.ink());
        int textWidth = Math.min(layout.listWidth() - 40, 220);
        String help = label("Los servidores que se agregan quedan en esta lista. Conexión directa entra sin guardar la dirección.",
                "Added servers stay on this list. Direct Connection joins without saving the address.");
        int y = start + 18;
        for (var line : font.split(Component.literal(help), Math.max(1, textWidth))) {
            if (y + font.lineHeight > layout.bottom() - 10) break;
            centered(g, line, center, y, SiegePaper.muted());
            y += font.lineHeight + 3;
        }
    }

    private void renderSelectionSummary(GuiGraphics g, int mouseX, int mouseY) {
        var selected = serverSelectionList.getSelected();
        ServerData server = selectedServer();
        String status = server == null
                ? selected instanceof ServerSelectionList.NetworkServerEntry ? label("RED LOCAL", "LOCAL NETWORK")
                    : label("Sin destino elegido", "No destination chosen")
                : SiegeDeploymentStatus.label(server, spanish());
        int color = server == null ? 0xFFB9AE9F : SiegeDeploymentStatus.accent(server);

        // Compact layouts have no detail panel, so they receive a concise operational footer.
        if (layout.detailWidth() <= 0) {
            int footerY = layout.bottom() + 13;
            String summary = server == null ? status
                    : SiegeDeploymentStatus.plain(server.name) + " · " + (SiegeDeploymentStatus.state(server) == SiegeDeploymentStatus.State.ONLINE
                        ? SiegeDeploymentStatus.latencyLabel(server, spanish()) : status)
                        + (minecraft.options.hideServerAddress ? "" : " · " + server.ip);
            SiegePaper.sheet(g, layout.x(), layout.bottom() + 7, layout.width(), 19, server == null ? 0xFF865055 : color);
            g.drawString(font, SiegeTextFit.records(summary, layout.width() - 16), layout.x() + 8, footerY,
                    server == null ? SiegePaper.muted() : SiegePaper.tint(color), false);
            if (mouseX >= layout.x() && mouseX < layout.x() + layout.width()
                    && mouseY >= footerY && mouseY < footerY + 12
                    && font.width(summary) > layout.width() - 16)
                entryTooltip = List.of(Component.literal(summary));
            return;
        }

        int x = layout.detailX();
        int y = layout.top();
        int w = layout.detailWidth();
        int accent = server == null ? 0xFF865055 : color;
        SiegePaper.sheet(g, x, y - 3, w - 2, layout.bottom() - y + 6, accent);
        color = SiegePaper.tint(color);
        g.drawString(font, label("FICHA DE DESTINO", "DESTINATION RECORD"), x + 13, y + 10, SiegePaper.muted(), false);
        g.fill(x + 13, y + 24, x + w - 10, y + 25, SiegePaper.rule());
        if (server == null) {
            int noteY = drawWrapped(g, label("Sin destino elegido. La ficha se completa al señalar uno de la lista.",
                    "No destination chosen. This record fills in when one is picked from the list."),
                    x + 13, y + 36, w - 27, layout.bottom() - 8, SiegePaper.ink());
            drawWrapped(g, label("El estado se consulta al abrir esta hoja y otra vez con ACTUALIZAR.",
                    "The status is queried when this sheet opens and again with REFRESH."),
                    x + 13, noteY + 6, w - 27, layout.bottom() - 8, SiegePaper.muted());
            return;
        }

        int next = drawWrapped(g, SiegeDeploymentStatus.plain(server.name), x + 13, y + 36, w - 27, y + 66, SiegePaper.ink());
        boolean official = sameAddress(server.ip, OFFICIAL_ADDRESS);
        if (official) {
            SiegeTheme.icon(g, x + 13, next + 3, "pin", SiegePaper.tint(SiegeTheme.GOLD));
            g.drawString(font, label("DESTINO OFICIAL FIJADO", "PINNED OFFICIAL DESTINATION"),
                    x + 26, next + 3, SiegePaper.tint(SiegeTheme.GOLD), false);
            next += 15;
        }

        String deployment = SiegeDeploymentStatus.deploymentLabel(server, spanish());
        g.drawString(font, fit(deployment, w - 27), x + 13, next + 4, color, false);
        next += 14;
        // En linea ya lo dice el renglon anterior: aqui interesa cuanta gente hay.
        String players = SiegeDeploymentStatus.plain(server.status);
        String second = switch (SiegeDeploymentStatus.state(server)) {
            case ONLINE -> players.isEmpty() ? status : players + label(" jugadores", " players");
            case QUERYING -> minecraft.options.hideServerAddress ? "" : server.ip;
            default -> status;
        };
        g.drawString(font, fit(second, w - 27), x + 13, next + 2, color, false);
        next += 16;

        int meterW = Math.max(1, w - 27);
        g.fill(x + 13, next, x + 13 + meterW, next + 3, SiegePaper.rule());
        int fill = SiegeDeploymentStatus.latencyFill(server, meterW);
        if (fill > 0) g.fill(x + 13, next, x + 13 + fill, next + 3, color);
        next += 7;
        g.drawString(font, fit(SiegeDeploymentStatus.latencyLabel(server, spanish()), w - 27),
                x + 13, next, SiegePaper.muted(), false);
        next += 15;
        // Si contesto, queda anotado; el renglon dice cuando se lo vio la ultima vez.
        if (SiegeDeploymentStatus.state(server) == SiegeDeploymentStatus.State.ONLINE)
            SiegeConfig.markServerSeen(server.ip);
        g.drawString(font, fit(SiegeDeploymentStatus.lastSeenLabel(server, spanish()), w - 27),
                x + 13, next, SiegePaper.muted(), false);
        next += 15;

        if (official) {
            g.drawString(font, fit(OFFICIAL_ADDRESS, w - 27), x + 13, next, SiegePaper.muted(), false);
            if (mouseX >= x + 13 && mouseX < x + w - 10 && mouseY >= next && mouseY < next + font.lineHeight)
                entryTooltip = List.of(Component.literal(OFFICIAL_ADDRESS));
            next += 16;
        }

        if (server.pinged && server.ping >= 0 && !SiegeDeploymentStatus.offlineMarker(server)
                && server.protocol != SharedConstants.getCurrentVersion().getProtocolVersion()) {
            String version = SiegeDeploymentStatus.plain(server.version);
            if (!version.isEmpty()) {
                g.drawString(font, fit(label("SERVIDOR: ", "SERVER: ") + version, w - 27),
                        x + 13, next, SiegePaper.tint(RED), false);
                next += 15;
            }
            String client = label("CLIENTE: ", "CLIENT: ") + SharedConstants.getCurrentVersion().getName();
            g.drawString(font, fit(client, w - 27), x + 13, next, SiegePaper.tint(RED), false);
            next += 15;
            // Un servidor abierto con otro protocolo se avisa aqui, en la ficha,
            // sin rotular la lista entera: la partida la decide el juego al entrar.
            if (SiegeDeploymentStatus.protocolDiffers(server)) {
                g.drawString(font, fit(label("El servidor declara otra versión; el juego lo dirá al conectar.",
                                "The server reports another version; the game will tell you on connect."), w - 27),
                        x + 13, next, SiegePaper.tint(SiegeTheme.ORANGE), false);
                next += 15;
            }
        }

        int routeY = Math.max(next + 3, layout.bottom() - 42);
        if (routeY + 24 < layout.bottom()) {
            g.fill(x + 13, routeY, x + w - 10, routeY + 1, SiegePaper.rule());
            // La ruta y el paso siguiente dependen del estado: no es lo mismo un
            // destino disponible que uno apagado o con otra versión.
            String route = SiegeDeploymentStatus.routeStep(server, spanish());
            g.drawString(font, fit(route, w - 27), x + 13, routeY + 6, color, false);
            g.drawString(font, fit(nextStep(server), w - 27), x + 13, routeY + 18, SiegePaper.muted(), false);
        }

        // Sin consultar todavia, el juego deja este dato en null.
        String motd = SiegeDeploymentStatus.plain(server.motd);
        int motdBottom = Math.min(layout.bottom() - 48, routeY - 4);
        if (SiegeDeploymentStatus.state(server) != SiegeDeploymentStatus.State.QUERYING
                && SiegeDeploymentStatus.usefulMotd(server, motd) && next + font.lineHeight < motdBottom)
            drawWrapped(g, motd, x + 13, next, w - 27, motdBottom, SiegePaper.ink());
    }

    private void renderLockedActionTooltip(int mouseX, int mouseY) {
        if (!selectedServerIsOfficial()) return;
        for (Control control : controls) {
            if ((control.slot == 3 || control.slot == 4) && control.view.visible
                    && mouseX >= control.view.getX() && mouseX < control.view.getX() + control.view.getWidth()
                    && mouseY >= control.view.getY() && mouseY < control.view.getY() + control.view.getHeight()) {
                String reason = control.slot == 3
                        ? label("El servidor oficial está fijado y no se puede editar.",
                                "The official server is pinned and cannot be edited.")
                        : label("El servidor oficial está fijado y no se puede eliminar.",
                                "The official server is pinned and cannot be deleted.");
                entryTooltip = List.of(Component.literal(reason));
                return;
            }
        }
    }

    private void centered(GuiGraphics g, String text, int center, int y, int color) {
        g.drawString(font, text, center - font.width(text) / 2, y, color, false);
    }

    private void centered(GuiGraphics g, net.minecraft.util.FormattedCharSequence text, int center, int y, int color) {
        g.drawString(font, text, center - font.width(text) / 2, y, color, false);
    }

    private int drawWrapped(GuiGraphics g, String value, int x, int y, int w, int bottom, int color) {
        for (var line : font.split(Component.literal(value), Math.max(1, w))) {
            if (y + font.lineHeight > bottom) break;
            g.drawString(font, line, x, y, color, false);
            y += font.lineHeight + 3;
        }
        return y;
    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }

    private record Control(int slot, Button original, SiegeButton view) {}

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
