package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Parte de revisión: un informe de inspección, no una biblioteca.
 *
 * La hoja es una sola y continua: cabecera con los tres recuentos del parte,
 * hallazgos numerados con su marca de prioridad al margen y, debajo del punto
 * elegido, su estado, su impacto y la recomendación. Antes el informe se partía
 * en un índice y una ficha aparte —la composición de la biblioteca— y el punto
 * elegido se leía como un expediente más en vez de como una observación del parte.
 */
public final class SiegeDiagnosticsScreen extends Screen {
    /** Hora de apertura del parte: los datos son de ese momento, no del cuadro actual. */
    private final String openedStamp = String.format(java.util.Locale.ROOT, "%02d:%02d",
            java.time.LocalTime.now().getHour(), java.time.LocalTime.now().getMinute());
    private final Screen parent;
    private int panelX, panelY, panelW, panelBottom;
    private int sheetBottom, viewportTop, viewportBottom, listX, listW;
    private int scrollOffset, scrollMax, selectedIndex = -1;
    private boolean compact;
    private SiegeButton repairButton;
    private SiegeButton copyReportButton;
    private long copyFeedbackUntil;
    /** Ficha del punto desplegado, ya cortada en renglones. */
    private List<Passage> opened = List.of();
    private SiegeDiagnosticReport.Entry openedEntry;
    private int openedWidth;
    /** Punto recién atendido: se anuncia unos segundos porque sale del parte. */
    private String repairedNote;
    private long repairedUntil;
    private String repairMessageCache, repairBadgeCache;
    private boolean repairActiveCache;

