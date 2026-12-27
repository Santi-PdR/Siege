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
 * Es una hoja mas del archivo: mismo membrete, mismo papel y las veinte ranuras
 * numeradas en renglones. Cada renglon es un mensaje guardado y, a la derecha,
 * la tecla que lo manda al chat. No hay boton de enviar: el mensaje sale con su
 * tecla mientras el jugador juega. Esta ficha sirve para escribir y para atar
 * teclas.
 *
 * Reglas de la ficha:
 * - Clic en la tecla: se escucha la proxima; Esc cancela, Supr la borra y el
 *   clic derecho tambien. Los botones laterales 4 y 5 valen como tecla.
 * - Autoguardado medio segundo despues de la ultima tecla y al cerrar.
 * - Los avisos se limitan al estado de guardado y a la captura de una tecla.
 */
public final class SiegeCopyPasteScreen extends Screen {
    private static final int PANEL_MAX_W = 720;
    // 5.68: filas de 21 px con 7 de aire. Con 20/6 los campos se tocaban a
    // escala 2 y el texto de cada fila quedaba pegado al marco.
    private static final int ROW_H = 21;
    private static final int ROW_GAP = 7;
    private static final int ROW_STEP = ROW_H + ROW_GAP;
    /** Con la ventana alta los renglones respiran, pero siguen siendo una lista. */
    private static final int ROW_STEP_MAX = 36;
    private static final int GUTTER = 30;
    private static final long AUTOSAVE_MS = 600L;
    private static final long SAVE_RETRY_MS = 3_000L;
    private static final long STATUS_MS = 1_800L;

    private final Screen parent;
    private final List<EditBox> fields = new ArrayList<>();
    private final List<Integer> rowSlots = new ArrayList<>();

    private int panelX, panelY, panelW, panelH;
    private int rowsTop, rowStep = ROW_STEP, fieldX, fieldW, keyX, keyW;
    /** Renglón con el cursor dentro, para marcarlo al margen. */
    private int writingRow = -1;
    private int perPage = 1, page, pageCount = 1;
    private int awaitingSlot = SiegeCopyPasteLibrary.UNBOUND;
    private int hoveredRow = -1;
    private long lastEditMs;
    private long nextSaveAttemptMs;
    private String status = "";
    private boolean duplicateWarning;
    private boolean closeAfterSaveWarning;
    private long statusUntil;
    private String[] keyLabels;
    private int[] keyBindings;
    private int footerY;

    private final SiegeKeyCapture.Listener captureListener = this::captureKey;

    public SiegeCopyPasteScreen(Screen parent) {
        super(Component.literal(SiegeUiText.of("Mis textos", "My texts")));
        this.parent = parent;
    }

    // ------------------------------------------------------------------ init

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        SiegeCopyPaste.ensureLoaded();
        panelW = Math.min(PANEL_MAX_W, Math.max(1, width - 16));
        panelX = (width - panelW) / 2;
        // Misma banda superior que el resto de las hojas.
        panelY = SiegeUiLayout.panelTop(SiegeUiLayout.density(width, height) == SiegeUiLayout.Density.ULTRA_COMPACT
                || SiegeUiLayout.density(width, height) == SiegeUiLayout.Density.COMPACT);

        // Los primeros 20 px de la hoja son la cabecera N.o / MENSAJE / TECLA.
        rowsTop = panelY + 20;
        int rowsBottom = height - 36;
        int fit = Math.max(1, (rowsBottom - rowsTop) / ROW_STEP);
        // Medias listas parejas (01-10, 11-20) mejor que una hoja de doce y otra
        // de ocho; las veinte juntas solo si caben de verdad.
        perPage = fit >= SiegeCopyPasteLibrary.SLOT_COUNT ? SiegeCopyPasteLibrary.SLOT_COUNT
                : Math.min(SiegeCopyPasteLibrary.SLOT_COUNT / 2, fit);
        rowStep = Math.max(ROW_STEP, Math.min(ROW_STEP_MAX, (rowsBottom - rowsTop) / perPage));
        panelH = rowsTop - panelY + perPage * rowStep;
        footerY = panelY + panelH + 7;
        pageCount = (SiegeCopyPasteLibrary.SLOT_COUNT + perPage - 1) / perPage;
        page = Math.max(0, Math.min(page, pageCount - 1));

