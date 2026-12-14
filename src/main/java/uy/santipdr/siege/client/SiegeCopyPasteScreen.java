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
 * Cada renglon es un mensaje guardado con su campo de texto y, a la derecha, la
 * tecla que lo manda al chat. No hay boton de enviar: el mensaje sale con su
 * tecla mientras el jugador juega. Esta ficha sirve para escribir y para atar
 * teclas.
 *
 * Reglas de la ficha:
 * - Clic en la tecla: se escucha la proxima; Esc cancela, Supr la borra y el
 *   clic derecho tambien. Los botones laterales 4 y 5 valen como tecla.
 * - Autoguardado medio segundo despues de la ultima tecla y al cerrar.
 * - La tecla de apertura esta reservada: atarla a un mensaje abriria la ficha
 *   en vez de mandar el texto.
 * - Solo se muestra ayuda accionable. Si no hay nada que decir, se muestra una
 *   linea corta; el pie no repite lo que ya dice la pantalla.
 */
public final class SiegeCopyPasteScreen extends Screen {
    private static final int PANEL_MAX_W = 720;
    private static final int PANEL_MAX_H = 460;
    // 5.68: filas de 21 px con 7 de aire. Con 20/6 los campos se tocaban a
    // escala 2 y el texto de cada fila quedaba pegado al marco.
    private static final int ROW_H = 21;
    private static final int ROW_GAP = 7;
    private static final int ROW_STEP = ROW_H + ROW_GAP;
    private static final int GUTTER = 30;
    private static final long AUTOSAVE_MS = 600L;
    private static final long SAVE_RETRY_MS = 3_000L;
    private static final long STATUS_MS = 1_800L;
    private static final int OPEN_BUTTON_W = 150;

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
    private boolean duplicateWarning;
    private long statusUntil;
    private String[] keyLabels;
    private int[] keyBindings;
    private int footerY;

    /** Quien abre la ficha: el atajo pasa por aca sin conocer la clase. */
    public static final SiegeCopyPasteHotkeys.ScreenOpener OPENER = from -> {
        net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
        if (minecraft != null) minecraft.setScreen(new SiegeCopyPasteScreen(from));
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
        SiegeKeyHints.reset();
        SiegeCopyPaste.ensureLoaded();
        boolean compact = height < 320;
        panelW = Math.min(PANEL_MAX_W, Math.max(300, width - 24));
        panelH = Math.min(PANEL_MAX_H, Math.max(200, height - 24));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;

        // 4 px arriba del encabezado: ahi no hay texto y no se pisa el detalle.
        int openY = panelY + 2;
        // 12 px mas abajo que antes: ahi va la cabecera N.o / MENSAJE / TECLA.
        rowsTop = panelY + (compact ? 50 : 56);
        footerY = panelY + panelH - (compact ? 46 : 48);
        int rowsBottom = footerY - 10;
        int fit = Math.max(1, (rowsBottom - rowsTop) / ROW_STEP);
        perPage = Math.min(SiegeCopyPasteLibrary.SLOT_COUNT, Math.min(12, fit));
        pageCount = (SiegeCopyPasteLibrary.SLOT_COUNT + perPage - 1) / perPage;
        if (page >= pageCount) page = 0;

        keyW = Math.max(62, Math.min(96, panelW / 6));
        fieldX = panelX + GUTTER + 8;
        fieldW = Math.max(72, panelW - GUTTER - 22 - keyW - 14);
        keyX = fieldX + fieldW + 10;

        fields.clear();
        rowSlots.clear();
        int first = page * perPage;
        int last = Math.min(SiegeCopyPasteLibrary.SLOT_COUNT, first + perPage);
        for (int slot = first; slot < last; slot++) {
            int row = slot - first;
            int y = rowsTop + row * ROW_STEP;
            EditBox field = new EditBox(font, fieldX, y, fieldW, ROW_H,
                    Component.literal(SiegeCopyPaste.library().name(slot)));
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
            int target = SiegeCopyPaste.library().firstEmpty() - first;
            setInitialFocus(fields.get(Math.max(0, Math.min(fields.size() - 1, target))));
        }

        int backW = Math.min(150, panelW / 3);
        addRenderableWidget(new SiegeButton(panelX + (panelW - backW) / 2, panelY + panelH - 26, backW, 20,
                Component.literal(label("VOLVER", "BACK")), b -> onClose(), SiegeTheme.RED).withShortcut("Esc")
                .withIcon("back").setCompactCenter(true));

        if (pageCount > 1) {
            addRenderableWidget(new SiegeButton(panelX + 12, panelY + panelH - 26, 28, 20,
                    Component.literal("◀"), b -> turnPage(-1), SiegeTheme.CYAN).setCompactCenter(true));
            addRenderableWidget(new SiegeButton(panelX + panelW - 40, panelY + panelH - 26, 28, 20,
                    Component.literal("▶"), b -> turnPage(1), SiegeTheme.CYAN).setCompactCenter(true));
        }

        SiegeButton openKeyButton = new SiegeButton(panelX + panelW - 12 - OPEN_BUTTON_W, openY, OPEN_BUTTON_W, 18,
                Component.literal("ALT GR"), b -> captureOpenKey(), SiegeTheme.GOLD)
                .withIcon("settings").setCompactCenter(true);
        refreshOpenButtonLabel(openKeyButton);
        openKeyButton.setTooltip(Tooltip.create(Component.literal(label(
                "Tecla que abre esta ficha. También se cambia en Opciones → Controles → SIEGE.",
                "Key that opens this sheet. It can also be changed in Options → Controls → SIEGE."))));
        addRenderableWidget(openKeyButton);
    }

