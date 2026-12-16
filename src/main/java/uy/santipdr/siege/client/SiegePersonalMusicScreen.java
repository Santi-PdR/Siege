package uy.santipdr.siege.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * SIEGE 5.63 — personal menu music.
 *
 * One screen, three decisions: what to paste, how loud, and which family of
 * tracks may play. Every failure path is explicit (missing audio, missing
 * tools, rejected link), because a playlist entry that looks real but stays
 * silent is worse than no entry at all.
 */
public final class SiegePersonalMusicScreen extends Screen {
    private static final int GOLD = SiegeTheme.GOLD;
    private static final int ROW_HEIGHT = 22;

    private final Screen parent;
    private EditBox linkField;
    private boolean compact;
    private int panelX, panelY, panelW, panelH;
    private int listX, listY, listW, listH;
    private int visibleRows;
    private int listOffset;
    private String lastRevision = "";
    private SiegeButton toolsButton;
    /** Listado de la carpeta reciclado por cuadro: dibujar no debe ir al disco. */
    private java.util.List<java.nio.file.Path> folderSnapshot;
    private long folderSnapshotAt;

    public SiegePersonalMusicScreen(Screen parent) {
        super(Component.literal("SIEGE // PERSONAL MUSIC"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        SiegePersonalMusic.ensureLoaded();
        compact = width < 640 || height < 380;
        int margin = compact ? 7 : Math.max(12, width / 60);
        panelX = margin;
        panelY = compact ? 31 : 38;
        panelW = Math.max(1, width - margin * 2);
        panelH = Math.max(1, height - panelY - (compact ? 12 : 18));

        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, compact ? 62 : 88, 19,
                Component.literal(label("VOLVER", "BACK")), b -> onClose(), SiegeTheme.RED).withShortcut("Esc")
                .withIcon("back").setCompactCenter(true));
        back.setTooltip(Tooltip.create(Component.literal(label(
                "Vuelve a la Sala Multimedia; las descargas en cola continúan.",
                "Return to the Media Room; queued downloads keep running."))));

        int modeW = compact ? 118 : 150;
        SiegeButton modeButton = addRenderableWidget(new SiegeButton(width - modeW - 8, 7, modeW, 19,
                Component.literal(modeLabel()), b -> {
                    SiegeMenuAudio.cycleMode();
                    b.setMessage(Component.literal(modeLabel()));
                    SiegeUiSounds.confirm();
                }, SiegeTheme.CYAN).withIcon("music").setCompactCenter(true));
        modeButton.setTooltip(Tooltip.create(Component.literal(label(
                "Mezcla: SIEGE + pistas propias · Sólo personal · Sólo SIEGE. Cambia al instante, sin reiniciar la música.",
                "Mix: SIEGE + your tracks · Personal only · SIEGE only. Applies instantly without restarting music."))));

        int fieldY = panelY + 34;
        int actionsW = compact ? 150 : 186;
        int fieldW = Math.max(80, panelW - 20 - actionsW - 6);
        linkField = addRenderBox(new EditBox(font, panelX + 10, fieldY, fieldW, 20,
                Component.literal(label("Enlace", "Link"))));
        linkField.setMaxLength(400);
        linkField.setHint(Component.literal(label(
                "Enlace de YouTube o SoundCloud…", "YouTube or SoundCloud link…")));
        linkField.setResponder(value -> refreshStatus());

        int actionX = panelX + 10 + fieldW + 6;
        SiegeButton addLink = addRenderableWidget(new SiegeButton(actionX, fieldY, actionsW, 20,
                Component.literal(label("AGREGAR Y DESCARGAR", "ADD & DOWNLOAD")), b -> submitLink(), GOLD)
                .withIcon("music").setCompactCenter(true));
        addLink.setTooltip(Tooltip.create(Component.literal(label(
                "Valida y encola un enlace compatible de YouTube o SoundCloud.",
                "Validate and queue a supported YouTube or SoundCloud link."))));
        SiegeButton openFolder = addRenderableWidget(new SiegeButton(actionX, fieldY + 23, actionsW, 20,
                Component.literal(label("ABRIR CARPETA", "OPEN FOLDER")), b -> {
                    SiegeUiSounds.click();
                    openFolder();
                }, SiegeTheme.BLUE).withIcon("package").setCompactCenter(true));
        openFolder.setTooltip(Tooltip.create(Component.literal(label(
                "Abre la carpeta local de música para copiar archivos compatibles.",
                "Open the local music folder to copy in supported audio files."))));

        // Los fallos de descarga se reintentan desde aca, sin volver a pegar el
        // link. El boton solo aparece cuando hay algo que reintentar.
        boolean hasFailures = SiegePersonalMusic.queue().failed() > 0;
        SiegeButton retryButton = new SiegeButton(actionX, fieldY + 46, actionsW, 20,
                Component.literal(label("REINTENTAR FALLIDOS", "RETRY FAILED")), b -> retryImports(),
                SiegeTheme.ORANGE).withIcon("warning").setCompactCenter(true);
        retryButton.visible = hasFailures;
        retryButton.setTooltip(Tooltip.create(Component.literal(label(
                "Reintenta los enlaces fallidos guardados sin tener que pegarlos otra vez.",
                "Retry saved failed links without pasting them again."))));
        addRenderableWidget(retryButton);

        // Un .ogg suelto en la carpeta se reproduce recien despues de convertirlo.
        // Con veinte archivos, hacerlo fila por fila era una tarde de clics.
        boolean hasConversions = !SiegePersonalMusic.pendingConversions().isEmpty();
        SiegeButton convertButton = new SiegeButton(actionX, fieldY + 46, actionsW, 20,
                Component.literal(label("CONVERTIR TODO", "CONVERT ALL")), b -> convertAll(),
                SiegeTheme.CYAN).withIcon("overview").setCompactCenter(true);
        convertButton.visible = hasConversions && !hasFailures;
        convertButton.setTooltip(Tooltip.create(Component.literal(label(
                "Convierte de una vez todos los archivos pendientes a un formato reproducible.",
                "Convert all pending files to a playable format in one step."))));
        addRenderableWidget(convertButton);

        listX = panelX + 10;
        listW = panelW - 20;
        // Un solo renglon extra de botones, el que haga falta.
        listY = fieldY + (hasFailures || hasConversions ? 74 : 50);
        listH = Math.max(40, panelY + panelH - listY - 34);
        visibleRows = Math.max(1, listH / ROW_HEIGHT);
        int footerButtonW = Math.min(150, listW / 2);
        SiegeButton toolsButton = new SiegeButton(listX + footerButtonW + 6, panelY + panelH - 26,
                footerButtonW, 19, Component.literal(toolsButtonLabel()), b -> onToolsButton(), SiegeTheme.GREEN)
                .withIcon("package").setCompactCenter(true);
        this.toolsButton = addRenderableWidget(toolsButton);
        toolsButton.setTooltip(Tooltip.create(Component.literal(label(
                "Instala o actualiza las herramientas de descarga; si ya están listas, vuelve a leer la carpeta.",
                "Install or update download tools; when ready, reload the music folder."))));
        SiegeButton clearList = addRenderableWidget(new SiegeButton(listX, panelY + panelH - 26, footerButtonW, 19,
                Component.literal(label("VACIAR LISTA", "CLEAR LIST")), b -> confirmClear(), SiegeTheme.RED)
                .withIcon("warning").setCompactCenter(true));
        clearList.setTooltip(Tooltip.create(Component.literal(label(
                "Quita de la biblioteca las pistas personales; pide confirmación antes de borrar.",
                "Remove personal tracks from the library; confirmation is required first."))));
        setInitialFocus(linkField);
    }

