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
    /**
     * Pestañas que se muestran: los fondos con su música y las pistas que hay.
     *
     * "Actual" y "Visuales" eran dos formas de mirar lo mismo y se retiraron; el
     * reproductor sigue en el pie de la hoja, así que no se perdió ningún mando.
     */
    private static final Mode[] TABS = { Mode.MOODS, Mode.DVN_AUDIO };
    private Mode mode = Mode.MOODS;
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
        panelY = SiegeUiLayout.panelTop(compact);
        panelW = Math.max(1, width - margin * 2);
        panelH = Math.max(1, height - panelY - (compact ? 18 : 24));

        SiegeButton back = addRenderableWidget(new SiegeButton(8, 7, compact ? 62 : 88, 19,
                Component.literal(label("VOLVER", "BACK")), b -> onClose(), SiegeTheme.RED).withShortcut("Esc")
                .withIcon("back").setCompactCenter(true));
        back.setTooltip(Tooltip.create(Component.literal(label(
                "Regresa a la hoja anterior; la música sigue sonando.",
                "Return to the previous sheet; the music keeps playing."))));
        SiegeButton gallery = addRenderableWidget(new SiegeButton(Math.max(8, width - (compact ? 78 : 112) - 8), 7,
                compact ? 78 : 112, 19, Component.literal(label("GALERÍA", "GALLERY")),
                b -> minecraft.setScreen(new SiegeSceneScreen(this)), SiegeTheme.BLUE)
                .withIcon("image").setCompactCenter(true));
        gallery.setTooltip(Tooltip.create(Component.literal(label(
                "Abre la galería para fijar una escena o volver a la rotación automática.",
                "Open the gallery to pin a scene or resume automatic rotation."))));

        int tabY = panelY + 22;
        int tabX = panelX + 10;
        int gap = 4;
        int tabW = panelW - 20;
        int count = TABS.length;
        int[] names = new int[count];
        for (int i = 0; i < count; i++) names[i] = font.width(modeLabel(TABS[i]));
        int[] cells = SiegeUiLayout.tabWidths(names, tabW, gap);
        int tabLeft = tabX;
        for (int i = 0; i < count; i++) {
            Mode value = TABS[i];
            int x = tabLeft;
            int w = cells[i];
            tabLeft += w + gap;
            SiegeButton tab = addRenderableWidget(new SiegeButton(x, tabY, w, 19,
                    Component.literal(tabLabel(value, w)), b -> switchMode(value), modeAccent(value))
                    .setCompactCenter(true).setSelected(value == mode));
            tab.setTooltip(Tooltip.create(Component.literal(modeDescription(value))));
        }

        contentX = panelX + 10;
        contentY = tabY + 26;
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
        referenceSearch = new SiegeField(font, contentX + 9, contentY + 4,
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

    /** En el boton estrecho basta el valor: el aviso explica que limita. */
    private String scopeLabel() {
        String full = fullScopeLabel();
        return font.width(full) <= (compact ? 66 : 80) ? full : full.substring(full.indexOf("· ") + 2);
    }

    private String fullScopeLabel() {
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
        int y = contentY + (tightControls() ? 40 : 52);
        int rowStep = tightControls() ? 22 : 25;
        int w = Math.max(46, (contentW - gap * 2) / 3);
        // Cambiar de pieza suena con la misma marca que la portada y la mezcla de
        // audio (ui.track), no con el clic de un botón cualquiera.
        SiegeButton previous = addRenderableWidget(new SiegeButton(contentX, y, w, 19, Component.literal(label("ANTERIOR", "PREVIOUS")),
                b -> { SiegeMusic.previousTrack(); SiegeUiSounds.nextTrack(); }, SiegeTheme.CYAN)
                .withIcon("back").setCompactCenter(true));
        previous.setTooltip(Tooltip.create(Component.literal(label("Reproduce la pista anterior.", "Play the previous track."))));
        SiegeButton restart = addRenderableWidget(new SiegeButton(contentX + w + gap, y, w, 19, Component.literal(label("REINICIAR", "RESTART")),
                b -> { SiegeMusic.restartTrack(); SiegeUiSounds.nextTrack(); }, SiegeTheme.GOLD)
                .withIcon("music").setCompactCenter(true));
        restart.setTooltip(Tooltip.create(Component.literal(label("Vuelve al inicio de la pista actual.", "Restart the current track from the beginning."))));
        SiegeButton next = addRenderableWidget(new SiegeButton(contentX + (w + gap) * 2, y,
                contentX + contentW - (contentX + (w + gap) * 2), 19,
                Component.literal(label("SIGUIENTE", "NEXT")),
                b -> { SiegeMusic.nextTrack(); SiegeUiSounds.nextTrack(); }, SiegeTheme.CYAN)
                .withIcon("music").setCompactCenter(true));
        next.setTooltip(Tooltip.create(Component.literal(label("Avanza a la pista siguiente.", "Skip to the next track."))));
        // Sin pistas en la fuente activa no hay nada que transportar: los tres
        // mandos se apagan en vez de responder con un aviso tras el clic.
        boolean transport = !SiegeMusic.trackNames().isEmpty();
        previous.active = restart.active = next.active = transport;

        int half = (contentW - gap) / 2;
        playbackModeButton = addRenderableWidget(new SiegeButton(contentX, y + rowStep, half, 19,
                Component.literal(playbackModeLabel()), b -> togglePlaybackMode(), SiegeTheme.GOLD)
                .withIcon("music").setCompactCenter(true));
        playbackModeButton.setTooltip(Tooltip.create(Component.literal(label(
                "Fija la pista actual o vuelve al orden aleatorio sin repeticiones.",
                "Pin the current track or return to shuffle without repeats."))));
        // 5.63: your own music is one click away from where music is managed.
        SiegeButton personalMusic = addRenderableWidget(new SiegeButton(contentX + half + gap, y + rowStep, contentX + contentW - (contentX + half + gap), 19,
                Component.literal(label("MIS MÚSICAS", "MY MUSIC")),
                b -> { SiegeUiSounds.confirm(); minecraft.setScreen(new SiegePersonalMusicScreen(this)); },
                SiegeTheme.GREEN).withIcon("music").setCompactCenter(true));
        personalMusic.setTooltip(Tooltip.create(Component.literal(label(
                "Abre la biblioteca local para agregar, escuchar o retirar pistas propias.",
                "Open the local library to add, preview or remove personal tracks."))));

        int sceneY = sceneTextY() + (tightControls() ? 23 : 27);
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

    /** Con poco alto las dos filas de mandos se acercan, sin salir de la hoja. */
    private boolean tightControls() { return contentH < 176; }
    private int sceneTextY() { return contentY + (tightControls() ? 85 : 107); }

    private void togglePlaybackMode() {
        if (!SiegeMusic.shuffleEnabled()) {
            SiegeMusic.selectTrack(-1);
        } else if (!SiegeMusic.trackNames().isEmpty()) {
            if (!"".equals(SiegeConfig.selectedTrackKey)) {
                showMediaNotice(label("La selección guardada no está disponible; puede revisarse en Configuración.",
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
            showMediaNotice(label("No se pudo guardar la música; revisar Configuración.",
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
                            showMediaNotice(label("No se pudo guardar la escena; revisar Configuración.",
                                    "Scene could not be saved; check Settings."));
                            SiegeUiSounds.warning();
                        }
                    }, i == 1 ? SiegeTheme.CYAN : (i == 2 ? SiegeTheme.BLUE : SiegeTheme.RED))
                    .withIcon("image").setCompactCenter(true));
            presetButton.setTooltip(Tooltip.create(Component.literal(label(
                    "Fija la escena " + preset.title(true) + "; la música elegida no cambia.",
                    "Pins the " + preset.title(false) + " scene; the chosen music stays unchanged."))));
        }
    }

    private void shiftScene(int direction) {
        int current = SiegeBackgrounds.currentIndex(System.currentTimeMillis());
        int oldScene = SiegeConfig.selectedScene;
        SiegeConfig.selectedScene = Math.floorMod(current + direction, SiegeBackgrounds.count());
        SiegeConfig.save();
        if (!SiegeConfig.lastSaveSucceeded) {
            SiegeConfig.selectedScene = oldScene;
            showMediaNotice(label("No se pudo guardar la escena; revisar Configuración.",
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
            showMediaNotice(label("No se pudo guardar la escena; revisar Configuración.",
                    "Scene could not be saved; check Settings."));
            SiegeUiSounds.warning();
            return;
        }
        String selectedTrack = moodTrack(mood);
        if (!selectedTrack.isEmpty() && !SiegeMusic.selectTrackByName(selectedTrack)) {
            showMediaNotice(label("No se pudo guardar o identificar la pista; revisar Configuración.",
                    "Track could not be saved or identified; check Settings."));
            SiegeUiSounds.warning();
            return;
        }
        showMediaNotice(selectedTrack.isEmpty()
                ? label("Escena fijada; conserva la música actual (sin pista compatible instalada).", "Scene pinned; current music kept (no matching track installed).")
                : label("AMBIENTE SELECCIONADO · " + selectedTrack, "MOOD SELECTED · " + selectedTrack));
        SiegeUiSounds.confirm();
    }

    /** Pista que sonara de verdad con este ambiente; vacia si ninguna de las suyas esta instalada. */
    private String moodTrack(SiegeMediaReferenceData.Mood mood) {
        String track = referencePlaybackName(mood.bundledTrack());
        for (String reference : mood.referenceTracks()) {
            if (!track.isEmpty()) break;
            track = referencePlaybackName(reference);
        }
        return track;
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
            showMediaNotice(label("No se pudo guardar o identificar la pista; revisar Configuración.",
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
            showMediaNotice(label("No se pudo guardar la escena; revisar Configuración.",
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
        SiegeScreenChrome.renderDesk(g, width, height, this);
        SiegeTheme.panel(g, panelX, panelY, panelW, panelH, SiegeTheme.CYAN);
        SiegeScreenChrome.renderLetterhead(g, this, width, compact ? 78 : 104, width - (compact ? 78 : 112) - 18,
                label("SALA MULTIMEDIA", "MEDIA ROOM"), modeLabel(mode), modeAccent(mode));
        // El aviso se anuncia en la banda del título: antes caía sobre el pie del
        // panel y tapaba los mandos del reproductor cuando el alto era escaso.
        boolean notice = System.currentTimeMillis() < mediaNoticeUntil && !mediaNotice.isBlank();
        int noticeWidth = notice ? Math.min(panelW / 2, font.width(mediaNotice) + 12) : 0;
        int captionRoom = Math.max(80, panelW - 24 - (noticeWidth > 0 ? noticeWidth + 10 : 0));
        // Cada pestaña dice en una línea qué hace: antes solo había un atajo de
        // teclado ahí y no quedaba claro qué se estaba mirando ni qué hacía ACTIVAR.
        g.drawString(font, fit(switch (mode) {
                    case BUNDLED -> label("Lo que suena ahora y la escena que lo acompaña.",
                            "What is playing now and the scene behind it.");
                    case MOODS -> label("Cada ambiente fija una escena y su pista: ACTIVAR deja ese fondo.",
                            "Each ambience fixes a scene and its track: ACTIVATE keeps that backdrop.");
                    case DVN_AUDIO -> label("Las pistas del archivo, una por una.",
                            "The archive tracks, one by one.");
                    case VISUALS -> label("Las láminas del archivo, sin música.",
                            "The archive plates, without music.");
                }, captionRoom),
                panelX + 12, panelY + 8, SiegeTheme.MUTED, false);
        if (notice) {
            int nx = panelX + panelW - 12 - noticeWidth;
            g.fill(nx, panelY + 5, nx + noticeWidth, panelY + 17, 0xCC171410);
            g.fill(nx, panelY + 5, nx + 2, panelY + 17, SiegePaper.tint(SiegeTheme.GOLD));
            g.drawString(font, SiegeTextFit.cutPlain(mediaNotice, noticeWidth - 8), nx + 6, panelY + 8, SiegeTheme.GOLD, false);
        }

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

    /** Tiempo de una pieza como m:ss, sin depender de la fuente que lo dio. */
    private String timeLabel(long millis) {
        long seconds = Math.max(0L, millis) / 1_000L;
        return seconds / 60L + ":" + (seconds % 60L < 10L ? "0" : "") + seconds % 60L;
    }

    private void renderBundled(GuiGraphics g) {
        // Con sitio, la pieza muestra su caratula: iniciales sobre las bandas de la
        // seccion, compuesta con el propio nombre porque no hay imagen que bajar.
        int plate = contentW >= 430 && contentH >= 150 ? 46 : 0;
        String onAir = SiegeMusic.currentTrackName();
        if (plate > 0) SiegeDocument.cover(g, contentX + 9, contentY + 6, plate - 4, plate - 4,
                SiegeDocument.monogram(onAir), onAir,
                SiegeDocument.toneFor(onAir, SiegeTheme.GOLD));
        int x = contentX + 9 + plate;
        int y = contentY + 7;
        int w = contentW - 18 - plate;
        // Consola de emisión: primero si sale sonido ahora, después qué suena,
        // de dónde viene y cuánto lleva y le queda. Antes eran dos renglones
        // seguidos de texto y una barra sin más referencias que sí misma.
        boolean playing = SiegeMusic.isActuallyPlaying();
        // Misma voz que el anuncio de la portada y la lista de piezas.
        // Si la musica esta atenuada se dice: antes bajaba sola al abrir una
        // pregunta y parecia que el volumen fallaba.
        boolean ducked = SiegeMenuAudio.ducked();
        String live = ducked ? label("ATENUADA", "DUCKED")
                : playing ? label("EN EL AIRE", "ON AIR") : label("EN SILENCIO", "SILENT");
        int liveTone = playing && !ducked ? SiegeTheme.RED : SiegeTheme.MUTED;
        int blink = playing && (System.currentTimeMillis() / 600L) % 2L == 0L ? liveTone : SiegeTheme.MUTED;
        g.fill(x, y + 2, x + 3, y + 9, SiegePaper.tint(blink) & 0x00FFFFFF | 0x99000000);
        g.drawString(font, live, x + 7, y, SiegePaper.tint(liveTone), false);
        int nameX = x + 7 + font.width(live) + 9;
        String origin = "[" + SiegeMenuAudio.currentOriginLabel(spanish()) + "]";
        int originX = x + w - font.width(origin);
        g.drawString(font, fit(origin, Math.max(0, w / 3)), originX, y, SiegeTheme.MUTED, false);
        g.drawString(font, fit(SiegeMusic.currentTrackName(), Math.max(20, originX - nameX - 8)),
                nameX, y, SiegeTheme.GOLD, false);

        // Barra de tiempo: lo transcurrido a la izquierda, lo que falta a la
        // derecha y una marca por pieza del archivo.
        int barY = y + 15;
        String elapsed = timeLabel(SiegeMusic.currentElapsedMs());
        String remaining = "−" + timeLabel(Math.max(0L, SiegeMusic.currentRemainingMs()));
        g.drawString(font, elapsed, x, barY - 2, SiegeTheme.GOLD, false);
        int barX = x + font.width(elapsed) + 7;
        int barRight = x + w - font.width(remaining) - 7;
        if (barRight - barX > 24) {
            g.fill(barX, barY + 1, barRight, barY + 6, 0xFF302B22);
            g.fill(barX, barY + 1, barX + Math.round((barRight - barX) * SiegeMusic.currentProgress()), barY + 6, SiegeTheme.GOLD);
            int pieces = SiegeMusic.trackCount();
            // Las marcas solo entran si no se pegan entre sí.
            if (pieces > 1 && pieces <= 16) for (int i = 1; i < pieces; i++) {
                int mark = barX + (barRight - barX) * i / pieces;
                g.fill(mark, barY + 1, mark + 1, barY + 6, 0xFF17130E);
            }
        }
        g.drawString(font, remaining, x + w - font.width(remaining), barY - 2, SiegeTheme.MUTED, false);
        // Con poco alto los mandos suben: el estado se pega a la barra en vez de
        // quedar debajo de ellos.
        int stateY = tightControls() ? barY + 7 : barY + 14;
        // La cola deja de ser invisible: dice que viene, antes del tiempo y el modo.
        String next = String.join(" › ", SiegeMusic.upcomingNames(3));
        String progress = label("ESTADO: ", "STATE: ") + SiegeMusic.transitionLabel(spanish())
                + " · " + SiegeMusic.currentTrackNumber() + "/" + SiegeMusic.trackCount()
                + (next.isEmpty() ? "" : " · " + label("PRÓXIMAS ", "NEXT ") + next)
                + " · " + SiegeMusic.currentTimeLabel() + " · " + SiegeMenuAudio.modeLabel(spanish());
        // Barra de nivel: de un vistazo se ve si hay salida y cuánta.
        int meterW = 14;
        int meterFill = Math.round(meterW * Math.max(0.0F, Math.min(1.0F, SiegeMenuAudio.meterLevel())));
        g.fill(x, stateY + 1, x + meterW, stateY + 5, 0xFF302B22);
        if (meterFill > 0) g.fill(x, stateY + 1, x + meterFill, stateY + 5, SiegeTheme.GREEN);
        g.drawString(font, SiegeTextFit.records(progress, Math.max(0, w - meterW - 6)),
                x + meterW + 6, stateY, SiegeTheme.MUTED, false);

        int sceneY = sceneTextY();
        long now = System.currentTimeMillis();
        int scene = SiegeBackgrounds.currentIndex(now);
        String sceneLine = label("ESCENA: ", "SCENE: ") + SiegeBackgrounds.name(scene, spanish())
                + " · " + SiegeBackgrounds.sceneTag(scene, spanish())
                + " · " + SiegeBackgrounds.sourceTag(scene, spanish());
        g.drawString(font, SiegeTextFit.records(sceneLine, w), x, sceneY, SiegeTheme.CYAN, false);
        String rotationState = SiegeBackgrounds.rotationState(spanish(), now);
        String rotationDetail = SiegeConfig.selectedScene < 0 && SiegeConfig.animatedBackgrounds
                ? SiegeBackgrounds.rotationDetail(spanish(), now) : rotationState;
        g.drawString(font, fit(rotationDetail, w), x, sceneY + 12, SiegeTheme.MUTED, false);

        int listY = sceneY + 57;
        if (listY + 10 < contentY + contentH) {
            java.util.List<SiegeMenuAudio.Entry> audible = SiegeMenuAudio.audibleEntries();
            int current = SiegeMusic.isActuallyPlaying() ? SiegeMenuAudio.currentTrackNumber() - 1 : -1;
            int room = contentY + contentH - 6 - listY;
            boolean paper = room >= 62;
            // Sala de escucha: la lista de piezas ocupa la izquierda y la escena que
            // está en pantalla se proyecta a la derecha, como un pase privado del
            // archivo visual mientras suena el fondo.
            boolean projection = w >= 430 && room >= 94;
            int plateW = projection ? Math.max(120, Math.min(230, w * 38 / 100)) : 0;
            if (projection) {
                int plateH = Math.min(room - 30, plateW * 9 / 16 + 11);
                int px = x + w - plateW;
                // Sobre la copia, el rótulo que dice qué se está viendo; el nombre
                // del pase va en el pie, donde cabe entero.
                g.drawString(font, fit(label("EN PANTALLA · ESCENA", "ON SCREEN · SCENE"), plateW),
                        px, listY - 10, SiegeTheme.CYAN, false);
                SiegePlate.scene(g, px, listY, plateW, plateH, scene,
                        SiegeBackgrounds.name(scene, spanish()), SiegeTheme.CYAN);
                String under = SiegeBackgrounds.rotationDetail(spanish(), now);
                g.drawString(font, fit(under, plateW), px, listY + plateH + 3, SiegeTheme.MUTED, false);
                String kind = SiegeBackgrounds.sceneTag(scene, spanish()) + " · " + SiegeBackgrounds.sourceTag(scene, spanish());
                g.drawString(font, fit(kind, plateW), px, listY + plateH + 14, SiegeTheme.CYAN, false);
            }
            int listW = projection ? w - plateW - 10 : w;
            String title = label("PIEZAS EN EL ARCHIVO SONORO", "PIECES IN THE SOUND ARCHIVE");
            int left = paper ? x + 12 : x;
            int inner = paper ? listW - 24 : listW;
            // La hoja del programa mide lo que mide su contenido: una lista corta no
            // deja media página en blanco al lado de la proyección.
            int sheetH = paper ? Math.min(room, Math.max(58, audible.size() * 13 + 34)) : 0;
            if (paper) SiegeDocument.sheet(g, x, listY, listW, sheetH, SiegeNavigationModel.Section.MEDIA, SiegeTheme.GOLD);
            int yy = listY + (paper ? 8 : 0);
            g.drawString(font, fit(title, inner), left, yy, paper ? SiegePaper.tint(SiegeTheme.GOLD) : SiegeTheme.INK, false);
            if (paper) g.fill(left, yy + 11, left + inner, yy + 12, SiegePaper.rule());
            yy += paper ? 17 : 13;
            int bottom = paper ? listY + sheetH - 8 : contentY + contentH - 6;
            for (int i = 0; i < audible.size(); i++) {
                // Equal titles are not equal identities; highlight only the
                // resolved audible entry rather than every matching name.
                if (yy + font.lineHeight > bottom) break;
                var piece = audible.get(i);
                if (paper) {
                    boolean sounding = i == current;
                    long seconds = Math.max(0L, piece.durationMs()) / 1_000L;
                    String length = seconds == 0L ? "—" : seconds / 60L + ":" + (seconds % 60L < 10L ? "0" : "") + seconds % 60L;
                    int ink = sounding ? SiegePaper.tint(SiegeTheme.RED) : SiegePaper.ink();
                    int right = left + inner - font.width(length);
                    String name = fit((i + 1 < 10 ? "0" : "") + (i + 1) + "  " + piece.title(), Math.max(20, inner - 60));
                    g.drawString(font, name, left, yy, ink, false);
                    for (int dot = left + font.width(name) + 6; dot < right - 5; dot += 4)
                        g.fill(dot, yy + 7, dot + 1, yy + 8, SiegePaper.rule());
                    g.drawString(font, length, right, yy, ink, false);
                    yy += 13;
                } else {
                    g.drawString(font, fit("• " + audible.get(i).title(), w), x, yy,
                            i == current ? SiegeTheme.GOLD : SiegeTheme.MUTED, false);
                    yy += 11;
                }
            }
            if (paper) SiegePaper.ruled(g, left, yy, inner, bottom + 4, 13);
        }
    }

    /** Hoja del indice de referencias; el buscador queda fuera, sobre la mesa. */
    private void renderReferenceSheet(GuiGraphics g, int bottomInset) {
        int top = contentY + 25;
        SiegeDocument.sheet(g, contentX - 1, top, contentW + 2, contentY + contentH + 1 - bottomInset - top,
                SiegeNavigationModel.Section.MEDIA, modeAccent(mode));
    }

    /** Ficha elegida: marca al margen y papel sombreado; las demas, un filete. */
    private void renderReferenceRow(GuiGraphics g, int x, int y, int w, int height, boolean chosen) {
        if (chosen) {
            g.fill(x - 4, y - 2, x + w + 3, y + height, SiegePaper.dark() ? 0x24FFFFFF : 0x1C4A3A20);
            g.fill(x - 5, y - 2, x - 3, y + height, SiegePaper.tint(modeAccent(mode)));
        } else g.fill(x + 2, y + height - 1, x + w, y + height, SiegePaper.rule() & 0x00FFFFFF | 0x80000000);
    }

    private void renderMoods(GuiGraphics g) {
        var moods = filteredMoods();
        int x = contentX + 14;
        int y = contentY + 31;
        int w = contentW - 24;
        // Estante con caratula: la placa ocupa el margen izquierdo de la fila y el
        // texto arranca despues. Con ancho escaso se prescinde de la placa.
        boolean plates = w >= 340;
        int gutter = x;
        if (plates) {
            x += 22;
            w -= 22;
        }
        renderReferenceSheet(g, 30);
        String heading = label("AMBIENTES", "MOODS")
                + resultCount(moods.size(), SiegeMediaReferenceData.moods().size());
        g.drawString(font, fit(heading, w), x, y, SiegePaper.tint(SiegeTheme.GOLD), false);
        y += 13;
        g.drawString(font, SiegeTextFit.sentences(label(
                "ACTIVAR fija la escena y su música. Los botones de abajo solo cambian el fondo.",
                "ACTIVATE pins the scene and its music. The buttons below only change the background."), w),
                x, y, SiegePaper.tint(SiegeTheme.MUTED), false);
        y += 19;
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
            String moodNumber = (i + 1 < 10 ? "0" : "") + (i + 1);
            renderReferenceRow(g, gutter, y, w + (plates ? 26 : 0), 37, i == selectedReference);
            // La coleccion se ve como un estante de cintas: cada ambiente con su
            // caratula compuesta, su propio tono y su numero dentro.
            if (plates) SiegeDocument.cover(g, gutter, y - 1, 20, 20, moodNumber,
                    mood.title(spanish()), SiegeDocument.toneFor(mood.title(spanish()), SiegeTheme.CYAN));
            String sounding = moodTrack(mood);
            // La pieza pensada para el ambiente pasa a las referencias cuando no esta instalada.
            String wanted = sounding.equals(mood.bundledTrack()) ? "" : mood.bundledTrack() + " · ";
            String action = label("ACTIVAR", "ACTIVATE");
            int actionWidth = font.width(action);
            // Numero de ambiente al margen, igual que las piezas del repertorio.
            // Con caratula el numero sobra: la placa ya identifica la fila.
            if (!plates) g.drawString(font, moodNumber, x, y, SiegePaper.tint(SiegeTheme.MUTED), false);
            g.drawString(font, SiegeTextFit.records(mood.title(spanish()) + " · " + (sounding.isEmpty() ? label("conserva la música actual", "keeps the current music") : sounding), Math.max(1, w - actionWidth - 10)),
                    x, y, SiegePaper.tint(SiegeTheme.CYAN), false);
            g.drawString(font, action, x + w - actionWidth, y, SiegePaper.tint(SiegeTheme.GOLD), false);
            y += 11;
            g.drawString(font, SiegeTextFit.sentences(mood.purpose(spanish()), Math.max(0, w - 8)), x + 8, y, SiegePaper.tint(SiegeTheme.MUTED), false);
            y += 11;
            g.drawString(font, SiegeTextFit.records(label("REFERENCIAS: ", "REFERENCES: ") + wanted + String.join(" · ", mood.referenceTracks()), Math.max(0, w - 8)),
                    x + 8, y, SiegePaper.tint(SiegeTheme.GOLD), false);
            y += 17;
        }
        // Con una sola ficha a la vista su nombre ya esta escrito: el pie la taparia.
        if (contentH >= 144) renderScrollState(g, moods.size(), visible, bottomInset);
        else if (moods.size() > visible) {
            String place = (start + 1) + " / " + moods.size();
            g.drawString(font, place, x + w - font.width(place), contentY + 31, SiegePaper.tint(SiegeTheme.MUTED), false);
        }
    }

    private void renderDvnAudio(GuiGraphics g) {
        var tracks = filteredTracks();
        int x = contentX + 14;
        int y = contentY + 31;
        int w = contentW - 24;
        // Estante con caratula: la placa ocupa el margen izquierdo de la fila y el
        // texto arranca despues. Con ancho escaso se prescinde de la placa.
        boolean plates = w >= 340;
        int gutter = x;
        if (plates) {
            x += 26;
            w -= 26;
        }
        renderReferenceSheet(g, 0);
        String heading = label("REPERTORIO", "REPERTOIRE")
                + resultCount(tracks.size(), SiegeMediaReferenceData.dvnTracks().size());
        g.drawString(font, fit(heading, w), x, y, SiegePaper.tint(SiegeTheme.GOLD), false);
        y += 13;
        g.drawString(font, SiegeTextFit.sentences(label(
                "Las piezas instaladas pueden sonar. Las demás quedan como referencia hasta que se preparen.",
                "Installed pieces can be played. The rest stay as references until a prepared master exists."), w),
                x, y, SiegePaper.tint(SiegeTheme.MUTED), false);
        y += 17;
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
            String number = (i + 1 < 10 ? "0" : "") + (i + 1);
            // Caratula propia: el tono sale del nombre, asi que dos piezas nunca se
            // leen igual y la que suena se reconoce de un vistazo.
            int tone = SiegeDocument.toneFor(track.title(), SiegeTheme.CYAN);
            String sounding = referencePlaybackName(track.title());
            boolean onAir = playable && !sounding.isEmpty() && SiegeMenuAudio.isActuallyPlaying()
                    && sounding.equalsIgnoreCase(SiegeMusic.currentTrackName());
            renderReferenceRow(g, gutter, y, w + (plates ? 26 : 0), 23, i == selectedReference);
            if (plates) SiegeDocument.cover(g, gutter, y - 2, 20, 20, number,
                    track.title(), onAir ? SiegeTheme.GOLD : tone);
            String badge = onAir ? label("● EN EL AIRE", "● ON AIR")
                    : playable ? label("▶ LISTA", "▶ READY") : label("REFERENCIA", "REFERENCE");
            int badgeWidth = font.width(badge);
            // Numero de pieza al margen: lo mismo que usan la ficha y la biblioteca.
            if (!plates) g.drawString(font, number, x, y, SiegePaper.tint(SiegeTheme.MUTED), false);
            String titleLine = track.title() + " · " + track.use().label(spanish());
            g.drawString(font, SiegeTextFit.records(titleLine, Math.max(1, w - badgeWidth - 10)),
                    x, y, SiegePaper.tint(onAir ? SiegeTheme.GOLD : playable ? SiegeTheme.GREEN : SiegeTheme.INK), false);
            g.drawString(font, badge, x + w - badgeWidth, y,
                    SiegePaper.tint(onAir ? SiegeTheme.GOLD : playable ? SiegeTheme.GREEN : SiegeTheme.MUTED), false);
            y += 11;
            // La pieza en el aire lleva su avance debajo, con la misma barra que usa
            // la biblioteca personal: el repertorio y la sala hablan el mismo idioma.
            if (onAir) {
                int barW = Math.max(24, w - 8);
                int barY = y + 9;
                g.fill(x, barY, x + barW, barY + 2, SiegePaper.rule());
                int fill = Math.round(barW * SiegeMenuAudio.currentProgress());
                if (fill > 0) g.fill(x, barY, x + Math.max(1, fill), barY + 2, SiegePaper.tint(SiegeTheme.GOLD));
            }
            g.drawString(font, SiegeTextFit.sentences(track.note(spanish()), Math.max(0, w - 8)), x + 8, y, SiegePaper.tint(SiegeTheme.MUTED), false);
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
        int x = contentX + 14;
        int y = contentY + 31;
        int w = contentW - 24;
        // Estante con caratula: la placa ocupa el margen izquierdo de la fila y el
        // texto arranca despues. Con ancho escaso se prescinde de la placa.
        boolean plates = w >= 340;
        int gutter = x;
        if (plates) {
            x += 26;
            w -= 26;
        }
        renderReferenceSheet(g, 0);
        String heading = label("ESCENAS DE DVN Y DE SIEGE", "DVN AND SIEGE SCENES")
                + resultCount(visuals.size(), SiegeMediaReferenceData.visualReferences().size());
        g.drawString(font, fit(heading, w), x, y, SiegePaper.tint(SiegeTheme.BLUE), false);
        y += 14;
        g.drawString(font, SiegeTextFit.sentences(label(
                "Escenas oficiales y montajes de SIEGE. Las ideas todavía no tienen imagen.",
                "Official scenes and SIEGE composites. Concepts have no image yet."), w),
                x, y, SiegePaper.tint(SiegeTheme.MUTED), false);
        y += 19;
        int visible = visibleReferences();
        if (visuals.isEmpty()) {
            renderNoReferenceMatches(g);
            renderScrollState(g, 0, 0, 0);
            return;
        }
        int start = Math.min(listOffset, Math.max(0, visuals.size() - visible));
        for (int i = start; i < visuals.size() && i < start + visible; i++) {
            var visual = visuals.get(i);
            String visualNumber = (i + 1 < 10 ? "0" : "") + (i + 1);
            renderReferenceRow(g, gutter, y, w + (plates ? 26 : 0), 25, i == selectedReference);
            if (plates) SiegeDocument.cover(g, gutter, y - 2, 20, 20, visualNumber, visual.title(spanish()),
                    SiegeDocument.toneFor(visual.title(spanish()), SiegeTheme.BLUE));
            String action = visual.rotationReady()
                    ? label("FIJAR ESCENA", "PIN SCENE") : label("IDEA", "CONCEPT");
            int actionWidth = font.width(action);
            g.drawString(font, fit(visual.title(spanish()), Math.max(1, w - actionWidth - 10)), x, y,
                    SiegePaper.tint(visual.rotationReady() ? SiegeTheme.INK : SiegeTheme.MUTED), false);
            g.drawString(font, action, x + w - actionWidth, y,
                    SiegePaper.tint(visual.rotationReady() ? SiegeTheme.BLUE : SiegeTheme.MUTED), false);
            y += 11;
            g.drawString(font, SiegeTextFit.sentences(visual.note(spanish()), Math.max(0, w - 8)), x + 8, y, SiegePaper.tint(SiegeTheme.MUTED), false);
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
        g.drawString(font, title, contentX + 14, contentY + 66, SiegePaper.tint(SiegeTheme.GOLD), false);
        g.drawString(font, SiegeTextFit.sentences(detail, contentW - 24), contentX + 14, contentY + 79, SiegePaper.tint(SiegeTheme.MUTED), false);
    }

    private void renderScrollState(GuiGraphics g, int total, int visible, int bottomInset) {
        // El aviso ocupa este mismo renglon mientras dura.
        if (total <= visible || System.currentTimeMillis() < mediaNoticeUntil && !mediaNotice.isBlank()) return;
        int max = Math.max(0, total - visible);
        int current = Math.min(listOffset, max);
        String text = (current + 1) + "–" + Math.min(total, current + visible) + " / " + total
                + " · " + label("flechas o rueda", "arrows or wheel");
        String currentTitle = currentReferenceTitle();
        int titleWidth = Math.max(0, contentW - 24 - font.width(text) - 8);
        if (!currentTitle.isEmpty() && font.width(currentTitle) <= titleWidth) {
            text = currentTitle + "   " + text;
        }
        g.drawString(font, text, contentX + 14, contentY + contentH - 11 - bottomInset, SiegePaper.tint(SiegeTheme.MUTED), false);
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
            SiegeButton.releaseSpent(this);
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
            showMediaNotice(label("Seleccionar una referencia para copiarla.", "Select a reference to copy."));
            return;
        }
        String details = currentReferenceDetails();
        String clipboard = "SIEGE · " + modeLabel(mode) + "\n" + title
                + (details.isBlank() ? "" : "\n" + details);
        minecraft.keyboardHandler.setClipboard(clipboard);
        showMediaNotice(label("REFERENCIA COPIADA", "REFERENCE COPIED"));
        SiegeUiSounds.confirm();
    }

    /**
     * Texto del catálogo sin sorpresas.
     *
     * Algunas notas de ambiente llegan vacías o sin texto: preguntar si estaban en
     * blanco sin comprobarlo antes abortaba la pantalla al copiar la referencia.
     */
    private static String blankSafe(String value) { return value == null ? "" : value; }

    private String currentReferenceDetails() {
        int selected = selectedReference >= 0 ? selectedReference : listOffset;
        if (selected < 0) return "";
        return switch (mode) {
            case MOODS -> {
                var matches = filteredMoods();
                if (selected >= matches.size()) yield "";
                var mood = matches.get(selected);
                // Mood no guarda una nota propia: el detalle suma la pista asignada.
                String track = blankSafe(mood.bundledTrack());
                yield blankSafe(mood.purpose(spanish())) + (track.isBlank() ? "" : " · " + track);
            }
            case DVN_AUDIO -> {
                var matches = filteredTracks();
                if (selected >= matches.size()) yield "";
                var track = matches.get(selected);
                String note = blankSafe(track.note(spanish()));
                yield track.use().label(spanish()) + (note.isBlank() ? "" : " · " + note);
            }
            case VISUALS -> {
                var matches = filteredVisuals();
                if (selected >= matches.size()) yield "";
                var visual = matches.get(selected);
                String note = blankSafe(visual.note(spanish()));
                yield note.isBlank() ? visual.id() : note;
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
            case MOODS -> label("AMBIENTE", "MOODS");
            case DVN_AUDIO -> label("MÚSICA", "MUSIC");
            case VISUALS -> label("ESCENAS", "SCENES");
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
            case VISUALS -> label("Filtra escenas de rotación o conceptos; una escena instalada queda fija al pulsarla.",
                    "Filter rotation scenes or concepts; click an installed scene to pin it.");
        };
    }

    private String modeLabel(Mode value) {
        return switch (value) {
            case BUNDLED -> label("ACTUAL", "CURRENT");
            case MOODS -> label("AMBIENTES", "MOODS");
            case DVN_AUDIO -> label("REPERTORIO", "REPERTOIRE");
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
