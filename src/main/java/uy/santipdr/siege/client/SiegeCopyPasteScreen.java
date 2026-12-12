package uy.santipdr.siege.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * CopyPasteMod — la ficha, integrada al menú de SIEGE.
 *
 * Es el parte de CEDA de GripeVerde con el lenguaje visual de SIEGE: cada
 * renglon es un mensaje guardado con su campo de texto y, a la derecha, la tecla
 * que lo dispara. No hay boton de "enviar": el mensaje sale con su tecla cuando
 * el jugador esta jugando. Esta ficha sirve para escribir y para atar teclas.
 *
 * - Clic en la tecla: la ficha escucha; la proxima tecla que aprietes queda
 *   asignada (Esc cancela, Supr la borra, clic derecho tambien la borra). Los
 *   botones laterales 4 y 5 tambien valen.
 * - Autoguardado: se escribe medio segundo despues de la ultima tecla y al
 *   cerrar, asi una sesion larga de escritura no golpea el disco por letra.
 * - La tecla de apertura esta reservada y no puede atarse a un mensaje: si no,
 *   querer enviar abriria la ficha.
 */
public final class SiegeCopyPasteScreen extends Screen {
    private static final int PANEL_MAX_W = 560;
    private static final int PANEL_MAX_H = 400;
    private static final int ROW_H = 18;
    private static final int ROW_GAP = 8;
    private static final int ROW_STEP = ROW_H + ROW_GAP;
    private static final int GUTTER = 26;
    private static final long AUTOSAVE_MS = 600L;
    private static final long SAVE_RETRY_MS = 3_000L;
    private static final long STATUS_MS = 1_800L;

    private final Screen parent;
    private final List<EditBox> fields = new ArrayList<>();
    private final List<Integer> rowSlots = new ArrayList<>();

    private int panelX, panelY, panelW, panelH;
    private int rowsTop, fieldX, fieldW, keyX, keyW;
    private int perPage = 1, page, pageCount = 1;
    private int awaitingSlot = SiegeCopyPasteLibrary.UNBOUND;
    private int hoveredRow = -1;
    private long lastEditMs;
    private long nextSaveAttemptMs;
    private String status = "";
    private long statusUntil;
    private String[] keyLabels;
    private int[] keyBindings;
    private int footerY;

    /** Quien abre la ficha: el atajo pasa por aca sin conocer la clase. */
    public static final SiegeCopyPasteHotkeys.ScreenOpener OPENER = parent -> {
        net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
        if (minecraft != null) minecraft.setScreen(new SiegeCopyPasteScreen(parent));
    };

    private final SiegeKeyCapture.Listener captureListener = this::captureKey;

    public SiegeCopyPasteScreen(Screen parent) {
        super(Component.literal("SIEGE // COPYPASTEMOD"));
        this.parent = parent;
    }

    // ------------------------------------------------------------------ init

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        SiegeCopyPaste.ensureLoaded();
        boolean compact = height < 320;
        panelW = Math.min(PANEL_MAX_W, Math.max(280, width - 22));
        panelH = Math.min(PANEL_MAX_H, Math.max(196, height - 22));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;

        int titleY = panelY + (compact ? 24 : 28);
        rowsTop = titleY + 24;
        footerY = panelY + panelH - (compact ? 46 : 50);
        int rowsBottom = footerY - 12;
        int fit = Math.max(1, (rowsBottom - rowsTop) / ROW_STEP);
        perPage = Math.min(SiegeCopyPasteLibrary.SLOT_COUNT, Math.min(12, fit));
        pageCount = (SiegeCopyPasteLibrary.SLOT_COUNT + perPage - 1) / perPage;
        if (page >= pageCount) page = 0;

        keyW = Math.max(58, Math.min(92, panelW / 5));
        fieldX = panelX + GUTTER + 6;
        fieldW = Math.max(72, panelW - GUTTER - 18 - keyW - 12);
        keyX = fieldX + fieldW + 8;

        fields.clear();
        rowSlots.clear();
        int first = page * perPage;
        int last = Math.min(SiegeCopyPasteLibrary.SLOT_COUNT, first + perPage);
        for (int slot = first; slot < last; slot++) {
            int row = slot - first;
            int y = rowsTop + row * ROW_STEP;
            EditBox field = new EditBox(font, fieldX, y, fieldW, ROW_H,
                    Component.literal("Mensaje " + (slot + 1)));
            field.setMaxLength(SiegeCopyPasteLibrary.MAX_MESSAGE);
            field.setValue(SiegeCopyPaste.library().message(slot));
            field.setHint(Component.literal(label("Escribí el mensaje…", "Type the message…")));
            final int index = slot;
            field.setResponder(text -> onTextChanged(index, text));
            fields.add(field);
            rowSlots.add(slot);
            addRenderableWidget(field);
        }
        if (!fields.isEmpty()) {
            int target = SiegeCopyPaste.library().firstEmpty() - first;
            setInitialFocus(fields.get(Math.max(0, Math.min(fields.size() - 1, target))));
        }