    /** El boton del encabezado muestra solo la tecla, no una frase. */
    private void refreshOpenButtonLabel(SiegeButton button) {
        if (button == null) return;
        String key = SiegeCopyPasteLibrary.keyLabel(SiegeCopyPaste.library().openKey(), spanish());
        button.setMessage(Component.literal(localizedKey(key)));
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
        SiegeUiSounds.confirm();
    }

    private void turnPage(int delta) {
        if (pageCount <= 1) return;
        page = Math.floorMod(page + delta, pageCount);
        awaitingSlot = SiegeCopyPasteLibrary.UNBOUND;
        saveIfNeeded(true);
        rebuildWidgets();
    }

    /** Clic en la tecla del encabezado: la proxima tecla abre la ficha. */
    private void captureOpenKey() {
        awaitingSlot = -2;
        SiegeKeyCapture.begin(captureListener);
        setStatus(label("Registro de tecla de apertura · Esc cancela", "Recording open key · Esc cancels"));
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
            // La tecla es la misma que usa Controles: se escribe en el archivo
            // de SIEGE y en la configuracion de teclas, para que el jugador la
            // vea actualizada en los dos lados.
            SiegeCopyPasteKeys.applyOpenKey(keyCode);
            SiegeCopyPaste.save();
            stopCapture();
            setStatus(label("Tecla de apertura guardada", "Open key saved"));
            SiegeUiSounds.confirm();
            rebuildWidgets();
            return true;
        }
        if (!deleting && keyCode == SiegeCopyPaste.library().openKey()) {
            // La tecla de apertura no puede atarse: abriria la ficha en vez de
            // mandar el texto. Se avisa y se sigue escuchando, para que el
            // jugador pueda corregir sin volver a hacer clic en la tecla.
            setStatus(label("Esa tecla abre esta ficha · se elige otra",
                    "That key opens this sheet · pick another"));
            SiegeUiSounds.back();
            return true;
        }
        int previousOwner = SiegeCopyPaste.library().setKey(awaitingSlot, deleting
                ? SiegeCopyPasteLibrary.UNBOUND : keyCode);
        SiegeCopyPaste.save();
        stopCapture();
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
        if (binding == SiegeCopyPaste.library().openKey()) {
            setStatus(label("Esa tecla abre esta ficha", "That key opens this sheet"));
            return;
        }
        SiegeCopyPaste.library().setKey(slot, binding);
        SiegeCopyPaste.save();
        setStatus("");
        SiegeUiSounds.confirm();
    }

    // ---------------------------------------------------------------- dibujo

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying();
        SiegeBackgrounds.render(g, width, height, System.currentTimeMillis());
        g.fill(0, 0, width, height, SiegeConfig.highContrast ? 0xD008090B : 0xB008090B);
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, SiegeTheme.CYAN);

        // El conteo vive en la cabecera de columnas, junto al dato de que se
        // cuenta; el detalle del encabezado dice si la libreta esta en disco,
        // que es lo unico que la pantalla no deja deducir.
        String detail = SiegeCopyPaste.hasPendingSave()
                ? label("SIN GUARDAR", "UNSAVED")
                : label("TEXTO GUARDADO", "SAVED TEXT");
        // El hueco de la derecha lo ocupa solo la tecla de apertura: el titulo se
        // recorta antes de ella para no quedar debajo.
        SiegeScreenChrome.renderHeaderWithAction(g, this, panelX + 10, panelY + 7, panelW - 20, detail,
                OPEN_BUTTON_W + 10);

        renderRowGuide(g);
        renderRows(g, mouseX, mouseY);
        renderKeyColumn(g);
        renderFooter(g);

        super.render(g, mouseX, mouseY, partialTick);
        SiegeKeyHints.renderScreen(this, g, keys(), false);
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
        String columnB = label("MENSAJE", "MESSAGE");
        String columnC = label("TECLA", "KEY");
        // El contador dice cuantas ranuras tienen texto, no cuantas se ven: es el
        // dato que el jugador usa para saber si le queda libreta.
        int written = 0;
        for (int i = 0; i < SiegeCopyPasteLibrary.SLOT_COUNT; i++)
            if (!SiegeCopyPaste.library().message(i).isBlank()) written++;
        String counter = String.format(java.util.Locale.ROOT, "%02d / %02d %s", written,
                SiegeCopyPasteLibrary.SLOT_COUNT, label("CON TEXTO", "WITH TEXT"));
        int headerY = rowsTop - 12;
        g.fill(panelX + 8, headerY - 3, panelX + panelW - 8, headerY + font.lineHeight + 1, 0x3312161A);
        g.fill(panelX + 8, headerY - 3, panelX + 10, headerY + font.lineHeight + 1, SiegeTheme.CYAN);
        g.drawString(font, columnA, panelX + 15, headerY, SiegeTheme.INK, false);
        g.drawString(font, columnB, fieldX, headerY, SiegeTheme.INK, false);
        int keyHeaderX = keyX + (keyW - font.width(columnC)) / 2;
        g.drawString(font, columnC, keyHeaderX, headerY, SiegeTheme.INK, false);
        int counterX = panelX + panelW - 12 - font.width(counter);
        if (counterX > keyHeaderX + font.width(columnC) + 8) {
            g.drawString(font, counter, counterX, headerY, SiegeTheme.MUTED, false);
        }
        for (int i = 0; i < rowSlots.size(); i++) {
            int slot = rowSlots.get(i);
            if (slot == 0 || slot % 5 != 0) continue;
            int y = rowsTop + i * ROW_STEP - 4;
            // El separador ocupa todo el ancho del campo de mensaje: marca el
            // tramo sin cortar la columna de teclas, que sigue alineada.
            g.fill(panelX + 8, y, fieldX + fieldW, y + 1, 0xFF2A3035);
            String range = label("TRAMO ", "SERIES ") + String.format(java.util.Locale.ROOT, "%02d–%02d",
                    slot + 1, Math.min(SiegeCopyPasteLibrary.SLOT_COUNT, slot + 5));
            g.drawString(font, range, panelX + 15, y - 9, 0xFF5C656C, false);
        }
    }

    private void renderRows(GuiGraphics g, int mouseX, int mouseY) {
        hoveredRow = -1;
        for (int i = 0; i < rowSlots.size(); i++) {
            int slot = rowSlots.get(i);
            int y = rowsTop + i * ROW_STEP;
            boolean hot = mouseX >= fieldX && mouseX <= keyX + keyW
                    && mouseY >= y && mouseY < y + ROW_H;
            if (hot) hoveredRow = i;
            boolean listening = awaitingSlot == slot;
            boolean bound = SiegeCopyPaste.library().isBound(slot);
            boolean written = !SiegeCopyPaste.library().message(slot).isBlank();
            int accent = listening ? SiegeTheme.FOCUS
                    : bound ? SiegeTheme.GREEN
                    : written ? SiegeTheme.CYAN : 0xFF3A3D42;
            // Fondo tenue de la fila: separa los campos del panel y hace obvio
            // que numero, texto y tecla son la misma unidad.
            g.fill(panelX + 8, y - 1, panelX + panelW - 8, y + ROW_H + 1,
                    hot ? 0x40171C20 : 0x2612161A);
            g.fill(panelX + 8, y - 1, panelX + 11, y + ROW_H + 1, accent);
            // Marca de orden: un punto por ranura con texto, para leer el avance
            // de la lista sin contar filas.
            String number = String.format(java.util.Locale.ROOT, "%02d", slot + 1);
            g.drawString(font, number, panelX + 15, y + (ROW_H - font.lineHeight) / 2 + 1,
                    hot ? SiegeTheme.INK : SiegeTheme.MUTED, false);
            // Solo se dibuja el punto cuando hay texto: ocho puntos grises
            // seguidos parecian parte del marco.
            if (written) {
                int pipX = panelX + 15 + font.width(number) + 5;
                g.fill(pipX, y + ROW_H / 2 - 1, pipX + 3, y + ROW_H / 2 + 1, accent);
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
            int y = rowsTop + i * ROW_STEP;
            int binding = SiegeCopyPaste.library().key(slot);
            if (keyLabels[slot] == null || keyBindings[slot] != binding) {
                keyBindings[slot] = binding;
                keyLabels[slot] = SiegeCopyPasteLibrary.keyLabel(binding, spanish());
            }
            boolean listening = awaitingSlot == slot;
            boolean bound = binding != SiegeCopyPasteLibrary.UNBOUND;
            int accent = listening ? SiegeTheme.FOCUS : bound ? SiegeTheme.CYAN : 0xFF3A3D42;
            g.fill(keyX, y, keyX + keyW, y + ROW_H, listening ? 0xFF2A2E22 : 0xFF14181C);
            SiegeTheme.frame(g, keyX, y, keyW, ROW_H, accent);
            String text = listening
                    ? label("escuchando", "listening")
                    : bound ? fit(localizedKey(keyLabels[slot]), keyW - 8)
                    : label("asignar", "assign");
            g.drawString(font, text, keyX + (keyW - font.width(text)) / 2,
                    y + (ROW_H - font.lineHeight) / 2 + 1, bound || listening ? accent : 0xFF5A5F66, false);
        }
    }

    /**
     * Una sola linea de ayuda.
     *
     * Antes el pie tenia dos renglones fijos: el numero de pagina con el
     * archivo del que se habia importado, y una frase sobre el guardado. Nada
     * de eso cambia algo que el jugador pueda hacer, asi que ahora la linea se
     * usa para lo que si importa: la tecla escuchada, un aviso puntual, o la
     * ayuda base. El numero de pagina queda a la derecha, y solo si hay mas de
     * una.
     */
    private void renderFooter(GuiGraphics g) {
        SiegeTheme.divider(g, panelX + 12, footerY - 8, panelW - 24, SiegeTheme.CYAN);
        String hint;
        int color = SiegeTheme.MUTED;
        long now = System.currentTimeMillis();
        if (awaitingSlot == -2) {
            hint = label("Registro de tecla de apertura · Esc cancela", "Recording open key · Esc cancels");
            color = SiegeTheme.FOCUS;
        } else if (now < statusUntil && !status.isEmpty()) {
            // Un aviso puntual manda sobre la ayuda: si el jugador acaba de
            // elegir una tecla reservada, quiere leer eso, no el instructivo.
            hint = status;
            color = awaitingSlot != SiegeCopyPasteLibrary.UNBOUND ? SiegeTheme.FOCUS : SiegeTheme.CYAN;
        } else if (awaitingSlot != SiegeCopyPasteLibrary.UNBOUND) {
            hint = label("Pulse una tecla o clic 4/5 · Supr borra · Esc cancela",
                    "Press a key or click 4/5 · Del clears · Esc cancels");
            color = SiegeTheme.FOCUS;
        } else {
            hint = label("Clic en la tecla para cambiarla (o Intro) · clic derecho la borra · Mayús+Supr la suelta",
                    "Click a key to change it (or Enter) · right-click clears it · Shift+Del releases it");
        }
        if (pageCount > 1) {
            String pages = (page + 1) + "/" + pageCount;
            g.drawString(font, pages, panelX + panelW - 12 - font.width(pages), footerY, SiegeTheme.MUTED, false);
            // El aviso se recorta antes del contador de paginas en vez de pasarle
            // por encima cuando es largo (un nombre de copia, por ejemplo).
            hint = fit(hint, panelW - 24 - font.width(pages) - 8);
        } else {
            hint = fit(hint, panelW - 24);
        }
        g.drawString(font, hint, panelX + 12, footerY, color, false);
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
                setStatus("");
                SiegeUiSounds.back();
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
        if (pageCount > 1 && delta != 0.0D) {
            turnPage(delta < 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

        /** Teclas de la ficha, declaradas una sola vez (5.70). */
    private SiegeKeyHints.Keys keys() {
        return new SiegeKeyHints.Keys()
                .add("Tab / Mayús+Tab", label("pasar de ranura", "move between slots"))
                .add("Ctrl+Inicio / Ctrl+Fin", label("primera y última ranura", "first and last slot"))
                .add("Intro", label("escuchar la tecla de la ranura", "listen for the slot key"))
                .add("Ctrl+Supr", label("vaciar la ranura", "clear the slot"))
                .add("Mayús+Supr", label("soltar la tecla", "release the key"))
                .add("Re Pág / Av Pág", label("cambiar de página", "change page"))
                .add("F1", label("ver esta ayuda", "show this help"));
    }
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (SiegeKeyHints.handle(keyCode)) return true;
        if (captureKey(keyCode, modifiers)) return true;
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
                setStatus(label("Ranura " + (slot + 1) + " vaciada", "Slot " + (slot + 1) + " cleared"));
                SiegeUiSounds.back();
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
            // el reves de Ctrl+Supr, que vacia el texto y conserva la tecla.
            int current = fields.indexOf(getFocused());
            if (current >= 0) {
                int slot = rowSlots.get(current);
                if (SiegeCopyPaste.library().isBound(slot)) {
                    SiegeCopyPaste.library().setKey(slot, SiegeCopyPasteLibrary.UNBOUND);
                    SiegeCopyPaste.markDirty();
                    saveIfNeeded(true);
                    setStatus(label("Tecla de la ranura " + (slot + 1) + " liberada",
                            "Slot " + (slot + 1) + " key released"));
                    SiegeUiSounds.back();
                    return true;
                }
            }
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

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
