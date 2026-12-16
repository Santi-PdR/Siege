package uy.santipdr.siege.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** SIEGE 1.25 diagnostics: priority, impact, recommendation and explicit recovery. */
public final class SiegeDiagnosticsScreen extends Screen {
    private final Screen parent;
    private int panelX, panelY, panelW, panelBottom;
    private int viewportTop, viewportBottom, listX, listW, detailX, detailW;
    private int scrollOffset, scrollMax, selectedIndex;
    private boolean compact, split;
    private SiegeButton repairButton;
    private SiegeButton copyReportButton;
    private long copyFeedbackUntil;

    public SiegeDiagnosticsScreen(Screen parent) {
        super(Component.literal("SIEGE // DIAGNOSTICS"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        compact = SiegeUiLayout.density(width, height) == SiegeUiLayout.Density.ULTRA_COMPACT
                || SiegeUiLayout.density(width, height) == SiegeUiLayout.Density.COMPACT;
        split = width >= 760 && height >= 390;
        int margin = SiegeUiLayout.safeMargin(width, height);
        panelW = Math.min(920, Math.max(280, width - margin * 2));
        panelX = (width - panelW) / 2;
        panelY = compact ? 32 : 41;
        panelBottom = height - (compact ? 8 : 16);

        int backW = Math.min(88, Math.max(58, width / 7));
        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, backW, 19, Component.literal(label("VOLVER", "BACK")),
                b -> onClose(), SiegeTheme.RED).withShortcut("Esc").withIcon("back").setCompactCenter(true));
        back.setTooltip(Tooltip.create(Component.literal(label(
                "Regresa a Ajustes; el informe no modifica nada por sí solo.",
                "Return to Settings; the report makes no changes by itself."))));

        int innerX = panelX + 10;
        int innerW = panelW - 20;
        int buttonH = compact ? 18 : 20;
        int gap = 5;
        int bottomY = panelBottom - buttonH - 8;
        int half = (innerW - gap) / 2;
        repairButton = addRenderableWidget(new SiegeButton(innerX, bottomY, half, buttonH,
                Component.literal(label("REPARAR SELECCIÓN", "REPAIR SELECTED")), b -> repairSelected(), SiegeTheme.GOLD)
                .withIcon("settings").setCompactCenter(true));
        repairButton.setTooltip(Tooltip.create(Component.literal(label(
                "Aplica solo la recuperación segura del hallazgo seleccionado; puede estar desactivada.",
                "Apply only the selected finding's safe recovery; this can be unavailable."))));
        copyReportButton = addRenderableWidget(new SiegeButton(innerX + half + gap, bottomY, innerW - half - gap, buttonH,
                Component.literal(label("COPIAR INFORME", "COPY REPORT")), b -> copyReport(), SiegeTheme.CYAN)
                .withIcon("copy").setCompactCenter(true));
        copyReportButton.setTooltip(Tooltip.create(Component.literal(label(
                "Copia prioridades, hallazgos, impacto y recomendaciones. Atajo: Ctrl+C.",
                "Copy priorities, findings, impact and recommendations. Shortcut: Ctrl+C."))));

        // 5.70: desde el diagnostico se puede seguir a la pantalla que arregla lo
        // que se acaba de leer, sin volver a Ajustes y buscar la puerta.
        int quickY = panelY + (compact ? 52 : 58);
        int quickW = Math.max(72, (innerW - gap * 2) / 3);
        SiegeButton quickStatus = addRenderableWidget(new SiegeButton(innerX, quickY, quickW, compact ? 16 : 18,
                Component.literal(label("ESTADO DEL CLIENTE", "CLIENT STATUS")),
                b -> { SiegeUiSounds.confirm(); minecraft.setScreen(
                        new SiegeSystemScreen(this, SiegeSystemScreen.Area.ACTIONS)); },
                SiegeTheme.CYAN).withIcon("overview").setCompactCenter(true));
        quickStatus.setTooltip(Tooltip.create(Component.literal(label(
                "Salta a los controles de recuperación y estado operativo.",
                "Jump to recovery controls and operational status."))));
        SiegeButton quickPalette = addRenderableWidget(new SiegeButton(innerX + quickW + gap, quickY, quickW, compact ? 16 : 18,
                Component.literal(label("PALETA DE COMANDOS", "COMMAND PALETTE")),
                b -> { SiegeUiSounds.confirm(); minecraft.setScreen(new SiegeCommandPaletteScreen(this)); },
                SiegeTheme.GOLD).withIcon("search").setCompactCenter(true));
        quickPalette.setTooltip(Tooltip.create(Component.literal(label(
                "Busca y abre pantallas o acciones disponibles.",
                "Find and open available screens or actions."))));
        SiegeButton quickSettings = addRenderableWidget(new SiegeButton(innerX + (quickW + gap) * 2, quickY,
                innerW - (quickW + gap) * 2, compact ? 16 : 18,
                Component.literal(label("AJUSTES", "SETTINGS")),
                b -> { SiegeUiSounds.confirm(); minecraft.setScreen(new SiegeSettingsScreen(this)); },
                SiegeTheme.RED).withIcon("settings").setCompactCenter(true));
        quickSettings.setTooltip(Tooltip.create(Component.literal(label(
                "Abre las preferencias de interfaz, accesibilidad, música y fondos.",
                "Open interface, accessibility, music and background preferences."))));

        viewportTop = quickY + (compact ? 22 : 24);
        viewportBottom = bottomY - 8;
        listX = innerX;
        if (split) {
            listW = Math.max(260, (innerW - 8) * 44 / 100);
            detailX = listX + listW + 8;
            detailW = innerW - listW - 8;
        } else {
            listW = innerW;
            detailX = detailW = 0;
        }

        List<SiegeDiagnosticReport.Entry> entries = report();
        selectedIndex = Math.max(0, Math.min(selectedIndex, Math.max(0, entries.size() - 1)));
        int rowH = rowHeight();
        scrollMax = Math.max(0, entries.size() * rowH - Math.max(1, viewportBottom - viewportTop));
        scrollOffset = SiegeUiLayout.clampScroll(scrollOffset, scrollMax);
        refreshButtons();
    }

