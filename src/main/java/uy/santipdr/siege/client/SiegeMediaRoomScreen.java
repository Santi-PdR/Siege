package uy.santipdr.siege.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** SIEGE 5.61 audiovisual room: installed media, scene provenance and visual direction. */
public final class SiegeMediaRoomScreen extends Screen {
    private enum Mode { BUNDLED, MOODS, DVN_AUDIO, VISUALS }

    private final Screen parent;
    private Mode mode = Mode.BUNDLED;
    private int panelX, panelY, panelW, panelH, contentX, contentY, contentW, contentH;
    private int listOffset;
    private boolean compact;
    private SiegeButton playbackModeButton;
    private EditBox referenceSearch;
    private SiegeButton clearSearchButton;
    private String moodQuery = "", audioQuery = "", visualQuery = "";

    public SiegeMediaRoomScreen(Screen parent) {
        super(Component.literal("SIEGE // MEDIA ROOM"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        playbackModeButton = null;
        referenceSearch = null;
        clearSearchButton = null;
        compact = width < 640 || height < 370;
        int margin = compact ? 7 : Math.max(12, width / 80);
        panelX = margin;
        panelY = compact ? 31 : 38;
        panelW = Math.max(1, width - margin * 2);
        panelH = Math.max(1, height - panelY - (compact ? 18 : 24));

        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, compact ? 62 : 88, 19,
                Component.literal(label("VOLVER", "BACK")), b -> onClose(), SiegeTheme.RED).withShortcut("Esc")
                .withIcon("back").setCompactCenter(true));
        back.setTooltip(Tooltip.create(Component.literal(label(
                "Regresa al menú anterior; la reproducción sigue bajo tu control.",
                "Return to the previous screen; playback remains under your control."))));
        SiegeButton gallery = addRenderableWidget(new SiegeButton(Math.max(8, width - (compact ? 78 : 112) - 8), 7,
                compact ? 78 : 112, 19, Component.literal(label("GALERÍA", "GALLERY")),
                b -> minecraft.setScreen(new SiegeSceneScreen(this)), SiegeTheme.BLUE)
                .withIcon("image").setCompactCenter(true));
        gallery.setTooltip(Tooltip.create(Component.literal(label(
                "Abre la galería para fijar una escena o volver a la rotación automática.",
                "Open the gallery to pin a scene or resume automatic rotation."))));

        int tabY = panelY + 41;
        int tabX = panelX + 10;
        int gap = 4;
        int tabW = panelW - 20;
        int count = Mode.values().length;
        int cell = Math.max(34, (tabW - gap * (count - 1)) / count);
        for (int i = 0; i < count; i++) {
            Mode value = Mode.values()[i];
            int x = tabX + i * (cell + gap);
            int w = i == count - 1 ? panelX + panelW - 10 - x : cell;
            SiegeButton tab = addRenderableWidget(new SiegeButton(x, tabY, w, 19,
                    Component.literal(tabLabel(value, w)), b -> switchMode(value), modeAccent(value))
                    .setCompactCenter(true).setSelected(value == mode));
            tab.setTooltip(Tooltip.create(Component.literal(modeDescription(value))));
        }

        contentX = panelX + 10;
        contentY = tabY + 28;
        contentW = panelW - 20;
        contentH = Math.max(80, panelY + panelH - contentY - 10);
        if (mode != Mode.BUNDLED) initReferenceSearch();
        if (mode == Mode.BUNDLED) initBundledControls();
        else if (mode == Mode.MOODS) initMoodControls();
    }