    private EditBox addRenderBox(EditBox box) {
        addRenderableWidget(box);
        return box;
    }

    // ------------------------------------------------------------- actions

    private void submitLink() {
        String link = SiegeMusicLink.normalize(linkField == null ? "" : linkField.getValue());
        if (link.isEmpty()) {
            notify(label("Falta un enlace.", "A link is missing."));
            return;
        }
        if (!SiegeMusicLink.supported(link)) {
            notify(label("Sólo se aceptan enlaces de YouTube o SoundCloud.",
                    "Only YouTube or SoundCloud links are accepted."));
            return;
        }
        if (SiegePersonalMusic.library().isFull()) {
            notify(label("La lista llegó al máximo de 64 pistas.", "The list reached the 64-track limit."));
            return;
        }
        // El link se recuerda siempre, aunque todavia no se pueda bajar: asi el
        // jugador ve que su pedido quedo anotado y puede completarlo despues.
        boolean remembered = SiegePersonalMusic.addLink("", link);
        if (!SiegePersonalMusic.tools().canImportLinks()) {
            notify(label("Enlace guardado. INSTALAR descarga lo necesario y completa la pista.",
                    "Link saved. INSTALL fetches what is needed and downloads it."));
            return;
        }
        // Varios links seguidos: la cola baja de a uno. Antes el segundo rebotaba
        // con "ya hay una descarga en curso" y el jugador perdia el pedido.
        if (SiegePersonalMusic.importLink("", link)
                || SiegePersonalMusic.queue().retry(link, System.currentTimeMillis())) {
            int pending = SiegePersonalMusic.queue().pending();
            notify(pending > 1
                    ? label("En cola: " + pending + " links. La lista se actualiza sola al terminar.",
                            "Queued: " + pending + " links. The list updates itself when each one finishes.")
                    : label("Descargando… el menú sigue disponible.",
                            "Downloading… the menu stays available."));
            if (linkField != null) linkField.setValue("");
        } else if (remembered) {
            notify(label("Ese link ya está en la lista o en la cola.",
                    "That link is already in the list or the queue."));
        } else {
            notify(label("No se pudo encolar la descarga.", "The download could not be queued."));
        }
    }