        keyW = Math.max(62, Math.min(96, panelW / 6));
        keyX = panelX + panelW - 12 - keyW;
        fieldX = panelX + GUTTER + 8;
        fieldW = Math.max(1, keyX - 10 - fieldX);

        fields.clear();
        rowSlots.clear();
        int first = page * perPage;
        int last = Math.min(SiegeCopyPasteLibrary.SLOT_COUNT, first + perPage);
        for (int slot = first; slot < last; slot++) {
            int row = slot - first;
            int y = rowsTop + row * rowStep;
            EditBox field = new SiegeField(font, fieldX, y, fieldW, ROW_H,
                    Component.literal(SiegeCopyPaste.library().name(slot))).onPaper();
            field.setMaxLength(SiegeCopyPasteLibrary.MAX_MESSAGE);
            field.setValue(SiegeCopyPaste.library().message(slot));
            // El texto de ejemplo lleva la ranura: ocho "Escribí el mensaje…"
            // seguidos no dicen nada, y el numero visible ya no alcanza.
            field.setHint(Component.literal(label("Mensaje " + (slot + 1) + "…",
                    "Message " + (slot + 1) + "…")));
            final int index = slot;
            field.setResponder(text -> onTextChanged(index, text));
            fields.add(field);
            rowSlots.add(slot);
            addRenderableWidget(field);
        }
        if (!fields.isEmpty()) {
            int firstEmpty = SiegeCopyPaste.library().firstEmpty();
            // An empty slot on another page should not select the last row of
            // this page; focus the first visible record instead.
            int target = firstEmpty >= first && firstEmpty < last ? firstEmpty - first : 0;
            setInitialFocus(fields.get(target));
        }

        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, 82, 19,
                Component.literal(label("VOLVER", "BACK")), b -> onClose(), SiegeTheme.RED).withShortcut("Esc")
                .withIcon("back").setCompactCenter(true));
        back.setTooltip(Tooltip.create(Component.literal(label(
                "Intenta guardar y vuelve; si falla, los cambios quedan pendientes en memoria.",
                "Attempts to save and returns; unsaved changes remain in memory if saving fails."))));

        if (pageCount > 1) {
            SiegeButton previousPage = addRenderableWidget(new SiegeButton(panelX, footerY, 28, 20,
                    Component.literal("◀"), b -> turnPage(-1), SiegeTheme.CYAN).setCompactCenter(true));
            previousPage.setTooltip(Tooltip.create(Component.literal(label(
                    "Muestra las ranuras de mensajes anteriores.", "Show the previous message slots."))));
            SiegeButton nextPage = addRenderableWidget(new SiegeButton(panelX + panelW - 28, footerY, 28, 20,
                    Component.literal("▶"), b -> turnPage(1), SiegeTheme.CYAN).setCompactCenter(true));
            nextPage.setTooltip(Tooltip.create(Component.literal(label(
                    "Muestra las ranuras de mensajes siguientes.", "Show the next message slots."))));
        }

    }

    /**
     * La etiqueta generica vuelve a lo que muestra Minecraft, para que un
     * jugador en otro idioma no lea "sin tecla" en castellano.
     */
    private String localizedKey(String key) {
        if (key == null || key.isBlank()) return "—";
        if (!spanish()) {
            if (key.equals("sin tecla")) return "unbound";
            if (key.equals("CTRL DER")) return "RCtrl";
            if (key.equals("ALT GR")) return "AltGr";
            if (key.equals("MENÚ")) return "Menu";
        }
        return key;
    }

    // --------------------------------------------------------------- acciones

    private void onTextChanged(int slot, String text) {
        if (!SiegeCopyPaste.library().setMessage(slot, text)) return;
        lastEditMs = System.currentTimeMillis();
        closeAfterSaveWarning = false;
        SiegeCopyPaste.markDirty();
        // Mismo texto en dos teclas: casi siempre es un copiar y pegar que se
        // olvido de cambiar. Se avisa sin bloquear, mientras se escribe.
        int duplicate = SiegeCopyPaste.library().duplicateOf(slot, text);
        if (duplicate != SiegeCopyPasteLibrary.UNBOUND) {
            setStatus(label("Ese mismo mensaje ya está en la ranura " + (duplicate + 1),
                    "That same message is already on slot " + (duplicate + 1)));
            duplicateWarning = true;
        } else if (duplicateWarning) {
            // El aviso se retira solo cuando deja de ser cierto, para no quedar
            // con un error viejo encima de un texto ya corregido.
            duplicateWarning = false;
            setStatus("");
        }
    }

    private void saveIfNeeded(boolean force) {
        if (!SiegeCopyPaste.hasPendingSave()) return;
        long now = System.currentTimeMillis();
        if (!force && (now - lastEditMs < AUTOSAVE_MS || now < nextSaveAttemptMs)) return;
        boolean saved = SiegeCopyPaste.save();
        if (saved) closeAfterSaveWarning = false;
        nextSaveAttemptMs = saved ? 0L : now + SAVE_RETRY_MS;
        // Guardar bien es lo normal: solo se avisa cuando algo salio mal.
        if (!saved) setStatus(label("No se pudo guardar; quedan cambios pendientes",
                "Could not save; changes pending"));
    }

    private void setStatus(String message) {
        setStatus(message, STATUS_MS);
    }

    /** Aviso con su propio tiempo: una ruta necesita mas de dos segundos. */
    private void setStatus(String message, long millis) {
        status = message == null ? "" : message;
        statusUntil = System.currentTimeMillis() + Math.max(400L, millis);
    }

    /** Copia legible de la libreta y aviso de donde quedo. */
    private void exportBackup() {
        saveIfNeeded(true);
        java.nio.file.Path backup = SiegeCopyPaste.exportBackup();
        setStatus(backup == null
                ? label("No se pudo escribir la copia", "The backup could not be written")
                : label("Copia guardada: " + backup.getFileName(), "Backup saved: " + backup.getFileName()),
                backup == null ? STATUS_MS : 7_000L);
        if (backup == null) SiegeUiSounds.warning();
        else SiegeUiSounds.confirm();
    }

    private void turnPage(int delta) {
        if (pageCount <= 1) return;
        page = Math.floorMod(page + delta, pageCount);
        stopCapture();
        saveIfNeeded(true);
        rebuildWidgets();
    }

    /**
     * La ficha recibe la tecla desde el listener de eventos para que funcione
     * igual con el foco dentro de un EditBox. Devuelve true cuando la consumio.
     */
    boolean captureKey(int keyCode, int modifiers) {
        if (awaitingSlot == SiegeCopyPasteLibrary.UNBOUND) return false;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            stopCapture();
            setFocused(null);
            setStatus("");
            return true;
        }
        boolean deleting = keyCode == GLFW.GLFW_KEY_DELETE;
        if (SiegeCopyPasteLibrary.isModifierKey(keyCode) && !deleting) {
            // Shift, Ctrl o Alt solos no son atajo: se sigue escuchando.
            return true;
        }
        int previousOwner = SiegeCopyPaste.library().setKey(awaitingSlot, deleting
                ? SiegeCopyPasteLibrary.UNBOUND : keyCode);
        SiegeCopyPaste.markDirty();
        boolean saved = SiegeCopyPaste.save();
        stopCapture();
        if (!saved) {
            setStatus(label("No se pudo guardar; quedan cambios pendientes", "Could not save; changes pending"));
            SiegeUiSounds.warning();
            return true;
        }
        // Solo se avisa de lo que el jugador no puede deducir mirando la fila:
        // que la tecla se movio de ranura, o que el juego ya la usa para otra cosa.
        if (previousOwner != SiegeCopyPasteLibrary.UNBOUND) {
            setStatus(label("Esa tecla estaba en la ranura " + (previousOwner + 1),
                    "That key was on slot " + (previousOwner + 1)));
        } else if (!deleting) {
            String reserved = SiegeCopyPasteLibrary.reservedWarning(keyCode, spanish());
            setStatus(reserved == null ? "" : reserved);
        } else {
            setStatus("");
        }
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
        SiegeCopyPaste.library().setKey(slot, binding);
        SiegeCopyPaste.markDirty();
        if (!SiegeCopyPaste.save()) {
            setStatus(label("No se pudo guardar; quedan cambios pendientes", "Could not save; changes pending"));
            SiegeUiSounds.warning();
            return;
        }
        setStatus("");
        SiegeUiSounds.confirm();
    }

    // ---------------------------------------------------------------- dibujo

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying();
        SiegeScreenChrome.renderDesk(g, width, height, this);
        SiegePaper.sheet(g, panelX, panelY, panelW, panelH, SiegeTheme.CYAN);

        // El membrete dice si la libreta esta en disco, que es lo unico que la
        // pantalla no deja deducir, y cuantas ranuras tienen texto.
        String detail = !SiegeCopyPaste.lastSaveSucceeded()
                ? label("ERROR DE ARCHIVO", "FILE ERROR")
                : SiegeCopyPaste.hasPendingSave() ? label("SIN GUARDAR", "UNSAVED")
                : label("GUARDADO", "SAVED");
        int written = 0;
        for (int i = 0; i < SiegeCopyPasteLibrary.SLOT_COUNT; i++)
            if (!SiegeCopyPaste.library().message(i).isBlank()) written++;
        detail += " · " + written + "/" + SiegeCopyPasteLibrary.SLOT_COUNT;
        // En una ventana estrecha queda la cuenta sola antes que un titulo cortado.
        if (width >= 400) detail += " " + label("CON TEXTO", "WITH TEXT");
        // Un mensaje escrito sin tecla no se puede enviar: la hoja lo cuenta antes
        // de que el jugador lo descubra en mitad de una partida.
        if (width >= 520) {
            int noKey = 0;
            for (int i = 0; i < SiegeCopyPasteLibrary.SLOT_COUNT; i++)
                if (!SiegeCopyPaste.library().message(i).isBlank() && !SiegeCopyPaste.library().isBound(i)) noKey++;
            if (noKey > 0) detail += " · " + noKey + label(" SIN TECLA", " NO KEY");
        }
        // Herramienta de escritura: mientras se escribe, la hoja dice qué ranura
        // es y cuánto entra. El tope de la ranura llegaba en silencio —el texto
        // dejaba de aceptarse sin explicar por qué— y aquí se ve en el membrete.
        writingRow = -1;
        boolean atLimit = false;
        for (int i = 0; i < fields.size(); i++) {
            if (getFocused() != fields.get(i)) continue;
            writingRow = i;
            int used = fields.get(i).getValue().length();
            atLimit = used >= SiegeCopyPasteLibrary.MAX_MESSAGE;
            detail += " · " + label("ESCRIBIENDO ", "WRITING ")
                    + String.format(java.util.Locale.ROOT, "%02d", rowSlots.get(i) + 1)
                    + " " + used + "/" + SiegeCopyPasteLibrary.MAX_MESSAGE;
            if (atLimit) detail += label(" LLENO", " FULL");
            break;
        }
        boolean unsaved = !SiegeCopyPaste.lastSaveSucceeded();
        SiegeScreenChrome.renderLetterhead(g, width, 98, width - 8, label("MIS TEXTOS", "MY TEXTS"), detail,
                atLimit || unsaved ? SiegeTheme.ORANGE : SiegeTheme.CYAN, this);

        renderRowGuide(g);
        renderRows(g, mouseX, mouseY);
        renderKeyColumn(g);
        renderFooter(g);

        super.render(g, mouseX, mouseY, partialTick);

        SiegeUiSounds.updateHover(children());
    }

    /**
     * Cabecera de columnas y separadores de bloque.
     *
     * La ficha era una pila de ocho campos iguales: nada decia que cada fila es
     * numero + texto + tecla, ni donde empieza un bloque de cinco. Con la cabecera
     * y una linea cada cinco ranuras se lee como una lista de orden, no como una
     * pared de cajas.
     */
    private void renderRowGuide(GuiGraphics g) {
        if (rowSlots.isEmpty()) return;
        // Cabecera de orden: la ranura se numera como tramo de una lista de
        // despacho (01 / 08), no como una caja suelta.
        String columnA = label("N.º", "NO.");
        String columnB = label("MENSAJE", "MESSAGE") + " · " + label("TRAMO ", "SERIES ")
                + String.format(java.util.Locale.ROOT, "%02d–%02d", rowSlots.get(0) + 1,
                        rowSlots.get(rowSlots.size() - 1) + 1);
        String columnC = label("TECLA", "KEY");
        int headerY = panelY + 7;
        g.drawString(font, columnA, panelX + 14, headerY, SiegePaper.muted(), false);
        // La hoja se cuenta sobre la columna de mensajes, y cede si no entra.
        String leaf = pageCount > 1 ? (page + 1) + "/" + pageCount : "";
        int leafX = fieldX + fieldW - font.width(leaf);
        g.drawString(font, fit(columnB, Math.max(1, leafX - fieldX - 8)), fieldX + 4, headerY, SiegePaper.muted(), false);
        g.drawString(font, leaf, leafX, headerY, SiegePaper.tint(SiegeTheme.CYAN), false);
        int keyHeaderX = keyX + (keyW - font.width(columnC)) / 2;
        g.drawString(font, columnC, keyHeaderX, headerY, SiegePaper.muted(), false);
        for (int i = 0; i < rowSlots.size(); i++) {
            int slot = rowSlots.get(i);
            if (i == 0 || slot % 5 != 0) continue;
            int y = rowsTop + i * rowStep - (rowStep - ROW_H) / 2 - 1;
            g.fill(panelX + 12, y, panelX + panelW - 12, y + 1, SiegePaper.tint(SiegeTheme.CYAN) & 0x00FFFFFF | 0x66000000);
        }
    }

    private void renderRows(GuiGraphics g, int mouseX, int mouseY) {
        hoveredRow = -1;
        for (int i = 0; i < rowSlots.size(); i++) {
            int slot = rowSlots.get(i);
            int y = rowsTop + i * rowStep;
            boolean hot = mouseX >= fieldX && mouseX <= keyX + keyW
                    && mouseY >= y && mouseY < y + ROW_H;
            if (hot) hoveredRow = i;
            boolean bound = SiegeCopyPaste.library().isBound(slot);
            boolean written = !SiegeCopyPaste.library().message(slot).isBlank();
            String number = String.format(java.util.Locale.ROOT, "%02d", slot + 1);
            int numberY = y + (ROW_H - font.lineHeight) / 2 + 1;
            boolean editing = i == writingRow;
            g.drawString(font, number, panelX + 14, numberY,
                    editing ? SiegePaper.tint(SiegeTheme.CYAN)
                            : hot || written ? SiegePaper.ink() : SiegePaper.muted(), false);
            // Solo se marca el renglon escrito: verde si ya tiene tecla, y asi se
            // ve de un vistazo cual quedo sin forma de enviarse.
            if (written) {
                int pipX = panelX + 14 + font.width(number) + 4;
                g.fill(pipX, y + ROW_H / 2 - 1, pipX + 3, y + ROW_H / 2 + 2,
                        SiegePaper.tint(bound ? SiegeTheme.GREEN : SiegeTheme.ORANGE));
            }
        }
    }

    private void renderKeyColumn(GuiGraphics g) {
        if (keyLabels == null) {
            keyLabels = new String[SiegeCopyPasteLibrary.SLOT_COUNT];
            keyBindings = new int[SiegeCopyPasteLibrary.SLOT_COUNT];
            java.util.Arrays.fill(keyBindings, Integer.MIN_VALUE);
        }
        for (int i = 0; i < rowSlots.size(); i++) {
            int slot = rowSlots.get(i);
            int y = rowsTop + i * rowStep;
            int binding = SiegeCopyPaste.library().key(slot);
            if (keyLabels[slot] == null || keyBindings[slot] != binding) {
                keyBindings[slot] = binding;
                keyLabels[slot] = SiegeCopyPasteLibrary.keyLabel(binding, spanish());
            }
            boolean listening = awaitingSlot == slot;
            boolean bound = binding != SiegeCopyPasteLibrary.UNBOUND;
            int color = SiegePaper.tint(listening ? SiegeTheme.RED : bound ? SiegeTheme.CYAN : SiegeTheme.MUTED);
            boolean solid = listening || bound;
            if (listening) g.fill(keyX, y, keyX + keyW, y + ROW_H, color);
            else if (hoveredRow == i) g.fill(keyX, y, keyX + keyW, y + ROW_H, SiegePaper.dark() ? 0x18FFFFFF : 0x14000000);
            SiegeTheme.frame(g, keyX, y, keyW, ROW_H, solid ? color : SiegePaper.rule());
            String text = listening
                    ? label("escuchando", "listening")
                    : bound ? fit(localizedKey(keyLabels[slot]), keyW - 8)
                    : label("asignar", "assign");
            g.drawString(font, text, keyX + (keyW - font.width(text)) / 2,
                    y + (ROW_H - font.lineHeight) / 2 + 1, !listening ? color : SiegePaper.dark() ? 0xFF1B1814 : 0xFFF7EEDF, false);
        }
    }

    /**
     * Una sola linea de ayuda.
     *
     * Antes el pie tenia dos renglones fijos: el numero de pagina con el
     * archivo del que se habia importado, y una frase sobre el guardado. Nada
     * de eso cambia algo que el jugador pueda hacer, asi que ahora la linea se
     * usa para lo que si importa: la tecla escuchada, un aviso puntual, o la
     * ayuda base. Va entre las flechas de hoja y puede ocupar dos renglones:
     * cortada con puntos suspensivos no explicaba nada.
     */
    private void renderFooter(GuiGraphics g) {
        String hint;
        int color = SiegeTheme.MUTED;
        long now = System.currentTimeMillis();
        if (closeAfterSaveWarning && SiegeCopyPaste.hasPendingSave() && !SiegeCopyPaste.lastSaveSucceeded()) {
            hint = label("Sin guardar: VOLVER otra vez para salir", "Unsaved: press BACK again to leave");
            color = SiegeTheme.ORANGE;
        } else if (now < statusUntil && !status.isEmpty()) {
            // Un aviso puntual manda sobre la ayuda: si el jugador acaba de
            // elegir una tecla reservada, quiere leer eso, no el instructivo.
            hint = status;
            color = awaitingSlot != SiegeCopyPasteLibrary.UNBOUND ? SiegeTheme.FOCUS : SiegeTheme.CYAN;
        } else if (awaitingSlot != SiegeCopyPasteLibrary.UNBOUND) {
            hint = label("A la espera de una tecla o clic 4/5 · Supr borra · Esc cancela",
                    "Press a key or click 4/5 · Del clears · Esc cancels");
            color = SiegeTheme.FOCUS;
        } else {
            hint = label("Clic o Intro cambia la tecla. Clic derecho o Mayús+Supr la quita.",
                    "Click or Enter changes the key. Right-click or Shift+Del clears it.");
        }
        int inset = pageCount > 1 ? 36 : 4;
        var lines = font.split(Component.literal(hint), Math.max(1, panelW - inset * 2));
        int shown = Math.min(2, lines.size());
        for (int i = 0; i < shown; i++) {
            var line = lines.get(i);
            g.drawString(font, line, panelX + (panelW - font.width(line)) / 2,
                    footerY + 10 - shown * 5 + i * 10 + 1, color, false);
        }
    }

    // ----------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (int i = 0; i < rowSlots.size(); i++) {
            int slot = rowSlots.get(i);
            int y = rowsTop + i * rowStep;
            if (mouseX < keyX || mouseX > keyX + keyW || mouseY < y || mouseY > y + ROW_H) continue;
            if (button == 1) {
                SiegeCopyPaste.library().setKey(slot, SiegeCopyPasteLibrary.UNBOUND);
                SiegeCopyPaste.markDirty();
                if (!SiegeCopyPaste.save()) {
                    setStatus(label("No se pudo guardar; quedan cambios pendientes", "Could not save; changes pending"));
                    SiegeUiSounds.warning();
                } else {
                    setStatus("");
                    SiegeUiSounds.back();
                }
            } else if (button == 0) {
                awaitingSlot = slot;
                SiegeKeyCapture.begin(captureListener);
                setStatus("");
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
        if (pageCount > 1 && Double.isFinite(delta) && delta != 0.0D) {
            turnPage(delta < 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    /** Teclas de la ficha, declaradas una sola vez (5.70). */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {

        if (captureKey(keyCode, modifiers)) return true;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && getFocused() instanceof EditBox) {
            setFocused(null);
            return true;
        }
        if ((keyCode == GLFW.GLFW_KEY_PAGE_UP || keyCode == GLFW.GLFW_KEY_PAGE_DOWN) && pageCount > 1) {
            turnPage(keyCode == GLFW.GLFW_KEY_PAGE_UP ? -1 : 1);
            return true;
        }
        boolean control = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        if (control && (keyCode == GLFW.GLFW_KEY_DOWN || keyCode == GLFW.GLFW_KEY_UP) && !fields.isEmpty()) {
            // Ctrl+flechas salta de renglon sin soltar el teclado: Tab ya recorre,
            // pero en una lista de veinte mensajes se agradece el salto directo.
            int current = fields.indexOf(getFocused());
            int step = keyCode == GLFW.GLFW_KEY_DOWN ? 1 : -1;
            int next = current < 0 ? 0 : Math.floorMod(current + step, fields.size());
            setFocused(fields.get(next));
            return true;
        }
        if (control && keyCode == GLFW.GLFW_KEY_DELETE && !fields.isEmpty()) {
            // Ctrl+Supr vacia la ranura completa, sin borrar letra por letra.
            int current = fields.indexOf(getFocused());
            if (current >= 0) {
                int slot = rowSlots.get(current);
                SiegeCopyPaste.library().clear(slot);
                fields.get(current).setValue("");
                SiegeCopyPaste.markDirty();
                saveIfNeeded(true);
                if (SiegeCopyPaste.lastSaveSucceeded()) {
                    setStatus(label("Ranura " + (slot + 1) + " vaciada", "Slot " + (slot + 1) + " cleared"));
                    SiegeUiSounds.back();
                } else SiegeUiSounds.warning();
                return true;
            }
        }
        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
        boolean alt = (modifiers & GLFW.GLFW_MOD_ALT) != 0;
        if (control && (keyCode == GLFW.GLFW_KEY_HOME || keyCode == GLFW.GLFW_KEY_END) && !fields.isEmpty()) {
            // Ctrl+Inicio / Ctrl+Fin: primera y ultima ranura de la pagina sin
            // pasar por Tab cinco o seis veces.
            setFocused(fields.get(keyCode == GLFW.GLFW_KEY_HOME ? 0 : fields.size() - 1));
            return true;
        }
        if (!shift && !control && !alt && keyCode == GLFW.GLFW_KEY_ENTER && !fields.isEmpty()) {
            // Enter sobre el renglon enfocado empieza a escuchar su tecla: ata el
            // mensaje a un atajo sin soltar el teclado.
            int current = fields.indexOf(getFocused());
            if (current >= 0) {
                int slot = rowSlots.get(current);
                awaitingSlot = slot;
                SiegeKeyCapture.begin(captureListener);
                setStatus("");
                SiegeUiSounds.selection();
                return true;
            }
        }
        if (shift && keyCode == GLFW.GLFW_KEY_DELETE && !fields.isEmpty()) {
            // Mayus+Supr suelta la tecla del renglon enfocado y deja el mensaje:
            // Ctrl+Supr vacia toda la ranura, incluida la tecla.
            int current = fields.indexOf(getFocused());
            if (current >= 0) {
                int slot = rowSlots.get(current);
                if (SiegeCopyPaste.library().isBound(slot)) {
                    SiegeCopyPaste.library().setKey(slot, SiegeCopyPasteLibrary.UNBOUND);
                    SiegeCopyPaste.markDirty();
                    saveIfNeeded(true);
                    if (SiegeCopyPaste.lastSaveSucceeded()) {
                        setStatus(label("Tecla de la ranura " + (slot + 1) + " liberada",
                                "Slot " + (slot + 1) + " key released"));
                        SiegeUiSounds.back();
                    } else SiegeUiSounds.warning();
                    return true;
                }
            }
        }
        // Let Screen's normal Tab traversal reach the page and Back buttons as
        // well as the fields. Ctrl+arrow remains the direct field-only shortcut.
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
        if (SiegeCopyPaste.hasPendingSave() && !SiegeCopyPaste.lastSaveSucceeded()
                && !closeAfterSaveWarning) {
            closeAfterSaveWarning = true;
            setStatus(label("Sin guardar: VOLVER otra vez para salir",
                    "Unsaved: press BACK again to leave"), 7_000L);
            SiegeUiSounds.warning();
            return;
        }
        SiegeUiSounds.back();
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
