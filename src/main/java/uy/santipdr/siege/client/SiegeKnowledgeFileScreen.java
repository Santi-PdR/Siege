package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Full player-facing explanation for one current SIEGE topic. */
public final class SiegeKnowledgeFileScreen extends Screen implements SiegeScreenChrome.Trail {
    private final Screen parent;
    private final SiegeKnowledgeData.Entry entry;
    private int panelX, panelY, panelW, panelH;
    private int contentX, contentY, contentW, contentH;
    private int offset;
    private boolean compact;
    private static final int MARGIN_STEP = 13;
    private int marginW;
    /**
     * Parrafos del cuerpo y linea donde empiezan, para saltar con 1-9.
     *
     * Las fichas no usan encabezados: son parrafos corridos, asi que el indice
     * numera los parrafos y los nombra por su primera frase.
     */
    private List<SiegeKnowledgeData.Entry> references = List.of();
    /** Ilustración del artículo, cuando la ficha tiene una montada. */
    private SiegeArticleArt.Art art;
    /** Franja de identificacion de la ficha y numero de folio dentro del fondo. */
    private int bodyInset;
    private int folioNumber;
    private int folioTotal;
    private final List<String> sectionNames = new ArrayList<>();
    private final List<Integer> sectionLines = new ArrayList<>();
    /**
     * Artículo compuesto: sumario, cuerpo y procedencia en una sola columna.
     *
     * La hoja cortaba el resumen y el cuerpo como un bloque uniforme; ahora el
     * sumario abre con su marca al margen, los epígrafes internos —si la ficha los
     * trae— se componen como epígrafes y la fuente cierra el texto.
     */
    private record ArticleLine(FormattedCharSequence text, String plain, int style) { }
    private static final int STYLE_BODY = 0, STYLE_LEDE = 1, STYLE_HEADING = 2, STYLE_BLANK = 3,
            STYLE_SOURCE = 4;
    private final List<ArticleLine> articleLines = new ArrayList<>();
    /** Renglón del filete que cierra el sumario, o -1. */
    private int ledeEnd = -1;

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
        panelY = SiegeUiLayout.panelTop(compact);
        panelW = Math.max(1, width - margin * 2);
        panelH = Math.max(1, height - panelY - (compact ? 17 : 23));
        // Con ancho suficiente, el indice de parrafos ocupa el margen izquierdo
        // de la hoja; en ventanas angostas vuelve a ser una linea.
        int paragraphs = entry == null ? 0 : (int)java.util.Arrays.stream(entry.body(spanish()).split("\\n\\n", -1))
                .filter(part -> !part.isBlank()).count();
        marginW = panelW >= 520 && paragraphs >= 3 ? Math.min(190, panelW * 27 / 100) : 0;
        contentX = panelX + 10 + (marginW == 0 ? 0 : marginW + 10);
        contentY = panelY + (marginW == 0 && paragraphs >= 2 ? 36 : 24);
        contentW = panelX + panelW - 10 - contentX;
        // Referencias cruzadas del propio registro: sustituyen a la cadena fija de
        // «siguiente» cuando la ficha cita otros expedientes.
        references = SiegeKnowledgeRegistry.relatedTo(entry, compact ? 2 : 3);
        art = SiegeArticleArt.forEntry(entry == null ? "" : entry.id());
        int footer = !references.isEmpty() || hasNextStep() ? 27 : 0;
        contentH = Math.max(30, panelY + panelH - contentY - 10 - footer);

        // Folio y franja de identificacion: la hoja deja de ser una tarjeta y pasa a
        // ser la ficha 04 de 73 del fondo documental.
        java.util.List<SiegeKnowledgeData.Entry> catalog = SiegeKnowledgeRegistry.entries();
        folioNumber = entry == null ? 0 : catalog.indexOf(entry) + 1;
        folioTotal = catalog.size();
        bodyInset = contentH >= 90 && contentW >= 150 ? 13 : 0;