    private void initReferenceSearch() {
        String hint = switch (mode) {
            case MOODS -> label("Buscar ambiente o pista…", "Search mood or track…");
            case DVN_AUDIO -> label("Buscar título, tipo o referencia…", "Search title, type or reference…");
            case VISUALS -> label("Buscar escena o descripción…", "Search scene or description…");
            case BUNDLED -> "";
        };
        referenceSearch = new EditBox(font, contentX + 9, contentY + 4,
                Math.max(40, contentW - 46), 18, Component.literal(label("Filtrar referencias", "Filter references")));
        referenceSearch.setMaxLength(80);
        referenceSearch.setHint(Component.literal(hint));
        referenceSearch.setValue(queryForMode());
        referenceSearch.setTooltip(Tooltip.create(Component.literal(label(
                "Filtra por nombre y descripción; borra el texto para ver todo.",
                "Filter by name and description; clear the text to show everything."))));
        clearSearchButton = addRenderableWidget(new SiegeButton(contentX + contentW - 29, contentY + 4, 20, 18,
                Component.literal("×"), b -> {
                    referenceSearch.setValue("");
                    setFocused(referenceSearch);
                    SiegeUiSounds.click();
                }, SiegeTheme.RED).setCompactCenter(true));
        clearSearchButton.setTooltip(Tooltip.create(Component.literal(label(
                "Borra el filtro de esta pestaña.", "Clear this tab's filter."))));
        clearSearchButton.visible = clearSearchButton.active = !queryForMode().isBlank();
        referenceSearch.setResponder(value -> {
            saveQueryForMode(value);
            listOffset = 0;
            if (clearSearchButton != null) clearSearchButton.visible = clearSearchButton.active = !value.isBlank();
        });
        addRenderableWidget(referenceSearch);
        setInitialFocus(referenceSearch);
    }

    private String queryForMode() {
        return switch (mode) {
            case MOODS -> moodQuery;
            case DVN_AUDIO -> audioQuery;
            case VISUALS -> visualQuery;
            case BUNDLED -> "";
        };
    }

    private void saveQueryForMode(String value) {
        switch (mode) {
            case MOODS -> moodQuery = value;
            case DVN_AUDIO -> audioQuery = value;
            case VISUALS -> visualQuery = value;
            case BUNDLED -> { }
        }
    }

    private boolean matchesReference(String query, String... fields) {
        String normalizedQuery = SiegeOperationsIndex.normalize(query);
        if (normalizedQuery.isBlank()) return true;
        StringBuilder haystack = new StringBuilder();
        for (String field : fields) {
            if (field != null) haystack.append(' ').append(field);
        }
        return SiegeOperationsIndex.normalize(haystack.toString()).contains(normalizedQuery);
    }

    private java.util.List<SiegeMediaReferenceData.Mood> filteredMoods() {
        return SiegeMediaReferenceData.moods().stream()
                .filter(mood -> matchesReference(moodQuery, mood.title(spanish()), mood.purpose(spanish()),
                        mood.bundledTrack(), String.join(" ", mood.referenceTracks())))
                .toList();
    }

    private java.util.List<SiegeMediaReferenceData.Track> filteredTracks() {
        return SiegeMediaReferenceData.dvnTracks().stream()
                .filter(track -> matchesReference(audioQuery, track.title(), track.use().label(spanish()), track.note(spanish())))
                .toList();
    }

    private java.util.List<SiegeMediaReferenceData.Visual> filteredVisuals() {
        return SiegeMediaReferenceData.visualReferences().stream()
                .filter(visual -> matchesReference(visualQuery, visual.title(spanish()), visual.note(spanish()), visual.id()))
                .toList();
    }

    private void switchMode(Mode next) {
        if (mode == next) return;
        mode = next;
        listOffset = 0;
        SiegeUiSounds.category();
        rebuildWidgets();
    }

