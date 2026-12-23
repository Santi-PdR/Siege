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
    private SiegeButton scopeButton;
    private EditBox referenceSearch;
    private SiegeMediaReferenceData.Use useFilter;
    private enum VisualScope { ALL, ROTATION, CONCEPTS }
    private VisualScope visualScope = VisualScope.ALL;
    private int selectedReference = -1;
    private String mediaNotice = "";
    private long mediaNoticeUntil;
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
        scopeButton = null;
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
        int total = referenceCount();
        listOffset = Math.max(0, Math.min(listOffset, Math.max(0, total - visibleReferences())));
        if (selectedReference >= total) selectedReference = total - 1;
        if (selectedReference >= 0)
            listOffset = SiegeListKeys.reveal(listOffset, selectedReference, visibleReferences());
    }

    private void initReferenceSearch() {
        String hint = switch (mode) {
            case MOODS -> label("Buscar ambiente o pista…", "Search mood or track…");
            case DVN_AUDIO -> label("Buscar título, tipo o referencia…", "Search title, type or reference…");
            case VISUALS -> label("Buscar escena o descripción…", "Search scene or description…");
            case BUNDLED -> "";
        };
        boolean hasScope = mode == Mode.DVN_AUDIO || mode == Mode.VISUALS;
        int scopeWidth = compact ? 78 : 92;
        int searchWidth = Math.max(40, contentW - 46 - (hasScope ? scopeWidth + 4 : 0));
        referenceSearch = new EditBox(font, contentX + 9, contentY + 4,
                searchWidth, 18, Component.literal(label("Filtrar referencias", "Filter references")));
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
        if (hasScope) {
            scopeButton = addRenderableWidget(new SiegeButton(contentX + contentW - 29 - 4 - scopeWidth,
                    contentY + 4, scopeWidth, 18, Component.literal(scopeLabel()),
                    b -> cycleScope(), SiegeTheme.GOLD).setCompactCenter(true));
            scopeButton.setTooltip(Tooltip.create(Component.literal(mode == Mode.DVN_AUDIO
                    ? label("Limita la lista a un uso: briefing, combate, boss, victoria…", "Limit references by use: briefing, combat, boss, victory…")
                    : label("Alterna todas las referencias, escenas instaladas o ideas de diseño.", "Cycle all references, installed scenes or design concepts."))));
        }
        clearSearchButton.visible = clearSearchButton.active = !queryForMode().isBlank();
        referenceSearch.setResponder(value -> {
            saveQueryForMode(value);
            listOffset = 0;
            selectedReference = -1;
            if (clearSearchButton != null) clearSearchButton.visible = clearSearchButton.active = !value.isBlank();
        });
        addRenderableWidget(referenceSearch);
        setInitialFocus(referenceSearch);
    }

    private String scopeLabel() {
        if (mode == Mode.DVN_AUDIO) {
            return label("USO · ", "USE · ") + (useFilter == null ? label("TODOS", "ALL") : useFilter.label(spanish()));
        }
        return label("ESCENAS · ", "SCENES · ") + switch (visualScope) {
            case ALL -> label("TODAS", "ALL");
            case ROTATION -> label("ROTACIÓN", "ROTATION");
            case CONCEPTS -> label("IDEAS", "IDEAS");
        };
    }

    private void cycleScope() {
        if (mode == Mode.DVN_AUDIO) {
            SiegeMediaReferenceData.Use[] uses = SiegeMediaReferenceData.Use.values();
            useFilter = useFilter == null ? uses[0]
                    : useFilter.ordinal() == uses.length - 1 ? null : uses[useFilter.ordinal() + 1];
        } else if (mode == Mode.VISUALS) {
            visualScope = VisualScope.values()[(visualScope.ordinal() + 1) % VisualScope.values().length];
        }
        listOffset = 0; selectedReference = -1;
        if (scopeButton != null) scopeButton.setMessage(Component.literal(scopeLabel()));
        SiegeUiSounds.category();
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
                .filter(track -> useFilter == null || track.use() == useFilter)
                .filter(track -> matchesReference(audioQuery, track.title(), track.use().label(spanish()), track.note(spanish())))
                .toList();
    }

    private java.util.List<SiegeMediaReferenceData.Visual> filteredVisuals() {
        return SiegeMediaReferenceData.visualReferences().stream()
                .filter(visual -> visualScope == VisualScope.ALL
                        || (visualScope == VisualScope.ROTATION) == visual.rotationReady())
                .filter(visual -> matchesReference(visualQuery, visual.title(spanish()), visual.note(spanish()), visual.id()))
                .toList();
    }

    private void switchMode(Mode next) {
        if (mode == next) return;
        mode = next;
        listOffset = 0;
        selectedReference = -1;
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
            if (!"".equals(SiegeConfig.selectedTrackKey)) {
                showMediaNotice(label("La selección guardada no está disponible; revísala en Ajustes.",
                        "The saved selection is unavailable; check Settings."));
                SiegeUiSounds.warning();
                return;
            }
            int current = SiegeMusic.currentTrackNumber() - 1;
            if (current < 0) {
                showMediaNotice(label("No hay una pista actual para fijar.", "There is no current track to pin."));
                SiegeUiSounds.back();
                return;
            }
            SiegeMusic.selectTrack(current);
        }
        if (!SiegeConfig.lastSaveSucceeded) {
            showMediaNotice(label("No se pudo guardar la música; revisa Ajustes.",
                    "Music could not be saved; check Settings."));
            SiegeUiSounds.warning();
        } else SiegeUiSounds.confirm();
        if (playbackModeButton != null) playbackModeButton.setMessage(Component.literal(playbackModeLabel()));
    }

    private String playbackModeLabel() {
        if (SiegeMusic.shuffleEnabled() && !"".equals(SiegeConfig.selectedTrackKey))
            return label("SELECCIÓN NO DISPONIBLE · AJUSTES", "SELECTION UNAVAILABLE · SETTINGS");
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
                        else {
                            showMediaNotice(label("No se pudo guardar la escena; revisa Ajustes.",
                                    "Scene could not be saved; check Settings."));
                            SiegeUiSounds.warning();
                        }
                    }, i == 1 ? SiegeTheme.CYAN : (i == 2 ? SiegeTheme.BLUE : SiegeTheme.RED))
                    .withIcon("image").setCompactCenter(true));
            presetButton.setTooltip(Tooltip.create(Component.literal(label(
                    "Fija la escena " + preset.title(true) + "; no cambia tu selección de música.",
                    "Pins the " + preset.title(false) + " scene; your music selection stays unchanged."))));
        }
    }

    private void shiftScene(int direction) {
        int current = SiegeBackgrounds.currentIndex(System.currentTimeMillis());
        int oldScene = SiegeConfig.selectedScene;
        SiegeConfig.selectedScene = Math.floorMod(current + direction, SiegeBackgrounds.count());
        SiegeConfig.save();
        if (!SiegeConfig.lastSaveSucceeded) {
            SiegeConfig.selectedScene = oldScene;
            showMediaNotice(label("No se pudo guardar la escena; revisa Ajustes.",
                    "Scene could not be saved; check Settings."));
            SiegeUiSounds.warning();
            return;
        }
        SiegeUiSounds.click();
    }

    /** Activate a curated mood: pin its mapped scene and use its first currently audible reference track. */
    private void activateMood(SiegeMediaReferenceData.Mood mood) {
        String sceneId = SiegeMediaReferenceData.sceneIdForMood(mood.id());
        int scene = SiegeSceneCatalog.indexOfId(sceneId);
        if (scene < 0) { showMediaNotice(label("No hay escena asignada a este ambiente.", "No scene is mapped to this mood.")); return; }
        int oldScene = SiegeConfig.selectedScene;
        boolean oldAnimated = SiegeConfig.animatedBackgrounds;
        SiegeConfig.selectedScene = scene;
        SiegeConfig.animatedBackgrounds = true;
        SiegeConfig.save();
        if (!SiegeConfig.lastSaveSucceeded) {
            SiegeConfig.selectedScene = oldScene;
            SiegeConfig.animatedBackgrounds = oldAnimated;
            showMediaNotice(label("No se pudo guardar la escena; revisa Ajustes.",
                    "Scene could not be saved; check Settings."));
            SiegeUiSounds.warning();
            return;
        }
        String selectedTrack = referencePlaybackName(mood.bundledTrack());
        if (selectedTrack.isEmpty()) {
            for (String reference : mood.referenceTracks()) {
                selectedTrack = referencePlaybackName(reference);
                if (!selectedTrack.isEmpty()) break;
            }
        }
        if (!selectedTrack.isEmpty() && !SiegeMusic.selectTrackByName(selectedTrack)) {
            showMediaNotice(label("No se pudo guardar o identificar la pista; revisa Ajustes.",
                    "Track could not be saved or identified; check Settings."));
            SiegeUiSounds.warning();
            return;
        }
        showMediaNotice(selectedTrack.isEmpty()
                ? label("Escena fijada; conserva la música actual (sin pista compatible instalada).", "Scene pinned; current music kept (no matching track installed).")
                : label("AMBIENTE SELECCIONADO · " + selectedTrack, "MOOD SELECTED · " + selectedTrack));
        SiegeUiSounds.confirm();
    }

    private void playReference(SiegeMediaReferenceData.Track track) {
        String playable = referencePlaybackName(track.title());
        if (playable.isEmpty()) {
            showMediaNotice(label("Referencia curada; no está instalada en esta lista musical.",
                    "Curated reference; not installed in the current music list."));
            SiegeUiSounds.back();
        } else if (SiegeMusic.selectTrackByName(playable)) {
            showMediaNotice(label("PISTA SELECCIONADA · " + playable, "TRACK SELECTED · " + playable));
            SiegeUiSounds.confirm();
        } else {
            showMediaNotice(label("No se pudo guardar o identificar la pista; revisa Ajustes.",
                    "Track could not be saved or identified; check Settings."));
            SiegeUiSounds.warning();
        }
    }

    private void pinVisual(SiegeMediaReferenceData.Visual visual) {
        if (!visual.rotationReady()) {
            showMediaNotice(label("Referencia de diseño: todavía no forma parte de la galería.",
                    "Design reference: not yet part of the gallery."));
            SiegeUiSounds.back();
            return;
        }
        String sceneId = SiegeMediaReferenceData.sceneIdForVisual(visual);
        int index = SiegeSceneCatalog.indexOfId(sceneId);
        if (index < 0) {
            showMediaNotice(label("La referencia no está disponible en esta rotación.", "This reference is not available in the current rotation."));
            SiegeUiSounds.back();
            return;
        }
        int oldScene = SiegeConfig.selectedScene;
        boolean oldAnimated = SiegeConfig.animatedBackgrounds;
        SiegeConfig.selectedScene = index;
        SiegeConfig.animatedBackgrounds = true;
        SiegeConfig.save();
        if (!SiegeConfig.lastSaveSucceeded) {
            SiegeConfig.selectedScene = oldScene;
            SiegeConfig.animatedBackgrounds = oldAnimated;
            showMediaNotice(label("No se pudo guardar la escena; revisa Ajustes.",
                    "Scene could not be saved; check Settings."));
            SiegeUiSounds.warning();
            return;
        }
        showMediaNotice(label("ESCENA FIJADA · " + SiegeSceneCatalog.label(index, true),
                "SCENE PINNED · " + SiegeSceneCatalog.label(index, false)));
        SiegeUiSounds.confirm();
    }

    private void showMediaNotice(String text) {
        mediaNotice = text;
        mediaNoticeUntil = System.currentTimeMillis() + 4_000L;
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
                "Música y referencias del frente · Ctrl+C copia la referencia seleccionada.",
                "Music and front references · Ctrl+C copies the selected reference."), panelW - 24),
                panelX + 12, panelY + 21, SiegeTheme.MUTED, false);

        SiegeTheme.panel(g, contentX - 3, contentY - 3, contentW + 6, contentH + 6, modeAccent(mode));
        switch (mode) {
            case BUNDLED -> renderBundled(g);
            case MOODS -> renderMoods(g);
            case DVN_AUDIO -> renderDvnAudio(g);
            case VISUALS -> renderVisuals(g);
        }

        super.render(g, mouseX, mouseY, partialTick);
        if (System.currentTimeMillis() < mediaNoticeUntil && !mediaNotice.isBlank()) {
            int noticeWidth = Math.min(panelW - 20, font.width(mediaNotice) + 16);
            int x = panelX + (panelW - noticeWidth) / 2;
            int y = panelY + panelH - 19;
            g.fill(x, y - 2, x + noticeWidth, y + 11, 0xEE101619);
            g.drawString(font, fit(mediaNotice, noticeWidth - 12), x + 6, y, SiegeTheme.GOLD, false);
        }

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
            g.drawString(font, fit(label("PLAYLIST DISPONIBLE EN ESTE BUILD", "PLAYLIST AVAILABLE IN THIS BUILD"), w), x, listY, SiegeTheme.INK, false);
            int yy = listY + 13;
            java.util.List<SiegeMenuAudio.Entry> audible = SiegeMenuAudio.audibleEntries();
            int current = SiegeMusic.isActuallyPlaying() ? SiegeMenuAudio.currentTrackNumber() - 1 : -1;
            for (int i = 0; i < audible.size(); i++) {
                // Equal titles are not equal identities; highlight only the
                // resolved audible entry rather than every matching name.
                if (yy + font.lineHeight > contentY + contentH - 6) break;
                g.drawString(font, fit("• " + audible.get(i).title(), w), x, yy,
                        i == current ? SiegeTheme.GOLD : SiegeTheme.MUTED, false);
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
                "ACTIVAR fija la escena y selecciona música compatible; los presets inferiores sólo cambian el fondo.",
                "ACTIVATE pins the scene and selects compatible music; the presets below change only the scene."), w),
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
            if (i == selectedReference) g.fill(x - 3, y - 2, x + w + 3, y + 37, 0x663A444B);
            String action = label("ACTIVAR", "ACTIVATE");
            int actionWidth = font.width(action);
            g.drawString(font, fit(mood.title(spanish()) + "  //  " + mood.bundledTrack(), Math.max(1, w - actionWidth - 10)),
                    x, y, SiegeTheme.CYAN, false);
            g.drawString(font, action, x + w - actionWidth, y, SiegeTheme.GOLD, false);
            y += 11;
            g.drawString(font, fit(mood.purpose(spanish()), Math.max(0, w - 8)), x + 8, y, SiegeTheme.MUTED, false);
            y += 11;
            g.drawString(font, fit(label("REFERENCIAS: ", "REFERENCES: ") + String.join(" · ", mood.referenceTracks()), Math.max(0, w - 8)),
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
            boolean playable = isAudibleReference(track);
            if (i == selectedReference) g.fill(x - 3, y - 2, x + w + 3, y + 23, 0x663A444B);
            String badge = playable ? label("▶ LISTA", "▶ READY") : label("REFERENCIA", "REFERENCE");
            int badgeWidth = font.width(badge);
            String titleLine = track.title() + "  //  " + track.use().label(spanish());
            g.drawString(font, fit(titleLine, Math.max(1, w - badgeWidth - 10)), x, y,
                    playable ? SiegeTheme.GREEN : SiegeTheme.CYAN, false);
            g.drawString(font, badge, x + w - badgeWidth, y, playable ? SiegeTheme.GREEN : SiegeTheme.MUTED, false);
            y += 11;
            g.drawString(font, fit(track.note(spanish()), Math.max(0, w - 8)), x + 8, y, SiegeTheme.MUTED, false);
            y += 14;
        }
        renderScrollState(g, tracks.size(), visible, 0);
    }

    private boolean isAudibleReference(SiegeMediaReferenceData.Track track) {
        return !referencePlaybackName(track.title()).isEmpty();
    }

    /** Resolve the two known catalog labels without guessing arbitrary titles. */
    private String referencePlaybackName(String title) {
        if (title == null) return "";
        java.util.List<String> audible = SiegeMusic.trackNames();
        String match = "";
        for (String name : audible) if (name.equalsIgnoreCase(title)) {
            if (!match.isEmpty()) return "";
            match = name;
        }
        if (!match.isEmpty()) return match;
        String packaged = switch (title) {
            case "Music Box" -> "Kaptain Music Box";
            case "Arc - Enemy" -> "Arc - Enemy · Potoe";
            default -> "";
        };
        for (String name : audible) if (name.equalsIgnoreCase(packaged)) {
            if (!match.isEmpty()) return "";
            match = name;
        }
        return match;
    }

    private void activateSelectedReference() {
        if (selectedReference < 0) selectedReference = Math.min(listOffset, Math.max(0, referenceCount() - 1));
        switch (mode) {
            case MOODS -> {
                var matches = filteredMoods();
                if (selectedReference < matches.size()) activateMood(matches.get(selectedReference));
            }
            case DVN_AUDIO -> {
                var matches = filteredTracks();
                if (selectedReference < matches.size()) playReference(matches.get(selectedReference));
            }
            case VISUALS -> {
                var matches = filteredVisuals();
                if (selectedReference < matches.size()) pinVisual(matches.get(selectedReference));
            }
            case BUNDLED -> { }
        }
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
            if (i == selectedReference) g.fill(x - 3, y - 2, x + w + 3, y + 25, 0x663A444B);
            String action = visual.rotationReady()
                    ? label("FIJAR ESCENA", "PIN SCENE") : label("IDEA", "CONCEPT");
            int actionWidth = font.width(action);
            g.drawString(font, fit(visual.title(spanish()), Math.max(1, w - actionWidth - 10)), x, y,
                    visual.rotationReady() ? SiegeTheme.GOLD : SiegeTheme.MUTED, false);
            g.drawString(font, action, x + w - actionWidth, y,
                    visual.rotationReady() ? SiegeTheme.CYAN : SiegeTheme.MUTED, false);
            y += 11;
            g.drawString(font, fit(visual.note(spanish()), Math.max(0, w - 8)), x + 8, y, SiegeTheme.MUTED, false);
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
        if ((modifiers & org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL) != 0
                && keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_C) {
            copySelectedReference();
            return true;
        }
        if (SiegeListKeys.confirm(keyCode) || SiegeListKeys.space(keyCode)) {
            if (getFocused() instanceof SiegeButton) return super.keyPressed(keyCode, scanCode, modifiers);
            if (mode != Mode.BUNDLED) { activateSelectedReference(); return true; }
        }
        SiegeListKeys.Action action = SiegeListKeys.action(keyCode, modifiers);
        if (action == SiegeListKeys.Action.NONE) return super.keyPressed(keyCode, scanCode, modifiers);
        int total = referenceCount();
        if (total <= 0) return true;
        setFocused(null);
        int visible = Math.max(1, Math.min(total, visibleReferences()));
        int base = selectedReference < 0 ? Math.min(listOffset, total - 1) : selectedReference;
        selectedReference = SiegeListKeys.apply(base, total - 1, action, visible);
        listOffset = SiegeListKeys.reveal(listOffset, selectedReference, visible);
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && mode != Mode.BUNDLED
                && mouseX >= contentX + 6 && mouseX <= contentX + contentW - 6) {
            int firstY = switch (mode) {
                case MOODS -> contentY + 63;
                case DVN_AUDIO -> contentY + 61;
                case VISUALS -> contentY + 64;
                case BUNDLED -> Integer.MAX_VALUE;
            };
            int rowHeight = switch (mode) {
                case MOODS -> 39;
                case DVN_AUDIO -> 25;
                case VISUALS -> 27;
                case BUNDLED -> 1;
            };
            int listBottom = referenceListBottom();
            if (mouseY >= firstY && mouseY < listBottom) {
                int index = listOffset + (int) ((mouseY - firstY) / rowHeight);
                if (index >= 0 && index < referenceCount()) {
                    setFocused(null);
                    selectedReference = index;
                    activateSelectedReference();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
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

    private void copySelectedReference() {
        String title = currentReferenceTitle();
        if (title.isBlank() || mode == Mode.BUNDLED) {
            showMediaNotice(label("Selecciona una referencia para copiarla.", "Select a reference to copy."));
            return;
        }
        String details = currentReferenceDetails();
        String clipboard = "SIEGE // " + modeLabel(mode) + "\n" + title
                + (details.isBlank() ? "" : "\n" + details);
        minecraft.keyboardHandler.setClipboard(clipboard);
        showMediaNotice(label("REFERENCIA COPIADA", "REFERENCE COPIED"));
        SiegeUiSounds.confirm();
    }

    private String currentReferenceDetails() {
        int selected = selectedReference >= 0 ? selectedReference : listOffset;
        if (selected < 0) return "";
        return switch (mode) {
            case MOODS -> {
                var matches = filteredMoods();
                if (selected >= matches.size()) yield "";
                var mood = matches.get(selected);
                yield mood.purpose(spanish()) + (mood.note(spanish()).isBlank() ? "" : " · " + mood.note(spanish()));
            }
            case DVN_AUDIO -> {
                var matches = filteredTracks();
                if (selected >= matches.size()) yield "";
                var track = matches.get(selected);
                yield track.use().label(spanish()) + (track.note(spanish()).isBlank() ? "" : " · " + track.note(spanish()));
            }
            case VISUALS -> {
                var matches = filteredVisuals();
                if (selected >= matches.size()) yield "";
                var visual = matches.get(selected);
                yield visual.note(spanish()).isBlank() ? visual.id() : visual.note(spanish());
            }
            case BUNDLED -> "";
        };
    }

    /** Titulo de la referencia que el jugador tiene bajo la ventana. */
    private String currentReferenceTitle() {
        int index = selectedReference >= 0 ? selectedReference : listOffset;
        if (index < 0) return "";
        return switch (mode) {
            case MOODS -> {
                var matches = filteredMoods();
                yield index < matches.size() ? matches.get(index).title(spanish()) : "";
            }
            case DVN_AUDIO -> {
                var matches = filteredTracks();
                yield index < matches.size() ? matches.get(index).title() : "";
            }
            case VISUALS -> {
                var matches = filteredVisuals();
                yield index < matches.size() ? matches.get(index).title(spanish()) : "";
            }
            case BUNDLED -> "";
        };
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (mode == Mode.BUNDLED || !Double.isFinite(delta) || delta == 0.0D
                || mouseX < contentX + 9 || mouseX >= contentX + contentW - 9
                || mouseY < referenceListTop() || mouseY >= referenceListBottom()) {
            return super.mouseScrolled(mouseX, mouseY, delta);
        }
        int total = referenceCount();
        int maxOffset = Math.max(0, total - Math.max(1, Math.min(total, visibleReferences())));
        if (maxOffset <= 0) return super.mouseScrolled(mouseX, mouseY, delta);
        int nextOffset = Math.max(0, Math.min(maxOffset, listOffset + (delta < 0 ? 1 : -1)));
        if (nextOffset != listOffset) {
            listOffset = nextOffset;
            int visible = Math.max(1, Math.min(total, visibleReferences()));
            if (selectedReference < listOffset || selectedReference >= listOffset + visible)
                selectedReference = selectedReference < listOffset ? listOffset
                        : Math.min(total - 1, listOffset + visible - 1);
        }
        return true;
    }

    private int referenceListTop() {
        return contentY + switch (mode) {
            case MOODS -> 63;
            case DVN_AUDIO -> 61;
            case VISUALS -> 64;
            case BUNDLED -> contentH;
        };
    }

    private int referenceListBottom() {
        int rowHeight = switch (mode) {
            case MOODS -> 39;
            case DVN_AUDIO -> 25;
            case VISUALS -> 27;
            case BUNDLED -> 1;
        };
        int footer = mode == Mode.MOODS ? 31 : 11;
        return Math.min(contentY + contentH - footer,
                referenceListTop() + Math.max(0, visibleReferences()) * rowHeight);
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
            case MOODS -> label("Activa un ambiente para fijar su escena y elegir una pista disponible; si no hay pista, conserva la actual.",
                    "Activate a mood to pin its scene and choose an available track; otherwise the current track stays.");
            case DVN_AUDIO -> label("Filtra por uso; las pistas listas se pueden reproducir directamente desde esta lista.",
                    "Filter by use; ready tracks can be played directly from this list.");
            case VISUALS -> label("Filtra escenas de rotación o conceptos; pulsa una escena instalada para fijarla.",
                    "Filter rotation scenes or concepts; click an installed scene to pin it.");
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