        // Retomar donde quedó: si el expediente ya se consultó, vuelve a ese renglón.
        SiegeReadingTrail.opened(entry == null ? "" : entry.id());
        if (entry != null) offset = SiegeReadingTrail.offsetFor(entry.id());

        indexParagraphs();
        // Con una ficha citada debajo, VOLVER no vuelve al indice sino al texto que
        // se estaba leyendo: el boton lo dice en lugar de prometer otra cosa.
        boolean chained = parent instanceof SiegeKnowledgeFileScreen;
        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, compact ? 62 : 86, 19,
                Component.literal(chained ? label("ANTERIOR", "PREVIOUS") : label("VOLVER", "BACK")),
                b -> onClose(), SiegeTheme.RED).withShortcut("Esc")
                .withIcon("back").setCompactCenter(true));
        back.setTooltip(Tooltip.create(Component.literal(chained
                ? label("Vuelve al expediente anterior: «" + ((SiegeKnowledgeFileScreen)parent).entry.title(true) + "».",
                        "Return to the previous file: \"" + ((SiegeKnowledgeFileScreen)parent).entry.title(false) + "\".")
                : label("Vuelve al índice anterior; la posición de lectura se conserva mientras la biblioteca siga abierta.",
                        "Return to the previous index; reading position is kept while the library stays open."))));

        if (!references.isEmpty()) {
            int footerY = panelY + panelH - 24;
            int gap = 4;
            int each = Math.max(48, (panelW - 20 - gap * (references.size() - 1)) / references.size());
            for (int i = 0; i < references.size(); i++) {
                SiegeKnowledgeData.Entry target = references.get(i);
                String name = target.title(spanish());
                SiegeButton chip = addRenderableWidget(new SiegeButton(
                        panelX + 10 + i * (each + gap), footerY, each, 19,
                        Component.literal("\u2197 " + SiegeTextFit.cut(name, each - 16)),
                        b -> openReference(target), SiegeTheme.CYAN).withIcon("overview").setCompactCenter(true));
                chip.setTooltip(Tooltip.create(Component.literal(name + "\n" + label(
                        "Abre el expediente citado; la partida no cambia.",
                        "Opens the cited file; the game is unchanged."))));
            }
        } else if (hasNextStep()) {
            int footerY = panelY + panelH - 24;
            SiegeButton nextStep = addRenderableWidget(new SiegeButton(panelX + 10, footerY, panelW - 20, 19,
                    Component.literal(nextStepLabel()), b -> openNextStep(), SiegeTheme.CYAN)
                    .withIcon(nextStepIcon()).setCompactCenter(true));
            nextStep.setTooltip(Tooltip.create(Component.literal(label(
                    "Abre el expediente relacionado. No altera la partida.",
                    "Open the related file. The game is not affected."))));
        }
    }

    /** Camino del membrete: si se abrio desde otra ficha, dice cual. */
    @Override
    public String trail(boolean spanish) {
        return parent instanceof SiegeKnowledgeFileScreen previous ? previous.entry.title(spanish) : "";
    }

    /**
     * Zona del archivo: el expediente vigente y el fondo histórico no se mezclan
     * en un archivo real, y la hoja lo dice en su franja.
     */
    private String zoneLabel() {
        if (entry == null) return "";
        return switch (entry.zone()) {
            case SERVER -> label("ARCHIVO VIGENTE", "CURRENT FILE");
            case HISTORY -> label("FONDO HISTÓRICO", "HISTORICAL FUND");
        };
    }

    /** Confianza en una palabra: el sello mide poco y no admite medias frases. */
    private String shortConfidence() {
        return switch (confidence()) {
            case STAFF_CONFIRMED -> label("CONFIRMADO", "CONFIRMED");
            case SYSTEM_OBSERVED -> label("OBSERVADO", "OBSERVED");
            case HISTORICAL -> label("HISTÓRICO", "HISTORICAL");
            case CONTRADICTION -> label("CONTRADICE", "CONTRADICTS");
            case UNCONFIRMED -> label("VERIFICAR", "UNVERIFIED");
        };
    }

    /** Confianza declarada por la ficha original, no por la copia sin fuentes. */
    private SiegeKnowledgeData.Confidence confidence() {
        return entry == null ? SiegeKnowledgeData.Confidence.UNCONFIRMED
                : SiegeKnowledgeRegistry.confidenceOf(entry.id());
    }

    /** Ancho del sello; sin sitio junto al resumen no se dibuja. */
    private int sealW() { return panelW >= 500 ? Math.min(104, panelW / 5) : 0; }

    private int confidenceAccent(SiegeKnowledgeData.Confidence confidence) {
        return switch (confidence) {
            case STAFF_CONFIRMED -> SiegeTheme.GREEN;
            case SYSTEM_OBSERVED -> SiegeTheme.CYAN;
            case HISTORICAL -> SiegeTheme.BLUE;
            case CONTRADICTION -> SiegeTheme.RED;
            case UNCONFIRMED -> SiegeTheme.ORANGE;
        };
    }

    /**
     * Pasa al expediente vecino del catálogo. Se abre con la misma carpeta de
     * origen, así que la cadena de VOLVER no crece al hojear.
     */
    private boolean flipEntry(int step) {
        java.util.List<SiegeKnowledgeData.Entry> catalog = SiegeKnowledgeRegistry.entries();
        int at = catalog.indexOf(entry);
        if (at < 0 || catalog.size() < 2 || minecraft == null) return false;
        SiegeKnowledgeData.Entry target = catalog.get(Math.floorMod(at + step, catalog.size()));
        if (target == null) return false;
        SiegeUiSounds.selection();
        minecraft.setScreen(new SiegeKnowledgeFileScreen(parent, target));
        return true;
    }

    /** Una ficha citada por esta, abierta encima para poder volver al texto. */
    private void openReference(SiegeKnowledgeData.Entry target) {
        if (minecraft == null || target == null) return;
        SiegeUiSounds.confirm();
        minecraft.setScreen(new SiegeKnowledgeFileScreen(this, target));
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
            case "bosses-basics" -> label("ABRIR INTEL · UNIDADES Y JEFES", "OPEN INTEL · UNITS AND BOSSES");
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
        // Como las hojas de una carpeta: ← y → pasan al expediente vecino del
        // fondo documental sin volver al índice. Arriba y abajo siguen siendo texto.
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT) {
            if (flipEntry(keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT ? 1 : -1)) return true;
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
     * Se toma de la composición real del artículo —mismo ancho de corte que el
     * dibujo— para que el salto caiga exactamente donde el jugador ve el párrafo.
     */
    private void indexParagraphs() {
        composeArticle();
    }

    /**
     * Compone el artículo: sumario como entrada, cuerpo por párrafos y la fuente
     * al pie. Los índices de sección salen de la misma composición, así que el
     * salto con 1-9 cae exactamente donde se ve el párrafo.
     */
    private void composeArticle() {
        articleLines.clear();
        sectionNames.clear();
        sectionLines.clear();
        ledeEnd = -1;
        if (entry == null) return;
        int width = Math.max(24, bodyWidth());
        String summary = entry.summary(spanish()).strip();
        if (!summary.isBlank()) {
            for (FormattedCharSequence line : font.split(Component.literal(summary), width))
                articleLines.add(new ArticleLine(line, "", STYLE_LEDE));
            ledeEnd = articleLines.size();
            articleLines.add(blankLine());
        }
        for (String paragraph : entry.body(spanish()).split("\\n\\n", -1)) {
            String clean = paragraph.strip();
            if (clean.isEmpty()) continue;
            if (!articleLines.isEmpty() && articleLines.get(articleLines.size() - 1).style() != STYLE_BLANK)
                articleLines.add(blankLine());
            if (SiegeSheet.heading(clean)) {
                articleLines.add(new ArticleLine(Component.literal(clean).getVisualOrderText(), clean, STYLE_HEADING));
                continue;
            }
            sectionNames.add(paragraphTitle(clean));
            sectionLines.add(articleLines.size() + 1);
            for (FormattedCharSequence line : font.split(Component.literal(clean), width))
                articleLines.add(new ArticleLine(line, "", STYLE_BODY));
        }
        String source = sourceLine();
        if (!source.isBlank()) {
            articleLines.add(blankLine());
            articleLines.add(new ArticleLine(Component.literal(source).getVisualOrderText(), source, STYLE_SOURCE));
        }
    }

    private ArticleLine blankLine() {
        return new ArticleLine(Component.empty().getVisualOrderText(), "", STYLE_BLANK);
    }

    /** Procedencia: la sección, la fecha y el grado que declara el registro. */
    private String sourceLine() {
        if (entry == null) return "";
        String provenance = SiegeKnowledgeRegistry.provenanceOf(entry.id(), spanish());
        return provenance.isBlank() ? "" : label("FUENTE · ", "SOURCE · ") + provenance;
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

    /**
     * Ancho de la ilustración del artículo.
     *
     * Con hoja ancha la copia ocupa el margen derecho y el texto se compone a su
     * lado; en ventanas estrechas desaparece y el artículo recupera el ancho entero.
     */
    private int artWidth() {
        if (art == null || contentW < 400 || contentH < 210) return 0;
        return Math.min(232, Math.max(128, contentW * 30 / 100));
    }

    private int artHeight() { return artWidth() * 9 / 16 + 11; }

    /** Ancho real del cuerpo: el que deja la ilustración cuando la hay. */
    private int bodyWidth() {
        int art = artWidth();
        return contentW - 16 - (art > 0 ? art + 12 : 0);
    }

    /** Copia montada al margen del artículo: escena oficial o captura del manual. */
    private void renderArt(GuiGraphics g) {
        int width = artWidth();
        if (width <= 0) return;
        int x = contentX + contentW - 8 - width;
        int y = bodyTop();
        if (art.scene() >= 0) SiegePlate.scene(g, x, y, width, artHeight(), art.scene(), art.caption(spanish()), SiegeTheme.CYAN);
        else SiegePlate.picture(g, x, y, width, artHeight(), art.texture(), art.sourceW(), art.sourceH(),
                art.caption(spanish()), art.source(spanish()), SiegeTheme.CYAN);
    }

    /** Linea a la que salta el parrafo {@code index}, dejando un renglon de contexto. */
    private int jumpToSection(int index) {
        int visible = visibleBodyLines();
        int target = sectionLines.get(index) - 1;
        return Math.max(0, Math.min(Math.max(0, lineCount() - visible), target));
    }

    /** Match the top and bottom padding used by the text renderer. */
    /** Primer renglon del cuerpo: la franja de identificacion, cuando cabe, lo baja. */
    private int bodyTop() { return contentY + 7 + bodyInset; }

    /** Paso de renglón del artículo; con lectura cómoda la hoja respira más. */
    private int lineStep() { return SiegeConfig.comfortableReading ? 14 : 11; }

    private int visibleBodyLines() {
        int bottom = contentY + contentH - (openRecord() ? 16 : 6);
        return Math.max(1, 1 + Math.floorDiv(bottom - bodyTop() - font.lineHeight, lineStep()));
    }

    /** Lineas del articulo compuesto, con el mismo corte que el dibujo. */
    private int lineCount() { return articleLines.size(); }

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
        SiegeScreenChrome.renderDesk(g, width, height, this);
        int accent = entry == null ? SiegeTheme.MUTED : domainAccent(entry.domain());
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, accent);

        String title = entry == null ? label("INFORMACIÓN NO DISPONIBLE", "INFORMATION UNAVAILABLE") : entry.title(spanish());
        String meta = entry == null ? "--" : entry.domain().label(spanish());
        SiegeScreenChrome.renderLetterhead(g, this, width, compact ? 78 : 104, width - 10, title, meta, accent);
        if (entry != null) {
            // La franja identifica el expediente —zona y dominio—; el sumario ya
            // abre el artículo dentro de la hoja, así que no se repite dos veces.
            String strip = SiegeTextFit.records(zoneLabel() + " · " + entry.domain().label(spanish()),
                    Math.max(40, panelW - 24 - sealW()));
            g.drawString(font, strip, panelX + 12, panelY + 8, SiegeTheme.MUTED, false);
            // Sello de la ficha: la confianza del registro, estampada donde el ojo
            // busca la clasificacion antes de empezar a leer.
            if (sealW() > 0) SiegeDocument.seal(g, panelX + panelW - 8 - sealW(), panelY + 6, sealW(),
                    entry.critical() ? label("CRÍTICO", "CRITICAL") : shortConfidence(),
                    entry.critical() ? SiegeTheme.RED : confidenceAccent(confidence()));
            if (marginW > 0) renderMargin(g, mouseX, mouseY, accent);
            else if (sectionNames.size() > 1)
                g.drawString(font, fit(indexLine(), panelW - 22), panelX + 12, panelY + 20, accent, false);
        }

        SiegeDocument.sheet(g, contentX - 3, contentY - 3, contentW + 6, contentH + 6,
                SiegeNavigationModel.Section.KNOWLEDGE, accent);
        if (bodyInset > 0) SiegeDocument.banner(g, contentX + 8, contentY + 7, contentW - 16,
                SiegeDocument.of(SiegeNavigationModel.Section.KNOWLEDGE).kind(),
                SiegeDocument.folio(SiegeNavigationModel.Section.KNOWLEDGE, folioNumber, folioTotal),
                entry == null ? "" : sealW() > 0 ? zoneLabel() : shortConfidence(), accent);
        renderArt(g);
        renderContent(g, accent);
        super.render(g, mouseX, mouseY, partialTick);

        SiegeUiSounds.updateHover(children());
        SiegeScreenChrome.renderOverlay(this, g);
    }

    /** Indice al margen: numero y primera frase de cada parrafo. */
    private void renderMargin(GuiGraphics g, int mouseX, int mouseY, int accent) {
        int x = panelX + 12;
        g.drawString(font, label("ÍNDICE", "INDEX"), x, contentY + 4, accent, false);
        g.fill(x, contentY + 15, x + marginW - 6, contentY + 16, SiegeTheme.RULE);
        int current = 0;
        for (int i = 0; i < sectionLines.size(); i++) if (sectionLines.get(i) - 1 <= offset) current = i;
        int hovered = marginEntry(mouseX, mouseY);
        for (int i = 0; i < marginRows(); i++) {
            int y = contentY + 21 + i * MARGIN_STEP;
            boolean here = i == current;
            if (i == hovered) g.fill(x - 2, y - 3, x + marginW - 6, y + 10, 0x30C9B48C);
            if (here) g.fill(x - 2, y - 3, x, y + 10, accent);
            g.drawString(font, i < 9 ? String.valueOf(i + 1) : "·", x + 4, y, here ? accent : 0xFF9A8B72, false);
            g.drawString(font, fit(sectionNames.get(i), marginW - 26), x + 16, y,
                    here || i == hovered ? SiegeTheme.INK : SiegeTheme.MUTED, false);
        }
    }

    private int marginRows() {
        return Math.min(sectionNames.size(), Math.max(0, (contentH - 22) / MARGIN_STEP));
    }

    private int marginEntry(double mouseX, double mouseY) {
        if (marginW == 0 || mouseX < panelX + 10 || mouseX >= panelX + 10 + marginW) return -1;
        int row = (int)Math.floor((mouseY - (contentY + 18)) / MARGIN_STEP);
        return row >= 0 && row < marginRows() ? row : -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int row = button == 0 ? marginEntry(mouseX, mouseY) : -1;
        if (row >= 0) {
            offset = jumpToSection(row);
            SiegeUiSounds.selection();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Indice en una linea: `1 Primera frase · 2 Segunda frase · …`. */
    private String indexLine() {
        if (sectionNames.size() < 2) return entry.summary(spanish());
        StringBuilder out = new StringBuilder(label("1–9 SALTAR: ", "1–9 JUMP: "));
        for (int i = 0; i < sectionNames.size(); i++) {
            if (i > 0) out.append(" · ");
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
        int top = bodyTop();
        int bottom = contentY + contentH - (openRecord() ? 16 : 6);
        int step = lineStep();
        int width = bodyWidth();
        int visible = visibleBodyLines();
        int max = Math.max(0, articleLines.size() - visible);
        offset = Math.max(0, Math.min(max, offset));
        SiegePaper.ruled(g, contentX + 8, top, Math.max(8, width - 10), bottom, step);
        g.enableScissor(contentX + 4, top - 1, contentX + 10 + width, bottom);
        int y = top;
        for (int i = offset; i < articleLines.size() && y + font.lineHeight <= bottom + 1; i++) {
            ArticleLine line = articleLines.get(i);
            switch (line.style()) {
                case STYLE_LEDE -> {
                    // Entrada del artículo: marca al margen y tinta suave, para que
                    // el resumen se lea como arranque y no como un renglón más.
                    g.fill(contentX + 2, y, contentX + 4, y + font.lineHeight + 1, SiegePaper.tint(accent));
                    g.drawString(font, line.text(), contentX + 8, y, SiegePaper.muted(), false);
                }
                case STYLE_HEADING -> SiegePaper.subhead(g, contentX + 8, y, width, line.plain(), accent);
                case STYLE_SOURCE -> SiegePaper.provenance(g, contentX + 8, y + 2, width - 8,
                        line.plain(), accent);
                case STYLE_BLANK -> {
                    // El filete que cierra el sumario cae en su renglón en blanco.
                    if (i == ledeEnd) g.fill(contentX + 8, y + 5, contentX + 8 + width, y + 6, SiegePaper.rule());
                }
                default -> g.drawString(font, line.text(), contentX + 8, y, SiegePaper.ink(), false);
            }
            y += step;
        }
        g.disableScissor();
        SiegeScreenChrome.renderScroll(g, contentX + 8 + width - 2, top, bottom - top, offset, visible,
                articleLines.size(), SiegePaper.tint(accent));
        SiegeReadingTrail.remember(entry.id(), offset);
        renderEndOfRecords(g);
    }

    /**
     * Cierre de expediente. Cuando el registro no tiene confirmación suficiente,
     * la ficha lo dice con la fórmula del archivo en vez de dejar el cuerpo cortado
     * como si faltara texto por cargar.
     */
    private void renderEndOfRecords(GuiGraphics g) {
        if (entry == null) return;
        // Mientras quede texto por leer, el cierre seria falso.
        if (!openRecord() || offset < Math.max(0, lineCount() - visibleBodyLines())) return;
        String line = label("No constan más registros sobre este asunto. · HOJEAR CON ← →",
                "No further records are currently available. · FLIP WITH ← →");
        g.fill(contentX + 8, contentY + contentH - 13, contentX + contentW - 8, contentY + contentH - 12, SiegePaper.rule());
        g.drawString(font, fit(line, contentW - 16), contentX + 8,
                contentY + contentH - font.lineHeight, SiegePaper.muted(), false);
    }

    private boolean openRecord() {
        return entry != null && SiegeKnowledgeRegistry.open(entry.id());
    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }

    @Override public void onClose() {
        if (entry != null) SiegeReadingTrail.remember(entry.id(), offset);
        SiegeUiSounds.back();
        if (minecraft != null) minecraft.setScreen(parent);
    }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