    private void initBundledControls() {
        int gap = 4;
        int y = contentY + 52;
        int w = Math.max(46, (contentW - gap * 2) / 3);
        SiegeButton previous = addRenderableWidget(new SiegeButton(contentX, y, w, 19, Component.literal(label("ANTERIOR", "PREVIOUS")),
                b -> { SiegeMusic.previousTrack(); SiegeUiSounds.click(); }, SiegeTheme.CYAN)
                .withIcon("back").setCompactCenter(true));
        previous.setTooltip(Tooltip.create(Component.literal(label("Reproduce la pista anterior.", "Play the previous track."))));
        SiegeButton restart = addRenderableWidget(new SiegeButton(contentX + w + gap, y, w, 19, Component.literal(label("REINICIAR", "RESTART")),
                b -> { SiegeMusic.restartTrack(); SiegeUiSounds.click(); }, SiegeTheme.GOLD)
                .withIcon("music").setCompactCenter(true));
        restart.setTooltip(Tooltip.create(Component.literal(label("Vuelve al inicio de la pista actual.", "Restart the current track from the beginning."))));
        SiegeButton next = addRenderableWidget(new SiegeButton(contentX + (w + gap) * 2, y,
                contentX + contentW - (contentX + (w + gap) * 2), 19,
                Component.literal(label("SIGUIENTE", "NEXT")),
                b -> { SiegeMusic.nextTrack(); SiegeUiSounds.click(); }, SiegeTheme.CYAN)
                .withIcon("music").setCompactCenter(true));
        next.setTooltip(Tooltip.create(Component.literal(label("Avanza a la pista siguiente.", "Skip to the next track."))));

        int half = (contentW - gap) / 2;
        playbackModeButton = addRenderableWidget(new SiegeButton(contentX, y + 25, half, 19,
                Component.literal(playbackModeLabel()), b -> togglePlaybackMode(), SiegeTheme.GOLD)
                .withIcon("music").setCompactCenter(true));
        playbackModeButton.setTooltip(Tooltip.create(Component.literal(label(
                "Fija la pista actual o vuelve al orden aleatorio sin repeticiones.",
                "Pin the current track or return to shuffle without repeats."))));
        // 5.63: your own music is one click away from where music is managed.
        SiegeButton personalMusic = addRenderableWidget(new SiegeButton(contentX + half + gap, y + 25, contentX + contentW - (contentX + half + gap), 19,
                Component.literal(label("MIS MÚSICAS", "MY MUSIC")),
                b -> { SiegeUiSounds.confirm(); minecraft.setScreen(new SiegePersonalMusicScreen(this)); },
                SiegeTheme.GREEN).withIcon("music").setCompactCenter(true));
        personalMusic.setTooltip(Tooltip.create(Component.literal(label(
                "Abre tu biblioteca local para agregar, escuchar o retirar pistas propias.",
                "Open your local library to add, preview or remove your own tracks."))));

        int sceneY = y + 72;
        SiegeButton previousScene = addRenderableWidget(new SiegeButton(contentX, sceneY, w, 19,
                Component.literal(label("◀ FONDO", "◀ SCENE")), b -> shiftScene(-1), SiegeTheme.BLUE)
                .withIcon("image").setCompactCenter(true));
        previousScene.setTooltip(Tooltip.create(Component.literal(label(
                "Fija la escena anterior de la galería.", "Pin the previous gallery scene."))));
        SiegeButton autoScene = addRenderableWidget(new SiegeButton(contentX + w + gap, sceneY, w, 19,
                Component.literal(compact ? label("AUTO", "AUTO") : label("ROTACIÓN AUTO", "AUTO ROTATE")),
                b -> { SiegeConfig.selectedScene = -1; SiegeConfig.animatedBackgrounds = true; SiegeConfig.save(); SiegeUiSounds.confirm(); },
                SiegeTheme.GREEN).withIcon("image").setCompactCenter(true));
        autoScene.setTooltip(Tooltip.create(Component.literal(label(
                "Quita el fondo fijado y reanuda la rotación automática.",
                "Unpins the current scene and resumes automatic rotation."))));
        SiegeButton nextScene = addRenderableWidget(new SiegeButton(contentX + (w + gap) * 2, sceneY,
                contentX + contentW - (contentX + (w + gap) * 2), 19,
                Component.literal(label("FONDO ▶", "SCENE ▶")), b -> shiftScene(1), SiegeTheme.BLUE)
                .withIcon("image").setCompactCenter(true));
        nextScene.setTooltip(Tooltip.create(Component.literal(label(
                "Fija la escena siguiente de la galería.", "Pin the next gallery scene."))));
    }

