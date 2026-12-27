package uy.santipdr.siege.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Acta de estado del puesto: lo pendiente primero, despues los datos y los puntos en orden. */
public final class SiegeSystemScreen extends Screen {
    private final Screen parent;
    private int panelX, panelY, panelW, panelBottom, contentX, contentW;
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
        panelY = SiegeUiLayout.panelTop(compact);
        panelBottom = height - (compact ? 7 : 14);
        contentX = panelX;
        contentW = panelW;

        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, Math.min(88, Math.max(60, width / 7)), 19,
                Component.literal(label("VOLVER", "BACK")), b -> onClose(), SiegeTheme.RED).withShortcut("Esc")
                .withIcon("back").setCompactCenter(true));
        back.setTooltip(Tooltip.create(Component.literal(label(
                "Regresa a la pantalla anterior; el acta no modifica nada.",
                "Return to the previous screen; the record changes nothing."))));

        int controlH = compact ? 18 : 20;
        int bottomRows = contentW >= 600 ? 2 : 3;
        int controlsTop = panelBottom - bottomRows * controlH - (bottomRows - 1) * 5;
        initActions(controlsTop, controlH);
        refreshButtons();
    }

    private void initActions(int top, int h) {
        int gap = 5;
        int half = (contentW - gap) / 2;
        // Contraste y destellos se ajustan en Ajustes > Lectura. Aqui solo quedan
        // como enlace: dos interruptores para el mismo valor se desincronizan
        // en cuanto una de las dos pantallas se queda atras.
        visualLink = addRenderableWidget(new SiegeButton(contentX, top, contentW, h,
                Component.literal(label("CONTRASTE Y DESTELLOS", "CONTRAST AND FLASHES")), b -> {
                    SiegeUiSounds.click(); minecraft.setScreen(SiegeSettingsScreen.at(this, SiegeSettingsScreen.Section.READING));
                }, SiegeTheme.CYAN).withIcon("eye"));
        visualLink.setTooltip(Tooltip.create(Component.literal(label(
                "Abre Lectura, donde se ajustan. Aquí solo consta su estado.",
                "Opens Reading, where they are adjusted. Only their state is recorded here."))));
        // En ventana estrecha solo cabe el dato que cambia, no la frase entera.
        if (contentW < 420) visualLink.withBadge(SiegeConfig.reduceFlashes
                ? label("REDUCIDOS", "REDUCED") : label("NORMALES", "NORMAL"));
        else visualLink.withBadge(label(
                (SiegeConfig.autoContrast ? "CONTRASTE AUTOMÁTICO" : "CONTRASTE FIJO") + " · "
                        + (SiegeConfig.reduceFlashes ? "DESTELLOS REDUCIDOS" : "DESTELLOS NORMALES"),
                (SiegeConfig.autoContrast ? "AUTOMATIC CONTRAST" : "FIXED CONTRAST") + " · "
                        + (SiegeConfig.reduceFlashes ? "FLASHES REDUCED" : "FLASHES NORMAL")));

        int row2 = top + h + gap;
        boolean oneRow = contentW >= 600;
        if (oneRow) half = (contentW - gap * 2) / 3;
        diagnosticsButton = addRenderableWidget(new SiegeButton(contentX, row2, half, h,
                Component.literal(half < 190 ? label("DIAGNÓSTICO", "DIAGNOSTICS")
                        : label("DIAGNÓSTICO Y RECUPERACIÓN", "DIAGNOSTICS & RECOVERY")), b -> {
                    SiegeUiSounds.click(); minecraft.setScreen(new SiegeDiagnosticsScreen(this));
                }, SiegeRuntimeStatus.healthAccent()).withIcon("overview").setCompactCenter(true));
        diagnosticsButton.setTooltip(Tooltip.create(Component.literal(label(
                "Consulta hallazgos y recuperaciones; nada se aplica hasta confirmarlo.",
                "Review findings and recoveries; nothing is applied without confirmation."))));
        SiegeButton settings = addRenderableWidget(new SiegeButton(contentX + half + gap, row2, oneRow ? half : contentW - half - gap, h,
                Component.literal(label("CONFIGURACIÓN SIEGE", "SIEGE SETTINGS")), b -> {
                    SiegeUiSounds.click(); minecraft.setScreen(new SiegeSettingsScreen(this));
                }, SiegeTheme.RED).withIcon("settings").setCompactCenter(true));
        settings.setTooltip(Tooltip.create(Component.literal(label(
                "Abre los ajustes propios de SIEGE.", "Open SIEGE's own settings."))));

        int lastX = oneRow ? contentX + (half + gap) * 2 : contentX;
        SiegeButton minecraftOptions = addRenderableWidget(new SiegeButton(lastX, oneRow ? row2 : row2 + h + gap,
                contentX + contentW - lastX, h,
                Component.literal(label("OPCIONES DE MINECRAFT", "MINECRAFT OPTIONS")), b -> {
                    SiegeUiSounds.click(); minecraft.setScreen(new OptionsScreen(this, minecraft.options));
                }, SiegeTheme.ORANGE).withIcon("settings").setCompactCenter(true));
        minecraftOptions.setTooltip(Tooltip.create(Component.literal(label(
                "Abre las opciones generales de Minecraft.", "Open Minecraft's general options."))));
    }

    /**
     * Hallazgos pendientes del parte.
     *
     * El acta ya los cuenta en su primer renglón; el botón que abre el parte no
     * lo decía, así que había que entrar para saber si había algo que revisar.
     */
    private int pendingFindings() {
        return (int)SiegeDiagnosticReport.entries(spanish()).stream()
                .filter(entry -> entry.severity() != SiegeDiagnosticReport.Severity.OK).count();
    }

    private void refreshButtons() {
        if (diagnosticsButton == null) return;
        int pending = pendingFindings();
        diagnosticsButton.withBadge(pending == 0 ? "" : Integer.toString(pending));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeScreenChrome.renderDesk(g, width, height, this);
        renderHeader(g);
        renderRecord(g);
        super.render(g, mouseX, mouseY, partialTick);

        SiegeUiSounds.updateHover(children());
    }

    private void renderHeader(GuiGraphics g) {
        SiegeScreenChrome.renderLetterhead(g, this, width, Math.min(88, Math.max(60, width / 7)) + 18, width - 10,
                label("ESTADO DEL PUESTO", "POST STATUS"), SiegeRuntimeStatus.healthLabel(spanish()),
                SiegeRuntimeStatus.healthAccent());
    }

    /**
     * El acta: recuento, datos del puesto, lo que reclama atencion y, con sitio de
     * sobra, los puntos que estan en orden. Lo que no entra se cuenta al pie.
     */
    private void renderRecord(GuiGraphics g) {
        int bottom = (visualLink == null ? panelBottom - 78 : visualLink.getY()) - 7;
        int accent = SiegeRuntimeStatus.healthAccent();
        SiegePaper.sheet(g, contentX, panelY, contentW, bottom - panelY, accent);
        int left = contentX + 13, inner = contentW - 26;
        bottom -= 5;

        List<SiegeDiagnosticReport.Entry> entries = SiegeDiagnosticReport.entries(spanish()).stream()
                .sorted(java.util.Comparator.comparingInt(entry -> switch (entry.severity()) {
                    case ERROR -> 0; case WARNING -> 1; case NOTICE -> 2; default -> 3;
                })).toList();
        int pending = (int)entries.stream().filter(entry -> entry.severity() != SiegeDiagnosticReport.Severity.OK).count();
        int fine = entries.size() - pending;
        int y = panelY + 9;
        String count = pending == 0 ? label("Sin novedades", "Nothing to report")
                : pending + label(" por atender", pending == 1 ? " needs attention" : " need attention");
        g.drawString(font, count, left + inner - font.width(count), y, SiegePaper.tint(accent), false);
        g.drawString(font, fit(label("PUNTOS EN ORDEN: ", "POINTS IN ORDER: ") + fine + label(" DE ", " OF ") + entries.size(),
                inner - font.width(count) - 8), left, y, SiegePaper.muted(), false);
        g.fill(left, y + 11, left + inner, y + 12, SiegePaper.rule());
        y += 17;

        String[][] records = {
                {label("ESCENA", "SCENE"), SiegeRuntimeStatus.sceneLabel(spanish())},
                {label("MÚSICA", "MUSIC"), SiegeRuntimeStatus.audioLabel(spanish())},
                {label("EXPEDIENTES", "DOSSIERS"), IntelCatalog.total() + " " + label("en archivo", "on file")},
                {label("LECTURA", "READING"), SiegeRuntimeStatus.accessibilityLabel(spanish())},
                {label("IMAGEN", "IMAGE"), SiegeRuntimeStatus.renderBackend()}
        };
        // Una observacion pendiente no se pierde por falta de alto: tiene su renglon reservado.
        int reserved = pending == 0 ? 0 : font.lineHeight + 18;
        int step = font.lineHeight + 4;
        for (int i = 0; i < records.length; i++) {
            if (y + font.lineHeight + reserved > bottom) break;
            boolean wrap = bottom - y >= (records.length - i) * step + 10 + reserved;
            y += SiegeScreenChrome.renderLedger(g, left, y, inner, records[i][0], records[i][1], SiegeTheme.MUTED, wrap);
        }
        if (bottom - y >= 58) {
            y += 6;
            g.drawString(font, pending > 0 ? label("OBSERVACIONES", "OBSERVATIONS") : label("PUNTOS EN ORDEN", "POINTS IN ORDER"),
                    left, y, SiegePaper.tint(accent), false);
            g.fill(left, y + 11, left + inner, y + 12, SiegePaper.rule());
            y += 17;
        } else if (pending == 0) return;
        else {
            g.fill(left, y, left + inner, y + 1, SiegePaper.rule());
            y += 4;
        }
        int room = Math.max(1, (bottom - y + 4) / step);
        int shown = entries.size() <= room ? entries.size() : Math.max(1, room - 1);
        if (bottom - y < step * 2 + 6) shown = 1;
        for (int i = 0; i < shown; i++) {
            SiegeDiagnosticReport.Entry entry = entries.get(i);
            boolean wrap = shown == 1 || bottom - y >= (shown - i + (shown < entries.size() ? 1 : 0)) * step + 14;
            // Lo pendiente y lo que esta en orden no se leen como una sola lista.
            if (i == pending && i > 0 && wrap) {
                g.fill(left, y, left + inner, y + 1, SiegePaper.rule());
                y += 5;
            }
            y += SiegeScreenChrome.renderLedger(g, left, y, inner, entry.title(), entry.detail(),
                    SiegeDiagnosticReport.accent(entry.severity()), wrap);
        }
        int rest = entries.size() - shown;
        if (rest > 0 && shown < pending && y + font.lineHeight <= bottom + 1)
            g.drawString(font, fit(label("Por atender en el parte de revisión: " + (pending - shown) + " más.",
                    "Pending in the inspection report: " + (pending - shown) + " more."), inner),
                    left, y, SiegePaper.tint(accent), false);
        else if (rest > 0 && y + font.lineHeight <= bottom + 1)
            g.drawString(font, fit(label(rest == 1 ? "Un punto más en el parte de revisión." : rest + " puntos más en el parte de revisión.",
                    rest == 1 ? "One more point in the inspection report." : rest + " more points in the inspection report."), inner),
                    left, y, SiegePaper.muted(), false);
        else if (rest == 0) SiegePaper.ruled(g, left, y, inner, bottom, step);
    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }

    @Override
    public void onClose() { SiegeUiSounds.back(); minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
