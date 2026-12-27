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
    private EditBox librarySearch;
    private String libraryQuery = "", pendingLink = "", selectedTrackId;
    private SiegeButton libraryFilterButton, librarySortButton;
    private enum LibraryFilter { ALL, READY, NEEDS_ATTENTION }
    private enum LibrarySort { MANUAL, TITLE, RECENT, STATUS }
    private LibraryFilter libraryFilter = LibraryFilter.ALL;
    private LibrarySort librarySort = LibrarySort.MANUAL;
    private boolean compact;
    /** Franja de la pista en foco: carátula, datos y estado de escucha. */
    private int featureY, featureH;
    private int panelX, panelY, panelW, panelH;
    private int listX, listY, listW, listH;
    private final SiegeSheet emptySheet = new SiegeSheet();
    private int visibleRows;
    /** Hasta donde puede llegar el rango del rotulo sin pisar el boton de la derecha. */
    private int headingRight;
    private int listOffset;
    private SiegeButton toolsButton, queueButton;
    private boolean queueOpen;
    private boolean layoutHasFailures, layoutHasConversions, layoutHasRetired;
    private int layoutCheckTicks;
    private int queueSelected = -1, queueOffset;
    private String queueSelectedJobId;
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
        librarySearch = null;
        libraryFilterButton = librarySortButton = null;
        SiegePersonalMusic.ensureLoaded();
        compact = width < 640 || height < 380;
        int margin = compact ? 7 : Math.max(12, width / 60);
        panelX = margin;
        panelY = SiegeUiLayout.panelTop(compact);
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
                "Mezcla: SIEGE + pistas propias · Sólo personal · Sólo SIEGE. Al cambiar se vuelve a elegir la música.",
                "Mix: SIEGE + personal tracks · Personal only · SIEGE only. Changing mode reselects the music."))));

        int fieldY = panelY + 10;
        int actionsW = compact ? 150 : 186;
        int fieldW = Math.max(80, panelW - 20 - actionsW - 6);
        linkField = addRenderBox(new SiegeField(font, panelX + 10, fieldY, fieldW, 20,
                Component.literal(label("Enlace", "Link"))));
        linkField.setMaxLength(400);
        linkField.setHint(Component.literal(linkHint()));
        linkField.setValue(pendingLink);
        linkField.setResponder(value -> { pendingLink = value; refreshStatus(); });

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
                "Abre la carpeta local de música. Las fuentes originales convertidas se conservan en originals/.",
                "Open the local music folder. Original sources are preserved in originals/ after conversion."))));

        // Los fallos de descarga se reintentan desde aca, sin volver a pegar el
        // link. El boton solo aparece cuando hay algo que reintentar.
        boolean hasFailures = SiegePersonalMusic.queue().failed() > 0;
        SiegeButton retryButton = new SiegeButton(actionX, fieldY + 46, actionsW, 19,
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
        layoutHasFailures = hasFailures;
        layoutHasConversions = hasConversions;
        SiegeButton convertButton = new SiegeButton(actionX, fieldY + 46, actionsW, 19,
                Component.literal(label("CONVERTIR TODO", "CONVERT ALL")), b -> convertAll(),
                SiegeTheme.CYAN).withIcon("overview").setCompactCenter(true);
        convertButton.visible = hasConversions && !hasFailures;
        convertButton.setTooltip(Tooltip.create(Component.literal(label(
                "Convierte de una vez todos los archivos pendientes a un formato reproducible.",
                "Convert all pending files to a playable format in one step."))));
        addRenderableWidget(convertButton);

        int controlsX = panelX + 10;
        int controlsY = fieldY + 24;
        int controlsW = fieldW;
        if (controlsW >= 250) {
            int filterW = Math.max(66, controlsW * 22 / 100);
            int searchW = Math.max(72, controlsW * 46 / 100);
            int sortW = controlsW - searchW - filterW - 8;
            if (sortW < 58) { searchW = Math.max(58, controlsW - filterW - 66 - 8); sortW = controlsW - searchW - filterW - 8; }
            librarySearch = addRenderBox(new SiegeField(font, controlsX, controlsY, searchW, 18,
                    Component.literal(label("Buscar biblioteca", "Search library"))));
            librarySearch.setMaxLength(80);
            librarySearch.setHint(Component.literal(label(compact ? "Título o archivo…" : "Título, archivo o enlace…",
                    compact ? "Title or file…" : "Title, file or link…")));
            librarySearch.setValue(libraryQuery);
            librarySearch.setResponder(value -> { libraryQuery = value; listOffset = 0; selectedIndex = -1; });
            libraryFilterButton = addRenderableWidget(new SiegeButton(controlsX + searchW + 4, controlsY,
                    filterW, 18, Component.literal(libraryFilterLabel()), b -> cycleLibraryFilter(), SiegeTheme.CYAN)
                    .setCompactCenter(true));
            libraryFilterButton.setTooltip(Tooltip.create(Component.literal(label(
                    "Alterna todas, reproducibles o pistas que requieren atención.",
                    "Cycle all tracks, playable tracks or tracks needing attention."))));
            librarySortButton = addRenderableWidget(new SiegeButton(controlsX + searchW + filterW + 8, controlsY,
                    sortW, 18, Component.literal(librarySortLabel()), b -> cycleLibrarySort(), SiegeTheme.GOLD)
                    .setCompactCenter(true));
            librarySortButton.setTooltip(Tooltip.create(Component.literal(label(
                    "Orden manual, alfabético, recientes o por estado. El orden manual se puede mover con Alt y flechas.",
                    "Manual, alphabetical, newest or status order. Manual order can be changed with Alt and arrows."))));
        } else {
            librarySearch = addRenderBox(new SiegeField(font, controlsX, controlsY, controlsW, 18,
                    Component.literal(label("Buscar biblioteca", "Search library"))));
            librarySearch.setMaxLength(80);
            librarySearch.setHint(Component.literal(label(compact ? "Título o archivo…" : "Título, archivo o enlace…",
                    compact ? "Title or file…" : "Title, file or link…")));
            librarySearch.setValue(libraryQuery);
            librarySearch.setResponder(value -> { libraryQuery = value; listOffset = 0; selectedIndex = -1; });
            librarySearch.setTooltip(Tooltip.create(Component.literal(label(
                    "F filtra estado · S cambia orden · Alt+flechas mueve una pista en orden manual.",
                    "F filters state · S changes sorting · Alt+arrows moves a track in manual order."))));
        }

        listX = panelX + 10;
        listW = panelW - 20;
        // El boton de convertir comparte renglon con el rotulo de la lista.
        listY = fieldY + (hasFailures || hasConversions ? 69 : 62);
        headingRight = hasFailures || hasConversions ? actionX - 6 : listX + listW - 2;
        listH = Math.max(ROW_HEIGHT, panelY + panelH - listY - 56);
        // La ficha de la pista en foco abre la lista: la colección deja de ser una
        // tira de nombres y cada pista tiene su carátula, sus datos y su estado.
        featureH = 0;
        featureY = listY;
        if (!compact && listW >= 330 && listH >= 190) {
            featureH = 56;
            listY += featureH + 6;
            listH -= featureH + 6;
        }
        visibleRows = Math.max(1, listH / ROW_HEIGHT);
        layoutHasRetired = SiegePersonalMusic.retiredCount() > 0;
        int footerButtonW = Math.max(1, Math.min(150, (listW - 18) / (layoutHasRetired ? 4 : 3)));
        int footerY = panelY + panelH - 26;
        // Las bajas se pueden reponer: quitar una pista no destruye su archivo.
        if (layoutHasRetired) {
            SiegeButton restore = addRenderableWidget(new SiegeButton(listX + (footerButtonW + 6) * 2, footerY,
                    footerButtonW, 19, Component.literal(footerButtonW >= 118
                            ? label("REPONER BAJAS · ", "RESTORE REMOVED · ") + SiegePersonalMusic.retiredCount()
                            : label("BAJAS · ", "REMOVED · ") + SiegePersonalMusic.retiredCount()),
                    b -> restoreRetired(), GOLD).setCompactCenter(true));
            restore.setTooltip(Tooltip.create(Component.literal(label(
                    "Vuelve a inscribir los archivos que quitaste de la lista y siguen en la carpeta.",
                    "List again the removed files that are still in the folder."))));
        }
        int toolsX = listX + (footerButtonW + 6) * (layoutHasRetired ? 3 : 2);
        SiegeButton toolsButton = new SiegeButton(toolsX, footerY,
                Math.max(1, listX + listW - toolsX), 19,
                Component.literal(toolsButtonLabel()), b -> onToolsButton(), SiegeTheme.GREEN)
                .withIcon("package").setCompactCenter(true);
        this.toolsButton = addRenderableWidget(toolsButton);
        toolsButton.setTooltip(Tooltip.create(Component.literal(label(
                "Instala o actualiza las herramientas de descarga; si ya están listas, vuelve a leer la carpeta.",
                "Install or update download tools; when ready, reload the music folder."))));
        queueButton = addRenderableWidget(new SiegeButton(listX + footerButtonW + 6, footerY, footerButtonW, 19,
                Component.literal(queueButtonLabel()), b -> {
                    queueOpen = !queueOpen;
                    queueSelected = -1; queueOffset = 0; queueSelectedJobId = null;
                    if (queueOpen) selectQueueAt(SiegePersonalMusic.queue().snapshot(), 0);
                    setFocused(null);
                    SiegeUiSounds.click();
                }, SiegeTheme.CYAN).withIcon("overview").setCompactCenter(true));
        queueButton.setTooltip(Tooltip.create(Component.literal(label(
                "Revisar cada descarga, cancelar lo que espera o reintentar un fallo (Q).",
                "Inspect downloads, cancel waiting work or retry one failure (Q)."))));
        SiegeButton clearList = addRenderableWidget(new SiegeButton(listX, footerY, footerButtonW, 19,
                Component.literal(label("VACIAR LISTA", "CLEAR LIST")), b -> confirmClear(), SiegeTheme.RED)
                .withIcon("warning").setCompactCenter(true));
        clearList.setTooltip(Tooltip.create(Component.literal(label(
                "Quita de la biblioteca las pistas personales; pide confirmación antes de borrar.",
                "Remove personal tracks from the library; confirmation is required first."))));
        visibleTracks();
        if (selectedIndex >= 0) listOffset = SiegeListKeys.reveal(listOffset, selectedIndex, visibleRows);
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
        if (SiegePersonalMusic.library().indexOfLink(link) == -2) {
            notify(label("El enlace corresponde a varias pistas; no se eligió ninguna.",
                    "The link matches multiple tracks; none was selected."));
            SiegeUiSounds.warning();
            return;
        }
        if (SiegePersonalMusic.library().isFull()
                && SiegePersonalMusic.library().indexOfLink(link) < 0) {
            notify(label("La lista llegó al máximo de 64 pistas.", "The list reached the 64-track limit."));
            return;
        }
        // El link se recuerda siempre, aunque todavia no se pueda bajar: asi el
        // jugador ve que su pedido quedo anotado y puede completarlo despues.
        boolean remembered = SiegePersonalMusic.addLink("", link);
        boolean stored = SiegePersonalMusic.library().indexOfLink(link) >= 0;
        if (!remembered && !stored) {
            notify(label("No se pudo guardar el enlace; revisar los permisos de la carpeta de configuración.",
                    "The link could not be saved; check permissions on the config folder."));
            return;
        }
        SiegePersonalMusic.tools();
        if (SiegePersonalMusic.toolsChecking()) {
            notify(label("Enlace guardado; comprobando herramientas. Reintenta cuando termine la revisión.",
                    "Link saved; checking tools. Retry when the check finishes."));
            return;
        }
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
        } else if (stored) {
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
        if (++layoutCheckTicks >= 20) {
            layoutCheckTicks = 0;
            boolean failures = SiegePersonalMusic.queue().failed() > 0;
            boolean conversions = !SiegePersonalMusic.pendingConversions().isEmpty();
            boolean retired = SiegePersonalMusic.retiredCount() > 0;
            if (failures != layoutHasFailures || conversions != layoutHasConversions || retired != layoutHasRetired) {
                boolean linkFocused = linkField != null && linkField.isFocused();
                boolean searchFocused = librarySearch != null && librarySearch.isFocused();
                rebuildWidgets();
                setFocused(searchFocused ? librarySearch : linkFocused ? linkField : null);
            }
        }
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
        if (SiegePersonalMusic.libraryReadFailed() || SiegePersonalMusic.folderRefreshFailed()) return label("ACTUALIZAR", "REFRESH");
        SiegePersonalMusic.tools();
        if (SiegePersonalMusic.toolsChecking()) return label("COMPROBANDO", "CHECKING");
        if (SiegePersonalMusic.tools().canImportLinks()) return label("ACTUALIZAR", "REFRESH");
        return label("INSTALAR", "INSTALL");
    }

    private void onToolsButton() {
        SiegeAudioToolchain.Status status = SiegeAudioToolchain.status();
        SiegePersonalMusic.tools();
        if (status.busy()) {
            notify(label("Instalando herramientas…", "Installing tools…"));
            return;
        }
        if (SiegePersonalMusic.toolsChecking() && !SiegePersonalMusic.libraryReadFailed() && !SiegePersonalMusic.folderRefreshFailed()) {
            notify(label("Comprobando yt-dlp y ffmpeg…", "Checking yt-dlp and ffmpeg…"));
            return;
        }
        if (SiegePersonalMusic.libraryReadFailed() || SiegePersonalMusic.folderRefreshFailed() || SiegePersonalMusic.tools().canImportLinks()) {
            SiegePersonalMusic.refreshTools();
            SiegePersonalMusic.reload();
            if (SiegePersonalMusic.libraryReadFailed()) {
                notify(label("No se pudo leer la biblioteca; revisar los permisos y actualizar otra vez.",
                        "Could not read the library; check permissions and refresh again."));
                SiegeUiSounds.warning();
            } else if (SiegePersonalMusic.folderRefreshFailed()) {
                notify(label("No se pudo actualizar la carpeta o guardar la biblioteca; revisar los permisos.",
                        "Could not refresh the folder or save the library; check permissions."));
                SiegeUiSounds.warning();
            } else {
                notify(label("Carpeta releída.", "Folder reloaded."));
                SiegeUiSounds.confirm();
            }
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
            List<String> command = os.startsWith("windows")
                    ? List.of("explorer", target)
                    : (os.contains("mac") || os.startsWith("darwin"))
                    ? List.of("open", target) : List.of("xdg-open", target);
            ProcessBuilder builder = new ProcessBuilder(command);
            // Si el explorador escribe en la salida y nadie la lee, el proceso
            // queda vivo esperando: se descarta explicitamente.
            builder.redirectOutput(ProcessBuilder.Redirect.DISCARD);
            builder.redirectError(ProcessBuilder.Redirect.DISCARD);
            builder.start();
            // Starting the system command does not prove a file manager opened.
            notify(label("Apertura solicitada. Copiar ahí WAV, OGG, MP3, M4A, FLAC, OPUS o AAC y ACTUALIZAR.",
                    "Folder opening requested. Copy WAV, OGG, MP3, M4A, FLAC, OPUS or AAC, then press REFRESH."));
        } catch (Exception error) {
            notify(label("No se pudo abrir la carpeta: " + SiegePersonalPaths.musicDir().toAbsolutePath(),
                    "Could not open the folder: " + SiegePersonalPaths.musicDir().toAbsolutePath()));
        }
    }

    private void confirmClear() {
        SiegePersonalMusic.library();
        minecraft.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) {
                if (SiegePersonalMusic.clearLibrary()) {
                    notify(label("Lista vaciada. Los archivos de audio siguen en la carpeta.",
                            "Playlist cleared. Audio files remain in the folder."));
                    SiegeUiSounds.confirm();
                } else {
                    notify(label("No se pudo guardar el cambio; la lista se conservó.",
                            "Could not save the change; the playlist was preserved."));
                    SiegeUiSounds.warning();
                }
            }
            minecraft.setScreen(this);
        }, Component.literal(label("¿VACIAR LA LISTA PERSONAL?", "CLEAR THE PERSONAL PLAYLIST?")),
                Component.literal(label("Se dan de baja todas las pistas. Los archivos siguen en la carpeta y no regresan solos; REPONER BAJAS los inscribe otra vez.",
                        "Every track is removed. Files stay in the folder and do not come back on their own; RESTORE REMOVED lists them again."))));
    }

    private void restoreRetired() {
        int restored = SiegePersonalMusic.restoreRetired();
        if (restored < 0) {
            SiegeUiSounds.warning();
            notify(label("No se pudo guardar el cambio; las bajas se conservan.",
                    "Could not save the change; removed files are kept."));
            return;
        }
        SiegeUiSounds.confirm();
        notify(restored == 0
                ? label("Los archivos dados de baja ya no están en la carpeta.",
                        "The removed files are no longer in the folder.")
                : label("Pistas repuestas: " + restored + ".", "Tracks restored: " + restored + "."));
        folderSnapshot = null;
        rebuildWidgets();
    }

    private void removeEntry(SiegePersonalTrack track) {
        if (track == null) return;
        if (!SiegePersonalMusic.remove(track.id())) {
            SiegeUiSounds.warning();
            notify(label("No se pudo guardar el cambio; la pista sigue en la lista.",
                    "Could not save the change; the track remains in the list."));
            return;
        }
        SiegeUiSounds.back();
        notify(track.hasFile()
                ? label("Pista dada de baja; su archivo sigue en la carpeta y puede reponerse.",
                        "Track removed; its file stays in the folder and can be restored.")
                : label("Pista quitada de la lista.", "Track removed from the list."));
    }

    /**
     * Escucha la fila sin cambiarla de lugar en la rotacion.
     *
     * La lista muestra temas ya listos: oirlos antes de dejarlos en el menu era
     * imposible sin fijarlos como tema fijo y esperar el arranque.
     */
    private void previewEntry(SiegePersonalTrack track) {
        if (track == null) return;
        if (!isReady(track)) {
            notify(label("Esa pista todavía no tiene audio reproducible.",
                    "That track has no playable audio yet."));
            return;
        }
        int slot = slotOfReady(track);
        if (slot < 0) {
            notify(label("El modo actual excluye la música personal.",
                    "The current mode excludes personal music."));
            return;
        }
        if (SiegeMenuAudio.previewingPersonal(track.id())) {
            SiegeMenuAudio.stopPreview();
            notify(label("Escucha detenida.", "Preview stopped."));
        } else if (SiegeMenuAudio.previewPersonalById(track.id())) {
            notify(label("Escucha solicitada: " + fit(track.title(), Math.max(60, panelW - 170)),
                    "Preview requested: " + fit(track.title(), Math.max(60, panelW - 170))));
        } else {
            notify(label("No se pudo solicitar la escucha.", "Could not request preview."));
        }
        SiegeUiSounds.selection();
    }

    /** Audible slots include bundled tracks in MIX; resolve by durable identity. */
    private int slotOfReady(SiegePersonalTrack track) {
        List<SiegeMenuAudio.Entry> audible = SiegeMenuAudio.audibleEntries();
        for (int i = 0; i < audible.size(); i++) {
            SiegeMenuAudio.Entry entry = audible.get(i);
            if (entry.personal() && track.id().equals(entry.identity())) return i;
        }
        return -1;
    }

    private boolean isReady(SiegePersonalTrack track) {
        for (SiegePersonalTrack ready : SiegePersonalMusic.readyTracks())
            if (ready.id().equals(track.id())) return true;
        return false;
    }

    private void convertEntry(SiegePersonalTrack track) {
        if (track == null || !track.hasFile()) return;
        if (deferForToolProbe()) return;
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
        if (queueOpen) {
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_Q) {
                queueOpen = false; return true;
            }
            List<SiegeImportQueue.Entry> queue = SiegePersonalMusic.queue().snapshot();
            int rows = queueVisibleRows(queue.size());
            reconcileQueueSelection(queue);
            queueOffset = Math.max(0, Math.min(queueOffset, Math.max(0, queue.size() - rows)));
            if (queueSelected >= 0 && (queueSelected < queueOffset || queueSelected >= queueOffset + rows))
                queueOffset = SiegeListKeys.reveal(queueOffset, queueSelected, Math.max(1, rows));
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_UP || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN
                    || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_UP || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN) {
                if (!queue.isEmpty()) {
                    int step = keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_UP ? -1
                            : keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN ? 1
                            : Math.max(1, rows)
                            * (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_UP ? -1 : 1);
                    selectQueueAt(queue, queueSelected < 0 ? queueOffset : queueSelected + step);
                    queueOffset = SiegeListKeys.reveal(queueOffset, queueSelected, Math.max(1, rows));
                }
                return true;
            }
            if ((modifiers & org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL) != 0
                    && keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_C) {
                if (queueSelected >= 0 && queueSelected < queue.size()) {
                    minecraft.keyboardHandler.setClipboard(queue.get(queueSelected).link());
                    notify(label("Enlace de cola copiado.", "Queue link copied."));
                }
                return true;
            }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_DELETE || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE) {
                if (queueSelected >= 0 && queueSelected < queue.size()) {
                    SiegeImportQueue.Entry entry = queue.get(queueSelected);
                    if (SiegePersonalMusic.queue().removeSelected(entry)) notify(label("Trabajo quitado de la cola.", "Queue item removed."));
                    else notify(label("La descarga activa no se puede cancelar.", "The active download cannot be cancelled."));
                }
                return true;
            }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) {
                if (queueSelected >= 0 && queueSelected < queue.size()) {
                    SiegeImportQueue.Entry entry = queue.get(queueSelected);
                    if (entry.state() == SiegeImportQueue.State.FAILED
                            && SiegePersonalMusic.queue().retrySelected(entry, System.currentTimeMillis()))
                        notify(label("Descarga reencolada.", "Download queued again."));
                }
                return true;
            }
            return true;
        }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_Q
                && (linkField == null || !linkField.isFocused())
                && (librarySearch == null || !librarySearch.isFocused())) {
            queueOpen = true; queueSelected = -1; queueOffset = 0; queueSelectedJobId = null;
            selectQueueAt(SiegePersonalMusic.queue().snapshot(), 0);
            setFocused(null);
            return true;
        }
        boolean typing = (linkField != null && linkField.isFocused())
                || (librarySearch != null && librarySearch.isFocused());
        if (typing && keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            setFocused(null);
            return true;
        }
        List<SiegePersonalTrack> tracks = visibleTracks();
        if (!typing) {
            if ((modifiers & org.lwjgl.glfw.GLFW.GLFW_MOD_ALT) != 0
                    && (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_UP || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN)) {
                if (librarySort != LibrarySort.MANUAL || libraryFilter != LibraryFilter.ALL
                        || (librarySearch != null && !librarySearch.getValue().isBlank())) {
                    notify(label("Se reordena con el filtro Todas, la búsqueda vacía y el orden Manual.",
                            "To reorder, use All filter, an empty search and Manual sorting."));
                    return true;
                }
                if (selectedIndex >= 0 && selectedIndex < tracks.size()) {
                    int direction = keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_UP ? -1 : 1;
                    SiegePersonalTrack selected = tracks.get(selectedIndex);
                    if (SiegePersonalMusic.move(selected.id(), direction)) {
                        selectRow(selectedIndex + direction);
                        notify(label("Orden de reproducción actualizado.", "Playlist order updated."));
                    }
                }
                return true;
            }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_F) { cycleLibraryFilter(); return true; }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_S) { cycleLibrarySort(); return true; }
            SiegeListKeys.Action action = SiegeListKeys.action(keyCode, modifiers);
            if (action != SiegeListKeys.Action.NONE) setFocused(null);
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
            if (SiegeListKeys.confirm(keyCode)) SiegeButton.releaseSpent(this);
            if (SiegeListKeys.confirm(keyCode) && getFocused() instanceof SiegeButton)
                return super.keyPressed(keyCode, scanCode, modifiers);
            if (SiegeListKeys.confirm(keyCode) || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_E) {
                if (selectedIndex >= 0 && selectedIndex < tracks.size()) {
                    // Wheel scrolling can leave the durable selection offscreen.
                    // Reveal it first rather than playing an invisible row.
                    if (selectedIndex < listOffset || selectedIndex >= listOffset + visibleRows) {
                        listOffset = SiegeListKeys.reveal(listOffset, selectedIndex, visibleRows);
                        return true;
                    }
                    previewEntry(tracks.get(selectedIndex));
                } else if (!tracks.isEmpty()) {
                    previewEntry(tracks.get(Math.min(tracks.size() - 1, listOffset)));
                }
                return true;
            }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_R) {
                retryImports();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** Queue history can be trimmed or the same link re-enqueued; never keep a numeric slot
     * as the identity of a potentially destructive keyboard action. */
    private void reconcileQueueSelection(List<SiegeImportQueue.Entry> queue) {
        queueSelected = -1;
        if (queueSelectedJobId == null) return;
        for (int i = 0; i < queue.size(); i++) {
            if (queueSelectedJobId.equals(queue.get(i).jobId())) { queueSelected = i; return; }
        }
        queueSelectedJobId = null;
    }

    private void selectQueueAt(List<SiegeImportQueue.Entry> queue, int index) {
        if (queue.isEmpty()) { queueSelected = -1; queueSelectedJobId = null; return; }
        queueSelected = Math.max(0, Math.min(queue.size() - 1, index));
        queueSelectedJobId = queue.get(queueSelected).jobId();
    }

    /** Elige una fila, la deja a la vista y suena el aviso de seleccion. */
    private void selectRow(int index) {
        List<SiegePersonalTrack> tracks = visibleTracks();
        if (tracks.isEmpty()) return;
        selectedIndex = Math.max(0, Math.min(tracks.size() - 1, index));
        selectedTrackId = tracks.get(selectedIndex).id();
        listOffset = SiegeListKeys.reveal(listOffset, selectedIndex, visibleRows);
        SiegeUiSounds.selection();
    }

    private String libraryFilterLabel() {
        return label("FILTRO · ", "FILTER · ") + switch (libraryFilter) {
            case ALL -> label("TODAS", "ALL");
            case READY -> label("LISTAS", "READY");
            case NEEDS_ATTENTION -> label("ATENCIÓN", "ACTION");
        };
    }

    private String librarySortLabel() {
        return label("ORDEN · ", "SORT · ") + switch (librarySort) {
            case MANUAL -> label("MANUAL", "MANUAL");
            case TITLE -> "A–Z";
            case RECENT -> label("RECIENTES", "NEWEST");
            case STATUS -> label("ESTADO", "STATUS");
        };
    }

    private void cycleLibraryFilter() {
        libraryFilter = LibraryFilter.values()[(libraryFilter.ordinal() + 1) % LibraryFilter.values().length];
        if (libraryFilterButton != null) libraryFilterButton.setMessage(Component.literal(libraryFilterLabel()));
        listOffset = 0; selectedIndex = -1; SiegeUiSounds.category();
    }

    private void cycleLibrarySort() {
        librarySort = LibrarySort.values()[(librarySort.ordinal() + 1) % LibrarySort.values().length];
        if (librarySortButton != null) librarySortButton.setMessage(Component.literal(librarySortLabel()));
        listOffset = 0; selectedIndex = -1; SiegeUiSounds.category();
    }

    /** Filter/search/sort projection; the stored playlist order is untouched except by explicit manual moves. */
    private List<SiegePersonalTrack> visibleTracks() {
        List<SiegePersonalTrack> all = SiegePersonalMusic.library().tracks();
        List<java.nio.file.Path> folder = all.isEmpty() ? List.of() : folderSnapshot();
        String query = SiegeOperationsIndex.normalize(librarySearch == null ? "" : librarySearch.getValue());
        List<SiegePersonalTrack> out = new java.util.ArrayList<>();
        for (SiegePersonalTrack track : all) {
            SiegePersonalTrack.State state = track.state(SiegePersonalPaths.musicDir(), folder);
            if (libraryFilter == LibraryFilter.READY && state != SiegePersonalTrack.State.READY) continue;
            if (libraryFilter == LibraryFilter.NEEDS_ATTENTION && state == SiegePersonalTrack.State.READY) continue;
            if (!query.isBlank() && !SiegeOperationsIndex.normalize(track.title() + " " + track.fileName() + " " + track.link())
                    .contains(query)) continue;
            out.add(track);
        }
        java.util.Comparator<SiegePersonalTrack> byTitle = java.util.Comparator.comparing(
                track -> SiegeOperationsIndex.normalize(track.title()));
        switch (librarySort) {
            case MANUAL -> { }
            case TITLE -> out.sort(byTitle.thenComparing(SiegePersonalTrack::id));
            case RECENT -> out.sort(java.util.Comparator.comparingLong(SiegePersonalTrack::addedAt).reversed()
                    .thenComparing(byTitle));
            case STATUS -> out.sort(java.util.Comparator.<SiegePersonalTrack>comparingInt(track -> stateOrder(
                    track.state(SiegePersonalPaths.musicDir(), folder))).thenComparing(byTitle));
        }
        selectedIndex = -1;
        if (selectedTrackId != null) {
            boolean exists = all.stream().anyMatch(track -> selectedTrackId.equals(track.id()));
            if (!exists) selectedTrackId = null;
            else for (int i = 0; i < out.size(); i++) {
                if (selectedTrackId.equals(out.get(i).id())) { selectedIndex = i; break; }
            }
        }
        listOffset = Math.max(0, Math.min(listOffset, Math.max(0, out.size() - visibleRows)));
        return out;
    }

    private static int stateOrder(SiegePersonalTrack.State state) {
        return switch (state) {
            case READY -> 0;
            case PENDING -> 1;
            case NEEDS_CONVERSION -> 2;
            case MISSING_FILE -> 3;
            case INVALID -> 4;
        };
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
            notify(label("No hay archivos compatibles pendientes de conversión.",
                    "There are no supported files waiting for conversion."));
            return;
        }
        if (deferForToolProbe()) return;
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

    private boolean deferForToolProbe() {
        SiegePersonalMusic.tools();
        if (!SiegePersonalMusic.toolsChecking()) return false;
        notify(label("Comprobando herramientas de audio…", "Checking audio tools…"));
        return true;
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
        SiegeScreenChrome.renderDesk(g, width, height, this);
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, GOLD);

        String detail = SiegePersonalMusic.totalCount() + " " + label("EN LISTA", "LISTED");
        SiegeScreenChrome.renderLetterhead(g, this, width, compact ? 78 : 104, width - (compact ? 118 : 150) - 18,
                label("MÚSICA PERSONAL", "PERSONAL MUSIC"), detail, GOLD);

        // Ya no hay renglones de relleno entre el encabezado y el campo. El
        // estado de las herramientas vive en su boton (INSTALAR / ACTUALIZAR) y
        // el de la cola en el pie, que es donde el jugador lo busca.
        renderList(g, mouseX, mouseY);
        renderFooter(g);
        if (queueButton != null) queueButton.setMessage(Component.literal(queueButtonLabel()));
        super.render(g, mouseX, mouseY, partialTick);
        if (queueOpen) renderQueueOverlay(g, mouseX, mouseY);

        SiegeUiSounds.updateHover(children());
        SiegeScreenChrome.renderOverlay(this, g);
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

    private String queueButtonLabel() {
        SiegeImportQueue queue = SiegePersonalMusic.queue();
        int failed = queue.failed();
        return label("COLA " + queue.pending() + (failed == 0 ? "" : " · " + failed + (failed == 1 ? " FALLO" : " FALLOS")),
                "QUEUE " + queue.pending() + (failed == 0 ? "" : " · " + failed + " FAILED"));
    }

    private int queueVisibleRows(int size) {
        int boxH = Math.min(panelH - 32, Math.max(100, 60 + Math.min(8, size) * 22));
        return Math.min(Math.min(8, size), Math.max(0, (boxH - 34) / 22));
    }

    private void renderQueueOverlay(GuiGraphics g, int mouseX, int mouseY) {
        List<SiegeImportQueue.Entry> entries = SiegePersonalMusic.queue().snapshot();
        int boxW = Math.min(panelW - 24, Math.max(260, listW));
        int boxH = Math.min(panelH - 32, Math.max(100, 60 + Math.min(8, entries.size()) * 22));
        int x = panelX + (panelW - boxW) / 2;
        int y = panelY + Math.max(8, (panelH - boxH) / 2);
        g.fill(x - 2, y - 2, x + boxW + 2, y + boxH + 2, 0xEE090806);
        SiegeTheme.panel(g, x, y, boxW, boxH, SiegeTheme.CYAN);
        String title = label("COLA DE DESCARGA", "DOWNLOAD QUEUE");
        g.drawString(font, SiegeTextFit.cutPlain(title, boxW - 16), x + 8, y + 7, SiegeTheme.INK, false);
        g.drawString(font, SiegeTextFit.cutPlain(label("↑↓ mover · RePág/AvPág saltar · Enter reintentar · Supr cancelar · Ctrl+C copiar",
                "↑↓ move · PgUp/Dn jump · Enter retry · Delete cancel · Ctrl+C copy"), boxW - 16),
                x + 8, y + 20, SiegeTheme.MUTED, false);
        if (entries.isEmpty()) {
            g.drawString(font, label("No hay trabajos en cola.", "No queued jobs."), x + 8, y + 39, SiegeTheme.INK, false);
            return;
        }
        int rows = queueVisibleRows(entries.size());
        reconcileQueueSelection(entries);
        queueOffset = Math.max(0, Math.min(queueOffset, entries.size() - rows));
        for (int row = 0; row < rows; row++) {
            int at = queueOffset + row;
            SiegeImportQueue.Entry entry = entries.get(at);
            int ry = y + 34 + row * 22;
            boolean hover = mouseX >= x + 6 && mouseX < x + boxW - 6 && mouseY >= ry && mouseY < ry + 20;
            g.fill(x + 6, ry, x + boxW - 6, ry + 20, hover || at == queueSelected ? 0xFF2F2921 : 0xFF1B1813);
            if (at == queueSelected) SiegeTheme.focusCorners(g, x + 6, ry, boxW - 12, 20, SiegeTheme.FOCUS);
            String status = switch (entry.state()) {
                case WAITING -> entry.dueAt() > System.currentTimeMillis() ? label("ESPERA", "RETRY WAIT") : label("EN COLA", "QUEUED");
                case RUNNING -> label("DESCARGANDO", "DOWNLOADING");
                case DONE -> label("LISTO", "DONE");
                case FAILED -> label("FALLÓ", "FAILED");
            };
            String name = entry.title().isBlank() ? SiegeMusicLink.kindLabel(entry.link(), spanish()) : entry.title();
            String age = entry.state() == SiegeImportQueue.State.WAITING && entry.dueAt() > System.currentTimeMillis()
                    ? " · " + Math.max(1L, (entry.dueAt() - System.currentTimeMillis() + 999L) / 1_000L) + "s"
                    : entry.attempts() > 0 ? " · " + label("intento ", "try ") + entry.attempts() : "";
            String line = status + age + " · " + name + (entry.reason().isBlank() ? "" : " · " + describeFailure(entry.reason(), false));
            g.drawString(font, SiegeTextFit.cutPlain(line, boxW - 22), x + 11, ry + 6,
                    entry.state() == SiegeImportQueue.State.FAILED ? SiegeTheme.ORANGE : SiegeTheme.INK, false);
        }
    }

    /** Hoja de una lista sin estrenar: explica las dos vias para agregar musica. */
    private void renderEmptySheet(GuiGraphics g) {
        int h = listH - 4;
        SiegeDocument.sheet(g, listX, listY, listW, h, SiegeNavigationModel.Section.MEDIA, SiegeTheme.GOLD);
        int x = listX + 14;
        int w = listW - 28;
        SiegePaper.title(g, x, listY + 9, w, label("Lista sin estrenar", "An empty list"),
                label("DOS FORMAS DE AGREGAR MÚSICA", "TWO WAYS TO ADD MUSIC"), SiegeTheme.GOLD);
        emptySheet.set(font, label(
                "1. Pegar un enlace de YouTube o SoundCloud y pulsar AGREGAR Y DESCARGAR.\n\n"
                        + "2. Copiar archivos de audio en la carpeta personal, que se abre con ABRIR CARPETA. "
                        + "Aparecen aquí solos; los que haya que convertir quedan señalados.",
                "1. Paste a YouTube or SoundCloud link and press ADD & DOWNLOAD.\n\n"
                        + "2. Copy audio files into the personal folder, opened with OPEN FOLDER. "
                        + "They appear here on their own; any that need converting are marked."), w)
                .render(g, font, x, listY + 43, w, listY + h - 6, 0, SiegeTheme.GOLD);
    }

    private void renderList(GuiGraphics g, int mouseX, int mouseY) {
        List<SiegePersonalTrack> tracks = visibleTracks();
        readyCount = SiegePersonalMusic.readyTracks().size();
        waitingCount = SiegePersonalMusic.pendingConversions().size();
        List<java.nio.file.Path> folder = tracks.isEmpty() ? List.of() : folderSnapshot();
        if (featureH > 0) renderFeature(g, tracks);
        int labelY = (featureH > 0 ? featureY : listY) - 14;
        g.drawString(font, label("LISTA PERSONAL", "PERSONAL LIST"), listX, labelY, SiegeTheme.INK, false);
        // Duracion total de la lista: el dato que convierte una lista en un registro.
        if (!narrowRows()) {
            long total = 0L;
            for (SiegePersonalTrack each : tracks) total += Math.max(0L, each.durationMs());
            if (total > 0L) {
                String sum = label("TOTAL ", "TOTAL ") + formatTime(total);
                // headingRight ya descuenta el boton de CONVERTIR TODO cuando existe.
                if (headingRight - font.width(sum) > listX + 110)
                    g.drawString(font, sum, headingRight - font.width(sum), listY - 14, SiegeTheme.MUTED, false);
            }
        }
        if (SiegePersonalMusic.duplicateLibraryIds()) {
            g.drawString(font, fit(label("IDs duplicados; biblioteca original conservada. Revisar el archivo.",
                    "Duplicate IDs; original library preserved. Check the file."), listW),
                    listX, listY + 6, SiegeTheme.ORANGE, false);
            return;
        }
        if (SiegePersonalMusic.libraryReadFailed()) {
            g.drawString(font, fit(label("Error al leer biblioteca; revisar los permisos y ACTUALIZAR.",
                    "Library read failed; check permissions and press REFRESH."), listW),
                    listX, listY + 6, SiegeTheme.ORANGE, false);
            return;
        }
        if (tracks.isEmpty()) {
            String empty = SiegePersonalMusic.library().isEmpty()
                    ? label("Sin música agregada. Entra por enlace o al copiar audio en la carpeta personal.",
                            "No music yet. Use a link or copy audio into the personal folder.")
                    : label("Ninguna pista coincide con la búsqueda y el filtro actuales.",
                            "No tracks match the current search and filter.");
            if (!SiegePersonalMusic.library().isEmpty() || listH < 92 || listW < 200) {
                SiegeDocument.sheet(g, listX - 2, listY - 3, listW + 4, listH - 2,
                        SiegeNavigationModel.Section.MEDIA, GOLD);
                int y = listY + 6;
                for (var line : font.split(Component.literal(empty), Math.max(1, listW - 22))) {
                    if (y + font.lineHeight > listY + listH - 6) break;
                    g.drawString(font, line, listX + 11, y, SiegePaper.muted(), false);
                    y += 11;
                }
            } else renderEmptySheet(g);
            return;
        }
        if (tracks.size() > visibleRows) {
            int max = tracks.size() - visibleRows;
            // El rango se ve siempre, no solo con el mouse encima: el jugador
            // que navega con las flechas tambien necesita saber donde esta.
            String range = (listOffset + 1) + "–"
                    + Math.min(tracks.size(), listOffset + visibleRows) + " / " + tracks.size();
            g.drawString(font, range, headingRight - font.width(range), listY - 14, SiegeTheme.MUTED, false);
            listOffset = Math.min(listOffset, max);
        }
        SiegeDocument.sheet(g, listX - 2, listY - 3, listW + 4, visibleRows * ROW_HEIGHT + 4,
                SiegeNavigationModel.Section.MEDIA, GOLD);
        int shown = 0;
        for (int i = listOffset; i < tracks.size() && shown < visibleRows; i++, shown++) {
            SiegePersonalTrack track = tracks.get(i);
            int rowY = listY + shown * ROW_HEIGHT;
            boolean hot = mouseX >= listX && mouseX <= listX + listW && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT - 2;
            boolean chosen = i == selectedIndex;
            boolean listening = SiegeMenuAudio.previewingPersonal(track.id());
            int shade = SiegePaper.dark() ? 0xFFFFFF : 0x4A3A20;
            if (listening || chosen || hot) g.fill(listX, rowY, listX + listW, rowY + ROW_HEIGHT - 2,
                    shade | (listening ? 0x38000000 : chosen ? 0x24000000 : 0x14000000));
            g.fill(listX + 6, rowY + ROW_HEIGHT - 2, listX + listW, rowY + ROW_HEIGHT - 1, SiegePaper.rule());
            // La fila elegida se marca con un marco, no solo con un tono: en
            // alto contraste un cambio de fondo casi no se distingue.
            if (chosen) SiegeTheme.focusCorners(g, listX, rowY, listW, ROW_HEIGHT - 2, SiegePaper.ink());
            int stateTone = switch (track.state(SiegePersonalPaths.musicDir(), folder)) {
                case READY -> SiegeTheme.GREEN;
                case NEEDS_CONVERSION -> SiegeTheme.CYAN;
                case PENDING -> GOLD;
                case MISSING_FILE -> SiegeTheme.ORANGE;
                case INVALID -> SiegeTheme.RED;
            };
            int accent = SiegePaper.tint(stateTone);
            g.fill(listX, rowY, listX + 2, rowY + ROW_HEIGHT - 2, accent);
            // Un archivo de la carpeta dice en qué formato llegó: es el dato que el
            // archivero necesita si hay que convertirlo.
            String kind = track.hasLink() ? SiegeMusicLink.kindLabel(track.link(), spanish()) : localFormat(track);
            // Numero de corte dentro de la carátula: la lista se lee como el
            // indice de una cinta, no como una tabla de nombres de archivo.
            String number = (i + 1 < 10 ? "0" : "") + (i + 1);
            SiegeDocument.cover(g, listX + 5, rowY + 3, ROW_HEIGHT - 6, ROW_HEIGHT - 6,
                    number, track.id() == null ? track.title() : track.id(), stateTone);
            String head = track.title() + " · " + kind;
            int titleRoom = narrowRows() ? listW - 174 : listW >= 520 ? listW - 324 : listW - 252;
            g.drawString(font, fit(narrowRows() ? track.title() : head, titleRoom),
                    listX + 26, rowY + 6, SiegePaper.ink(), false);
            String state = track.ambiguousLegacyFile(SiegePersonalPaths.musicDir(), folder)
                    ? label("NOMBRE AMBIGUO", "AMBIGUOUS NAME")
                    : stateLabel(track.state(SiegePersonalPaths.musicDir(), folder), spanish());
            // Con ancho suficiente la fila se ordena en columnas —estado, duracion,
            // accion— como la caratula de una cinta; en estrecho se apila.
            boolean wide = !narrowRows() && listW >= 520;
            if (wide) {
                String time = track.durationMs() > 0L ? formatTime(track.durationMs()) : "—";
                g.drawString(font, fit(state, 92), listX + listW - 246, rowY + 6, accent, false);
                g.drawString(font, time, listX + listW - 148, rowY + 6, SiegePaper.muted(), false);
            } else {
                String timing = track.durationMs() > 0L ? " · " + formatTime(track.durationMs()) : "";
                // En fila estrecha el titulo pesa mas que la duracion.
                g.drawString(font, narrowRows() ? fit(state, 72) : state + timing,
                        listX + listW - (narrowRows() ? 138 : 214), rowY + 6, accent, false);
            }
            // Escuchar se ofrece solo cuando hay algo que suene; el resto de la
            // fila sigue siendo la accion de convertir lo que falta.
            boolean playable = isReady(track);
            boolean playingPreview = listening && SiegeMenuAudio.currentPersonal(track.id())
                    && SiegeMenuAudio.isActuallyPlaying();
            String action = listening ? (playingPreview ? label("DETENER", "STOP") : label("CANCELAR", "CANCEL"))
                    : playable ? label("ESCUCHAR", "LISTEN")
                    : label("QUITAR", "REMOVE");
            g.drawString(font, action, listX + listW - (narrowRows() ? 60 : 74), rowY + 6,
                    SiegePaper.tint(hot ? SiegeTheme.RED : playable ? SiegeTheme.GREEN : SiegeTheme.MUTED), false);
        }
        renderScrollBar(g);
    }

    /**
     * Ficha de la pista en foco.
     *
     * Antes la colección era una sola tira de filas: para saber qué sonaba, de qué
     * formato venía o cuánto duraba había que leer una fila apretada. La ficha
     * monta la carátula de archivo de esa pista y pone sus datos en dos renglones.
     */
    private void renderFeature(GuiGraphics g, List<SiegePersonalTrack> tracks) {
        SiegeDocument.sheet(g, listX - 2, featureY - 3, listW + 4, featureH + 2,
                SiegeNavigationModel.Section.MEDIA, GOLD);
        int size = Math.max(28, Math.min(featureH - 10, 46));
        int coverX = listX + 6;
        int coverY = featureY + 1 + (featureH - size) / 2;
        if (tracks.isEmpty()) {
            SiegeDocument.cover(g, coverX, coverY, size, size, "—", "vacio", SiegeTheme.MUTED);
            g.drawString(font, fit(label("Sin pista en foco: elige una fila",
                    "No track in focus: pick a row"),
                    listX + listW - (coverX + size + 14)), coverX + size + 8,
                    featureY + featureH / 2 - 4, SiegePaper.muted(), false);
            return;
        }
        int index = selectedIndex >= 0 ? selectedIndex : Math.min(listOffset, tracks.size() - 1);
        index = Math.max(0, Math.min(tracks.size() - 1, index));
        SiegePersonalTrack track = tracks.get(index);
        List<java.nio.file.Path> folder = folderSnapshot();
        SiegePersonalTrack.State state = track.state(SiegePersonalPaths.musicDir(), folder);
        int tone = SiegeDocument.toneFor(track.id() == null ? track.title() : track.id(),
                switch (state) {
                    case READY -> SiegeTheme.GREEN;
                    case NEEDS_CONVERSION -> SiegeTheme.CYAN;
                    case PENDING -> GOLD;
                    case MISSING_FILE -> SiegeTheme.ORANGE;
                    case INVALID -> SiegeTheme.RED;
                });
        SiegeDocument.cover(g, coverX, coverY, size, size, SiegeDocument.monogram(track.title()),
                track.id() == null ? track.title() : track.id(), tone);

        int textX = coverX + size + 9;
        int textW = Math.max(24, listX + listW - 8 - textX);
        // Numero de corte y titulo: lo mismo que muestra la fila, con sitio para leerlo.
        String number = ((index + 1) < 10 ? "0" : "") + (index + 1);
        String head = number + " · " + track.title();
        g.drawString(font, fit(head, textW), textX, featureY + 8, SiegePaper.ink(), false);

        boolean listening = SiegeMenuAudio.previewingPersonal(track.id());
        boolean playing = listening && SiegeMenuAudio.currentPersonal(track.id());
        String stateText = track.ambiguousLegacyFile(SiegePersonalPaths.musicDir(), folder)
                ? label("NOMBRE AMBIGUO", "AMBIGUOUS NAME") : stateLabel(state, spanish());
        String meta = localFormat(track) + " · "
                + (track.durationMs() > 0L ? formatTime(track.durationMs()) : "—") + " · " + stateText;
        g.drawString(font, fit(meta, textW), textX, featureY + 21, SiegePaper.muted(), false);

        // Estado de escucha: la barra dice cuanto lleva la pista en el aire.
        int barY = featureY + featureH - 13;
        int barW = Math.max(20, textW);
        String line = playing
                ? label("● EN EL AIRE", "● ON AIR")
                : listening ? label("PREPARANDO…", "PREPARING…")
                : isReady(track) ? label("LISTA PARA ESCUCHAR", "READY TO LISTEN")
                : label("REQUIERE CONVERSIÓN", "NEEDS CONVERSION");
        g.drawString(font, fit(line, Math.max(24, barW - 58)), textX, barY, SiegePaper.tint(tone), false);
        long elapsed = playing ? SiegeMenuAudio.currentElapsedMs() : 0L;
        long duration = playing ? SiegeMenuAudio.currentDurationMs() : track.durationMs();
        if (playing && duration > 0L) {
            String time = formatTime(elapsed) + " / " + formatTime(duration);
            g.drawString(font, time, textX + barW - font.width(time), barY, SiegePaper.muted(), false);
            int progressW = Math.max(0, barW - font.width(time) - 62);
            if (progressW > 12) {
                g.fill(textX, barY + 8, textX + progressW, barY + 10, SiegePaper.rule());
                int fill = (int) Math.min(progressW, progressW * elapsed / Math.max(1L, duration));
                if (fill > 0) g.fill(textX, barY + 8, textX + fill, barY + 10, SiegePaper.tint(tone));
            }
        } else if (duration > 0L) {
            String time = formatTime(duration);
            g.drawString(font, time, textX + barW - font.width(time), barY, SiegePaper.muted(), false);
        }
    }

    private boolean narrowRows() { return listW < 440; }

    /** Formato del archivo local por su extension, o LOCAL si todavia no tiene uno. */
    private String localFormat(SiegePersonalTrack track) {
        String name = track.fileName();
        int dot = name == null ? -1 : name.lastIndexOf('.');
        if (dot < 0 || dot + 1 >= name.length()) return label("LOCAL", "LOCAL");
        String extension = name.substring(dot + 1).toUpperCase(java.util.Locale.ROOT);
        return extension.length() > 4 ? label("LOCAL", "LOCAL") : extension;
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
        SiegeScreenChrome.renderScroll(g, listX + listW + 4, listY, visibleRows * ROW_HEIGHT - 2,
                listOffset, visibleRows, visibleTracks().size(), GOLD);
    }

    private void renderFooter(GuiGraphics g) {
        int y = panelY + panelH - 51;
        g.fill(listX, y - 5, listX + listW, y - 4, SiegeTheme.RULE);
        SiegeAudioImporter.Job job = SiegePersonalMusic.importJob();
        String status;
        int color = SiegeTheme.MUTED;
        int pending = SiegePersonalMusic.queue().pending();
        int failed = SiegePersonalMusic.queue().failed();
        int converting = SiegePersonalMusic.conversionsPending();
        String selectionWarning = SiegeMenuAudio.selectionWarning(spanish());
        if (SiegePersonalMusic.conversionRecoveryNeeded()) {
            status = label("ORIGINAL CONSERVADO · REVISAR originals/", "ORIGINAL RETAINED · CHECK originals/");
            color = SiegeTheme.ORANGE;
        } else if (SiegePersonalMusic.folderRefreshFailed()) {
            status = label("ERROR DE CARPETA O GUARDADO · ACTUALIZAR", "FOLDER OR SAVE ERROR · REFRESH");
            color = SiegeTheme.ORANGE;
        } else if (job != null && job.running()) {
            if (job.converting()) {
                status = label("NORMALIZANDO AUDIO", "PREPARING AUDIO")
                        + (job.percent() >= 0 ? " " + job.percent() + "%" : "…")
                        + (converting > 0 ? label(" · quedan " + converting, " · " + converting + " queued") : "");
                color = SiegeTheme.CYAN;
            } else {
                status = label("DESCARGANDO", "DOWNLOADING")
                        + (job.percent() >= 0 ? " " + job.percent() + "%" : "…")
                        + (pending > 1 ? label(" · en cola: " + (pending - 1), " · queued: " + (pending - 1)) : "")
                        + " · " + label("no cierres el juego", "do not close the game");
                color = GOLD;
            }
        } else if (failed > 0) {
            // Un fallo concreto no puede quedar escondido detras de un aviso
            // generico: se dice cuantos son y donde reintentar.
            status = label(failed + " descarga(s) fallaron · REINTENTAR FALLIDOS",
                    failed + " download(s) failed · RETRY FAILED");
            color = SiegeTheme.ORANGE;
        } else if (job != null && job.state() == SiegeAudioImporter.State.FAILED) {
            status = label("FALLÓ: ", "FAILED: ") + describeFailure(job.message(), job.converting());
            color = SiegeTheme.RED;
        } else if (!selectionWarning.isEmpty()) {
            status = selectionWarning;
            color = SiegeTheme.ORANGE;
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
            } else {
                SiegePersonalMusic.tools();
                if (SiegePersonalMusic.toolsChecking()) {
                    status = label("COMPROBANDO HERRAMIENTAS DE AUDIO…", "CHECKING AUDIO TOOLS…");
                    color = GOLD;
                } else if (SiegePersonalMusic.tools().canImportLinks()) {
                    status = label("F filtro · S orden · Alt+↑↓ mueve · Enter escucha · R reintenta.",
                            "F filter · S sort · Alt+↑↓ moves · Enter plays · R retries.");
                } else if (install.state() == SiegeAudioToolchain.State.FAILED) {
                    status = SiegeAudioToolchain.describe(spanish())
                            + label(" · requiere conexión y reintento", " · needs a connection and another attempt");
                    color = SiegeTheme.RED;
                } else {
                    status = label("Falta lo necesario para bajar links: INSTALAR lo descarga.",
                            "Links need extra tools: press INSTALL.");
                    color = GOLD;
                }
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
        String summary = (ready == 0 ? label("Ninguna pista lista", "No track ready")
                : ready + label(ready == 1 ? " pista lista" : " pistas listas", ready == 1 ? " track ready" : " tracks ready"))
                + (waiting > 0 ? " · " + waiting + label(" para convertir", " to convert") : "");
        g.drawString(font, fit(summary, panelW - 24), panelX + 10, y + 11, SiegeTheme.MUTED, false);
    }

    /** Motivo de un fallo en palabras. Lo que no se reconoce se muestra tal como llego. */
    private String describeFailure(String message, boolean converting) {
        if (message == null) return "?";
        String lower = message.toLowerCase(java.util.Locale.ROOT);
        if (message.startsWith("timed out")) return label("5 minutos sin avanzar, o media hora en total",
                "5 minutes without progress, or half an hour in total");
        if (lower.contains("no space") || lower.contains("not enough space") || lower.contains("espacio en")
                // ffmpeg sale con el error del sistema: 28 es disco lleno.
                || message.equals("exit 228") || message.equals("exit -28"))
            return label("no queda espacio en el disco", "the disk is full");
        if (message.startsWith("track removed")) return label("la pista se quitó de la lista", "the track was removed");
        if (message.startsWith("ambiguous link")) return label("varias pistas usan ese enlace", "several tracks share that link");
        if (message.startsWith("conversion saved")) return label("convertida; el original no se pudo apartar en originals/",
                "converted; the original could not be moved to originals/");
        if (message.startsWith("conversion not saved")) return label("no se guardó; el original sigue intacto",
                "not saved; the original is untouched");
        if (message.contains("inspect originals/")) return label("guardado dudoso; hay copia en originals/",
                "uncertain save; a copy is in originals/");
        if (message.startsWith("library save"))
            return label("la lista no se pudo guardar; el audio sigue en la carpeta",
                    "the playlist was not saved; the audio is still in the folder");
        if (message.startsWith("exit ") || message.startsWith("no audio") || message.startsWith("unsupported or invalid"))
            return converting ? label("el archivo no contiene audio legible", "the file holds no readable audio")
                    : label("el enlace no entregó audio (privado, retirado o sin conexión)",
                            "the link gave no audio (private, removed or offline)");
        if (message.contains("yt-dlp") || message.contains("ffmpeg")) {
            return label("faltan las herramientas de audio (yt-dlp, ffmpeg)",
                    "the audio tools (yt-dlp, ffmpeg) are missing");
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

    private String linkHint() {
        return compact ? label("Enlace de YouTube…", "YouTube link…")
                : label("Enlace de YouTube o SoundCloud…", "YouTube or SoundCloud link…");
    }

    private void refreshStatus() {
        if (linkField == null) return;
        if (linkField.getValue().isBlank()) {
            if (!lastHintKind.isEmpty()) {
                lastHintKind = "";
                linkField.setHint(Component.literal(linkHint()));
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
        if (queueOpen) {
            List<SiegeImportQueue.Entry> entries = SiegePersonalMusic.queue().snapshot();
            int boxW = Math.min(panelW - 24, Math.max(260, listW));
            int boxH = Math.min(panelH - 32, Math.max(100, 60 + Math.min(8, entries.size()) * 22));
            int x = panelX + (panelW - boxW) / 2;
            int y = panelY + Math.max(8, (panelH - boxH) / 2);
            int row = (int) ((mouseY - (y + 34)) / 22);
            int at = queueOffset + row;
            if (mouseX >= x + 6 && mouseX < x + boxW - 6 && mouseY >= y + 34
                    && row >= 0 && row < queueVisibleRows(entries.size()) && at < entries.size()
                    && (mouseY - (y + 34)) % 22 < 20) {
                SiegeImportQueue.Entry entry = entries.get(at);
                selectQueueAt(entries, at);
                if (button == 1) {
                    if (SiegePersonalMusic.queue().removeSelected(entry)) notify(label("Trabajo quitado de la cola.", "Queue item removed."));
                    else notify(label("La descarga activa no se puede cancelar.", "The active download cannot be cancelled."));
                } else if (entry.state() == SiegeImportQueue.State.FAILED
                        && SiegePersonalMusic.queue().retrySelected(entry, System.currentTimeMillis())) {
                    notify(label("Descarga reencolada.", "Download queued again."));
                }
                return true;
            }
            if (button == 0) queueOpen = false;
            return true;
        }
        if (button == 0 && mouseX >= listX && mouseX <= listX + listW
                && mouseY >= listY && mouseY < listY + listH) {
            int row = (int) ((mouseY - listY) / ROW_HEIGHT);
            List<SiegePersonalTrack> tracks = visibleTracks();
            int index = listOffset + row;
            if (row >= visibleRows || (mouseY - listY) % ROW_HEIGHT >= ROW_HEIGHT - 2
                    || index < 0 || index >= tracks.size()) return super.mouseClicked(mouseX, mouseY, button);
            SiegePersonalTrack track = tracks.get(index);
            setFocused(null);
            selectedTrackId = track.id();
            selectedIndex = index;
            boolean ready = isReady(track);
            // La zona de QUITAR queda a la derecha y solo existe cuando la fila
            // no se puede escuchar; si hay audio, ahi dice ESCUCHAR / DETENER.
            if (!ready && mouseX > listX + listW - (narrowRows() ? 66 : 90)) {
                removeEntry(track);
                return true;
            }
            if (ready) {
                previewEntry(track);
                return true;
            }
            if (track.hasFile() && track.state(SiegePersonalPaths.musicDir(), folderSnapshot())
                    != SiegePersonalTrack.State.MISSING_FILE) {
                if (deferForToolProbe()) return true;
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
                if (deferForToolProbe()) return true;
                if (!SiegePersonalMusic.tools().canImportLinks()) {
                    notify(label("Falta lo necesario para bajar este link: INSTALAR lo descarga.",
                            "Fetching this link needs extra tools: press INSTALL."));
                } else if (SiegePersonalMusic.queue().retry(track.link(), System.currentTimeMillis())
                        || SiegePersonalMusic.importLink(track.title(), track.link())) {
                    notify(label("Reintentando la descarga.", "Retrying the download."));
                } else {
                    notify(label("No se pudo encolar el enlace; revisar la cola o el estado del archivo.",
                            "Could not queue the link; check the queue or the file status."));
                }
                return true;
            }
        }
        // Clic derecho en la lista: saca la entrada sin tocar el archivo de audio.
        if (button == 1 && mouseX >= listX && mouseX <= listX + listW
                && mouseY >= listY && mouseY < listY + listH) {
            int row = (int) ((mouseY - listY) / ROW_HEIGHT);
            List<SiegePersonalTrack> tracks = visibleTracks();
            int index = listOffset + row;
            if (row < visibleRows && (mouseY - listY) % ROW_HEIGHT < ROW_HEIGHT - 2
                    && index >= 0 && index < tracks.size()) {
                removeEntry(tracks.get(index));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (queueOpen) {
            if (!Double.isFinite(delta) || delta == 0.0D) return true;
            List<SiegeImportQueue.Entry> queue = SiegePersonalMusic.queue().snapshot();
            if (!queue.isEmpty()) {
                int rows = Math.max(1, queueVisibleRows(queue.size()));
                queueOffset = Math.max(0, Math.min(Math.max(0, queue.size() - rows),
                        queueOffset + (delta < 0 ? 1 : -1)));
                reconcileQueueSelection(queue);
                if (queueSelected >= 0)
                    selectQueueAt(queue, Math.max(queueOffset, Math.min(queueOffset + rows - 1, queueSelected)));
            }
            return true;
        }
        if (Double.isFinite(delta) && delta != 0.0D && mouseX >= listX && mouseX <= listX + listW
                && mouseY >= listY && mouseY <= listY + listH) {
            int total = visibleTracks().size();
            listOffset = Math.max(0, Math.min(Math.max(0, total - visibleRows),
                    listOffset + (delta < 0 ? 1 : -1)));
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