    private void togglePlaybackMode() {
        if (!SiegeMusic.shuffleEnabled()) {
            SiegeMusic.selectTrack(-1);
        } else if (!SiegeMusic.trackNames().isEmpty()) {
            int current = SiegeMusic.currentTrackNumber() - 1;
            SiegeMusic.selectTrack(current >= 0 ? current : 0);
        }
        SiegeUiSounds.confirm();
        if (playbackModeButton != null) playbackModeButton.setMessage(Component.literal(playbackModeLabel()));
    }

    private String playbackModeLabel() {
        if (!SiegeMusic.shuffleEnabled()) {
            return compact ? label("VOLVER A ALEATORIO", "RETURN TO SHUFFLE")
                    : label("PISTA FIJA · VOLVER A ALEATORIO", "PINNED TRACK · RETURN TO SHUFFLE");
        }
        return compact ? label("FIJAR PISTA ACTUAL", "PIN CURRENT TRACK")
                : label("ALEATORIO SIN REPETIR · FIJAR PISTA ACTUAL", "SHUFFLE WITHOUT REPEATS · PIN CURRENT TRACK");
    }

    /** Presets deliberately affect only the scene; music remains under explicit player control. */
    private void initMoodControls() {
        var presets = SiegeMediaPresets.presets();
        if (presets.isEmpty()) return;
        int gap = 4;
        int y = contentY + contentH - 23;
        int cell = Math.max(44, (contentW - gap * (presets.size() - 1)) / presets.size());
        for (int i = 0; i < presets.size(); i++) {
            var preset = presets.get(i);
            int x = contentX + i * (cell + gap);
            int w = i == presets.size() - 1 ? contentX + contentW - x : cell;
            SiegeButton presetButton = addRenderableWidget(new SiegeButton(x, y, w, 19,
                    Component.literal(preset.title(spanish())), b -> {
                        if (SiegeMediaPresets.apply(preset.id())) SiegeUiSounds.confirm();
                        else SiegeUiSounds.back();
                    }, i == 1 ? SiegeTheme.CYAN : (i == 2 ? SiegeTheme.BLUE : SiegeTheme.RED))
                    .withIcon("image").setCompactCenter(true));
            presetButton.setTooltip(Tooltip.create(Component.literal(label(
                    "Fija la escena " + preset.title(true) + "; no cambia tu selección de música.",
                    "Pins the " + preset.title(false) + " scene; your music selection stays unchanged."))));
        }
    }

    private void shiftScene(int direction) {
        int current = SiegeBackgrounds.currentIndex(System.currentTimeMillis());
        SiegeConfig.selectedScene = Math.floorMod(current + direction, SiegeBackgrounds.count());
        SiegeConfig.save();
        SiegeUiSounds.click();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying();
        SiegeBackgrounds.render(g, width, height, System.currentTimeMillis());
        g.fill(0, 0, width, height, SiegeConfig.highContrast ? 0xC9000000 : 0xA0000000);
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, SiegeTheme.CYAN);
        g.drawString(font, fit(label("SALA MULTIMEDIA", "MEDIA ROOM") + " // " + SiegeRuntimeStatus.version(), panelW - 24),
                panelX + 12, panelY + 9, SiegeTheme.INK, false);
        g.drawString(font, fit(label(
                "Música disponible, escenas y dirección audiovisual del frente actual.",
                "Available music, scenes and audiovisual direction for the current front."), panelW - 24),
                panelX + 12, panelY + 21, SiegeTheme.MUTED, false);

