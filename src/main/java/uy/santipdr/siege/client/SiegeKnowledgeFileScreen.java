package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Full player-facing explanation for one current SIEGE topic. */
public final class SiegeKnowledgeFileScreen extends Screen {
    private final Screen parent;
    private final SiegeKnowledgeData.Entry entry;
    private int panelX, panelY, panelW, panelH;
    private int contentX, contentY, contentW, contentH;
    private int offset;
    private boolean compact;
    /**
     * Parrafos del cuerpo y linea donde empiezan, para saltar con 1-9.
     *
     * Las fichas no usan encabezados: son parrafos corridos, asi que el indice
     * numera los parrafos y los nombra por su primera frase.
     */
    private final List<String> sectionNames = new ArrayList<>();
    private final List<Integer> sectionLines = new ArrayList<>();

    public SiegeKnowledgeFileScreen(Screen parent, SiegeKnowledgeData.Entry entry) {
        super(Component.literal("SIEGE // INFO"));
        this.parent = parent;
        this.entry = entry;
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        compact = width < 620 || height < 360;
        int margin = compact ? 7 : Math.max(12, width / 80);
        panelX = margin;
        panelY = compact ? 31 : 36;
        panelW = Math.max(1, width - margin * 2);
        panelH = Math.max(1, height - panelY - (compact ? 17 : 23));
        contentX = panelX + 10;
        contentY = panelY + 48;
        contentW = panelW - 20;
        int footer = hasNextStep() ? 27 : 0;
        contentH = Math.max(60, panelY + panelH - contentY - 10 - footer);

        indexParagraphs();
        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, compact ? 62 : 86, 19,
                Component.literal(label("VOLVER", "BACK")), b -> onClose(), SiegeTheme.RED).withShortcut("Esc")
                .withIcon("back").setCompactCenter(true));
        back.setTooltip(Tooltip.create(Component.literal(label(
                "Vuelve al índice anterior; la posición de lectura se conserva mientras la biblioteca siga abierta.",
                "Return to the previous index; reading position is kept while the library stays open."))));

        if (hasNextStep()) {
            int footerY = panelY + panelH - 24;
            SiegeButton nextStep = addRenderableWidget(new SiegeButton(contentX, footerY, contentW, 19,
                    Component.literal(nextStepLabel()), b -> openNextStep(), SiegeTheme.CYAN)
                    .withIcon(nextStepIcon()).setCompactCenter(true));
            nextStep.setTooltip(Tooltip.create(text("Continúa con el tema relacionado; no cambia la partida.",
                    "Continue to the related topic; this does not change the game.")));
        }
    }

    private boolean hasNextStep() {
        if (entry == null) return false;
        return switch (entry.id()) {
            case "server-overview", "race-system", "progression-v1-v4", "trials-basics", "bosses-basics",
                 "race-subhuman", "race-saiyan", "race-ghoul" -> true;
            default -> false;
        };
    }

    private String nextStepLabel() {
        if (entry == null) return "";
        return switch (entry.id()) {
            case "server-overview" -> label("SIGUIENTE · CÓMO EMPEZAR", "NEXT · HOW TO START");
            case "race-system" -> label("ABRIR ATLAS DE RAZAS", "OPEN RACE ATLAS");
            case "progression-v1-v4" -> label("ABRIR MAPA DE PROGRESIÓN", "OPEN PROGRESSION MAP");
            case "trials-basics" -> label("VER TRIALS EN EL ATLAS", "OPEN TRIALS IN ATLAS");
            case "bosses-basics" -> label("ABRIR INTEL · UNIDADES Y BOSSES", "OPEN INTEL · UNITS AND BOSSES");
            case "race-subhuman" -> label("VER VARIANTES SUBHUMAN", "OPEN SUBHUMAN VARIANTS");
            case "race-saiyan" -> label("VER TRANSFORMACIONES SAIYAN", "OPEN SAIYAN TRANSFORMATIONS");
            case "race-ghoul" -> label("VER EVOLUCIONES GHOUL", "OPEN GHOUL EVOLUTIONS");
            default -> "";
        };
    }

    private String nextStepIcon() {
        if (entry == null) return "overview";
        return switch (entry.id()) {
            case "bosses-basics", "race-system", "race-subhuman", "race-saiyan", "race-ghoul" -> "intel";
            default -> "overview";
        };
    }

    private void openNextStep() {
        if (entry == null || minecraft == null) return;
        SiegeUiSounds.confirm();
        switch (entry.id()) {
            case "server-overview" -> minecraft.setScreen(new SiegeKnowledgeFileScreen(this,
                    SiegeKnowledgeRegistry.get("newcomer-operational-rule")));
            case "race-system" -> minecraft.setScreen(new SiegeRaceAtlasScreen(this));
            case "progression-v1-v4" -> minecraft.setScreen(new SiegeProgressionMapScreen(this));
            case "trials-basics" -> minecraft.setScreen(new SiegeAtlasScreen(this, SiegeAtlasIndex.View.PROGRESSION));
            case "bosses-basics" -> minecraft.setScreen(new IntelScreenV3(this));
            case "race-subhuman" -> minecraft.setScreen(new SiegeRaceVariantsScreen(this, "subhuman"));
            case "race-saiyan" -> minecraft.setScreen(new SiegeRaceVariantsScreen(this, "saiyan"));
            case "race-ghoul" -> minecraft.setScreen(new SiegeRaceVariantsScreen(this, "ghoul"));
            default -> { }
        }
    }

    /**
     * Teclado de lectura: flechas para el texto, AvPg/RePg por pagina, Inicio y
     * Fin para los extremos.
     *
     * Una ficha larga solo se leia con la rueda, y el aviso del pie hablaba
     * unicamente de la rueda. Ahora el teclado hace lo mismo y el pie lo dice.
     */
        /** Teclas de la ficha, declaradas una sola vez (5.70). */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // 1-9 saltan al parrafo numerado: una ficha de diez pantallas no se
        // recorre a flechazos cuando lo que se busca es el final del texto.
        int digit = keyCode - org.lwjgl.glfw.GLFW.GLFW_KEY_1;
        if (digit >= 0 && digit < 9 && digit < sectionLines.size()) {
            offset = jumpToSection(digit);
            return true;
        }
        SiegeListKeys.Action action = SiegeListKeys.action(keyCode, modifiers);
        if (action == SiegeListKeys.Action.NONE) return super.keyPressed(keyCode, scanCode, modifiers);
        int visibleLines = visibleBodyLines();
        offset = SiegeListKeys.applyLines(offset, Math.max(0, lineCount() - visibleLines), action, visibleLines);
        return true;
    }

    /**
     * Indice de parrafos: nombre corto y linea donde empieza cada uno.
     *
     * Se mide con el mismo ancho de corte que el dibujo para que el salto caiga
     * exactamente donde el jugador ve el parrafo.
     */
    private void indexParagraphs() {
        sectionNames.clear();
        sectionLines.clear();
        if (entry == null) return;
        List<FormattedCharSequence> lines = new ArrayList<>();
        FormattedCharSequence blank = Component.empty().getVisualOrderText();
        String[] paragraphs = entry.body(spanish()).split("\\n\\n", -1);
        for (int i = 0; i < paragraphs.length; i++) {
            String paragraph = paragraphs[i];
            if (!paragraph.isBlank()) {
                sectionNames.add(paragraphTitle(paragraph));
                sectionLines.add(lines.size() + 1);
            }
            addParagraph(lines, paragraph, contentW - 16, blank);
            if (i + 1 < paragraphs.length) lines.add(blank);
        }
    }

    /** Nombre corto del parrafo: su primera frase, recortada para el indice. */
    private String paragraphTitle(String paragraph) {
        String flat = paragraph.replace('\n', ' ').strip();
        int end = flat.length();
        for (int i = 0; i < flat.length(); i++) {
            char c = flat.charAt(i);
            if (c == '.' || c == ':' || c == '?' || c == '!') { end = i; break; }
        }
        String head = flat.substring(0, end).strip();
        if (head.isEmpty()) head = flat;
        return fit(head, Math.max(40, panelW / 3));
    }

    /** Linea a la que salta el parrafo {@code index}, dejando un renglon de contexto. */
    private int jumpToSection(int index) {
        int visible = visibleBodyLines();
        int target = sectionLines.get(index) - 1;
        return Math.max(0, Math.min(Math.max(0, lineCount() - visible), target));
    }

    /** Match the top and bottom padding used by the text renderer. */
    private int visibleBodyLines() {
        int usable = contentH - 15;
        return Math.max(1, 1 + Math.floorDiv(usable - font.lineHeight, font.lineHeight + 2));
    }

    /** Lineas del cuerpo con el mismo corte que el dibujo. */
    private int lineCount() {
        if (entry == null) return 0;
        List<FormattedCharSequence> lines = new ArrayList<>();
        addParagraph(lines, entry.body(spanish()), contentW - 16, Component.empty().getVisualOrderText());
        return lines.size();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (Double.isFinite(delta) && delta != 0.0D
                && mouseX >= contentX && mouseX < contentX + contentW
                && mouseY >= contentY && mouseY < contentY + contentH) {
            int visibleLines = visibleBodyLines();
            int maxOffset = Math.max(0, lineCount() - visibleLines);
            int next = offset + (delta > 0.0D ? -2 : 2);
            offset = Math.max(0, Math.min(maxOffset, next));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying();
        SiegeBackgrounds.render(g, width, height, System.currentTimeMillis());
        g.fill(0, 0, width, height, SiegeConfig.highContrast ? 0xC7000000 : 0x99000000);
        int accent = entry == null ? SiegeTheme.MUTED : domainAccent(entry.domain());
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, accent);

        String title = entry == null ? label("INFORMACIÓN NO DISPONIBLE", "INFORMATION UNAVAILABLE") : entry.title(spanish());
        g.drawString(font, fit(title, panelW - 24), panelX + 12, panelY + 9, SiegeTheme.INK, false);
        String meta = entry == null ? "--" : entry.domain().label(spanish());
        g.drawString(font, fit(meta, panelW - 24), panelX + 12, panelY + 22, accent, false);
        if (entry != null) {
            g.drawString(font, fit(indexLine(), panelW - 24),
                    panelX + 12, panelY + 34, sectionNames.size() > 1 ? accent : SiegeTheme.MUTED, false);
        }

        SiegeTheme.panel(g, contentX - 3, contentY - 3, contentW + 6, contentH + 6, accent);
        renderContent(g, accent);
        super.render(g, mouseX, mouseY, partialTick);

        SiegeUiSounds.updateHover(children());
        SiegeScreenChrome.renderOverlay(this, g);
    }

    /** Indice en una linea: `1 Primera frase · 2 Segunda frase · …`. */
    private String indexLine() {
        if (sectionNames.size() < 2) return entry.summary(spanish());
        StringBuilder out = new StringBuilder(label("1–9 SALTAR: ", "1–9 JUMP: "));
        for (int i = 0; i < sectionNames.size(); i++) {
            if (out.length() > 0) out.append(" · ");
            out.append(i + 1).append(' ').append(sectionNames.get(i));
        }
        return fit(out.toString(), panelW - 24);
    }

    private int domainAccent(SiegeKnowledgeData.Domain domain) {
        return switch (domain) {
            case RACES -> SiegeTheme.GREEN;
            case PROGRESSION, TRIALS, MEDITATION -> SiegeTheme.GOLD;
            case EXECUTORS, BOSSES, DEATH_REVIVE -> SiegeTheme.RED;
            case ITEMS, RELICS, ASSEMBLING -> SiegeTheme.BLUE;
            default -> SiegeTheme.CYAN;
        };
    }

    private void renderContent(GuiGraphics g, int accent) {
        if (entry == null) return;
        List<FormattedCharSequence> lines = new ArrayList<>();
        FormattedCharSequence blank = Component.empty().getVisualOrderText();
        addParagraph(lines, entry.body(spanish()), contentW - 16, blank);

        int visibleLines = visibleBodyLines();
        int maxOffset = Math.max(0, lines.size() - visibleLines);
        offset = Math.max(0, Math.min(offset, maxOffset));
        int x = contentX + 8;
        int y = contentY + 7;
        int maxY = contentY + contentH - 8;
        g.enableScissor(contentX, contentY, contentX + contentW, contentY + contentH);
        for (int i = offset; i < lines.size() && y + font.lineHeight <= maxY; i++) {
            g.drawString(font, lines.get(i), x, y, SiegeTheme.INK, false);
            y += font.lineHeight + 2;
        }
        g.disableScissor();

        if (maxOffset > 0) {
            String scroll = label("FLECHAS O RUEDA PARA LEER MÁS", "ARROWS OR WHEEL TO READ MORE");
            g.drawString(font, scroll, contentX + contentW - font.width(scroll) - 7,
                    contentY + contentH - 11, accent, false);
        }
        renderEndOfRecords(g);
    }

    /**
     * Cierre de expediente. Cuando el registro no tiene confirmación suficiente,
     * la ficha lo dice con la fórmula del archivo en vez de dejar el cuerpo cortado
     * como si faltara texto por cargar.
     */
    private void renderEndOfRecords(GuiGraphics g) {
        if (entry == null) return;
        boolean open = entry.confidence() == SiegeKnowledgeData.Confidence.UNCONFIRMED
                || entry.confidence() == SiegeKnowledgeData.Confidence.CONTRADICTION;
        if (!open) return;
        String line = label("No further records are currently available.",
                "No further records are currently available.");
        // Una linea por encima del aviso de desplazamiento, para no pisarlo.
        g.drawString(font, fit(line, contentW - 16), contentX + 8,
                contentY + contentH - font.lineHeight - 13, SiegeTheme.MUTED, false);
    }

    private void addParagraph(List<FormattedCharSequence> lines, String text, int width,
                              FormattedCharSequence blank) {
        for (String paragraph : text.split("\\n", -1)) {
            if (paragraph.isEmpty()) lines.add(blank);
            else lines.addAll(font.split(Component.literal(paragraph), width));
        }
    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }

    @Override public void onClose() { if (minecraft != null) minecraft.setScreen(parent); }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