    /** Reintenta los links que fallaron, sin tener que volver a pegarlos. */
    private void retryImports() {
        int retried = SiegePersonalMusic.retryFailedImports();
        if (retried > 0) {
            notify(label("Reintentando " + retried + " link(s) que habían fallado.",
                    "Retrying " + retried + " link(s) that had failed."));
        } else {
            notify(label("No hay descargas falladas para reintentar.",
                    "There are no failed downloads to retry."));
        }
        SiegeUiSounds.confirm();
    }

    /**
     * Un boton, dos trabajos: si faltan herramientas las instala, y si ya estan
     * relee la carpeta. Antes este lugar decia ACTUALIZAR y no hacia nada por
     * el jugador sin yt-dlp/ffmpeg, que es el caso normal en una instalacion
     * nueva.
     */
    @Override
    public void tick() {
        if (toolsButton != null) {
            // El texto cambia con la instalacion y con la toolchain: se compara
            // contra el mensaje actual para no reconstruir el widget por cuadro.
            String text = toolsButtonLabel();
            if (!text.equals(toolsButton.getMessage().getString())) {
                toolsButton.setMessage(Component.literal(text));
            }
        }
    }

    private String toolsButtonLabel() {
        SiegeAudioToolchain.Status status = SiegeAudioToolchain.status();
        if (status.busy()) return (status.perMille() / 10) + "%";
        if (SiegePersonalMusic.tools().canImportLinks()) return label("ACTUALIZAR", "REFRESH");
        return label("INSTALAR", "INSTALL");
    }

    private void onToolsButton() {
        SiegeAudioToolchain.Status status = SiegeAudioToolchain.status();
        if (status.busy()) {
            notify(label("Instalando herramientas…", "Installing tools…"));
            return;
        }
        if (SiegePersonalMusic.tools().canImportLinks()) {
            SiegePersonalMusic.refreshTools();
            SiegePersonalMusic.reload();
            notify(label("Carpeta releída.", "Folder reloaded."));
            SiegeUiSounds.confirm();
            return;
        }
        java.util.List<SiegeAudioToolchain.Download> plan = SiegeAudioToolchain.plan();
        if (plan.isEmpty()) {
            notify(label("Sin descarga para este sistema. Los .wav se copian a la carpeta.",
                    "No download for this system. .wav files go into the folder."));
            return;
        }
        confirmInstall(plan);
    }

    /**
     * Instalar baja unos 110 MB de binarios. Se pregunta una vez, en texto que
     * dice que se baja, cuanto ocupa y donde queda; nunca se hace solo.
     */
    private void confirmInstall(java.util.List<SiegeAudioToolchain.Download> plan) {
        StringBuilder names = new StringBuilder();
        for (SiegeAudioToolchain.Download download : plan) {
            if (names.length() > 0) names.append(", ");
            names.append(download.tool() == SiegeAudioToolchain.Tool.FFMPEG ? "ffmpeg" : "yt-dlp");
        }
        minecraft.setScreen(new ConfirmScreen(confirmed -> {
            minecraft.setScreen(this);
            if (!confirmed) return;
            if (SiegeAudioToolchain.install(plan, line -> { })) {
                notify(label("Instalando " + names + " (" + SiegeAudioToolchain.approximateSize()
                                + "). El menú sigue disponible.",
                        "Installing " + names + " (" + SiegeAudioToolchain.approximateSize()
                                + "). The menu stays available."));
            } else {
                notify(label("Ya hay una instalación en curso.", "An installation is already running."));
            }
        }, Component.literal(label("¿INSTALAR LAS HERRAMIENTAS?", "INSTALL THE TOOLS?")),
                Component.literal(label(
                        "Se descargan " + names + " (" + SiegeAudioToolchain.approximateSize()
                                + ") en config/siege/tools para poder bajar links de YouTube y SoundCloud. "
                                + "Nada del sistema se modifica y esa carpeta puede borrarse en cualquier momento.",
                        "Downloads " + names + " (" + SiegeAudioToolchain.approximateSize()
                                + ") into config/siege/tools so YouTube and SoundCloud links can be fetched. "
                                + "Nothing outside that folder is touched and the folder can be deleted at any time."))));
    }