        SiegeTheme.panel(g, contentX - 3, contentY - 3, contentW + 6, contentH + 6, modeAccent(mode));
        switch (mode) {
            case BUNDLED -> renderBundled(g);
            case MOODS -> renderMoods(g);
            case DVN_AUDIO -> renderDvnAudio(g);
            case VISUALS -> renderVisuals(g);
        }

        super.render(g, mouseX, mouseY, partialTick);

        if (playbackModeButton != null) playbackModeButton.setMessage(Component.literal(playbackModeLabel()));
        SiegeUiSounds.updateHover(children());
        SiegeScreenChrome.renderOverlay(this, g);
    }

    private void renderBundled(GuiGraphics g) {
        int x = contentX + 9;
        int y = contentY + 8;
        int w = contentW - 18;
        g.drawString(font, fit(label("PISTA: ", "TRACK: ") + SiegeMusic.currentTrackName()
                + "  [" + SiegeMenuAudio.currentOriginLabel(spanish()) + "]", w), x, y, SiegeTheme.GOLD, false);
        y += 12;
        String progress = label("ESTADO: ", "STATE: ") + SiegeMusic.transitionLabel(spanish())
                + " · " + SiegeMusic.currentTrackNumber() + "/" + SiegeMusic.trackCount()
                + " · " + SiegeMusic.currentTimeLabel() + " · " + SiegeMenuAudio.modeLabel(spanish());
        g.drawString(font, fit(progress, w), x, y, SiegeTheme.MUTED, false);
        y += 12;
        g.fill(x, y, x + w, y + 3, 0xFF272C30);
        g.fill(x, y, x + Math.round(w * SiegeMusic.currentProgress()), y + 3, SiegeTheme.GOLD);

        int sceneY = contentY + 105;
        long now = System.currentTimeMillis();
        int scene = SiegeBackgrounds.currentIndex(now);
        String sceneLine = label("ESCENA: ", "SCENE: ") + SiegeBackgrounds.name(scene, spanish())
                + " · " + SiegeBackgrounds.sceneTag(scene, spanish())
                + " · " + SiegeBackgrounds.sourceTag(scene, spanish());
        g.drawString(font, fit(sceneLine, w), x, sceneY, SiegeTheme.CYAN, false);
        String rotationState = SiegeBackgrounds.rotationState(spanish(), now);
        String rotationDetail = SiegeConfig.selectedScene < 0 && SiegeConfig.animatedBackgrounds
                ? SiegeBackgrounds.rotationDetail(spanish(), now) : rotationState;
        g.drawString(font, fit(rotationDetail, w), x, sceneY + 12, SiegeTheme.MUTED, false);

        int listY = contentY + 153;
        if (listY + 10 < contentY + contentH) {
            g.drawString(font, label("PLAYLIST DISPONIBLE EN ESTE BUILD", "PLAYLIST AVAILABLE IN THIS BUILD"), x, listY, SiegeTheme.INK, false);
            int yy = listY + 13;
            for (String name : SiegeMusic.trackNames()) {
                // Personal tracks and SIEGE tracks share one list; origin is part of the entry.
                if (yy + font.lineHeight > contentY + contentH - 6) break;
                g.drawString(font, "• " + name, x, yy,
                        name.equals(SiegeMusic.currentTrackName()) ? SiegeTheme.GOLD : SiegeTheme.MUTED, false);
                yy += 11;
            }
        }
    }

    private void renderMoods(GuiGraphics g) {
        var moods = filteredMoods();
        int x = contentX + 9;
        int y = contentY + 29;
        int w = contentW - 18;
        String heading = label("AMBIENTES OPERACIONALES", "OPERATIONAL MOODS")
                + resultCount(moods.size(), SiegeMediaReferenceData.moods().size());
        g.drawString(font, fit(heading, w), x, y, SiegeTheme.GOLD, false);
        y += 14;
        g.drawString(font, fit(label(
                "Los presets inferiores cambian sólo el fondo; la música siempre queda bajo tu control.",
                "The presets below change only the scene; music always remains under your control."), w),
                x, y, SiegeTheme.MUTED, false);
        y += 20;
        int bottomInset = 31;
        if (moods.isEmpty()) {
            renderNoReferenceMatches(g);
            renderScrollState(g, 0, 0, bottomInset);
            return;
        }
        int visible = visibleReferences();
        int start = Math.min(listOffset, Math.max(0, moods.size() - visible));
        for (int i = start; i < moods.size() && i < start + visible; i++) {
            var mood = moods.get(i);
            g.drawString(font, fit(mood.title(spanish()) + "  //  " + mood.bundledTrack(), w), x, y, SiegeTheme.CYAN, false);
            y += 11;
            g.drawString(font, fit(mood.purpose(spanish()), w), x + 8, y, SiegeTheme.MUTED, false);
            y += 11;
            g.drawString(font, fit(label("REFERENCIAS: ", "REFERENCES: ") + String.join(" · ", mood.referenceTracks()), w),
                    x + 8, y, SiegeTheme.GOLD, false);
            y += 17;
        }
        renderScrollState(g, moods.size(), visible, bottomInset);
    }

    private void renderDvnAudio(GuiGraphics g) {
        var tracks = filteredTracks();
        int x = contentX + 9;
        int y = contentY + 29;
        int w = contentW - 18;
        String heading = label("MÚSICA / REFERENCIAS QUE ENCAJAN CON SIEGE", "MUSIC / REFERENCES THAT FIT SIEGE")
                + resultCount(tracks.size(), SiegeMediaReferenceData.dvnTracks().size());
        g.drawString(font, fit(heading, w), x, y, SiegeTheme.GOLD, false);
                x, y, SiegeTheme.GOLD, false);
        y += 14;
        g.drawString(font, fit(label(
                "Separa las pistas instaladas, las incorporaciones aprobadas y otras referencias. Las opcionales sólo aparecen cuando existe su master preparado.",
                "Separates installed tracks, approved additions and other references. Optional additions appear only when a prepared master exists."), w),
                x, y, SiegeTheme.MUTED, false);
        y += 18;
        int visible = visibleReferences();
        if (tracks.isEmpty()) {
            renderNoReferenceMatches(g);
            renderScrollState(g, 0, 0, 0);
            return;
        }
        int start = Math.min(listOffset, Math.max(0, tracks.size() - visible));
        for (int i = start; i < tracks.size() && i < start + visible; i++) {
            var track = tracks.get(i);
            g.drawString(font, fit(track.title() + "  //  " + track.use().label(spanish()), w), x, y, SiegeTheme.CYAN, false);
            y += 11;
            g.drawString(font, fit(track.note(spanish()), w), x + 8, y, SiegeTheme.MUTED, false);
            y += 14;
        }
        renderScrollState(g, tracks.size(), visible, 0);
    }

    private void renderVisuals(GuiGraphics g) {
        var visuals = filteredVisuals();
        int x = contentX + 9;
        int y = contentY + 29;
        int w = contentW - 18;
        String heading = label("DIRECCIÓN DE FONDOS DVN / SIEGE", "DVN / SIEGE BACKGROUND DIRECTION")
                + resultCount(visuals.size(), SiegeMediaReferenceData.visualReferences().size());
        g.drawString(font, fit(heading, w), x, y, SiegeTheme.BLUE, false);
        y += 15;
        g.drawString(font, fit(label(
                "Se distinguen las capturas oficiales, tratamientos SIEGE y escenas de archivo.",
                "Official captures, SIEGE treatments and archive scenes stay explicitly distinct."), w),
                x, y, SiegeTheme.MUTED, false);
        y += 20;
        int visible = visibleReferences();
        if (visuals.isEmpty()) {
            renderNoReferenceMatches(g);
            renderScrollState(g, 0, 0, 0);
            return;
        }
        int start = Math.min(listOffset, Math.max(0, visuals.size() - visible));
        for (int i = start; i < visuals.size() && i < start + visible; i++) {
            var visual = visuals.get(i);
            g.drawString(font, fit(visual.title(spanish()), w), x, y, SiegeTheme.GOLD, false);
            y += 11;
            g.drawString(font, fit(visual.note(spanish()), w), x + 8, y, SiegeTheme.MUTED, false);
            y += 16;
        }
        renderScrollState(g, visuals.size(), visible, 0);
    }

    private String resultCount(int matches, int total) {
        return label(" · " + matches + "/" + total + " resultados",
                " · " + matches + "/" + total + " results");
    }

    private void renderNoReferenceMatches(GuiGraphics g) {
        String title = label("SIN COINCIDENCIAS", "NO MATCHES");
        String detail = label("Borra o cambia el filtro para volver a ver todas las referencias.",
                "Clear or change the filter to see all references again.");
        g.drawString(font, title, contentX + 9, contentY + 54, SiegeTheme.GOLD, false);
        g.drawString(font, fit(detail, contentW - 18), contentX + 9, contentY + 67, SiegeTheme.MUTED, false);
    }

    private void renderScrollState(GuiGraphics g, int total, int visible, int bottomInset) {
        if (total <= visible) return;
        int max = Math.max(0, total - visible);
        int current = Math.min(listOffset, max);
        String text = (current + 1) + "–" + Math.min(total, current + visible) + " / " + total
                + " · " + label("flechas o rueda", "arrows or wheel");
        String currentTitle = currentReferenceTitle();
        int titleWidth = Math.max(0, contentW - 18 - font.width(text) - 8);
        if (!currentTitle.isEmpty() && titleWidth > 24) {
            text = SiegeTextFit.cutPlain(currentTitle, titleWidth) + "   " + text;
        }
        g.drawString(font, text, contentX + 9, contentY + contentH - 11 - bottomInset, SiegeTheme.MUTED, false);
    }

    /**
     * Teclado de la Sala de Medios: flechas para recorrer, AvPag/RePag para
     * saltar, Inicio/Fin para los extremos.
     *
     * Con la rueda se podia bajar, pero la lista no decia donde estabas parado
     * despues de moverte con el teclado. Ahora el pie tambien nombra la referencia
     * elegida, que es lo que se mira al comparar musica con SIEGE.
     */
        /** Teclas de la ficha, declaradas una sola vez (5.70). */
    @Override
    public boolean charTyped(char character, int modifiers) {
        if (SiegeTypeAhead.typed(this, referenceSearch, character)) return true;
        return super.charTyped(character, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Mientras se escribe, las flechas y Home/End editan el filtro; Escape
        // devuelve el foco a la lista sin cerrar la Sala Multimedia.
        if (referenceSearch != null && referenceSearch.isFocused()) {
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
                setFocused(null);
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        SiegeListKeys.Action action = SiegeListKeys.action(keyCode);
        if (action == SiegeListKeys.Action.NONE) return super.keyPressed(keyCode, scanCode, modifiers);
        int total = referenceCount();
        if (total <= 0) return true;
        int visible = Math.max(1, Math.min(total, visibleReferences()));
        int maxOffset = Math.max(0, total - visible);
        listOffset = SiegeListKeys.apply(listOffset, maxOffset, action, visible);
        return true;
    }

    /** Cuantas referencias tiene la pestaña abierta. */
    private int referenceCount() {
        return switch (mode) {
            case MOODS -> filteredMoods().size();
            case DVN_AUDIO -> filteredTracks().size();
            case VISUALS -> filteredVisuals().size();
            case BUNDLED -> 0;
        };
    }

    /** Cuantas filas entran en la pestaña abierta, con el mismo calculo del dibujo. */
    private int visibleReferences() {
        return switch (mode) {
            // Mismos carriles de cabecera, pie y alto de fila que cada render;
            // el offset debe terminar en la ultima pagina completa visible.
            case MOODS -> Math.max(1, (contentH - 105) / 39);
            case DVN_AUDIO -> Math.max(1, (contentH - 72) / 25);
            case VISUALS -> Math.max(1, (contentH - 75) / 27);
            case BUNDLED -> 1;
        };
    }

    /** Titulo de la referencia que el jugador tiene bajo la ventana. */
    private String currentReferenceTitle() {
        if (listOffset < 0) return "";
        return switch (mode) {
            case MOODS -> {
                var matches = filteredMoods();
                int maximum = Math.max(0, matches.size() - Math.max(1, Math.min(matches.size(), visibleReferences())));
                int start = Math.min(listOffset, maximum);
                yield start < matches.size() ? matches.get(start).title(spanish()) : "";
            }
            // Track.title() no lleva idioma: el nombre de la obra es el mismo.
            case DVN_AUDIO -> {
                var matches = filteredTracks();
                int maximum = Math.max(0, matches.size() - Math.max(1, Math.min(matches.size(), visibleReferences())));
                int start = Math.min(listOffset, maximum);
                yield start < matches.size() ? matches.get(start).title() : "";
            }
            case VISUALS -> {
                var matches = filteredVisuals();
                int maximum = Math.max(0, matches.size() - Math.max(1, Math.min(matches.size(), visibleReferences())));
                int start = Math.min(listOffset, maximum);
                yield start < matches.size() ? matches.get(start).title(spanish()) : "";
            }
            case BUNDLED -> "";
        };
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (mode == Mode.BUNDLED || mouseX < contentX || mouseX > contentX + contentW
                || mouseY < contentY + 58 || mouseY > contentY + contentH) {
            return super.mouseScrolled(mouseX, mouseY, delta);
        }
        int total = referenceCount();
        if (total <= 0) return true;
        int maxOffset = Math.max(0, total - Math.max(1, Math.min(total, visibleReferences())));
        listOffset = Math.max(0, Math.min(maxOffset, listOffset + (delta < 0 ? 1 : -1)));
        return true;
    }

    private String tabLabel(Mode value, int width) {
        String full = modeLabel(value);
        if (font.width(full) <= Math.max(8, width - 12)) return full;
        return switch (value) {
            case BUNDLED -> label("ACTUAL", "CURRENT");
            case MOODS -> label("AMBI.", "MOODS");
            case DVN_AUDIO -> label("MÚSICA", "MUSIC");
            case VISUALS -> "BG";
        };
    }

    private String modeDescription(Mode value) {
        return switch (value) {
            case BUNDLED -> label("Pista actual, progreso y escena activa del menú.",
                    "Current track, playback progress and active menu scene.");
            case MOODS -> label("Ambientes y referencias; los presets cambian solo el fondo.",
                    "Moods and references; presets change only the background.");
            case DVN_AUDIO -> label("Referencias musicales DVN y su disponibilidad en este build.",
                    "DVN music references and their availability in this build.");
            case VISUALS -> label("Origen y tipo de cada referencia visual, sin mezclar archivo y material oficial.",
                    "Source and type of each visual reference, keeping archive and official material distinct.");
        };
    }

    private String modeLabel(Mode value) {
        return switch (value) {
            case BUNDLED -> label("ACTUAL", "CURRENT");
            case MOODS -> label("AMBIENTES", "MOODS");
            case DVN_AUDIO -> label("MÚSICA / REF.", "MUSIC / REF.");
            case VISUALS -> label("VISUALES", "VISUALS");
        };
    }

    private int modeAccent(Mode value) {
        return switch (value) {
            case BUNDLED -> SiegeTheme.CYAN;
            case MOODS -> SiegeTheme.GREEN;
            case DVN_AUDIO -> SiegeTheme.GOLD;
            case VISUALS -> SiegeTheme.BLUE;
        };
    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }

    @Override public void onClose() { SiegeUiSounds.back(); minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
