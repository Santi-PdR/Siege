package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Current newcomer path: front context first, then the systems a player needs. */
public final class SiegeBriefingScreen extends Screen {
    /** El recorrido de entrada, expuesto para la biblioteca. */
    public static List<String> steps() { return STEPS; }

    private static final List<String> STEPS = List.of(
            "server-overview",
            "el-nucleo",
            "stronghold-55",
            "factions-current-front",
            "warfare-pillars",
            "newcomer-operational-rule",
            "race-system",
            "abilities-experience",
            "progression-v1-v4",
            "trials-basics",
            "executors-basics",
            "threat-classes",
            "bosses-basics",
            "death-revive-current"
    );

    private final Screen parent;
    private final List<SiegeButton> cards = new ArrayList<>();
    private int panelX, panelY, panelW, panelH;
    private int startY, cardW, cardH, gap, columns;
    private int offset, focusedIndex;
    private boolean compact;

    public SiegeBriefingScreen(Screen parent) {
        super(Component.literal("SIEGE // BRIEFING"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        cards.clear();
        compact = width < 620 || height < 360;
        int margin = compact ? 7 : Math.max(12, width / 80);
        panelX = margin;
        panelY = compact ? 31 : 36;
        panelW = Math.max(1, width - margin * 2);
        panelH = Math.max(1, height - panelY - (compact ? 17 : 23));

        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, compact ? 62 : 86, 19,
                Component.literal(label("VOLVER", "BACK")), b -> onClose(), SiegeTheme.RED).withShortcut("Esc")
                .withIcon("back").setCompactCenter(true));
        back.setTooltip(Tooltip.create(Component.literal(label(
                "Vuelve al menú anterior; el recorrido conserva el paso visible.",
                "Return to the previous menu; the briefing keeps its visible step."))));

        int atlasW = compact ? 84 : 118;
        SiegeButton atlas = addRenderableWidget(new SiegeButton(panelX + panelW - atlasW - 10, panelY + 8, atlasW, 18,
                Component.literal(compact ? "ATLAS" : label("ABRIR ATLAS", "OPEN ATLAS")), b -> {
            SiegeUiSounds.confirm();
            minecraft.setScreen(new SiegeAtlasScreen(this, SiegeAtlasIndex.View.RACES));
        }, SiegeTheme.CYAN).withIcon("overview").setCompactCenter(true));
        atlas.setTooltip(Tooltip.create(Component.literal(label(
                "Abre la enciclopedia completa; el recorrido inicial sigue disponible al volver.",
                "Open the full encyclopedia; the newcomer path remains available when you return."))));

        startY = panelY + (compact ? 58 : 66);
        gap = compact ? 4 : 6;
        cardH = compact ? 22 : 28;
        columns = compact && panelW < 410 ? 1 : 2;
        cardW = Math.max(1, (panelW - 20 - gap * (columns - 1)) / columns);
        int available = panelY + panelH - startY - 10;
        int visibleRows = Math.max(1, available / (cardH + gap));
        int visibleCards = visibleRows * columns;

        for (int i = 0; i < visibleCards; i++) {
            int slot = i;
            int row = i / columns;
            int col = i % columns;
            int x = panelX + 10 + col * (cardW + gap);
            int y = startY + row * (cardH + gap);
            SiegeButton button = new SiegeButton(x, y, cardW, cardH, Component.empty(),
                    b -> openSlot(slot), i < 2 ? SiegeTheme.ORANGE : SiegeTheme.GOLD)
                    .withIcon(i < 2 ? "shield" : "overview");
            button.visible = false;
            button.active = false;
            cards.add(addRenderableWidget(button));
        }
        List<SiegeKnowledgeData.Entry> entries = availableSteps();
        focusedIndex = Math.max(0, Math.min(focusedIndex, entries.size() - 1));
        revealFocused(entries);
        refresh();
    }

    private List<SiegeKnowledgeData.Entry> availableSteps() {
        List<SiegeKnowledgeData.Entry> out = new ArrayList<>();
        for (String id : STEPS) {
            SiegeKnowledgeData.Entry entry = SiegeKnowledgeRegistry.get(id);
            if (entry != null) out.add(entry);
        }
        return out;
    }

    private int maxOffset(List<SiegeKnowledgeData.Entry> entries) {
        int rows = (entries.size() + columns - 1) / columns;
        int visibleRows = Math.max(1, (cards.size() + columns - 1) / columns);
        return Math.max(0, rows - visibleRows) * columns;
    }

    private void revealFocused(List<SiegeKnowledgeData.Entry> entries) {
        int visibleRows = Math.max(1, (cards.size() + columns - 1) / columns);
        int max = maxOffset(entries);
        if (focusedIndex < offset) offset = (focusedIndex / columns) * columns;
        else if (focusedIndex >= offset + cards.size())
            offset = Math.max(0, (focusedIndex / columns - visibleRows + 1) * columns);
        offset = Math.max(0, Math.min(max, (offset / columns) * columns));
    }