        int backW = Math.min(140, panelW / 3);
        addRenderableWidget(new SiegeButton(panelX + (panelW - backW) / 2, panelY + panelH - 26, backW, 19,
                Component.literal(label("VOLVER", "BACK")), b -> onClose(), SiegeTheme.RED)
                .withIcon("back").setCompactCenter(true));

        if (pageCount > 1) {
            addRenderableWidget(new SiegeButton(panelX + 12, panelY + panelH - 26, 26, 19,
                    Component.literal("◀"), b -> turnPage(-1), SiegeTheme.CYAN).setCompactCenter(true));
            addRenderableWidget(new SiegeButton(panelX + panelW - 38, panelY + panelH - 26, 26, 19,
                    Component.literal("▶"), b -> turnPage(1), SiegeTheme.CYAN).setCompactCenter(true));
        }

        SiegeButton openKeyButton = new SiegeButton(panelX + panelW - 150, panelY + 5, 138, 18,
                Component.literal(label("ABRIR: ", "OPEN: ") + SiegeCopyPasteLibrary.keyLabel(
                        SiegeCopyPaste.library().openKey(), spanish())),
                b -> captureOpenKey(), SiegeTheme.GOLD).withIcon("settings").setCompactCenter(true);
        openKeyButton.setTooltip(Tooltip.create(Component.literal(label(
                "Tecla que abre esta ficha. También se cambia en Opciones → Controles → SIEGE.",
                "Key that opens this sheet. It can also be changed in Options → Controls → SIEGE."))));
        addRenderableWidget(openKeyButton);
    }

    // --------------------------------------------------------------- acciones

    private void onTextChanged(int slot, String text) {
        if (!SiegeCopyPaste.library().setMessage(slot, text)) return;
        lastEditMs = System.currentTimeMillis();
        SiegeCopyPaste.markDirty();
    }

    private void saveIfNeeded(boolean force) {
        if (!SiegeCopyPaste.hasPendingSave()) return;
        long now = System.currentTimeMillis();
        if (!force && (now - lastEditMs < AUTOSAVE_MS || now < nextSaveAttemptMs)) return;
        boolean saved = SiegeCopyPaste.save();
        nextSaveAttemptMs = saved ? 0L : now + SAVE_RETRY_MS;
        setStatus(label(saved ? "Guardado" : "No se pudo guardar; quedan cambios pendientes",
                saved ? "Saved" : "Could not save; changes pending"));
    }

    private void setStatus(String message) {
        status = message;
        statusUntil = System.currentTimeMillis() + STATUS_MS;
    }

    private void turnPage(int delta) {
        if (pageCount <= 1) return;
        page = Math.floorMod(page + delta, pageCount);
        awaitingSlot = SiegeCopyPasteLibrary.UNBOUND;
        saveIfNeeded(true);
        rebuildWidgets();
    }

    /** Clic en el boton ABRIR: la proxima tecla se vuelve la tecla de apertura. */
    private void captureOpenKey() {
        awaitingSlot = -2;
        SiegeKeyCapture.begin(captureListener);
        setStatus(label("Apretá la tecla que abre la ficha · Esc cancela",
                "Press the key that opens the sheet · Esc cancels"));
        SiegeUiSounds.selection();
    }

    /**
     * La ficha recibe la tecla desde el listener de eventos para que funcione
     * igual con el foco dentro de un EditBox. Devuelve true cuando la consumio.
     */
    boolean captureKey(int keyCode, int modifiers) {
        if (awaitingSlot == SiegeCopyPasteLibrary.UNBOUND) return false;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            stopCapture();
            setStatus("");
            return true;
        }
        boolean deleting = keyCode == GLFW.GLFW_KEY_DELETE;
        if (SiegeCopyPasteLibrary.isModifierKey(keyCode) && !deleting) {
            // Shift, Ctrl o Alt solos no son atajo: se sigue escuchando.
            return true;
        }
        if (awaitingSlot == -2) {
            if (deleting) {
                stopCapture();
                return true;
            }
            SiegeCopyPaste.library().setOpenKey(keyCode);
            SiegeCopyPasteKeys.applyOpenKey(keyCode);
            SiegeCopyPaste.save();
            stopCapture();
            setStatus(label("Tecla de apertura guardada", "Open key saved"));
            SiegeUiSounds.confirm();
            rebuildWidgets();
            return true;
        }
        int previousOwner = SiegeCopyPaste.library().setKey(awaitingSlot, deleting
                ? SiegeCopyPasteLibrary.UNBOUND : keyCode);
        SiegeCopyPaste.save();
        stopCapture();
        setStatus(deleting
                ? label("Tecla borrada", "Key cleared")
                : previousOwner != SiegeCopyPasteLibrary.UNBOUND
                        ? label("Tecla movida desde otra ranura", "Key moved from another slot")
                        : label("Tecla guardada", "Key saved"));
        SiegeUiSounds.confirm();
        return true;
    }

    private void stopCapture() {
        awaitingSlot = SiegeCopyPasteLibrary.UNBOUND;
        SiegeKeyCapture.end(captureListener);
    }

    private void bindMouse(int slot, int button) {
        int binding = SiegeCopyPasteLibrary.encodeMouse(button);
        if (binding == SiegeCopyPasteLibrary.UNBOUND) return;
        if (binding == SiegeCopyPaste.library().openKey()) {
            setStatus(label("Esa tecla abre esta ficha", "That key opens this sheet"));
            return;
        }
        SiegeCopyPaste.library().setKey(slot, binding);
        SiegeCopyPaste.save();
        setStatus(label("Tecla guardada", "Key saved"));
        SiegeUiSounds.confirm();
    }

    // ---------------------------------------------------------------- dibujo

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying();
        SiegeBackgrounds.render(g, width, height, System.currentTimeMillis());
        g.fill(0, 0, width, height, SiegeConfig.highContrast ? 0xD008090B : 0xB008090B);
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, SiegeTheme.CYAN);

        String detail = SiegeCopyPaste.library().countWithText() + "/" + SiegeCopyPasteLibrary.SLOT_COUNT
                + " · " + label("ATAJOS DE CHAT", "CHAT HOTKEYS");
        SiegeScreenChrome.renderHeader(g, this, panelX + 10, panelY + 7, panelW - 20, detail);

        g.drawString(font, fit(label("COPYPASTEMOD · TUS TEXTOS EN UNA TECLA",
                        "COPYPASTEMOD · YOUR TEXT ON ONE KEY"), panelW - 160),
                panelX + 10, panelY + 26, SiegeTheme.CYAN, false);

        renderRows(g, mouseX, mouseY);
        renderFooter(g);

        super.render(g, mouseX, mouseY, partialTick);
        // Las teclas van encima de los campos, nunca debajo: un EditBox dibuja
        // su propio fondo y taparia el renglon de la tecla.
        renderKeyColumn(g, mouseY);
        SiegeUiSounds.updateHover(children());
    }

    private void renderRows(GuiGraphics g, int mouseX, int mouseY) {
        int first = page * perPage;
        hoveredRow = -1;
        for (int i = 0; i < rowSlots.size(); i++) {
            int slot = rowSlots.get(i);
            int y = rowsTop + i * ROW_STEP;
            boolean hot = mouseX >= fieldX && mouseX <= keyX + keyW
                    && mouseY >= y && mouseY < y + ROW_H;
            if (hot) hoveredRow = i;
            boolean listening = awaitingSlot == slot;
            int accent = listening ? SiegeTheme.FOCUS
                    : SiegeCopyPaste.library().isBound(slot) ? SiegeTheme.GREEN : SiegeTheme.MUTED;
            g.fill(panelX + 12, y - 2, panelX + 18, y + ROW_H - 2, accent);
            String number = String.format(java.util.Locale.ROOT, "%02d", slot + 1);
            g.drawString(font, number, panelX + 21, y + 5, hot ? SiegeTheme.INK : SiegeTheme.MUTED, false);
            if (SiegeCopyPaste.library().message(slot).isBlank()) {
                // Un renglon vacio se marca en el margen: no se confunde con uno escrito.
                g.drawString(font, "·", panelX + 13, y + 5, SiegeTheme.MUTED, false);
            }
        }
    }

    private void renderKeyColumn(GuiGraphics g, int mouseY) {
        if (keyLabels == null) {
            keyLabels = new String[SiegeCopyPasteLibrary.SLOT_COUNT];
            keyBindings = new int[SiegeCopyPasteLibrary.SLOT_COUNT];
            java.util.Arrays.fill(keyBindings, Integer.MIN_VALUE);
        }
        for (int i = 0; i < rowSlots.size(); i++) {
            int slot = rowSlots.get(i);
            int y = rowsTop + i * ROW_STEP;
            int binding = SiegeCopyPaste.library().key(slot);
            if (keyLabels[slot] == null || keyBindings[slot] != binding) {
                keyBindings[slot] = binding;
                keyLabels[slot] = SiegeCopyPasteLibrary.keyLabel(binding, spanish());
            }
            boolean listening = awaitingSlot == slot;
            int accent = listening ? SiegeTheme.FOCUS
                    : binding == SiegeCopyPasteLibrary.UNBOUND ? 0xFF3A3D42 : SiegeTheme.CYAN;
            g.fill(keyX, y, keyX + keyW, y + ROW_H, listening ? 0xFF2A2E22 : 0xFF14181C);
            SiegeTheme.frame(g, keyX, y, keyW, ROW_H, accent);
            String text = listening ? label("…", "…") : fit(keyLabels[slot], keyW - 8);
            g.drawString(font, text, keyX + (keyW - font.width(text)) / 2,
                    y + (ROW_H - font.lineHeight) / 2, accent == 0xFF3A3D42 ? SiegeTheme.MUTED : accent, false);
        }
    }

    private void renderFooter(GuiGraphics g) {
        SiegeTheme.divider(g, panelX + 12, footerY - 6, panelW - 24, SiegeTheme.CYAN);
        String hint;
        int color = SiegeTheme.MUTED;
        if (System.currentTimeMillis() < statusUntil && !status.isEmpty()) {
            hint = status;
            color = SiegeTheme.CYAN;
        } else if (awaitingSlot == -2) {
            hint = label("Apretá la tecla de apertura · Esc cancela", "Press the open key · Esc cancels");
            color = SiegeTheme.FOCUS;
        } else if (awaitingSlot != SiegeCopyPasteLibrary.UNBOUND) {
            hint = label("Apretá una tecla para esta ranura · clic 4/5 también · Supr borra · Esc cancela",
                    "Press a key for this slot · click 4/5 also binds · Del clears · Esc cancels");
            color = SiegeTheme.FOCUS;
        } else {
            hint = label("Clic en la tecla para cambiarla · clic derecho la borra · los mensajes salen en partida",
                    "Click a key to change it · right-click clears it · messages fire in game");
        }
        g.drawString(font, fit(hint, panelW - 24), panelX + 12, footerY, color, false);
        String pageLabel = pageCount > 1
                ? label("PÁGINA ", "PAGE ") + (page + 1) + "/" + pageCount + "  ·  "
                : "";
        String file = SiegeCopyPaste.importedFrom().isEmpty()
                ? label("Archivo propio", "Own file")
                : label("Importado de ", "Imported from ") + SiegeCopyPaste.importedFrom();
        g.drawString(font, fit(pageLabel + file, panelW - 24), panelX + 12, footerY + 11, SiegeTheme.MUTED, false);
    }

    // ----------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (int i = 0; i < rowSlots.size(); i++) {
            int slot = rowSlots.get(i);
            int y = rowsTop + i * ROW_STEP;
            if (mouseX < keyX || mouseX > keyX + keyW || mouseY < y || mouseY > y + ROW_H) continue;
            if (button == 1) {
                SiegeCopyPaste.library().setKey(slot, SiegeCopyPasteLibrary.UNBOUND);
                SiegeCopyPaste.save();
                setStatus(label("Tecla borrada", "Key cleared"));
                SiegeUiSounds.back();
            } else if (button == 0) {
                awaitingSlot = slot;
                SiegeKeyCapture.begin(captureListener);
                setStatus(label("Escuchando…", "Listening…"));
                SiegeUiSounds.selection();
            } else {
                bindMouse(slot, button);
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (pageCount > 1 && delta != 0.0D) {
            turnPage(delta < 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (captureKey(keyCode, modifiers)) return true;
        if ((keyCode == GLFW.GLFW_KEY_PAGE_UP || keyCode == GLFW.GLFW_KEY_PAGE_DOWN) && pageCount > 1) {
            turnPage(keyCode == GLFW.GLFW_KEY_PAGE_UP ? -1 : 1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_TAB && !fields.isEmpty()) {
            int current = fields.indexOf(getFocused());
            int step = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? -1 : 1;
            int next = current < 0 ? 0 : Math.floorMod(current + step, fields.size());
            setFocused(fields.get(next));
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void tick() {
        saveIfNeeded(false);
    }

    @Override
    public void removed() {
        SiegeKeyCapture.end(captureListener);
        saveIfNeeded(true);
        super.removed();
    }

    @Override
    public void onClose() {
        SiegeKeyCapture.end(captureListener);
        saveIfNeeded(true);
        SiegeUiSounds.back();
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private String fit(String value, int px) {
        if (value == null || px <= 0) return "";
        if (font.width(value) <= px) return value;
        return font.plainSubstrByWidth(value, Math.max(1, px - font.width("…"))) + "…";
    }

    private boolean spanish() { return SiegeUiText.spanish(); }

    private String label(String es, String en) { return spanish() ? es : en; }
}