    public SiegeDiagnosticsScreen(Screen parent) {
        super(Component.literal("SIEGE // DIAGNOSTICS"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        compact = SiegeUiLayout.density(width, height) == SiegeUiLayout.Density.ULTRA_COMPACT
                || SiegeUiLayout.density(width, height) == SiegeUiLayout.Density.COMPACT;
        int margin = SiegeUiLayout.safeMargin(width, height);
        panelW = Math.min(920, Math.max(280, width - margin * 2));
        panelX = (width - panelW) / 2;
        panelY = SiegeUiLayout.panelTop(compact);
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
        listW = innerW;
        // El informe pierde la cabecera de tres mandos: los recuentos ocupan su
        // banda y la nota de teclas va al pie de la hoja.
        viewportTop = panelY + 40;
        viewportBottom = sheetBottom - 18;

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
        SiegeDiagnosticsScreen next = new SiegeDiagnosticsScreen(parent);
        // El punto sale del parte al quedar atendido: sin este aviso parece que
        // la pantalla se cerró sola o que el informe perdió un renglón.
        next.announceRepair(entry.title());
        minecraft.setScreen(next);
    }

    /** Deja anotado, en el parte recién abierto, cuál fue el punto atendido. */
    private void announceRepair(String title) {
        repairedNote = title;
        repairedUntil = System.currentTimeMillis() + 5000L;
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
            String message = canRepair ? recoveryLabel(entry.recovery()) : label("NADA QUE REPARAR", "NOTHING TO REPAIR");
            String badge = canRepair && repairButton.getWidth() >= 190 ? label("LISTO", "READY") : "";
            // Se llama en cada cuadro: solo se toca el botón cuando cambia algo.
            if (!message.equals(repairMessageCache) || repairActiveCache != canRepair) {
                repairButton.active = canRepair;
                repairButton.setSelected(canRepair);
                repairButton.setMessage(Component.literal(message));
                repairMessageCache = message;
                repairActiveCache = canRepair;
            }
            if (!badge.equals(repairBadgeCache)) {
                repairButton.withBadge(badge);
                repairBadgeCache = badge;
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeScreenChrome.renderDesk(g, width, height, this);

        int accent = SiegeRuntimeStatus.healthAccent();
        SiegePaper.sheet(g, listX, panelY, listW, sheetBottom - panelY, accent);
        renderHeader(g);
        renderEntries(g, mouseX, mouseY);
        renderReportFoot(g);

        super.render(g, mouseX, mouseY, partialTick);

        SiegeUiSounds.updateHover(children());
        refreshButtons();
    }

    /**
     * Pie del parte: lo que hace cada tecla y el estado del cliente.
     *
     * La nota de teclas no ocupa una fila de mandos —los mandos están abajo— y
     * el estado se lee aquí, en el mismo orden que en la portada y la tira.
     */
    private void renderReportFoot(GuiGraphics g) {
        int y = sheetBottom - 13;
        int left = listX + 12;
        int right = listX + listW - 12;
        g.fill(left, y - 4, right, y - 3, SiegePaper.rule());
        boolean repaired = repairedNote != null && System.currentTimeMillis() < repairedUntil;
        String hint = repaired
                ? label("PUNTO ATENDIDO · ", "POINT RESOLVED · ") + repairedNote
                : label("ENTER: ", "ENTER: ") + label("REPARAR EL PUNTO", "REPAIR THE POINT")
                + " · " + label("CTRL+C: COPIAR", "CTRL+C: COPY");
        List<SiegeStatusLine.Segment> segments = SiegeStatusLine.fit(
                SiegeStatusLine.segments(spanish(), SiegeCommandStrip.fields()),
                Math.max(0, (right - left) / 2), font::width);
        String status = SiegeStatusLine.join(segments);
        int statusWidth = status.isEmpty() ? 0 : font.width(status);
        int hintRoom = Math.max(40, right - left - (statusWidth > 0 ? statusWidth + 10 : 0));
        g.drawString(font, SiegeTextFit.cutPlain(hint, hintRoom), left, y,
                repaired ? SiegePaper.tint(SiegeTheme.GREEN) : SiegePaper.muted(), false);
        if (statusWidth > 0) {
            int sx = right - statusWidth;
            int separator = font.width("  ·  ");
            for (SiegeStatusLine.Segment segment : segments) {
                g.drawString(font, segment.text(), sx, y, SiegePaper.tint(segment.accent()), false);
                sx += font.width(segment.text()) + separator;
            }
        }
    }

    private void renderHeader(GuiGraphics g) {
        String detail = SiegeTextFit.cutPlain(SiegeDiagnosticReport.priorityLabel(highestSeverity(), spanish()),
                Math.max(40, width / 4));
        SiegeDiagnosticReport.Entry chosen = selectedEntry();
        if (chosen != null && chosen.recovery() != SiegeDiagnosticReport.Recovery.NONE)
            detail += " · " + SiegeTextFit.cutPlain(recoveryLabel(chosen.recovery()), Math.max(40, width / 4));
        SiegeScreenChrome.renderLetterhead(g, this, width, Math.min(88, Math.max(58, width / 7)) + 18, width - 10,
                label("PARTE DE REVISIÓN", "INSPECTION REPORT"), detail, SiegeRuntimeStatus.healthAccent());

        int x = listX + 12, w = listW - 24;
        int critical = SiegeDiagnosticReport.errors(spanish());
        int attention = SiegeDiagnosticReport.warnings(spanish()) + SiegeDiagnosticReport.notices(spanish());
        int fine = Math.max(0, report().size() - critical - attention);
        // Los tres recuentos del parte, con su marca al margen: se leen como la
        // escala de un informe, no como una frase suelta.
        int cell = Math.max(1, w / 3);
        ledgerCount(g, x, panelY + 7, cell - 8, label("CRÍTICOS", "CRITICAL"), critical, SiegeTheme.RED);
        ledgerCount(g, x + cell, panelY + 7, cell - 8, label("POR ATENDER", "NEEDS ATTENTION"),
                attention, SiegeTheme.ORANGE);
        ledgerCount(g, x + cell * 2, panelY + 7, w - cell * 2, label("EN ORDEN", "IN ORDER"), fine, SiegeTheme.GREEN);
        g.fill(x, panelY + 33, x + w, panelY + 34, SiegePaper.rule());
        g.drawString(font, fit(label("PUNTOS REVISADOS: ", "POINTS CHECKED: ") + report().size()
                + " · " + label("PARTE DE LAS ", "REPORT OF ") + openedStamp, w),
                x, panelY + 22, SiegePaper.muted(), false);
    }

    /** Recuento del parte: marca de color, rótulo en versalitas y cifra en tinta. */
    private void ledgerCount(GuiGraphics g, int x, int y, int width, String label, int count, int accent) {
        if (width < 24) return;
        int tone = SiegePaper.tint(count == 0 ? SiegeTheme.MUTED : accent);
        g.fill(x, y + 1, x + 2, y + 9, tone);
        String name = SiegeTextFit.cutPlain(label, Math.max(12, width - font.width(Integer.toString(count)) - 10));
        g.drawString(font, name, x + 6, y, count == 0 ? SiegePaper.muted() : tone, false);
        String value = Integer.toString(count);
        g.drawString(font, value, x + width - font.width(value), y, count == 0 ? SiegePaper.muted() : SiegePaper.ink(), false);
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

            // Margen del informe: número de la observación y su marca de prioridad.
            String number = String.format(java.util.Locale.ROOT, "%02d", i + 1);
            g.drawString(font, number, left + 2, y + 4, selected ? tone : SiegePaper.muted(), false);
            g.fill(left + 17, y + 4, left + 19, y + h - 5, tone);

            int x = left + 26, w = right - x - 4;
            String priority = SiegeDiagnosticReport.priorityLabel(entry.severity(), spanish());
            int priorityX = right - 4 - font.width(priority);
            g.drawString(font, priority, priorityX, y + 4, tone, false);
            String title = fit(entry.title(), Math.max(30, priorityX - x - 8));
            g.drawString(font, title, x, y + 4, SiegePaper.ink(), false);
            if (selected) {
                int line = y + 17;
                for (Passage passage : opened) {
                    // Los tres bloques del punto se componen como apartados del
                    // parte, no como renglones de un expediente.
                    if (passage.heading() != null) {
                        SiegePaper.subhead(g, x, line - 1, w, passage.heading(), passage.accent());
                    } else g.drawString(font, passage.text(), x, line, SiegePaper.ink(), false);
                    line += passage.height();
                }
            } else {
                // Lo encontrado acompaña al nombre solo cuando entra completo.
                String summary = SiegeTextFit.records(entry.detail(), w);
                if (!summary.endsWith("…")) g.drawString(font, summary, x, y + 14, SiegePaper.muted(), false);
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
        SiegeDiagnosticReport.Entry entry = selectedEntry();
        int w = Math.max(40, listW - 50);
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
        target.add(new Passage(heading, null, accent, 15));
        List<FormattedCharSequence> lines = font.split(Component.literal(body), w);
        for (int i = 0; i < lines.size(); i++)
            target.add(new Passage(null, lines.get(i), accent, i == lines.size() - 1 ? 14 : 10));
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
        if (index != selectedIndex) return 24;
        int h = 20;
        for (Passage passage : opened) h += passage.height();
        return h;
    }

    private int visibleRowCount() { return Math.max(1, (viewportBottom - viewportTop) / 24); }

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