    private void openFolder() {
        try {
            java.nio.file.Files.createDirectories(SiegePersonalPaths.musicDir());
            String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
            String target = SiegePersonalPaths.musicDir().toAbsolutePath().toString();
            List<String> command = os.contains("win")
                    ? List.of("explorer", target)
                    : os.contains("mac") ? List.of("open", target) : List.of("xdg-open", target);
            ProcessBuilder builder = new ProcessBuilder(command);
            // Si el explorador escribe en la salida y nadie la lee, el proceso
            // queda vivo esperando: se descarta explicitamente.
            builder.redirectOutput(ProcessBuilder.Redirect.DISCARD);
            builder.redirectError(ProcessBuilder.Redirect.DISCARD);
            builder.start();
            notify(label("Carpeta abierta. Los .ogg o .wav se copian ahí y se usa ACTUALIZAR.",
                    "Folder opened. .ogg or .wav files go there, then REFRESH."));
        } catch (Exception error) {
            notify(label("No se pudo abrir la carpeta: " + SiegePersonalPaths.musicDir().toAbsolutePath(),
                    "Could not open the folder: " + SiegePersonalPaths.musicDir().toAbsolutePath()));
        }
    }

    private void confirmClear() {
        SiegePersonalMusic.library();
        minecraft.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) {
                SiegePersonalMusic.library().clear();
                SiegePersonalMusic.reload();
                SiegeUiSounds.confirm();
            }
            minecraft.setScreen(this);
        }, Component.literal(label("¿VACIAR TU MÚSICA?", "CLEAR YOUR MUSIC?")),
                Component.literal(label("Se quitan las entradas de la lista. Los archivos de audio de tu carpeta no se borran.",
                        "Entries are removed from the list. Audio files in your folder are not deleted."))));
    }

    private void removeEntry(SiegePersonalTrack track) {
        if (track == null) return;
        SiegePersonalMusic.remove(track.id());
        SiegeUiSounds.back();
        notify(label("Pista quitada de la lista.", "Track removed from the list."));
    }

    /**
     * Escucha la fila sin cambiarla de lugar en la rotacion.
     *
     * La lista muestra temas ya listos: oirlos antes de dejarlos en el menu era
     * imposible sin fijarlos como tema fijo y esperar el arranque.
     */
    private void previewEntry(SiegePersonalTrack track) {
        if (track == null) return;
        int slot = slotOfReady(track);
        if (slot < 0) {
            notify(label("Esa pista todavía no tiene audio reproducible.",
                    "That track has no playable audio yet."));
            return;
        }
        if (SiegeMenuAudio.previewSlot() == slot) {
            SiegeMenuAudio.stopPreview();
            notify(label("Escucha detenida.", "Preview stopped."));
        } else if (SiegeMenuAudio.previewPersonal(slot)) {
            notify(label("Escuchando: " + fit(track.title(), 60), "Listening: " + fit(track.title(), 60)));
        }
        SiegeUiSounds.selection();
    }

    /** Indice de la pista entre las que realmente suenan. */
    private int slotOfReady(SiegePersonalTrack track) {
        List<SiegePersonalTrack> ready = SiegePersonalMusic.readyTracks();
        for (int i = 0; i < ready.size(); i++) {
            if (ready.get(i).id().equals(track.id())) return i;
        }
        return -1;
    }

    private void convertEntry(SiegePersonalTrack track) {
        if (track == null || !track.hasFile()) return;
        if (!SiegePersonalMusic.tools().canConvertFiles()) {
            notify(label("ffmpeg no está instalado.", "ffmpeg is not installed."));
            return;
        }
        if (SiegePersonalMusic.convertExisting(track.fileName())) {
            notify(label("Convirtiendo a WAV…", "Converting to WAV…"));
        }
    }

    /**
     * Atajos de la ficha.
     *
     * Escuchar y reintentar son acciones de lista: el jugador ya tiene las dos
     * manos en el teclado despues de pegar un link. Se usan letras que no
     * escriben en el campo de enlace, y solo cuando el foco no esta en el.
     */
        /** Teclas de la ficha, declaradas una sola vez (5.70). */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {

        boolean typing = linkField != null && linkField.isFocused();
        if (typing && keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            setFocused(null);
            return true;
        }
        List<SiegePersonalTrack> tracks = SiegePersonalMusic.library().tracks();
        if (!typing) {
            SiegeListKeys.Action action = SiegeListKeys.action(keyCode);
            if (action == SiegeListKeys.Action.PREVIOUS || action == SiegeListKeys.Action.NEXT) {
                if (tracks.isEmpty()) return true;
                // Flechas: eligen la pista y la mantienen a la vista. Antes E
                // escuchaba siempre la primera fila de la pagina, no la elegida.
                int base = selectedIndex < 0 ? listOffset : selectedIndex;
                int next = Math.max(0, Math.min(tracks.size() - 1,
                        base + (action == SiegeListKeys.Action.NEXT ? 1 : -1)));
                selectRow(next);
                return true;
            }
            if (action == SiegeListKeys.Action.PAGE_UP || action == SiegeListKeys.Action.PAGE_DOWN
                    || action == SiegeListKeys.Action.FIRST || action == SiegeListKeys.Action.LAST) {
                if (tracks.isEmpty()) return true;
                int next = action == SiegeListKeys.Action.FIRST ? 0
                        : action == SiegeListKeys.Action.LAST ? tracks.size() - 1
                        : (action == SiegeListKeys.Action.PAGE_DOWN ? Math.min(tracks.size() - 1, listOffset + visibleRows)
                        : Math.max(0, listOffset - visibleRows));
                selectRow(next);
                return true;
            }
            if (SiegeListKeys.confirm(keyCode)) {
                if (selectedIndex >= 0 && selectedIndex < tracks.size()) {
                    previewEntry(tracks.get(selectedIndex));
                } else if (!tracks.isEmpty()) {
                    previewEntry(tracks.get(Math.min(tracks.size() - 1, listOffset)));
                }
                return true;
            }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_E) {
                if (!tracks.isEmpty()) previewEntry(tracks.get(Math.min(tracks.size() - 1, listOffset)));
                return true;
            }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_R) {
                retryImports();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** Elige una fila, la deja a la vista y suena el aviso de seleccion. */
    private void selectRow(int index) {
        List<SiegePersonalTrack> tracks = SiegePersonalMusic.library().tracks();
        if (tracks.isEmpty()) return;
        selectedIndex = Math.max(0, Math.min(tracks.size() - 1, index));
        listOffset = SiegeListKeys.reveal(listOffset, selectedIndex, visibleRows);
        lastRevision = "";
        SiegeUiSounds.selection();
    }

    /**
     * Convierte todo lo que falte, de a un archivo.
     *
     * La pantalla no puede lanzar veinte ffmpeg a la vez: el motor de la cola
     * trabaja de a uno. Se encola el primero y, cuando termina, el boton vuelve
     * a estar disponible con el siguiente.
     */
    private void convertAll() {
        java.util.List<SiegePersonalTrack> pending = SiegePersonalMusic.pendingConversions();
        if (pending.isEmpty()) {
            notify(label("No hay archivos para convertir: o son WAV o no están en la carpeta.",
                    "Nothing to convert: files are either WAV already or not in the folder."));
            return;
        }
        if (!SiegePersonalMusic.tools().canConvertFiles()) {
            notify(label("Para convertir hace falta ffmpeg: INSTALAR lo descarga.",
                    "Converting needs ffmpeg: press INSTALL."));
            return;
        }
        if (SiegePersonalMusic.convertAllPending() > 0) {
            notify(label("Convirtiendo " + fit(pending.get(0).title(), 40)
                            + (pending.size() > 1 ? " · quedan " + (pending.size() - 1) : ""),
                    "Converting " + fit(pending.get(0).title(), 40)
                            + (pending.size() > 1 ? " · " + (pending.size() - 1) + " left" : "")));
        } else {
            notify(label("Ya hay una conversión en curso.", "A conversion is already running."));
        }
    }

    private void notify(String message) {
        notice = message;
        noticeUntil = System.currentTimeMillis() + 5_000L;
    }

    private String notice = "";
    private long noticeUntil;
    /** Fila elegida con el teclado o el mouse: -1 cuando no hay ninguna. */
    private int selectedIndex = -1;

    // -------------------------------------------------------------- render

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying();
        SiegeBackgrounds.render(g, width, height, System.currentTimeMillis());
        g.fill(0, 0, width, height, SiegeConfig.highContrast ? 0xD008090B : 0xB008090B);
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, GOLD);

        String detail = SiegeMenuAudio.modeLabel(spanish()) + " · " + SiegePersonalMusic.totalCount()
                + " " + label("EN LISTA", "LISTED");
        SiegeScreenChrome.renderHeader(g, this, panelX + 10, panelY + 7, panelW - 20, detail);

        // Ya no hay renglones de relleno entre el encabezado y el campo. El
        // estado de las herramientas vive en su boton (INSTALAR / ACTUALIZAR) y
        // el de la cola en el pie, que es donde el jugador lo busca.
        renderList(g, mouseX, mouseY);
        renderFooter(g);
        super.render(g, mouseX, mouseY, partialTick);

        SiegeUiSounds.updateHover(children());
    }

    /**
     * Listado unico de la carpeta para todo el cuadro.
     *
     * Antes cada fila llamaba a {@code track.state(...)}, y un tema cuyo nombre
     * guardado no coincide exacto con el archivo lista la carpeta entera: con
     * veinte filas eso son decenas de listados por segundo solo por dibujar. Se
     * arma una vez cada 500 ms y se reutiliza en todas las filas.
     */
    private List<java.nio.file.Path> folderSnapshot() {
        long now = System.currentTimeMillis();
        if (folderSnapshot == null || now - folderSnapshotAt > 500L) {
            folderSnapshotAt = now;
            folderSnapshot = listFolder();
        }
        return folderSnapshot;
    }

    private static List<java.nio.file.Path> listFolder() {
        java.nio.file.Path root = SiegePersonalPaths.musicDir();
        if (root == null || !java.nio.file.Files.isDirectory(root)) return List.of();
        try (var files = java.nio.file.Files.list(root)) {
            return files.filter(java.nio.file.Files::isRegularFile).toList();
        } catch (Exception ignored) {
            return List.of();
        }
    }

    /** Cuantas pistas suenan y cuantas esperan conversion, recalculado con la lista. */
    private int readyCount, waitingCount;

    private void renderList(GuiGraphics g, int mouseX, int mouseY) {
        List<SiegePersonalTrack> tracks = SiegePersonalMusic.library().tracks();
        readyCount = SiegePersonalMusic.readyTracks().size();
        waitingCount = SiegePersonalMusic.pendingConversions().size();
        List<java.nio.file.Path> folder = tracks.isEmpty() ? List.of() : folderSnapshot();
        g.drawString(font, label("LISTA PERSONAL", "PERSONAL LIST"), listX, listY - 11, SiegeTheme.INK, false);
        if (tracks.isEmpty()) {
            g.drawString(font, fit(label(
                            "Sin música agregada. Un enlace de YouTube/SoundCloud arriba, o archivos .ogg/.wav en la carpeta.",
                            "No music yet. A YouTube/SoundCloud link above, or .ogg/.wav files in the folder."),
                    listW), listX, listY + 6, SiegeTheme.MUTED, false);
            return;
        }
        if (tracks.size() > visibleRows) {
            int max = tracks.size() - visibleRows;
            // El rango se ve siempre, no solo con el mouse encima: el jugador
            // que navega con las flechas tambien necesita saber donde esta.
            String range = (listOffset + 1) + "–"
                    + Math.min(tracks.size(), listOffset + visibleRows) + " / " + tracks.size();
            g.drawString(font, range, listX + listW - font.width(range) - 2, listY - 11, SiegeTheme.MUTED, false);
            listOffset = Math.min(listOffset, max);
        }
        int shown = 0;
        for (int i = listOffset; i < tracks.size() && shown < visibleRows; i++, shown++) {
            SiegePersonalTrack track = tracks.get(i);
            int rowY = listY + shown * ROW_HEIGHT;
            boolean hot = mouseX >= listX && mouseX <= listX + listW && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT - 2;
            boolean chosen = i == selectedIndex;
            int readySlot = slotOfReady(track);
            boolean listening = readySlot >= 0 && SiegeMenuAudio.previewSlot() == readySlot;
            g.fill(listX, rowY, listX + listW, rowY + ROW_HEIGHT - 2,
                    listening ? 0xFF1D2A22 : chosen ? 0xFF23282D : hot ? 0xFF171C20 : 0xFF12161A);
            // La fila elegida se marca con un marco, no solo con un tono: en
            // alto contraste un cambio de fondo casi no se distingue.
            if (chosen) SiegeTheme.focusCorners(g, listX, rowY, listW, ROW_HEIGHT - 2, SiegeTheme.FOCUS);
            int accent = switch (track.state(SiegePersonalPaths.musicDir(), folder)) {
                case READY -> SiegeTheme.GREEN;
                case NEEDS_CONVERSION -> SiegeTheme.CYAN;
                case PENDING -> GOLD;
                case MISSING_FILE -> SiegeTheme.ORANGE;
                case INVALID -> SiegeTheme.RED;
            };
            g.fill(listX, rowY, listX + 2, rowY + ROW_HEIGHT - 2, accent);
            String kind = track.hasLink() ? SiegeMusicLink.kindLabel(track.link(), spanish()) : label("LOCAL", "LOCAL");
            String head = track.title() + "  //  " + kind;
            g.drawString(font, fit(head, listW - 230), listX + 7, rowY + 4, SiegeTheme.INK, false);
            String state = stateLabel(track.state(SiegePersonalPaths.musicDir(), folder), spanish());
            String timing = track.durationMs() > 0L ? " · " + formatTime(track.durationMs()) : "";
            g.drawString(font, state + timing, listX + listW - 214, rowY + 4, accent, false);
            // Escuchar se ofrece solo cuando hay algo que suene; el resto de la
            // fila sigue siendo la accion de convertir lo que falta.
            boolean playable = readySlot >= 0;
            String action = listening ? label("DETENER", "STOP")
                    : playable ? label("ESCUCHAR", "LISTEN")
                    : label("QUITAR", "REMOVE");
            g.drawString(font, action, listX + listW - 74, rowY + 4,
                    hot ? SiegeTheme.FOCUS : playable ? SiegeTheme.GREEN : SiegeTheme.MUTED, false);
        }
        renderScrollBar(g);
    }

    /** Etiqueta del estado sin volver a tocar el disco: el estado ya se sabe. */
    private String stateLabel(SiegePersonalTrack.State state, boolean spanish) {
        return switch (state) {
            case READY -> spanish ? "LISTA" : "READY";
            case NEEDS_CONVERSION -> spanish ? "CONVERTIR" : "CONVERT";
            case PENDING -> spanish ? "SIN AUDIO" : "NO AUDIO";
            case MISSING_FILE -> spanish ? "ARCHIVO AUSENTE" : "FILE MISSING";
            case INVALID -> spanish ? "INVÁLIDA" : "INVALID";
        };
    }

    private void renderScrollBar(GuiGraphics g) {
        int total = SiegePersonalMusic.library().tracks().size();
        if (total <= visibleRows) return;
        int thumb = Math.max(10, listH * visibleRows / total);
        int top = listY + (listH - thumb) * listOffset / Math.max(1, total - visibleRows);
        g.fill(listX + listW + 3, listY, listX + listW + 5, listY + listH, 0xFF252A2E);
        g.fill(listX + listW + 3, top, listX + listW + 5, top + thumb, GOLD);
    }

    private void renderFooter(GuiGraphics g) {
        int y = panelY + panelH - 40;
        SiegeAudioImporter.Job job = SiegePersonalMusic.importJob();
        String status;
        int color = SiegeTheme.MUTED;
        int pending = SiegePersonalMusic.queue().pending();
        int failed = SiegePersonalMusic.queue().failed();
        int converting = SiegePersonalMusic.conversionsPending();
        if (job != null && job.running()) {
            status = label("DESCARGANDO", "DOWNLOADING")
                    + (job.percent() >= 0 ? " " + job.percent() + "%" : "…")
                    + (pending > 1 ? label(" · en cola: " + (pending - 1), " · queued: " + (pending - 1)) : "")
                    + " · " + label("no cierres el juego", "do not close the game");
            color = GOLD;
        } else if (failed > 0) {
            // Un fallo concreto no puede quedar escondido detras de un aviso
            // generico: se dice cuantos son y donde reintentar.
            status = label(failed + " descarga(s) fallaron · REINTENTAR FALLIDOS",
                    failed + " download(s) failed · RETRY FAILED");
            color = SiegeTheme.ORANGE;
        } else if (job != null && job.state() == SiegeAudioImporter.State.FAILED) {
            status = label("FALLÓ: ", "FAILED: ") + describeFailure(job.message());
            color = SiegeTheme.RED;
        } else if (converting > 0) {
            status = label("CONVIRTIENDO · quedan " + converting, "CONVERTING · " + converting + " left");
            color = SiegeTheme.CYAN;
        } else if (System.currentTimeMillis() < noticeUntil) {
            status = notice;
            color = SiegeTheme.CYAN;
        } else if (!SiegeUiSounds.silenceHint(spanish()).isEmpty()) {
            // Con el volumen general en cero nada suena y el jugador cree que la
            // pista esta rota: se dice arriba de cualquier otro estado.
            status = SiegeUiSounds.silenceHint(spanish());
            color = SiegeTheme.ORANGE;
        } else {
            SiegeAudioToolchain.Status install = SiegeAudioToolchain.status();
            if (install.busy()) {
                status = SiegeAudioToolchain.describe(spanish());
                color = GOLD;
            } else if (SiegePersonalMusic.tools().canImportLinks()) {
                // Con las herramientas listas el pie no repite lo que ya se ve:
                // dice las teclas que ahorran el mouse.
                status = label("Listo. Flechas eligen · Enter escucha · R reintenta fallidas.",
                        "Ready. Arrows select · Enter plays · R retries failed ones.");
            } else if (install.state() == SiegeAudioToolchain.State.FAILED) {
                status = SiegeAudioToolchain.describe(spanish())
                        + label(" · requiere conexión y reintento",
                        " · check your connection and try again");
                color = SiegeTheme.RED;
            } else {
                status = label("Falta lo necesario para bajar links: INSTALAR lo descarga.",
                        "Links need extra tools: press INSTALL.");
                color = GOLD;
            }
        }
        g.drawString(font, fit(status, panelW - 24), panelX + 10, y, color, false);
        // La ruta completa ocupaba un renglon fijo para algo que ABRIR CARPETA
        // resuelve mejor. En su lugar, el dato que si cambia la decision: cuantas
        // pistas suenan de verdad y cuantas esperan conversion.
        // Se cuelgan del listado que ya se refresca cada medio segundo: dibujar
        // no debe volver a recorrer la carpeta en cada cuadro.
        int ready = readyCount;
        int waiting = waitingCount;
        String summary = ready + label(ready == 1 ? " suena" : " suenan", ready == 1 ? " ready" : " ready")
                + (waiting > 0 ? " · " + waiting + label(" para convertir", " to convert") : "");
        g.drawString(font, fit(summary, panelW - 24), panelX + 10, y + 11, SiegeTheme.MUTED, false);
    }

    private String describeFailure(String message) {
        if (message == null) return "?";
        if (message.contains("yt-dlp") || message.contains("ffmpeg")) {
            return label("faltan yt-dlp y/o ffmpeg en el sistema",
                    "yt-dlp and/or ffmpeg are missing on this system");
        }
        if (message.contains("unsupported")) return label("enlace no compatible", "unsupported link");
        return message;
    }

    /**
     * The hint is recomputed only when the typed text actually changes kind.
     * EditBox#setResponder fires on every keystroke, so rebuilding the
     * Component each time would allocate per character.
     */
    private String lastHintKind = "";

    private void refreshStatus() {
        if (linkField == null || linkField.getValue().isBlank()) {
            if (!lastHintKind.isEmpty()) {
                lastHintKind = "";
                linkField.setHint(Component.literal(label(
                        "Enlace de YouTube o SoundCloud…", "YouTube or SoundCloud link…")));
            }
            return;
        }
        String kind = SiegeMusicLink.kindLabel(linkField.getValue(), spanish());
        if (kind.equals(lastHintKind)) return;
        lastHintKind = kind;
        linkField.setHint(Component.literal(kind));
    }

    // --------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && mouseX >= listX && mouseX <= listX + listW
                && mouseY >= listY && mouseY < listY + listH) {
            int row = (int) ((mouseY - listY) / ROW_HEIGHT);
            int index = listOffset + row;
            List<SiegePersonalTrack> tracks = SiegePersonalMusic.library().tracks();
            if (index < 0 || index >= tracks.size()) return super.mouseClicked(mouseX, mouseY, button);
            SiegePersonalTrack track = tracks.get(index);
            boolean ready = slotOfReady(track) >= 0;
            // La zona de QUITAR queda a la derecha y solo existe cuando la fila
            // no se puede escuchar; si hay audio, ahi dice ESCUCHAR / DETENER.
            if (!ready && mouseX > listX + listW - 90) {
                removeEntry(track);
                return true;
            }
            if (ready) {
                previewEntry(track);
                return true;
            }
            if (track.hasFile()) {
                if (!SiegePersonalMusic.tools().canConvertFiles()) {
                    notify(label("Para convertir este archivo falta ffmpeg: INSTALAR lo descarga.",
                            "Converting this file needs ffmpeg: press INSTALL."));
                    return true;
                }
                convertEntry(track);
                return true;
            }
            // Un link guardado sin audio: se puede reintentar o instalar.
            if (track.hasLink()) {
                if (!SiegePersonalMusic.tools().canImportLinks()) {
                    notify(label("Falta lo necesario para bajar este link: INSTALAR lo descarga.",
                            "Fetching this link needs extra tools: press INSTALL."));
                } else if (SiegePersonalMusic.queue().retry(track.link(), System.currentTimeMillis())) {
                    notify(label("Reintentando la descarga.", "Retrying the download."));
                } else {
                    notify(label("Este link ya está en la cola.", "This link is already in the queue."));
                }
                return true;
            }
        }
        // Clic derecho en la lista: saca la entrada sin tocar el archivo de audio.
        if (button == 1 && mouseX >= listX && mouseX <= listX + listW
                && mouseY >= listY && mouseY < listY + listH) {
            int row = (int) ((mouseY - listY) / ROW_HEIGHT);
            List<SiegePersonalTrack> tracks = SiegePersonalMusic.library().tracks();
            int index = listOffset + row;
            if (index >= 0 && index < tracks.size()) {
                removeEntry(tracks.get(index));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (delta != 0.0D && mouseX >= listX && mouseX <= listX + listW
                && mouseY >= listY && mouseY <= listY + listH) {
            int total = SiegePersonalMusic.library().tracks().size();
            listOffset = Math.max(0, Math.min(Math.max(0, total - visibleRows),
                    listOffset + (delta < 0 ? 1 : -1)));
            lastRevision = "";
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    private String modeLabel() {
        return label("MODO: ", "MODE: ") + SiegeMenuAudio.modeLabel(spanish());
    }

    private String formatTime(long millis) {
        long totalSeconds = Math.max(0L, millis) / 1_000L;
        return String.format(java.util.Locale.ROOT, "%d:%02d", totalSeconds / 60L, totalSeconds % 60L);
    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }

    @Override public void onClose() { SiegeUiSounds.back(); minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
