package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Parte de revision: cada punto con su estado, su impacto y lo que conviene hacer.
 *
 * Con ancho de sobra el indice y la ficha van en dos hojas. En el resto de las
 * ventanas hay una sola y el punto elegido se despliega en su sitio: antes ahi
 * no se podia leer ni el impacto ni la recomendacion.
 */
public final class SiegeDiagnosticsScreen extends Screen {
    private final Screen parent;
    private int panelX, panelY, panelW, panelBottom;
    private int sheetBottom, viewportTop, viewportBottom, listX, listW, detailX, detailW;
    private int scrollOffset, scrollMax, selectedIndex = -1;
    private boolean compact, split;
    private SiegeButton repairButton;
    private SiegeButton copyReportButton;
    private long copyFeedbackUntil;
    /** Ficha del punto desplegado, ya cortada en renglones. */
    private List<Passage> opened = List.of();
    private SiegeDiagnosticReport.Entry openedEntry;
    private int openedWidth;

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
        panelY = 34;
        panelBottom = height - (compact ? 7 : 14);

        int backW = Math.min(88, Math.max(58, width / 7));
        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, backW, 19, Component.literal(label("VOLVER", "BACK")),
                b -> onClose(), SiegeTheme.RED).withShortcut("Esc").withIcon("back").setCompactCenter(true));
        back.setTooltip(Tooltip.create(Component.literal(label(
                "Regresa a la hoja anterior; el informe no modifica nada por sí solo.",
                "Returns to the previous page; the report makes no changes by itself."))));

        int innerX = panelX;
        int innerW = panelW;
        int buttonH = compact ? 18 : 20;
        int gap = 5;
        // Con ancho suficiente los cuatro mandos comparten una fila.
        boolean oneRow = innerW >= 600;
        int bottomY = panelBottom - buttonH - (oneRow ? 0 : buttonH + gap);
        int half = oneRow ? (innerW - gap * 3) / 4 : (innerW - gap) / 2;
        repairButton = addRenderableWidget(new SiegeButton(innerX, bottomY, half, buttonH,
                Component.literal(label("REPARAR PUNTO ELEGIDO", "REPAIR SELECTED POINT")), b -> repairSelected(), SiegeTheme.GOLD)
                .withIcon("settings").setCompactCenter(true));
        repairButton.setTooltip(Tooltip.create(Component.literal(label(
                "Aplica solo la recuperación segura del hallazgo seleccionado; puede estar desactivada.",
                "Apply only the selected finding's safe recovery; this can be unavailable."))));
        copyReportButton = addRenderableWidget(new SiegeButton(innerX + half + gap, bottomY, oneRow ? half : innerW - half - gap, buttonH,
                Component.literal(label("COPIAR INFORME", "COPY REPORT")), b -> copyReport(), SiegeTheme.CYAN)
                .withIcon("copy").setCompactCenter(true));
        copyReportButton.setTooltip(Tooltip.create(Component.literal(label(
                "Copia prioridades, hallazgos, impacto y recomendaciones. Atajo: Ctrl+C.",
                "Copy priorities, findings, impact and recommendations. Shortcut: Ctrl+C."))));

        // 5.70: desde el diagnostico se puede seguir a la pantalla que arregla lo
        // que se acaba de leer, sin volver a Ajustes y buscar la puerta.
        int quickX = oneRow ? innerX + (half + gap) * 2 : innerX;
        int quickY = oneRow ? bottomY : bottomY + buttonH + gap;
        SiegeButton quickStatus = addRenderableWidget(new SiegeButton(quickX, quickY, half, buttonH,
                Component.literal(label("ESTADO DEL PUESTO", "POST STATUS")),
                b -> { SiegeUiSounds.confirm(); minecraft.setScreen(
                        new SiegeSystemScreen(this, SiegeSystemScreen.Area.ACTIONS)); },
                SiegeTheme.CYAN).withIcon("overview").setCompactCenter(true));
        quickStatus.setTooltip(Tooltip.create(Component.literal(label(
                "Salta a los controles de recuperación y estado operativo.",
                "Jump to recovery controls and operational status."))));
        SiegeButton quickSettings = addRenderableWidget(new SiegeButton(quickX + half + gap, quickY,
                innerX + innerW - quickX - half - gap, buttonH,
                Component.literal(label("CONFIGURACIÓN", "SETTINGS")),
                b -> { SiegeUiSounds.confirm(); minecraft.setScreen(new SiegeSettingsScreen(this)); },
                SiegeTheme.RED).withIcon("settings").setCompactCenter(true));
        quickSettings.setTooltip(Tooltip.create(Component.literal(label(
                "Abre las preferencias de interfaz, accesibilidad, música y fondos.",
                "Open interface, accessibility, music and background preferences."))));

        sheetBottom = bottomY - 7;
        listX = innerX;
        if (split) {
            listW = Math.max(260, (innerW - 8) * 46 / 100);
            detailX = listX + listW + 8;
            detailW = innerW - listW - 8;
        } else {
            listW = innerW;
            detailX = detailW = 0;
        }
        viewportTop = panelY + 24;
        viewportBottom = sheetBottom - 5;

        List<SiegeDiagnosticReport.Entry> entries = report();
        // El parte se abre por lo que reclama atencion, no por el primer renglon.
        if (selectedIndex < 0) for (int i = 0; i < entries.size(); i++)
            if (entries.get(i).severity() == highestSeverity()) { selectedIndex = i; break; }
        selectedIndex = Math.max(0, Math.min(selectedIndex, Math.max(0, entries.size() - 1)));
        revealSelected();
        refreshButtons();
    }

    /** Copies the current report as plain text so players can share support details. */
    private void copyReport() {
        List<SiegeDiagnosticReport.Entry> entries = report();
        StringBuilder text = new StringBuilder(label("SIEGE · PARTE DE REVISIÓN", "SIEGE · INSPECTION REPORT"));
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
            repairButton.withBadge(canRepair && repairButton.getWidth() >= 190 ? label("LISTO", "READY") : "");
            repairButton.setMessage(Component.literal(canRepair ? recoveryLabel(entry.recovery())
                    : label("NADA QUE REPARAR", "NOTHING TO REPAIR")));
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeScreenChrome.renderDesk(g, width, height);

        int accent = SiegeRuntimeStatus.healthAccent();
        SiegePaper.sheet(g, listX, panelY, listW, sheetBottom - panelY, accent);
        renderHeader(g);
        renderEntries(g, mouseX, mouseY);
        if (split) renderSelectedDetail(g);

        super.render(g, mouseX, mouseY, partialTick);

        SiegeUiSounds.updateHover(children());
        refreshButtons();
    }

    private void renderHeader(GuiGraphics g) {
        String detail = SiegeDiagnosticReport.priorityLabel(highestSeverity(), spanish());
        SiegeDiagnosticReport.Entry chosen = selectedEntry();
        if (chosen != null && chosen.recovery() != SiegeDiagnosticReport.Recovery.NONE)
            detail += " · " + recoveryLabel(chosen.recovery());
        SiegeScreenChrome.renderLetterhead(g, this, width, Math.min(88, Math.max(58, width / 7)) + 18, width - 10,
                label("PARTE DE REVISIÓN", "INSPECTION REPORT"), detail, SiegeRuntimeStatus.healthAccent());
        int critical = SiegeDiagnosticReport.errors(spanish());
        int attention = SiegeDiagnosticReport.warnings(spanish()) + SiegeDiagnosticReport.notices(spanish());
        String summary = critical + attention == 0 ? label("Todo en orden", "All in order")
                : (critical == 0 ? "" : critical + label(critical == 1 ? " crítico" : " críticos", " critical"))
                + (critical > 0 && attention > 0 ? " · " : "")
                + (attention == 0 ? "" : attention + label(" por atender", attention == 1 ? " needs attention" : " need attention"));
        int x = listX + 12, w = listW - 24;
        g.drawString(font, summary, x + w - font.width(summary), panelY + 9, SiegePaper.tint(SiegeRuntimeStatus.healthAccent()), false);
        g.drawString(font, fit(label("PUNTOS REVISADOS: ", "POINTS CHECKED: ") + report().size(), w - font.width(summary) - 8),
                x, panelY + 9, SiegePaper.muted(), false);
        g.fill(x, panelY + 20, x + w, panelY + 21, SiegePaper.rule());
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
        measure();
        scrollOffset = SiegeUiLayout.clampScroll(scrollOffset, scrollMax);
        int left = listX + 9, right = listX + listW - 9;
        g.enableScissor(left, viewportTop, listX + listW - 1, viewportBottom);
        for (int i = 0; i < entries.size(); i++) {
            SiegeDiagnosticReport.Entry entry = entries.get(i);
            int y = viewportTop + rowTop(i) - scrollOffset, h = rowHeight(i);
            if (y + h < viewportTop || y >= viewportBottom) continue;
            int tone = SiegePaper.tint(SiegeDiagnosticReport.accent(entry.severity()));
            boolean selected = i == selectedIndex;
            boolean hovered = mouseX >= left && mouseX < right && mouseY >= Math.max(y, viewportTop)
                    && mouseY < Math.min(y + h, viewportBottom);
            if (selected || hovered) g.fill(left, y, right, y + h - 1, SiegePaper.dark() ? 0x16FFFFFF : 0x12000000);
            g.fill(left, y + h - 1, right, y + h, SiegePaper.rule());
            if (selected) g.fill(left, y, left + 2, y + h - 1, tone);

            int x = left + 7, w = right - x - 5;
            String priority = SiegeDiagnosticReport.priorityLabel(entry.severity(), spanish());
            int priorityX = right - 5 - font.width(priority);
            g.drawString(font, priority, priorityX, y + 5, tone, false);
            String title = fit(entry.title(), priorityX - x - 6);
            g.drawString(font, title, x, y + 5, SiegePaper.ink(), false);
            if (split) {
                g.drawString(font, SiegeTextFit.records(entry.detail(), w), x, y + 16, SiegePaper.muted(), false);
            } else if (selected) {
                int line = y + 19;
                for (Passage passage : opened) {
                    if (passage.heading() != null) {
                        g.drawString(font, passage.heading(), x, line, SiegePaper.tint(passage.accent()), false);
                    } else g.drawString(font, passage.text(), x, line, SiegePaper.ink(), false);
                    line += passage.height();
                }
            } else {
                // Lo encontrado acompana al nombre solo cuando entra completo.
                int column = Math.max(x + font.width(title) + 10, x + w * 32 / 100);
                // Solo datos enteros: el resto se lee al abrir el punto.
                String summary = priorityX - column < 60 ? "" : SiegeTextFit.records(entry.detail(), priorityX - column - 8);
                if (!summary.endsWith("…"))
                    g.drawString(font, summary, column, y + 5, SiegePaper.muted(), false);
            }
        }
        g.disableScissor();

        if (scrollMax > 0) {
            int trackH = viewportBottom - viewportTop;
            int thumbH = SiegeUiLayout.scrollThumb(trackH, trackH + scrollMax);
            int thumbY = viewportTop + (trackH - thumbH) * scrollOffset / Math.max(1, scrollMax);
            int bar = listX + listW - 5;
            g.fill(bar + 1, viewportTop, bar + 2, viewportBottom, SiegePaper.rule());
            g.fill(bar, thumbY, bar + 3, thumbY + thumbH, SiegePaper.tint(SiegeRuntimeStatus.healthAccent()));
        }
    }

    private record Passage(String heading, FormattedCharSequence text, int accent, int height) { }

    /** Corta la ficha del punto elegido y calcula cuanto mide la lista con ella abierta. */
    private void measure() {
        SiegeDiagnosticReport.Entry entry = split ? null : selectedEntry();
        int w = Math.max(40, listW - 30);
        if (entry == null) opened = List.of();
        else if (entry != openedEntry || w != openedWidth) {
            List<Passage> next = new ArrayList<>();
            passage(next, label("ESTADO", "STATE"), entry.detail(), SiegeDiagnosticReport.accent(entry.severity()), w);
            passage(next, label("IMPACTO", "IMPACT"), entry.impact(), SiegeTheme.GOLD, w);
            passage(next, label("RECOMENDACIÓN", "RECOMMENDATION"), entry.recommendation(), SiegeTheme.CYAN, w);
            opened = next;
        }
        openedEntry = entry;
        openedWidth = w;
        int total = report().size();
        scrollMax = total == 0 ? 0 : Math.max(0, rowTop(total - 1) + rowHeight(total - 1) - (viewportBottom - viewportTop));
    }

    private void passage(List<Passage> target, String heading, String body, int accent, int w) {
        target.add(new Passage(heading, null, accent, 10));
        List<FormattedCharSequence> lines = font.split(Component.literal(body), w);
        for (int i = 0; i < lines.size(); i++)
            target.add(new Passage(null, lines.get(i), accent, i == lines.size() - 1 ? 14 : 10));
    }

    private void renderSelectedDetail(GuiGraphics g) {
        SiegeDiagnosticReport.Entry entry = selectedEntry();
        if (entry == null || detailW < 120) return;
        int accent = SiegeDiagnosticReport.accent(entry.severity());
        SiegePaper.sheet(g, detailX, panelY, detailW, sheetBottom - panelY, accent);
        int x = detailX + 13;
        int y = panelY + 9;
        int w = detailW - 25;
        g.drawString(font, fit(entry.title(), Math.max(30, w - 12 - font.width(SiegeDiagnosticReport.priorityLabel(entry.severity(), spanish())))), x, y, SiegePaper.ink(), false);
        String priority = SiegeDiagnosticReport.priorityLabel(entry.severity(), spanish());
        g.drawString(font, priority, x + w - font.width(priority), y, SiegePaper.tint(accent), false);
        y += 11;
        g.fill(x, y, x + w, y + 1, SiegePaper.rule());
        y += 9;
        y = drawBlock(g, label("ESTADO", "STATE"), entry.detail(), x, y, w, sheetBottom - 8, accent);
        y = drawBlock(g, label("IMPACTO", "IMPACT"), entry.impact(), x, y + 4, w, sheetBottom - 8, SiegeTheme.GOLD);
        y = drawBlock(g, label("RECOMENDACIÓN", "RECOMMENDATION"), entry.recommendation(), x, y + 4, w,
                sheetBottom - 8, SiegeTheme.CYAN);
        SiegePaper.ruled(g, x, y + 2, w, sheetBottom - 8, font.lineHeight + 3);
    }

    private int drawBlock(GuiGraphics g, String title, String body, int x, int y, int w, int bottom, int accent) {
        if (y + font.lineHeight > bottom) return y;
        g.drawString(font, title, x, y, SiegePaper.tint(accent), false);
        y += 12;
        for (FormattedCharSequence line : font.split(Component.literal(body), Math.max(32, w))) {
            if (y + font.lineHeight > bottom) break;
            g.drawString(font, line, x, y, SiegePaper.ink(), false);
            y += font.lineHeight + 2;
        }
        return y;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && x >= listX && x < listX + listW && y >= viewportTop && y < viewportBottom) {
            measure();
            int index = -1;
            for (int i = 0; i < report().size(); i++) {
                int top = rowTop(i) - scrollOffset + viewportTop;
                if (y >= top && y < top + rowHeight(i)) index = i;
            }
            if (index >= 0) {
                if (selectedIndex != index) SiegeUiSounds.selection();
                selectedIndex = index;
                setFocused(null);
                revealSelected();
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
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_C && Screen.hasControlDown()) {
            copyReport();
            return true;
        }
        if (SiegeListKeys.confirm(keyCode)) {
            // Focused controls (especially Back) must keep their own action;
            // Enter on a focused button must never repair an unrelated entry.
            if (getFocused() != null) return super.keyPressed(keyCode, scanCode, modifiers);
            int top = rowTop(selectedIndex);
            int bottom = top + rowHeight(selectedIndex);
            if (bottom <= scrollOffset || top >= scrollOffset + viewportBottom - viewportTop) {
                revealSelected();
                return true;
            }
            repairSelected();
            return true;
        }
        SiegeListKeys.Action action = SiegeListKeys.action(keyCode, modifiers);
        if (action == SiegeListKeys.Action.NONE) return super.keyPressed(keyCode, scanCode, modifiers);
        int total = report().size();
        if (total == 0) return true;
        if (action == SiegeListKeys.Action.PREVIOUS || action == SiegeListKeys.Action.NEXT) {
            // Una ficha abierta puede ser mas alta que la hoja: primero se termina de leer.
            int unread = action == SiegeListKeys.Action.NEXT
                    ? rowTop(selectedIndex) + rowHeight(selectedIndex) - scrollOffset - (viewportBottom - viewportTop)
                    : scrollOffset - rowTop(selectedIndex);
            if (unread > 0 && rowHeight(selectedIndex) > viewportBottom - viewportTop) {
                scrollOffset = SiegeUiLayout.clampScroll(scrollOffset
                        + Math.min(24, unread) * (action == SiegeListKeys.Action.NEXT ? 1 : -1), scrollMax);
                return true;
            }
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
        selectedIndex = SiegeListKeys.apply(selectedIndex, total - 1, action, visibleRows);
        revealSelected();
        refreshButtons();
        return true;
    }

    private int rowTop(int index) {
        int top = 0;
        for (int i = 0; i < index; i++) top += rowHeight(i);
        return top;
    }

    private int rowHeight(int index) {
        if (split) return 29;
        if (index != selectedIndex) return 18;
        int h = 19;
        for (Passage passage : opened) h += passage.height();
        return h;
    }

    private int visibleRowCount() { return Math.max(1, (viewportBottom - viewportTop) / (split ? 29 : 18)); }

    /** Deja el punto elegido, con su ficha abierta, dentro de la hoja. */
    private void revealSelected() {
        measure();
        int top = rowTop(selectedIndex), bottom = top + rowHeight(selectedIndex);
        int room = viewportBottom - viewportTop;
        if (bottom > scrollOffset + room) scrollOffset = bottom - room;
        if (top < scrollOffset) scrollOffset = top;
        scrollOffset = SiegeUiLayout.clampScroll(scrollOffset, scrollMax);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        if (delta != 0.0D && x >= listX && x < listX + listW && y >= viewportTop && y < viewportBottom) {
            scrollOffset = SiegeUiLayout.clampScroll(scrollOffset - (int)Math.round(delta * 30), scrollMax);
            return true;
        }
        return super.mouseScrolled(x, y, delta);
    }

    private String recoveryLabel(SiegeDiagnosticReport.Recovery recovery) {
        return switch (recovery) {
            case RESTORE_MUSIC_VOLUME -> label("RESTAURAR MÚSICA", "RESTORE MUSIC");
            case RESTORE_UI_VOLUME -> label("RESTAURAR EFECTOS", "RESTORE EFFECTS");
            case DISABLE_INTERFERENCE -> label("PROTEGER DESTELLOS", "PROTECT FLASHES");
            case PERFORMANCE_SAFE -> label("REDUCIR MOVIMIENTO", "REDUCE MOTION");
            case ENABLE_AUTO_CONTRAST -> label("ACTIVAR CONTRASTE AUTOMÁTICO", "ENABLE AUTOMATIC CONTRAST");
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