    /** Copies the current report as plain text so players can share support details. */
    private void copyReport() {
        List<SiegeDiagnosticReport.Entry> entries = report();
        StringBuilder text = new StringBuilder(label("SIEGE · INFORME DEL CLIENTE", "SIEGE · CLIENT REPORT"));
        text.append('\n').append(label("Prioridad: ", "Priority: "))
                .append(SiegeDiagnosticReport.priorityLabel(highestSeverity(), spanish()));
        for (SiegeDiagnosticReport.Entry entry : entries) {
            text.append("\n\n[").append(SiegeDiagnosticReport.priorityLabel(entry.severity(), spanish()))
                    .append("] ").append(entry.title()).append(" · ").append(entry.code())
                    .append('\n').append(entry.detail())
                    .append('\n').append(label("Impacto: ", "Impact: ")).append(entry.impact())
                    .append('\n').append(label("Recomendación: ", "Recommendation: ")).append(entry.recommendation());
        }
        minecraft.keyboardHandler.setClipboard(text.toString());
        copyFeedbackUntil = System.currentTimeMillis() + 1800L;
        if (copyReportButton != null)
            copyReportButton.setMessage(Component.literal(label("COPIADO", "COPIED")));
        SiegeUiSounds.confirm();
    }

    private void repairSelected() {
        SiegeDiagnosticReport.Entry entry = selectedEntry();
        if (entry == null || !SiegeDiagnosticReport.repair(entry)) {
            SiegeUiSounds.warning();
            return;
        }
        SiegeUiSounds.confirm();
        minecraft.setScreen(new SiegeDiagnosticsScreen(parent));
    }

    /**
     * Informe armado una vez por version y por idioma.
     *
     * Armar el informe recorre veinte comprobaciones y algunas tocan disco. Se
     * llamaba hasta seis veces por cuadro (encabezado, lista, detalle, botones,
     * teclado y clic), asi que el trabajo se repetia sin cambiar nada. Se
     * invalida solo cuando la pantalla se reconstruye o se repara algo.
     */
    private List<SiegeDiagnosticReport.Entry> report() {
        // El informe ya se guarda por version dentro de SiegeDiagnosticReport:
        // aca basta con pedirlo.
        return SiegeDiagnosticReport.entries(spanish());
    }

