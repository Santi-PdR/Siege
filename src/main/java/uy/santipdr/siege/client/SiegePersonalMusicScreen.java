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

        addRenderableWidget(new SiegeButton(8, 7, compact ? 62 : 88, 19,
                Component.literal(label("VOLVER", "BACK")), b -> onClose(), SiegeTheme.RED)
                .withIcon("back").setCompactCenter(true));

        int modeW = compact ? 118 : 150;
        SiegeButton modeButton = addRenderableWidget(new SiegeButton(width - modeW - 8, 7, modeW, 19,
                Component.literal(modeLabel()), b -> {
                    SiegeMenuAudio.cycleMode();
                    b.setMessage(Component.literal(modeLabel()));
                    SiegeUiSounds.confirm();
                }, SiegeTheme.CYAN).withIcon("music").setCompactCenter(true));
        modeButton.setTooltip(Tooltip.create(Component.literal(label(
                "Mezcla: SIEGE + tus pistas · Solo personal · Solo SIEGE. Cambia al instante, sin reiniciar la música.",
                "Mix: SIEGE + your tracks · Personal only · SIEGE only. Applies instantly without restarting music."))));

        int fieldY = panelY + 46;
        int actionsW = compact ? 150 : 186;
        int fieldW = Math.max(80, panelW - 20 - actionsW - 6);
        linkField = addRenderBox(new EditBox(font, panelX + 10, fieldY, fieldW, 20,
                Component.literal(label("Enlace", "Link"))));
        linkField.setMaxLength(400);
        linkField.setHint(Component.literal(label(
                "Pegá un link de YouTube o SoundCloud…", "Paste a YouTube or SoundCloud link…")));
        linkField.setResponder(value -> refreshStatus());

        int actionX = panelX + 10 + fieldW + 6;
        addRenderableWidget(new SiegeButton(actionX, fieldY, actionsW, 20,
                Component.literal(label("AGREGAR Y DESCARGAR", "ADD & DOWNLOAD")), b -> submitLink(), GOLD)
                .withIcon("music").setCompactCenter(true));
        addRenderableWidget(new SiegeButton(actionX, fieldY + 23, actionsW, 20,
                Component.literal(label("ABRIR CARPETA", "OPEN FOLDER")), b -> {
                    SiegeUiSounds.click();
                    openFolder();
                }, SiegeTheme.BLUE).withIcon("package").setCompactCenter(true));

        listX = panelX + 10;
        listW = panelW - 20;
        listY = fieldY + 50;
        listH = Math.max(40, panelY + panelH - listY - 34);
        visibleRows = Math.max(1, listH / ROW_HEIGHT);
        addRenderableWidget(new SiegeButton(listX, panelY + panelH - 26, Math.min(150, listW / 2), 19,
                Component.literal(label("ACTUALIZAR", "REFRESH")), b -> {
                    SiegePersonalMusic.refreshTools();
                    SiegePersonalMusic.reload();
                    SiegeUiSounds.confirm();
                }, SiegeTheme.GREEN).withIcon("overview").setCompactCenter(true));
        addRenderableWidget(new SiegeButton(listX + Math.min(150, listW / 2) + 6, panelY + panelH - 26,
                Math.min(150, listW / 2), 19,
                Component.literal(label("VACIAR LISTA", "CLEAR LIST")), b -> confirmClear(), SiegeTheme.RED)
                .withIcon("warning").setCompactCenter(true));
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
            notify(label("Pegá un enlace primero.", "Paste a link first."));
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
        // The link is always remembered, even when audio cannot be prepared yet.
        SiegePersonalMusic.addLink("", link);
        if (SiegePersonalMusic.importRunning()) {
            notify(label("Ya hay una descarga en curso.", "A download is already running."));
            return;
        }
        if (!SiegePersonalMusic.tools().canImportLinks()) {
            notify(label("Enlace guardado. Falta yt-dlp/ffmpeg para bajar el audio: mirá la ayuda de abajo.",
                    "Link saved. yt-dlp/ffmpeg are missing to fetch the audio: see the help below."));
            return;
        }
        if (SiegePersonalMusic.importLink("", link)) {
            notify(label("Descargando… podés seguir usando el menú.",
                    "Downloading… you can keep using the menu."));
            if (linkField != null) linkField.setValue("");
        } else {
            notify(label("No se pudo iniciar la descarga.", "The download could not start."));
        }
    }

    private void openFolder() {
        try {
            java.nio.file.Files.createDirectories(SiegePersonalPaths.musicDir());
            String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
            String target = SiegePersonalPaths.musicDir().toAbsolutePath().toString();
            List<String> command = os.contains("win")
                    ? List.of("explorer", target)
                    : os.contains("mac") ? List.of("open", target) : List.of("xdg-open", target);
            new ProcessBuilder(command).start();
            notify(label("Carpeta abierta. Copiá tus .ogg o .wav ahí y usá ACTUALIZAR.",
                    "Folder opened. Copy your .ogg or .wav files there and press REFRESH."));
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

    private void notify(String message) {
        notice = message;
        noticeUntil = System.currentTimeMillis() + 5_000L;
    }

    private String notice = "";
    private long noticeUntil;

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

        g.drawString(font, fit(label("TU MÚSICA · PERFIL PERSONAL", "YOUR MUSIC · PERSONAL PROFILE") + " // " + SiegeRuntimeStatus.version(),
                        panelW - 24), panelX + 10, panelY + 29, GOLD, false);
        String toolsLine = label("Herramientas: ", "Tools: ") + SiegePersonalMusic.tools().label(spanish());
        g.drawString(font, fit(toolsLine, panelW - 24), panelX + 10, panelY + 39, SiegeTheme.MUTED, false);

        renderList(g, mouseX, mouseY);
        renderFooter(g);
        super.render(g, mouseX, mouseY, partialTick);
        SiegeUiSounds.updateHover(children());
    }

    private void renderList(GuiGraphics g, int mouseX, int mouseY) {
        List<SiegePersonalTrack> tracks = SiegePersonalMusic.library().tracks();
        g.drawString(font, label("LISTA PERSONAL", "PERSONAL LIST"), listX, listY - 11, SiegeTheme.INK, false);
        if (tracks.isEmpty()) {
            g.drawString(font, fit(label(
                            "Todavía no agregaste música. Pegá un enlace de YouTube/SoundCloud arriba, o copiá archivos .ogg/.wav en la carpeta.",
                            "No music yet. Paste a YouTube/SoundCloud link above, or copy .ogg/.wav files into the folder."),
                    listW), listX, listY + 6, SiegeTheme.MUTED, false);
            return;
        }
        if (tracks.size() > visibleRows && mouseX >= listX && mouseX <= listX + listW
                && mouseY >= listY && mouseY <= listY + listH) {
            int max = tracks.size() - visibleRows;
            g.drawString(font, label("RUEDA: ", "WHEEL: ") + (listOffset + 1) + "–"
                            + Math.min(tracks.size(), listOffset + visibleRows) + " / " + tracks.size(),
                    listX + listW - 96, listY - 11, SiegeTheme.MUTED, false);
            listOffset = Math.min(listOffset, max);
        }
        int shown = 0;
        for (int i = listOffset; i < tracks.size() && shown < visibleRows; i++, shown++) {
            SiegePersonalTrack track = tracks.get(i);
            int rowY = listY + shown * ROW_HEIGHT;
            boolean hot = mouseX >= listX && mouseX <= listX + listW && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT - 2;
            g.fill(listX, rowY, listX + listW, rowY + ROW_HEIGHT - 2, hot ? 0xFF171C20 : 0xFF12161A);
            int accent = switch (track.state(SiegePersonalPaths.musicDir())) {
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
            String state = track.stateLabel(SiegePersonalPaths.musicDir(), spanish());
            String timing = track.durationMs() > 0L ? " · " + formatTime(track.durationMs()) : "";
            g.drawString(font, state + timing, listX + listW - 214, rowY + 4, accent, false);
            g.drawString(font, label("QUITAR", "REMOVE"), listX + listW - 74, rowY + 4,
                    hot ? SiegeTheme.FOCUS : SiegeTheme.MUTED, false);
        }
        renderScrollBar(g);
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
        if (job != null && job.running()) {
            status = label("DESCARGANDO", "DOWNLOADING")
                    + (job.percent() >= 0 ? " " + job.percent() + "%" : "…")
                    + " · " + label("no cierres el juego", "do not close the game");
            color = GOLD;
        } else if (job != null && job.state() == SiegeAudioImporter.State.FAILED) {
            status = label("FALLÓ: ", "FAILED: ") + describeFailure(job.message());
            color = SiegeTheme.RED;
        } else if (System.currentTimeMillis() < noticeUntil) {
            status = notice;
            color = SiegeTheme.CYAN;
        } else {
            status = SiegePersonalMusic.tools().canImportLinks()
                    ? label("Listo: los enlaces se descargan a tu carpeta personal.",
                    "Ready: links are downloaded into your personal folder.")
                    : label("Sin yt-dlp/ffmpeg: podés agregar enlaces y copiar archivos .ogg/.wav a mano.",
                    "Without yt-dlp/ffmpeg: you can add links and copy .ogg/.wav files manually.");
        }
        g.drawString(font, fit(status, panelW - 24), panelX + 10, y, color, false);
        String folder = label("Carpeta: ", "Folder: ") + SiegePersonalPaths.musicDir().toAbsolutePath();
        g.drawString(font, fit(folder, panelW - 24), panelX + 10, y + 11, SiegeTheme.MUTED, false);
        g.drawString(font, fit(label(
                        "Sólo se reproduce audio que exista en disco. Agregar un enlace no crea una entrada muda.",
                        "Only audio that exists on disk is played. Adding a link never creates a silent entry."),
                panelW - 24), panelX + 10, y + 22, SiegeTheme.MUTED, false);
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
                        "Pegá un link de YouTube o SoundCloud…", "Paste a YouTube or SoundCloud link…")));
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
            if (index >= 0 && index < tracks.size() && mouseX > listX + listW - 90) {
                removeEntry(tracks.get(index));
                return true;
            }
            if (index >= 0 && index < tracks.size()) {
                SiegePersonalTrack track = tracks.get(index);
                if (track.hasFile() && !track.fileName().toLowerCase(java.util.Locale.ROOT).endsWith(".wav")
                        && SiegePersonalMusic.tools().canConvertFiles()) {
                    convertEntry(track);
                    return true;
                }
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

    private String fit(String text, int px) {
        if (text == null || px <= 0) return "";
        if (font.width(text) <= px) return text;
        return font.plainSubstrByWidth(text, Math.max(1, px - font.width("…"))) + "…";
    }

    private boolean spanish() { return minecraft != null && minecraft.getLanguageManager().getSelected().startsWith("es_"); }
    private String label(String es, String en) { return spanish() ? es : en; }

    @Override public void onClose() { SiegeUiSounds.back(); minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