    private void refresh() {
        List<SiegeKnowledgeData.Entry> entries = availableSteps();
        int max = maxOffset(entries);
        offset = Math.max(0, Math.min(max, (offset / columns) * columns));
        for (int i = 0; i < cards.size(); i++) {
            SiegeButton button = cards.get(i);
            int index = offset + i;
            boolean present = index < entries.size();
            button.visible = present;
            button.active = present;
            if (!present) continue;
            SiegeKnowledgeData.Entry entry = entries.get(index);
            String number = String.format("%02d", index + 1);
            button.setMessage(Component.literal(number + " · " + entry.title(spanish())));
            button.setSelected(index == focusedIndex);
            button.setTooltip(Tooltip.create(Component.literal(entry.title(spanish()) + "\n\n"
                    + entry.summary(spanish()))));
        }
    }

    private void openSlot(int slot) {
        List<SiegeKnowledgeData.Entry> entries = availableSteps();
        int index = offset + slot;
        if (index < 0 || index >= entries.size()) return;
        focusedIndex = index;
        SiegeUiSounds.confirm();
        minecraft.setScreen(new SiegeKnowledgeFileScreen(this, entries.get(index)));
    }

    /**
     * Teclado del Briefing: flechas para recorrer los pasos, AvPg/RePg por
     * pantalla, Inicio/Fin a los extremos.
     *
     * La rueda movia la lista pero no decia nada sobre cuantas tarjetas entran a
     * la vez, asi que con el teclado el paso es el mismo que usa la rueda en esta
     * pantalla (una columna compacta, dos en el resto).
     */
    /** Teclas de la ficha, declaradas una sola vez (5.70). */

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {

        SiegeListKeys.Action action = SiegeListKeys.action(keyCode, modifiers);
        if (action == SiegeListKeys.Action.NONE) return super.keyPressed(keyCode, scanCode, modifiers);
        List<SiegeKnowledgeData.Entry> entries = availableSteps();
        if (entries.isEmpty()) return true;
        focusedIndex = SiegeListKeys.apply(focusedIndex, entries.size() - 1, action, Math.max(1, cards.size()));
        revealFocused(entries);
        refresh();
        int focusedSlot = focusedIndex - offset;
        if (focusedSlot >= 0 && focusedSlot < cards.size()) setFocused(cards.get(focusedSlot));
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && mouseY >= startY) {
            int stride = cardH + gap;
            int row = (int)((mouseY - startY) / stride);
            int within = (int)((mouseY - startY) % stride);
            int col = (int)((mouseX - (panelX + 10)) / (cardW + gap));
            if (within < cardH && col >= 0 && col < columns) {
                int slot = row * columns + col;
                int index = offset + slot;
                int cardX = panelX + 10 + col * (cardW + gap);
                if (slot < cards.size() && index < availableSteps().size()
                        && mouseX >= cardX && mouseX < cardX + cardW) {
                    focusedIndex = index;
                    refresh();
                    int cardSlot = slot;
                    if (cardSlot >= 0 && cardSlot < cards.size()) setFocused(cards.get(cardSlot));
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        int rows = (cards.size() + columns - 1) / columns;
        int listBottom = Math.min(panelY + panelH - 10, startY + rows * (cardH + gap) - gap);
        List<SiegeKnowledgeData.Entry> entries = availableSteps();
        int max = maxOffset(entries);
        if (Double.isFinite(delta) && delta != 0.0D && max > 0
                && mouseX >= panelX + 10 && mouseX < panelX + panelW - 10
                && mouseY >= startY && mouseY < listBottom) {
            int nextOffset = Math.max(0, Math.min(max, offset - (int)Math.signum(delta) * columns));
            if (nextOffset != offset) {
                // Cards are recycled; retain unrelated button focus and never
                // let an old focused card activate a different step.
                if (cards.contains(getFocused())) setFocused(null);
                offset = nextOffset;
                focusedIndex = Math.max(offset, Math.min(Math.min(entries.size() - 1,
                        offset + cards.size() - 1), focusedIndex));
                refresh();
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying();
        SiegeBackgrounds.render(g, width, height, System.currentTimeMillis());
        g.fill(0, 0, width, height, SiegeConfig.highContrast ? 0xC5000000 : 0x97000000);
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, SiegeTheme.ORANGE);

        int x = panelX + 12;
        int headerW = Math.max(30, panelW - (compact ? 112 : 160));
        g.drawString(font, fit("BRIEFING // " + SiegeRuntimeStatus.version(), headerW),
                x, panelY + 9, SiegeTheme.INK, false);
        g.drawString(font, fit(label(
                "Primero el frente, El Núcleo y Stronghold 5-5; la progresión viene después.",
                "The front, the Nucleus and Stronghold 5-5 come first; progression follows."), panelW - 24),
                x, panelY + 23, SiegeTheme.MUTED, false);
        g.drawString(font, fit(label(
                "La Enciclopedia explica sistemas; Intel es la referencia para identificar una amenaza concreta.",
                "The Encyclopedia explains systems; Intel is the reference for identifying a specific threat."), panelW - 24),
                x, panelY + 35, SiegeTheme.CYAN, false);
        SiegeTheme.divider(g, panelX + 10, startY - 8, panelW - 20, SiegeTheme.ORANGE);

        super.render(g, mouseX, mouseY, partialTick);
        SiegeUiSounds.updateHover(children());
        SiegeScreenChrome.renderOverlay(this, g);

    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }

    @Override public void onClose() { SiegeUiSounds.back(); minecraft.setScreen(parent); }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