    private SiegeDiagnosticReport.Entry selectedEntry() {
        List<SiegeDiagnosticReport.Entry> report = report();
        return report.isEmpty() ? null : report.get(Math.max(0, Math.min(selectedIndex, report.size() - 1)));
    }

    private void refreshButtons() {
        if (copyReportButton != null) {
            String label = System.currentTimeMillis() < copyFeedbackUntil
                    ? label("COPIADO", "COPIED") : label("COPIAR INFORME", "COPY REPORT");
            if (!copyReportButton.getMessage().getString().equals(label))
                copyReportButton.setMessage(Component.literal(label));
        }
        SiegeDiagnosticReport.Entry entry = selectedEntry();
        boolean canRepair = entry != null && entry.recovery() != SiegeDiagnosticReport.Recovery.NONE;
        if (repairButton != null) {
            repairButton.active = canRepair;
            repairButton.setSelected(canRepair);
            repairButton.withBadge(canRepair ? label("LISTO", "READY") : label("N/A", "N/A"));
            repairButton.setMessage(Component.literal(canRepair ? recoveryLabel(entry.recovery())
                    : label("SIN REPARACIÓN SEGURA", "NO SAFE REPAIR")));
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeBackgrounds.render(g, width, height, System.currentTimeMillis());
        g.fill(0, 0, width, height, SiegeConfig.highContrast ? 0xD908090B : 0xB808090B);

        int accent = SiegeRuntimeStatus.healthAccent();
        SiegeTheme.panel(g, panelX, panelY, panelW, Math.max(6, panelBottom - panelY), accent);
        renderHeader(g);
        renderEntries(g, mouseX, mouseY);
        if (split) renderSelectedDetail(g);

        super.render(g, mouseX, mouseY, partialTick);

        SiegeUiSounds.updateHover(children());
        refreshButtons();
    }

    private void renderHeader(GuiGraphics g) {
        int x = panelX + 11;
        int w = panelW - 22;
        String detail = SiegeDiagnosticReport.priorityLabel(highestSeverity(), spanish());
        SiegeDiagnosticReport.Entry chosen = selectedEntry();
        if (chosen != null && chosen.recovery() != SiegeDiagnosticReport.Recovery.NONE)
            detail += " · " + recoveryLabel(chosen.recovery());
        SiegeScreenChrome.renderHeader(g, this, x, panelY + 7, w,
                SiegeTextFit.cutPlain(detail, Math.max(40, w - 8)));
        int critical = SiegeDiagnosticReport.errors(spanish());
        int attention = SiegeDiagnosticReport.warnings(spanish()) + SiegeDiagnosticReport.notices(spanish());
        int operational = SiegeDiagnosticReport.operational(spanish());
        String summary = label("CRÍTICO ", "CRITICAL ") + critical
                + "  ·  " + label("ATENCIÓN ", "ATTENTION ") + attention
                + "  ·  " + label("OPERATIVO ", "OPERATIONAL ") + operational;
        g.drawString(font, fit(summary, w), x, panelY + (compact ? 30 : 32), SiegeTheme.MUTED, false);
    }

    private SiegeDiagnosticReport.Severity highestSeverity() {
        SiegeDiagnosticReport.Severity result = SiegeDiagnosticReport.Severity.OK;
        for (SiegeDiagnosticReport.Entry entry : report()) {
            if (entry.severity() == SiegeDiagnosticReport.Severity.ERROR) return entry.severity();
            if (entry.severity() == SiegeDiagnosticReport.Severity.WARNING) result = entry.severity();
            else if (entry.severity() == SiegeDiagnosticReport.Severity.NOTICE && result == SiegeDiagnosticReport.Severity.OK)
                result = entry.severity();
        }
        return result;
    }

    private void renderEntries(GuiGraphics g, int mouseX, int mouseY) {
        List<SiegeDiagnosticReport.Entry> entries = report();
        int rowH = rowHeight();
        g.enableScissor(listX, viewportTop, listX + listW, viewportBottom);
        for (int i = 0; i < entries.size(); i++) {
            SiegeDiagnosticReport.Entry entry = entries.get(i);
            int y = viewportTop + i * rowH - scrollOffset;
            if (y + rowH < viewportTop || y >= viewportBottom) continue;
            int accent = SiegeDiagnosticReport.accent(entry.severity());
            boolean selected = i == selectedIndex;
            boolean hovered = mouseX >= listX && mouseX < listX + listW && mouseY >= y && mouseY < y + rowH - 3;
            g.fill(listX, y, listX + listW, y + rowH - 3,
                    selected ? 0xF02A2528 : hovered ? 0xE5212529 : 0xD8171A1D);
            g.fill(listX, y, listX + (selected ? 4 : 3), y + rowH - 3, accent);
            if (selected) SiegeTheme.focusCorners(g, listX, y, listW, rowH - 3, accent);

            g.drawString(font, entry.code(), listX + 9, y + 6, accent, false);
            int titleX = listX + 44;
            String priority = SiegeDiagnosticReport.priorityLabel(entry.severity(), spanish());
            int priorityW = font.width(priority);
            g.drawString(font, fit(entry.title(), Math.max(24, listW - 57 - priorityW)),
                    titleX, y + 6, SiegeConfig.highContrast ? 0xFFFFFFFF : SiegeTheme.INK, false);
            g.drawString(font, priority, listX + listW - 8 - priorityW, y + 6, accent, false);
            g.drawString(font, fit(entry.detail(), Math.max(1, listW - 18)), listX + 9, y + 20, SiegeTheme.MUTED, false);
        }
        g.disableScissor();

        if (scrollMax > 0) {
            int trackH = viewportBottom - viewportTop;
            int thumbH = SiegeUiLayout.scrollThumb(trackH, trackH + scrollMax);
            int thumbY = viewportTop + (trackH - thumbH) * scrollOffset / Math.max(1, scrollMax);
            g.fill(listX + listW - 3, viewportTop, listX + listW, viewportBottom, 0xFF252A2E);
            g.fill(listX + listW - 3, thumbY, listX + listW, thumbY + thumbH, SiegeRuntimeStatus.healthAccent());
        }
    }

    private void renderSelectedDetail(GuiGraphics g) {
        SiegeDiagnosticReport.Entry entry = selectedEntry();
        if (entry == null || detailW < 120) return;
        int accent = SiegeDiagnosticReport.accent(entry.severity());
        int h = viewportBottom - viewportTop;
        SiegeTheme.panel(g, detailX, viewportTop, detailW, h, accent);
        int x = detailX + 11;
        int y = viewportTop + 10;
        int w = detailW - 22;
        g.drawString(font, entry.code() + " // " + fit(entry.title(), Math.max(30, w - 54)), x, y, SiegeTheme.INK, false);
        String priority = SiegeDiagnosticReport.priorityLabel(entry.severity(), spanish());
        g.drawString(font, priority, detailX + detailW - 11 - font.width(priority), y, accent, false);
        y += 15;
        SiegeTheme.divider(g, x, y, w, accent);
        y += 8;
        y = drawBlock(g, label("ESTADO", "STATE"), entry.detail(), x, y, w, viewportBottom - 12, accent);
        y = drawBlock(g, label("IMPACTO", "IMPACT"), entry.impact(), x, y + 4, w, viewportBottom - 12, SiegeTheme.GOLD);
        drawBlock(g, label("RECOMENDACIÓN", "RECOMMENDATION"), entry.recommendation(), x, y + 4, w,
                viewportBottom - 12, SiegeTheme.CYAN);
    }

    private int drawBlock(GuiGraphics g, String title, String body, int x, int y, int w, int bottom, int accent) {
        if (y + font.lineHeight > bottom) return y;
        g.drawString(font, title, x, y, accent, false);
        y += 12;
        for (FormattedCharSequence line : font.split(Component.literal(body), Math.max(32, w))) {
            if (y + font.lineHeight > bottom) break;
            g.drawString(font, line, x, y, SiegeTheme.MUTED, false);
            y += font.lineHeight + 2;
        }
        return y;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && x >= listX && x < listX + listW && y >= viewportTop && y < viewportBottom) {
            int rowH = rowHeight();
            int index = ((int)y - viewportTop + scrollOffset) / rowH;
            if (index >= 0 && index < report().size()) {
                if (selectedIndex != index) SiegeUiSounds.selection();
                selectedIndex = index;
                refreshButtons();
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }

    /**
     * Teclado: flechas para recorrer el informe, AvPag/RePag para mover la lista,
     * Enter para reparar el hallazgo elegido y Ctrl+C para copiar el informe.
     *
     * El informe se recorre con el mouse pero no habia forma de reparar sin
     * apuntar al boton; ahora el hallazgo elegido se atiende desde el teclado.
     */
    /** Teclas de la ficha, declaradas una sola vez (5.70). */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_C && Screen.hasControlDown()) {
            copyReport();
            return true;
        }
        if (SiegeListKeys.confirm(keyCode)) {
            repairSelected();
            return true;
        }
        SiegeListKeys.Action action = SiegeListKeys.action(keyCode);
        if (action == SiegeListKeys.Action.NONE) return super.keyPressed(keyCode, scanCode, modifiers);
        int total = report().size();
        if (total == 0) return true;
        if (action == SiegeListKeys.Action.PREVIOUS || action == SiegeListKeys.Action.NEXT) {
            int next = Math.max(0, Math.min(total - 1, selectedIndex + (action == SiegeListKeys.Action.NEXT ? 1 : -1)));
            if (next != selectedIndex) {
                selectedIndex = next;
                SiegeUiSounds.selection();
                revealSelected();
                refreshButtons();
            }
            return true;
        }
        if (action == SiegeListKeys.Action.FIRST || action == SiegeListKeys.Action.LAST) {
            selectedIndex = action == SiegeListKeys.Action.FIRST ? 0 : total - 1;
            revealSelected();
            refreshButtons();
            return true;
        }
        int visibleRows = Math.max(1, visibleRowCount());
        scrollOffset = SiegeListKeys.apply(scrollOffset, scrollMax, action, visibleRows) * rowHeight();
        scrollOffset = SiegeUiLayout.clampScroll(scrollOffset, scrollMax);
        return true;
    }

