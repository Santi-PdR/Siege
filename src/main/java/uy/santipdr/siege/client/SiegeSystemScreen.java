package uy.santipdr.siege.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** SIEGE 1.25 Command Center: priorities first, metrics second. */
public final class SiegeSystemScreen extends Screen {
    private final Screen parent;
    private int panelX, panelY, panelW, panelBottom, contentX, contentW;
    private int statusTop;
    private boolean compact;
    private SiegeButton diagnosticsButton, visualLink;

    /** Bloque del centro de comando que se muestra al abrir. */
    public enum Area { ACTIONS }

    private final Area area;

    public SiegeSystemScreen(Screen parent) {
        this(parent, Area.ACTIONS);
    }

    /**
     * Centro de comando embebido en Ajustes.
     *
     * No es una ventana de navegación independiente: Ajustes > Sistema abre
     * este bloque de acciones y diagnóstico. La clase se conserva para que
     * Ajustes reutilice sus tarjetas sin duplicar la lógica de dibujo.
     */
    public SiegeSystemScreen(Screen parent, Area area) {
        super(Component.literal("SIEGE // COMMAND CENTER"));
        this.parent = parent;
        this.area = area == null ? Area.ACTIONS : area;
    }

    public Area area() { return area; }

    /** Etiqueta corta del bloque, para el encabezado de Ajustes. */
    public static String areaLabel(Area area, boolean spanish) {
        return spanish ? "ACCIONES Y DIAGNÓSTICO" : "ACTIONS AND DIAGNOSTICS";
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        compact = width < 720 || height < 410;
        int margin = SiegeUiLayout.safeMargin(width, height);
        panelW = Math.max(270, Math.min(920, width - margin * 2));
        panelX = (width - panelW) / 2;
        panelY = compact ? 33 : 42;
        panelBottom = height - (compact ? 8 : 16);
        contentX = panelX + 11;
        contentW = panelW - 22;

        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, Math.min(88, Math.max(60, width / 7)), 19,
                Component.literal(label("VOLVER", "BACK")), b -> onClose(), SiegeTheme.RED).withShortcut("Esc")
                .withIcon("back").setCompactCenter(true));
        back.setTooltip(Tooltip.create(Component.literal(label(
                "Vuelve a Ajustes sin cambiar las opciones que ves aquí.",
                "Return to Settings without changing the options shown here."))));

        statusTop = panelY + 64;
        int priorityH = compact ? 27 : 32;
        int priorityRows = compact ? 2 : 1;

        int controlH = compact ? 18 : 21;
        int bottomRows = compact ? 3 : 2;
        int controlsTop = panelBottom - bottomRows * controlH - (bottomRows - 1) * 5 - 9;
        initActions(controlsTop, controlH);
        refreshButtons();
    }

    private void initActions(int top, int h) {
        int gap = 5;
        int half = (contentW - gap) / 2;
        // Contraste y destellos viven en Ajustes > Visuales. Aqui solo quedan
        // como enlace: dos interruptores para el mismo valor se desincronizan
        // en cuanto una de las dos pantallas se queda atras.
        visualLink = addRenderableWidget(new SiegeButton(contentX, top, contentW, h,
                Component.literal(label("CONTRASTE Y DESTELLOS", "CONTRAST AND FLASHES")), b -> {
                    SiegeUiSounds.click(); minecraft.setScreen(SiegeSettingsScreen.at(this, SiegeSettingsScreen.Section.VISUALS));
                }, SiegeTheme.CYAN).withIcon("eye"));
        visualLink.setTooltip(Tooltip.create(Component.literal(label(
                "Abre Apariencia, que es donde se ajustan. Aquí sólo se resume su estado.",
                "Opens Appearance, where they are adjusted. Here only their state is summarised."))));
        visualLink.withBadge(label(
                (SiegeConfig.autoContrast ? "CONTRASTE SÍ" : "CONTRASTE NO") + " · "
                        + (SiegeConfig.reduceFlashes ? "DESTELLOS SÍ" : "DESTELLOS NO"),
                (SiegeConfig.autoContrast ? "CONTRAST ON" : "CONTRAST OFF") + " · "
                        + (SiegeConfig.reduceFlashes ? "FLASHES ON" : "FLASHES OFF")));

        int row2 = top + h + gap;
        diagnosticsButton = addRenderableWidget(new SiegeButton(contentX, row2, half, h,
                Component.literal(label("DIAGNÓSTICO Y RECUPERACIÓN", "DIAGNOSTICS & RECOVERY")), b -> {
                    SiegeUiSounds.click(); minecraft.setScreen(new SiegeDiagnosticsScreen(this));
                }, SiegeRuntimeStatus.healthAccent()).withIcon("overview").setCompactCenter(true));
        diagnosticsButton.setTooltip(Tooltip.create(Component.literal(label(
                "Consulta hallazgos y recuperaciones; nada se aplica hasta confirmarlo.",
                "Review findings and recoveries; nothing is applied until you confirm."))));
        SiegeButton settings = addRenderableWidget(new SiegeButton(contentX + half + gap, row2, contentW - half - gap, h,
                Component.literal(label("CONFIGURACIÓN SIEGE", "SIEGE SETTINGS")), b -> {
                    SiegeUiSounds.click(); minecraft.setScreen(new SiegeSettingsScreen(this));
                }, SiegeTheme.RED).withIcon("settings").setCompactCenter(true));
        settings.setTooltip(Tooltip.create(Component.literal(label(
                "Abre los ajustes propios de SIEGE.", "Open SIEGE's own settings."))));

        if (compact) {
            int row3 = row2 + h + gap;
            SiegeButton minecraftOptions = addRenderableWidget(new SiegeButton(contentX, row3, contentW, h,
                    Component.literal(label("AJUSTES NATIVOS DE MINECRAFT", "MINECRAFT OPTIONS")), b -> {
                        SiegeUiSounds.click(); minecraft.setScreen(new OptionsScreen(this, minecraft.options));
                    }, SiegeTheme.ORANGE).withIcon("settings").setCompactCenter(true));
            minecraftOptions.setTooltip(Tooltip.create(Component.literal(label(
                    "Abre las opciones generales de Minecraft.", "Open Minecraft's general options."))));
        }
    }

    private void refreshButtons() {
        if (diagnosticsButton != null) diagnosticsButton.withBadge("");
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeBackgrounds.render(g, width, height, System.currentTimeMillis());
        g.fill(0, 0, width, height, SiegeConfig.highContrast ? 0xD208090B : 0xB208090B);
        SiegeTheme.panel(g, panelX, panelY, panelW, Math.max(6, panelBottom - panelY), SiegeRuntimeStatus.healthAccent());
        renderHeader(g);
        renderPriorityCards(g);
        renderOperationalSummary(g);
        super.render(g, mouseX, mouseY, partialTick);

        SiegeUiSounds.updateHover(children());
        refreshButtons();
    }

    private void renderHeader(GuiGraphics g) {
        SiegeScreenChrome.renderHeader(g, this, contentX, panelY + 7, contentW,
                SiegeRuntimeStatus.healthLabel(spanish()));
    }

    private void renderPriorityCards(GuiGraphics g) {
        int gap = 5;
        int critical = SiegeDiagnosticReport.errors(spanish());
        int attention = SiegeDiagnosticReport.warnings(spanish()) + SiegeDiagnosticReport.notices(spanish());
        int operational = SiegeDiagnosticReport.operational(spanish());
        if (!compact) {
            int w = (contentW - gap * 3) / 4;
            priorityCard(g, contentX, statusTop, w, 32, label("CRÍTICO", "CRITICAL"), Integer.toString(critical), SiegeTheme.RED);
            priorityCard(g, contentX + w + gap, statusTop, w, 32, label("ATENCIÓN", "ATTENTION"), Integer.toString(attention), SiegeTheme.GOLD);
            priorityCard(g, contentX + (w + gap) * 2, statusTop, w, 32, label("OPERATIVO", "OPERATIONAL"), Integer.toString(operational), SiegeTheme.GREEN);
            priorityCard(g, contentX + (w + gap) * 3, statusTop, contentX + contentW - (contentX + (w + gap) * 3), 32,
                    label("MÚSICA", "MUSIC"), SiegeMusic.isActuallyPlaying() ? label("ACTIVA", "PLAYING") : label("EN ESPERA", "IDLE"), SiegeTheme.CYAN);
        } else {
            int w = (contentW - gap) / 2;
            priorityCard(g, contentX, statusTop, w, 27, label("CRÍTICO", "CRITICAL"), Integer.toString(critical), SiegeTheme.RED);
            priorityCard(g, contentX + w + gap, statusTop, contentW - w - gap, 27, label("ATENCIÓN", "ATTENTION"), Integer.toString(attention), SiegeTheme.GOLD);
            int row2 = statusTop + 32;
            priorityCard(g, contentX, row2, w, 27, label("OPERATIVO", "OPERATIONAL"), Integer.toString(operational), SiegeTheme.GREEN);
            priorityCard(g, contentX + w + gap, row2, contentW - w - gap, 27,
                    label("MÚSICA", "MUSIC"), SiegeMusic.isActuallyPlaying() ? label("ACTIVA", "PLAYING") : label("EN ESPERA", "IDLE"), SiegeTheme.CYAN);
        }
    }

    private void priorityCard(GuiGraphics g, int x, int y, int w, int h, String label, String value, int accent) {
        SiegeTheme.panel(g, x, y, w, h, accent);
        g.fill(x, y, x + 3, y + h, accent);
        g.drawString(font, fit(label, Math.max(16, w - 34)), x + 8, y + 5, SiegeTheme.MUTED, false);
        g.drawString(font, value, x + w - 7 - font.width(value), y + 5, accent, false);
    }

    private void renderOperationalSummary(GuiGraphics g) {
        int bottomReserve = compact ? 70 : 55;
        int y = statusTop + (compact ? 66 : 38);
        int bottom = panelBottom - bottomReserve;
        if (bottom - y < 18) return;
        g.fill(contentX, y, contentX + contentW, y + 1, 0xFF31373C);
        y += 6;
        String[] lines = {
                label("RENDER: ", "RENDER: ") + SiegeRuntimeStatus.renderBackend(),
                "INTEL: " + IntelCatalog.total() + " · " + SiegeRuntimeStatus.backgroundLabel(spanish()),
                SiegeRuntimeStatus.audioLabel(spanish()) + " · " + SiegeRuntimeStatus.accessibilityLabel(spanish())
        };
        for (String line : lines) {
            if (y + font.lineHeight > bottom) break;
            g.drawString(font, fit(line, contentW), contentX, y, SiegeTheme.MUTED, false);
            y += 11;
        }
        List<SiegeDiagnosticReport.Entry> entries = SiegeDiagnosticReport.entries(spanish());
        SiegeDiagnosticReport.Entry issue = entries.stream().filter(e -> e.severity() == SiegeDiagnosticReport.Severity.ERROR).findFirst()
                .orElse(entries.stream().filter(e -> e.severity() == SiegeDiagnosticReport.Severity.WARNING).findFirst()
                        .orElse(entries.stream().filter(e -> e.severity() == SiegeDiagnosticReport.Severity.NOTICE).findFirst().orElse(null)));
        if (issue != null && y + font.lineHeight <= bottom) {
            g.drawString(font, fit("! " + issue.code() + " · " + issue.detail(), contentW), contentX, y,
                    SiegeDiagnosticReport.accent(issue.severity()), false);
        }
    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }

    @Override
    public void onClose() { SiegeUiSounds.back(); minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