    private int rowHeight() { return compact ? 34 : 39; }

    private int visibleRowCount() { return Math.max(1, (viewportBottom - viewportTop) / rowHeight()); }

    /** Deja el hallazgo elegido dentro de la ventana visible. */
    private void revealSelected() {
        int row = SiegeListKeys.reveal(scrollOffset / Math.max(1, rowHeight()), selectedIndex, visibleRowCount());
        scrollOffset = SiegeUiLayout.clampScroll(row * rowHeight(), scrollMax);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        if (delta != 0.0D && x >= listX && x < listX + listW && y >= viewportTop && y < viewportBottom) {
            scrollOffset = SiegeUiLayout.clampScroll(scrollOffset - (int)Math.round(delta * (compact ? 30 : 36)), scrollMax);
            return true;
        }
        return super.mouseScrolled(x, y, delta);
    }

    private String recoveryLabel(SiegeDiagnosticReport.Recovery recovery) {
        return switch (recovery) {
            case RESTORE_MUSIC_VOLUME -> label("RESTAURAR MÚSICA", "RESTORE MUSIC");
            case RESTORE_UI_VOLUME -> label("RESTAURAR EFECTOS", "RESTORE EFFECTS");
            case DISABLE_INTERFERENCE -> label("PROTEGER DESTELLOS", "PROTECT FLASHES");
            case PERFORMANCE_SAFE -> label("OPTIMIZAR RENDIMIENTO", "OPTIMIZE PERFORMANCE");
            case ENABLE_AUTO_CONTRAST -> label("ACTIVAR CONTRASTE AUTO", "ENABLE AUTO CONTRAST");
            // Reparaciones de la música personal (5.66).
            case INSTALL_MUSIC_TOOLS -> label("INSTALAR HERRAMIENTAS", "INSTALL TOOLS");
            case RETRY_MUSIC_IMPORTS -> label("REINTENTAR DESCARGAS", "RETRY DOWNLOADS");
            case NONE -> label("SIN REPARACIÓN", "NO REPAIR");
        };
    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }

    @Override
    public void onClose() {
        SiegeUiSounds.back();
        minecraft.setScreen(parent);
    }

    @Override public boolean isPauseScreen() { return false; }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
