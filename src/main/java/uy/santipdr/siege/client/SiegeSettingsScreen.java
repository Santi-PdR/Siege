package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** SIEGE settings: five clear sections with one responsive control language. */
public final class SiegeSettingsScreen extends Screen {
    private static final int ACCENT = SiegeTheme.RED;
    private static final int GOLD = SiegeTheme.GOLD;
    private static final EnumMap<Section, Integer> SECTION_SCROLL = new EnumMap<>(Section.class);

    private final Screen parent;
    private final Section section;
    private final List<Slot> controlSlots = new ArrayList<>();
    private final List<SiegeButton> navButtons = new ArrayList<>();
    private final List<SiegeButton> musicTracks = new ArrayList<>();
    private int panelX, panelY, panelWidth, panelBottom;
    private int sheetY;
    private int navX, navWidth, contentX, contentWidth;
    private int viewportTop, viewportBottom, controlStart;
    private int scrollOffset, scrollMax, contentHeight;
    private int scrollThumbTop, scrollThumbHeight;
    private boolean compact, draggingScrollbar;
    private SiegeButton shuffleButton;
    private SiegeButton sourceModeButton;
    private boolean restoreSourceModeFocus;
    private SiegeButton copyPasteOpenKeyButton;
    private boolean captureCopyPasteOpenKey;
    /** Aviso corto en el pie, solo cuando hay algo que decir. */
    private String notice = "";
    private long noticeUntil;
    private boolean noticeIsError;
    private boolean closeAfterSaveWarning;

    private void setNotice(String text, boolean error) {
        notice = text;
        noticeIsError = error;
        noticeUntil = System.currentTimeMillis() + 5_000L;
    }

    public SiegeSettingsScreen(Screen parent) { this(parent, Section.VISUALS); }

    /**
     * Abre Ajustes directamente en una seccion. Lo usa el centro de comando
     * para mandar a Visuales en vez de repetir los dos interruptores.
     */
    public static SiegeSettingsScreen at(Screen parent, Section section) {
        return new SiegeSettingsScreen(parent, section);
    }

    private SiegeSettingsScreen(Screen parent, Section section) {
        super(Component.literal("SIEGE // SETTINGS"));
        this.parent = parent;
        this.section = section == null ? Section.VISUALS : section;
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        controlSlots.clear(); navButtons.clear(); musicTracks.clear();
        compact = width < 680 || height < 350;
        int margin = SiegeUiLayout.safeMargin(width, height);
        panelWidth = SiegeSettingsLayout.panelWidth(width, margin);
        panelX = (width - panelWidth) / 2;
        // El carril de cabecera vive en la banda superior; la hoja empieza en sheetY.
        panelY = compact ? 3 : 14;
        panelBottom = height - (compact ? 7 : 14);

        addRenderableWidget(new SiegeButton(8, 7, Math.min(88, Math.max(58, width / 7)), 19,
                Component.literal(label("VOLVER", "BACK")), b -> onClose(), ACCENT)
                .withIcon("back").setCompactCenter(true).withShortcut("Esc"));

        if (compact) initCompactNavigation(); else initWideNavigation();
        buildSectionControls();
        scrollOffset = SiegeUiLayout.clampScroll(SECTION_SCROLL.getOrDefault(section, 0), scrollMax);
        layoutControls();
        if (restoreSourceModeFocus && sourceModeButton != null && sourceModeButton.visible) {
            setFocused(sourceModeButton);
        }
        restoreSourceModeFocus = false;
    }

    private void initCompactNavigation() {
        navX = panelX;
        navWidth = panelWidth;
        int gap = SiegeSettingsLayout.NAV_GAP;
        Section[] values = Section.values();
        int h = SiegeSettingsLayout.NAV_BUTTON_HEIGHT;
        // Las cinco pestanas van en una sola fila siempre que sus nombres
        // quepan enteros; el sitio que ocupaban las demas filas es de lectura.
        int[] names = new int[values.length];
        int asked = gap * (values.length - 1);
        for (int i = 0; i < values.length; i++) {
            names[i] = font.width(sectionLabel(values[i]));
            asked += names[i] + 11;
        }
        int[] tabs = asked <= navWidth ? SiegeUiLayout.tabWidths(names, navWidth, gap) : null;
        int columns = tabs != null ? values.length : SiegeSettingsLayout.navigationColumns(navWidth);
        int cellW = SiegeSettingsLayout.navigationCellWidth(navWidth, columns);
        int nextX = navX;
        for (int i = 0; i < values.length; i++) {
            Section value = values[i];
            int row = i / columns, col = i % columns;
            int x = tabs != null ? nextX : navX + col * (cellW + gap);
            int w = tabs != null ? tabs[i] : col == columns - 1 ? navX + navWidth - x : cellW;
            nextX = x + w + gap;
            int navTop = SiegeSettingsLayout.compactNavigationTop(panelY);
            SiegeButton button = new SiegeButton(x, navTop + row * (h + gap), w, h,
                    Component.literal(sectionLabel(value)), b -> switchSection(value), sectionAccent(value))
                    .setCompactCenter(true).setSelected(value == section);
            button.setTooltip(Tooltip.create(Component.literal(sectionDescription(value))));
            navButtons.add(addRenderableWidget(button));
        }
        int rows = (values.length + columns - 1) / columns;
        contentX = panelX + 12;
        contentWidth = panelWidth - 20;
        viewportTop = SiegeSettingsLayout.compactIntroTop(panelY, rows);
        sheetY = SiegeSettingsLayout.compactNavigationBottom(panelY, rows) + 4;
        viewportBottom = panelBottom - 5;
        controlStart = viewportTop + (contentWidth < SiegeSettingsLayout.NARROW_INTRO_WIDTH ? 29 : 18);
    }

    private void initWideNavigation() {
        navX = panelX;
        navWidth = Math.min(170, Math.max(132, panelWidth / 5));
        sheetY = 35;
        int y = sheetY + 14;
        int h = 20;
        for (Section value : Section.values()) {
            SiegeButton button = new SiegeButton(navX, y, navWidth, h, Component.literal(sectionLabel(value)),
                    b -> switchSection(value), sectionAccent(value)).withIcon(sectionIcon(value)).setSelected(value == section);
            button.setTooltip(Tooltip.create(Component.literal(sectionDescription(value))));
            navButtons.add(addRenderableWidget(button));
            y += h + 5;
        }
        contentX = navX + navWidth + 27;
        contentWidth = panelX + panelWidth - 12 - contentX;
        viewportTop = sheetY + 11;
        viewportBottom = panelBottom - 8;
        controlStart = viewportTop + 21;
    }

    private void switchSection(Section value) {
        if (value == section) return;
        SECTION_SCROLL.put(section, scrollOffset);
        SiegeUiSounds.category();
        minecraft.setScreen(new SiegeSettingsScreen(parent, value));
    }

    private void buildSectionControls() {
        int h = compact ? 21 : 23;
        int sliderH = compact ? 27 : 31;
        int gap = compact ? 6 : 7;
        int y = 0;
        switch (section) {
            case VISUALS -> {
                add(group(label("PANEL", "PANEL")), y); y += GROUP_H;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("OSCURIDAD DEL PANEL", "PANEL DARKNESS")),
                        Math.round((SiegeConfig.panelDarkness - 20) * 100.0F / 70.0F),
                        p -> SiegeConfig.panelDarkness = 20 + Math.round(p * 70.0F / 100.0F))
                        .withValueText(p -> (20 + Math.round(p * 70.0F / 100.0F)) + "%"), y); y += sliderH + gap;
                add(group(label("ESCENA Y FONDOS", "SCENE AND BACKGROUNDS")), y); y += GROUP_H;
                add(toggle(label("FONDOS ANIMADOS", "ANIMATED BACKGROUNDS"), () -> SiegeConfig.animatedBackgrounds,
                        () -> SiegeConfig.animatedBackgrounds = !SiegeConfig.animatedBackgrounds, SiegeTheme.BLUE, h), y); y += h + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("MOVIMIENTO DEL FONDO", "BACKGROUND MOTION")),
                        SiegeConfig.backgroundMotionIntensity,
                        p -> SiegeConfig.backgroundMotionIntensity = p)
                        .withAccent(SiegeTheme.CYAN).withValueText(p -> p + "%"), y); y += sliderH + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("DURACIÓN DE ESCENA", "SCENE DURATION")),
                        Math.round((SiegeConfig.backgroundSceneSeconds - 12) * 100.0F / 48.0F),
                        p -> SiegeConfig.backgroundSceneSeconds = 12 + Math.round(p * 48.0F / 100.0F))
                        .withAccent(SiegeTheme.BLUE).withValueText(p -> (12 + Math.round(p * 48.0F / 100.0F)) + " s"), y); y += sliderH + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("FUNDIDO ENTRE ESCENAS", "SCENE CROSSFADE")),
                        SiegeConfig.backgroundCrossfadeSeconds * 10,
                        p -> SiegeConfig.backgroundCrossfadeSeconds = Math.round(p * 10.0F / 100.0F))
                        .withAccent(SiegeTheme.CYAN).withValueText(p -> Math.round(p * 10.0F / 100.0F) + " s"), y); y += sliderH + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("OSCURIDAD DEL FONDO", "BACKGROUND DARKNESS")),
                        Math.round(SiegeConfig.backgroundDarkness * 100.0F / 70.0F),
                        p -> SiegeConfig.backgroundDarkness = Math.round(p * 70.0F / 100.0F))
                        .withAccent(SiegeTheme.BLUE).withValueText(p -> Math.round(p * 70.0F / 100.0F) + "%"), y); y += sliderH + gap;
                add(toggle(label("LÍNEAS DE ESCANEO", "SCANLINES"), () -> SiegeConfig.scanlines,
                        () -> { SiegeConfig.scanlines = !SiegeConfig.scanlines; if (SiegeConfig.scanlines && SiegeConfig.scanlineIntensity == 0) SiegeConfig.scanlineIntensity = 45; }, SiegeTheme.BLUE, h), y); y += h + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("INTENSIDAD DE LAS LÍNEAS", "SCANLINE INTENSITY")), SiegeConfig.scanlineIntensity,
                        p -> { SiegeConfig.scanlineIntensity = p; SiegeConfig.scanlines = p > 0; })
                        .withAccent(SiegeTheme.BLUE), y); y += sliderH + gap;
                add(group(label("MOVIMIENTO", "MOTION")), y); y += GROUP_H;
                add(toggle(label("EFECTOS TÁCTICOS", "TACTICAL EFFECTS"), () -> SiegeConfig.menuEffects,
                        () -> SiegeConfig.menuEffects = !SiegeConfig.menuEffects, SiegeTheme.RED, h), y); y += h + gap;
                add(toggle(label("INTERFERENCIA DEL TÍTULO", "TITLE INTERFERENCE"), () -> SiegeConfig.titleInterference,
                        () -> SiegeConfig.titleInterference = !SiegeConfig.titleInterference, SiegeTheme.RED, h), y); y += h + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("INTENSIDAD DE INTERFERENCIA", "INTERFERENCE INTENSITY")),
                        SiegeConfig.interferenceIntensity, p -> SiegeConfig.interferenceIntensity = p)
                        .withValueText(p -> p + "%"), y); y += sliderH + gap;
                SiegeButton gallery = new SiegeButton(0, 0, contentWidth, h,
                        Component.literal(label("GALERÍA DE FONDOS", "BACKGROUND GALLERY")),
                        b -> { SECTION_SCROLL.put(section, scrollOffset); SiegeUiSounds.confirm(); minecraft.setScreen(new SiegeSceneScreen(this)); },
                        SiegeTheme.BLUE).withIcon("image");
                gallery.setTooltip(Tooltip.create(Component.literal(label(
                        "Elegir una escena, fijarla o volver a la rotación automática.",
                        "Choose a scene, pin it, or return to automatic rotation."))));
                add(gallery, y); y += h + gap;
                SiegeButton resume = new SiegeButton(0, 0, contentWidth, h,
                        Component.literal(label("REACTIVAR ROTACIÓN", "RESUME ROTATION")),
                        b -> { SiegeConfig.selectedScene = -1; SiegeConfig.animatedBackgrounds = true; SiegeConfig.save(); SiegeUiSounds.confirm(); },
                        SiegeTheme.BLUE).withIcon("play");
                // Con la rotación ya en marcha el botón no tendría nada que hacer:
                // se apaga en vez de prometer un cambio que no existe.
                boolean rotating = SiegeConfig.selectedScene < 0 && SiegeConfig.animatedBackgrounds;
                resume.active = !rotating;
                resume.setTooltip(Tooltip.create(Component.literal(rotating
                        ? label("La rotación automática ya está en marcha.",
                                "Automatic rotation is already running.")
                        : label("Quita la escena fijada y retoma el cambio automático de fondos.",
                                "Unpins the current scene and resumes automatic background rotation."))));
                add(resume, y); y += h + gap;
            }
            case AUDIO -> {
                add(toggle(label("MÚSICA", "MUSIC"), () -> SiegeConfig.music,
                        () -> SiegeConfig.music = !SiegeConfig.music, GOLD, h), y); y += h + gap;
                // 5.63: which families of tracks may play, then the personal library.
                SiegeButton sourceMode = new SiegeButton(0, 0, contentWidth, h, Component.literal(sourceModeText()), b -> {
                    SiegeMenuAudio.cycleMode();
                    String updated = sourceModeText();
                    b.setMessage(Component.literal(updated));
                    if (b instanceof SiegeButton button) button.withFaceLabel(updated);
                    b.setTooltip(Tooltip.create(Component.literal(help(updated))));
                    restoreSourceModeFocus = getFocused() == b;
                    // Rebuild the projected track list; slot numbers depend on
                    // the source filter and an old row must never select a new song.
                    SECTION_SCROLL.put(section, scrollOffset);
                    SiegeUiSounds.selection();
                    rebuildWidgets();
                }, SiegeTheme.CYAN).withIcon("music").withFaceLabel(sourceModeText());
                sourceModeButton = sourceMode;
                sourceMode.setTooltip(Tooltip.create(Component.literal(help(sourceModeText()))));
                add(sourceMode, y); y += h + gap;
                SiegeButton personal = new SiegeButton(0, 0, contentWidth, h,
                        Component.literal(label("MIS MÚSICAS · AGREGAR POR ENLACE", "MY MUSIC · ADD BY LINK")),
                        b -> { SiegeUiSounds.confirm(); minecraft.setScreen(new SiegePersonalMusicScreen(SiegeSettingsScreen.this)); },
                        SiegeTheme.GREEN).withIcon("music").withBadge(personalBadge());
                personal.setTooltip(Tooltip.create(Component.literal(label(
                        "Admite enlaces de YouTube/SoundCloud o archivos .ogg/.wav. La selección decide entre sólo SIEGE, sólo pistas propias o una mezcla.",
                        "Paste YouTube/SoundCloud links or copy .ogg/.wav files. Choose SIEGE only, personal tracks only, or a mix."))));
                add(personal, y); y += h + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("VOLUMEN DE MÚSICA", "MUSIC VOLUME")), SiegeConfig.musicVolume,
                        SiegeMusic::setVolumeLive).withAccent(GOLD)
                        .withReleasePreview(SiegeUiSounds::confirm), y); y += sliderH + gap;
                int third = Math.max(46, (contentWidth - gap * 2) / 3);
                SiegeButton prev = new SiegeButton(0, 0, third, h, Component.literal("← " + label("ANTERIOR", "PREVIOUS")), b -> { SiegeMusic.previousTrack(); SiegeUiSounds.nextTrack(); }, GOLD).setCompactCenter(true);
                SiegeButton restart = new SiegeButton(0, 0, third, h, Component.literal(label("REINICIAR", "RESTART")), b -> { SiegeMusic.restartTrack(); SiegeUiSounds.confirm(); }, GOLD).setCompactCenter(true);
                SiegeButton next = new SiegeButton(0, 0, third, h, Component.literal(label("SIGUIENTE →", "NEXT →")), b -> { SiegeMusic.nextTrack(); SiegeUiSounds.nextTrack(); }, GOLD).setCompactCenter(true);
                prev.setTooltip(Tooltip.create(Component.literal(label("Reproduce la pista anterior.", "Play the previous track."))));
                restart.setTooltip(Tooltip.create(Component.literal(label("Vuelve al inicio de la pista actual.", "Restart the current track from the beginning."))));
                next.setTooltip(Tooltip.create(Component.literal(label("Avanza a la pista siguiente.", "Skip to the next track."))));
                addRow(List.of(prev, restart, next), y, gap); y += h + gap;
                add(toggle(label("AVISO DE NUEVA PISTA", "NEW TRACK NOTICE"), () -> SiegeConfig.trackAnnouncements,
                        () -> SiegeConfig.trackAnnouncements = !SiegeConfig.trackAnnouncements, GOLD, h), y); y += h + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("DURACIÓN DEL AVISO", "NOTICE DURATION")),
                        Math.round((SiegeConfig.trackNoticeSeconds - 3) * 100.0F / 12.0F),
                        p -> SiegeConfig.trackNoticeSeconds = 3 + Math.round(p * 12.0F / 100.0F))
                        .withAccent(GOLD).withValueText(p -> (3 + Math.round(p * 12.0F / 100.0F)) + " s"), y); y += sliderH + gap;
                shuffleButton = new SiegeButton(0, 0, contentWidth, h, Component.literal(label("ORDEN ALEATORIO SIN REPETIR", "SHUFFLE WITHOUT REPEATS")),
                        b -> { SiegeMusic.selectTrack(-1); SiegeUiSounds.confirm(); refreshMusicStates(); }, GOLD).withIcon("music");
                shuffleButton.setTooltip(Tooltip.create(Component.literal(label(
                        "Suenan pistas al azar, sin repetir hasta completar el ciclo.",
                        "Picks tracks at random without repeating until the cycle completes."))));
                add(shuffleButton, y); y += h + gap;
                // 5.63: only the packaged soundtrack is listed inline. Personal tracks
                // are managed in "MIS MÚSICAS"; a player with 64 of them must not turn
                // this tab into an endless scroll.
                List<String> tracks = SiegeMusic.trackNames();
                int inlineTracks = SiegeConfig.musicSource == SiegeConfig.MusicSource.PERSONAL_ONLY
                        ? 0 : Math.min(tracks.size(), SiegeMusic.bundledCount());
                for (int i = 0; i < inlineTracks; i++) {
                    int index = i;
                    SiegeButton track = new SiegeButton(0, 0, contentWidth, h, Component.literal((i + 1) + "  " + tracks.get(i)),
                            b -> { SiegeMusic.selectTrack(index); SiegeUiSounds.selection(); refreshMusicStates(); }, GOLD).withIcon("music");
                    musicTracks.add(track); add(track, y); y += h + gap;
                }
                if (tracks.size() > inlineTracks) {
                    add(new SiegeButton(0, 0, contentWidth, h, Component.literal(label(
                            "PISTAS PROPIAS: " + SiegePersonalMusic.readyCount() + " · ADMINISTRAR",
                            "PERSONAL TRACKS: " + SiegePersonalMusic.readyCount() + " · MANAGE")),
                            b -> { SiegeUiSounds.confirm(); minecraft.setScreen(new SiegePersonalMusicScreen(SiegeSettingsScreen.this)); },
                            SiegeTheme.GREEN).withIcon("music"), y); y += h + gap;
                }
                add(group(label("SONIDOS DE INTERFAZ", "INTERFACE SOUNDS")), y); y += GROUP_H;
                add(toggle(label("SONIDOS DE INTERFAZ", "UI SOUNDS"), () -> SiegeConfig.uiSounds,
                        () -> SiegeConfig.uiSounds = !SiegeConfig.uiSounds, SiegeTheme.CYAN, h), y); y += h + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("VOLUMEN DE LA INTERFAZ", "UI VOLUME")), SiegeConfig.uiVolume,
                        p -> SiegeConfig.uiVolume = p).withAccent(SiegeTheme.CYAN)
                        .withReleasePreview(SiegeUiSounds::confirm), y); y += sliderH + gap;
                add(toggle(label("SONIDO AL SEÑALAR", "HOVER SOUND"), () -> SiegeConfig.hoverSounds,
                        () -> SiegeConfig.hoverSounds = !SiegeConfig.hoverSounds, SiegeTheme.CYAN, h), y); y += h + gap;
            }
            case READING -> {
                add(group(label("EXPEDIENTES", "DOSSIERS")), y); y += GROUP_H;
                add(toggle(label("MODO LECTURA AL ABRIR", "OPEN IN READING MODE"), () -> SiegeConfig.intelReadingMode,
                        () -> SiegeConfig.intelReadingMode = !SiegeConfig.intelReadingMode, GOLD, h), y); y += h + gap;
                add(toggle(label("LECTURA CÓMODA", "COMFORTABLE READING"), () -> SiegeConfig.comfortableReading,
                        () -> SiegeConfig.comfortableReading = !SiegeConfig.comfortableReading, GOLD, h), y); y += h + gap;
                add(toggle(label("SPOILERS A LA VISTA", "SPOILERS VISIBLE"), () -> SiegeConfig.revealSpoilers,
                        () -> SiegeConfig.revealSpoilers = !SiegeConfig.revealSpoilers, SiegeTheme.RED, h), y); y += h + gap;
                add(toggle(label("PAPEL OSCURO", "DARK PAPER"), () -> SiegeConfig.darkIntelPaper,
                        () -> SiegeConfig.darkIntelPaper = !SiegeConfig.darkIntelPaper, GOLD, h), y); y += h + gap;
                add(toggle(label("INTEL EN PORTADA", "HOME INTEL"), () -> SiegeConfig.mainMenuIntel,
                        () -> SiegeConfig.mainMenuIntel = !SiegeConfig.mainMenuIntel, GOLD, h), y); y += h + gap;
                add(toggle(label("ANIMACIONES DE INTEL", "INTEL ANIMATIONS"), () -> SiegeConfig.animatedIntel,
                        () -> SiegeConfig.animatedIntel = !SiegeConfig.animatedIntel, GOLD, h), y); y += h + gap;
                add(toggle(label("ROTACIÓN AUTOMÁTICA", "AUTO ROTATE"), () -> SiegeConfig.autoRotateIntel,
                        () -> SiegeConfig.autoRotateIntel = !SiegeConfig.autoRotateIntel, GOLD, h), y); y += h + gap;
                add(toggle(label("PAUSA AL LEER", "PAUSE WHILE READING"), () -> SiegeConfig.pauseIntelOnHover,
                        () -> SiegeConfig.pauseIntelOnHover = !SiegeConfig.pauseIntelOnHover, GOLD, h), y); y += h + gap;
                add(toggle(label("PROGRESO DE ROTACIÓN", "ROTATION PROGRESS"), () -> SiegeConfig.showIntelProgress,
                        () -> SiegeConfig.showIntelProgress = !SiegeConfig.showIntelProgress, GOLD, h), y); y += h + gap;
                add(toggle(label("ESTADO DEL EXPEDIENTE", "DOSSIER STATE"), () -> SiegeConfig.showIntelState,
                        () -> SiegeConfig.showIntelState = !SiegeConfig.showIntelState, GOLD, h), y); y += h + gap;
                add(new SiegeButton(0, 0, contentWidth, h, Component.literal(label("ABRIR INTEL", "OPEN INTEL")),
                        b -> { SiegeUiSounds.confirm(); minecraft.setScreen(new IntelScreenV3(this)); }, GOLD).withIcon("intel"), y); y += h + gap;
                add(group(label("ACCESIBILIDAD", "ACCESSIBILITY")), y); y += GROUP_H;
                add(toggle(label("CONTRASTE AUTOMÁTICO", "AUTO CONTRAST"), () -> SiegeConfig.autoContrast,
                        () -> SiegeConfig.autoContrast = !SiegeConfig.autoContrast, SiegeTheme.CYAN, h), y); y += h + gap;
                add(toggle(label("ALTO CONTRASTE", "HIGH CONTRAST"), () -> SiegeConfig.highContrast,
                        () -> SiegeConfig.highContrast = !SiegeConfig.highContrast, SiegeTheme.CYAN, h), y); y += h + gap;
                add(toggle(label("REDUCIR DESTELLOS", "REDUCE FLASHES"), () -> SiegeConfig.reduceFlashes,
                        () -> SiegeConfig.reduceFlashes = !SiegeConfig.reduceFlashes, SiegeTheme.GREEN, h), y); y += h + gap;
                add(toggle(label("MOVIMIENTO REDUCIDO", "REDUCED MOTION"), () -> SiegeConfig.reducedMotion,
                        () -> SiegeConfig.reducedMotion = !SiegeConfig.reducedMotion, SiegeTheme.GREEN, h), y); y += h + gap;
            }
            case HOTKEYS -> {
                add(new SiegeButton(0, 0, contentWidth, h, Component.literal(label(
                        "COPYPASTEMOD · MIS TEXTOS", "COPYPASTEMOD · MY TEXT")),
                        b -> { SiegeUiSounds.confirm(); minecraft.setScreen(new SiegeCopyPasteScreen(this)); },
                        SiegeTheme.CYAN).withIcon("intel")
                        .withBadge(SiegeCopyPaste.library().countWithText() + "/" + SiegeCopyPasteLibrary.SLOT_COUNT), y);
                y += h + gap;
                add(toggle(label("ATAJOS EN PARTIDA", "HOTKEYS IN GAME"), () -> SiegeConfig.copyPasteEnabled,
                        () -> { SiegeConfig.copyPasteEnabled = !SiegeConfig.copyPasteEnabled; SiegeConfig.save(); },
                        SiegeTheme.CYAN, h), y); y += h + gap;
                copyPasteOpenKeyButton = new SiegeButton(0, 0, contentWidth, h,
                        Component.literal(copyPasteOpenKeyLabel()), b -> {
                    captureCopyPasteOpenKey = true;
                    b.setMessage(Component.literal(label("ESPERANDO UNA TECLA…", "WAITING FOR A KEY…")));
                    SiegeUiSounds.selection();
                }, SiegeTheme.GOLD).withIcon("settings");
                copyPasteOpenKeyButton.setTooltip(Tooltip.create(Component.literal(label(
                        "Cambia la tecla que abre Mis Textos. Supr restaura Alt Gr.",
                        "Change the key that opens My Texts. Delete restores Right Alt."))));
                add(copyPasteOpenKeyButton, y); y += h + gap;
            }
            case SYSTEM -> {
                SiegeButton diagnostics = new SiegeButton(0, 0, contentWidth, h,
                        Component.literal(label("DIAGNÓSTICO Y RECUPERACIÓN", "DIAGNOSTICS & RECOVERY")),
                        b -> { SiegeUiSounds.confirm(); minecraft.setScreen(new SiegeDiagnosticsScreen(this)); },
                        SiegeRuntimeStatus.healthAccent()).withIcon("overview");
                // El recuento de hallazgos se ve antes de abrir el parte.
                int pending = pendingFindings();
                diagnostics.withBadge(pending == 0 ? "" : Integer.toString(pending));
                diagnostics.setTooltip(Tooltip.create(Component.literal(label(
                        "Parte de revisión y recuperaciones seguras; nada se aplica sin confirmarlo.",
                        "Inspection report and safe recoveries; nothing is applied without confirmation."))));
                add(diagnostics, y); y += h + gap;
                add(new SiegeButton(0, 0, contentWidth, h, Component.literal(label("OPCIONES DE MINECRAFT", "MINECRAFT OPTIONS")),
                        b -> { SiegeUiSounds.click(); minecraft.setScreen(new OptionsScreen(this, minecraft.options)); }, SiegeTheme.ORANGE).withIcon("settings"), y); y += h + gap;
                add(new SiegeButton(0, 0, contentWidth, h, Component.literal(label("BIBLIOTECA SIEGE", "SIEGE LIBRARY")),
                        b -> { SiegeUiSounds.click(); minecraft.setScreen(new SiegeGuideScreen(this)); }, GOLD).withIcon("intel"), y); y += h + gap;
                // Auto contrast is an accessibility switch and lives in READING only:
                // two switches for one value in two tabs is exactly the confusion 5.63 removes.
                add(toggle(label("CONFIRMAR AL SALIR", "CONFIRM BEFORE QUIT"), () -> SiegeConfig.confirmQuit,
                        () -> SiegeConfig.confirmQuit = !SiegeConfig.confirmQuit, SiegeTheme.RED, h), y); y += h + gap;
                add(new SiegeButton(0, 0, contentWidth, h, Component.literal(label("RESTABLECER CONFIGURACIÓN SIEGE", "RESET SIEGE SETTINGS")),
                        b -> confirmReset(), SiegeTheme.RED).withIcon("warning"), y); y += h + gap;
            }
        }
        contentHeight = Math.max(0, y);
        int visible = Math.max(1, viewportBottom - controlStart);
        scrollMax = Math.max(0, contentHeight - visible);
    }

    /** Alto de una linea de grupo: separa bloques sin gastar una fila de control. */
    // 5.68: 18 px de cabecera de grupo y 6 de aire. Los grupos de ajustes se
    // pisaban entre si cuando habia dos seguidos, y a escala 2 se leia como un
    // unico bloque de botones.
    private static final int GROUP_H = 18;

    /** Marca de bloque dentro de una seccion; no es un control. */
    private AbstractWidget group(String text) {
        SiegeButton marker = new SiegeButton(0, 0, contentWidth, GROUP_H - 3,
                Component.literal(text), b -> { }, sectionAccent(section)).setHeading(true).onPaper();
        marker.active = false;
        return marker;
    }

    private void add(AbstractWidget widget, int baseY) {
        if (widget instanceof SiegeSlider slider) slider.onPaper();
        if (widget instanceof SiegeButton button) button.onPaper();
        if (widget instanceof SiegeSlider slider) {
            String base = help(widget.getMessage().getString());
            slider.setTooltip(Tooltip.create(Component.literal(base + "\n" + label(
                    "Flechas: ajustar · Mayús + flechas: de 10 en 10.",
                    "Arrows: adjust · Shift + arrows: 10 at a time."))));
        }
        widget.setX(contentX);
        widget.setWidth(contentWidth);
        addRenderableWidget(widget);
        controlSlots.add(new Slot(widget, baseY));
    }

    private void addRow(List<? extends AbstractWidget> widgets, int baseY, int gap) {
        int count = widgets.size();
        int cell = Math.max(1, (contentWidth - gap * (count - 1)) / count);
        for (int i = 0; i < count; i++) {
            AbstractWidget widget = widgets.get(i);
            int x = contentX + i * (cell + gap);
            int w = i == count - 1 ? contentX + contentWidth - x : cell;
            widget.setX(x); widget.setWidth(w);
            if (widget instanceof SiegeButton button) button.onPaper();
            addRenderableWidget(widget);
            controlSlots.add(new Slot(widget, baseY, x - contentX, w));
        }
    }

    private SiegeButton toggle(String text, Flag get, Runnable flip, int accent, int h) {
        SiegeButton button = new SiegeButton(0, 0, contentWidth, h, Component.literal(text), b -> {
            flip.run(); SiegeConfig.save(); SiegeUiSounds.click(); updateToggle((SiegeButton)b, text, get.get());
        }, accent).withFaceLabel(text);
        updateToggle(button, text, get.get());
        button.setTooltip(Tooltip.create(Component.literal(help(text))));
        return button;
    }

    private void updateToggle(SiegeButton button, String text, boolean enabled) {
        button.setMessage(Component.literal(text + ": " + label(enabled ? "SÍ" : "NO", enabled ? "YES" : "NO")));
        button.setFormValue(enabled);
    }

    private void confirmReset() {
        minecraft.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) {
                SiegeConfig.resetDefaults();
                boolean saved = SiegeConfig.lastSaveSucceeded;
                SiegeSettingsScreen next = new SiegeSettingsScreen(parent, saved ? Section.VISUALS : Section.SYSTEM);
                if (saved) {
                    SiegeCopyPasteKeys.applySavedBinding();
                    SiegeMenuAudio.refreshVolume();
                    String backup = SiegeConfig.lastBackupName();
                    next.setNotice(backup.isBlank() ? label("Preferencias restablecidas.", "Preferences reset.")
                            : label("Restablecido. Copia anterior: " + backup, "Reset. Previous copy: " + backup), false);
                    SiegeUiSounds.confirm();
                } else {
                    next.setNotice(label("No se pudo completar el restablecimiento; revisar el archivo de ajustes.",
                            "Reset could not be completed; check the settings file."), true);
                    SiegeUiSounds.warning();
                }
                minecraft.setScreen(next);
            } else minecraft.setScreen(new SiegeSettingsScreen(parent, Section.SYSTEM));
        }, Component.literal(label("¿RESTABLECER SIEGE?", "RESET SIEGE?")),
                Component.literal(label("Se restaurarán únicamente las preferencias del cliente SIEGE. Antes se guarda una copia fechada en la carpeta config.",
                        "Only SIEGE client preferences will be restored. A dated copy is saved in the config folder first."))));
    }

    private void layoutControls() {
        for (Slot slot : controlSlots) {
            AbstractWidget widget = slot.widget();
            int y = controlStart + slot.baseY() - scrollOffset;
            widget.setY(y);
            widget.setX(contentX + slot.relativeX());
            int room = contentWidth - (scrollMax > 0 ? 7 : 0);
            // La barra tiene su propia calle: antes los controles la tapaban.
            widget.setWidth(slot.width() <= 0 ? room : Math.max(24, Math.min(slot.width(), room - slot.relativeX())));
            // Se corta en el borde de la hoja, como cualquier impreso: ocultar la
            // fila entera dejaba media ventana en blanco.
            widget.visible = onSheet(widget);
            // Hidden scrolled-out widgets must not retain keyboard activation.
            if (!widget.visible && getFocused() == widget) setFocused(null);
        }
        refreshMusicStates();
    }

    private boolean onSheet(AbstractWidget widget) {
        return widget.getY() < viewportBottom - 2 && widget.getY() + widget.getHeight() > controlStart + 2;
    }

    /** Hallazgos pendientes del parte, para que la sección los anuncie. */
    private int pendingFindings() {
        return (int)SiegeDiagnosticReport.entries(spanish()).stream()
                .filter(entry -> entry.severity() != SiegeDiagnosticReport.Severity.OK).count();
    }

    private String sourceModeText() {
        return label("FUENTE DE MÚSICA: ", "MUSIC SOURCE: ") + SiegeMenuAudio.modeLabel(spanish());
    }

    private String personalBadge() {
        int ready = SiegePersonalMusic.readyCount();
        int total = SiegePersonalMusic.totalCount();
        if (total == 0) return label("NINGUNA", "NONE");
        return ready + "/" + total;
    }

    private void refreshMusicStates() {
        // An unresolved or unavailable durable pin may play via fallback, but
        // is not the same player choice as explicitly selecting shuffle.
        boolean shuffleChosen = "".equals(SiegeConfig.selectedTrackKey);
        if (shuffleButton != null) shuffleButton.setSelected(shuffleChosen)
                .withBadge(shuffleChosen ? label("ACTIVO", "ACTIVE") : "");
        for (int i = 0; i < musicTracks.size(); i++) {
            SiegeButton track = musicTracks.get(i);
            boolean selected = SiegeConfig.selectedTrack == i;
            boolean live = SiegeMusic.isActuallyPlaying() && SiegeMusic.currentTrackNumber() == i + 1;
            track.setSelected(selected).withBadge(live ? label("SUENA", "LIVE") : selected ? label("FIJO", "PINNED") : "");
            track.withIcon(live ? "play" : "music");
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying();
        layoutControls();
        SiegeScreenChrome.renderDesk(g, width, height, this);
        int sheetX = contentX - 12;
        SiegePaper.sheet(g, sheetX, sheetY, panelX + panelWidth - sheetX, panelBottom - sheetY, sectionAccent(section));

        String detail = sectionKicker(section);
        SiegeScreenChrome.renderLetterhead(g, this, width, Math.min(88, Math.max(58, width / 7)) + 18, width - 10,
                label("CONFIGURACIÓN", "SETTINGS"), detail, sectionAccent(section));
        if (!compact) {
            g.drawString(font, label("SECCIONES", "SECTIONS"), navX + 2, sheetY + 2, SiegeTheme.MUTED, false);
        }
        renderSectionIntro(g);
        renderScrollBar(g, mouseX, mouseY);
        // El aviso ocupa el renglon de la descripcion.
        String warning = "";
        int warningColor = SiegePaper.tint(SiegeTheme.ORANGE);
        // A recent action's result must not be hidden by a persistent warning.
        String selectionWarning = SiegeMenuAudio.selectionWarning(spanish());
        if (closeAfterSaveWarning && !SiegeConfig.lastSaveSucceeded) {
            warning = label("SIN GUARDAR · VOLVER otra vez para salir", "UNSAVED · press BACK again to leave");
        } else if (!SiegeConfig.lastSaveSucceeded) {
            warning = label("AJUSTES NO GUARDADOS · revisar el archivo", "SETTINGS NOT SAVED · check the file");
        } else if (!notice.isEmpty() && System.currentTimeMillis() < noticeUntil) {
            warning = notice;
            if (!noticeIsError) warningColor = SiegePaper.tint(SiegeTheme.GREEN);
        } else if (!selectionWarning.isEmpty()) {
            warning = selectionWarning;
        }
        renderSectionDescription(g, warning, warningColor);

        // Los controles se dibujan aparte, recortados por la hoja; el resto sigue
        // el camino normal de la pantalla.
        for (Slot slot : controlSlots) slot.widget().visible = false;
        super.render(g, mouseX, mouseY, partialTick);
        boolean inside = mouseY >= controlStart && mouseY < viewportBottom;
        g.enableScissor(contentX - 4, controlStart, contentX + contentWidth + 2, viewportBottom);
        for (Slot slot : controlSlots) {
            AbstractWidget widget = slot.widget();
            widget.visible = onSheet(widget);
            widget.render(g, inside ? mouseX : -1, inside ? mouseY : -1, partialTick);
        }
        g.disableScissor();

        SiegeUiSounds.updateHover(children());
        refreshMusicStates();
    }

    private void renderSectionIntro(GuiGraphics g) {
        SiegeSettingsLayout.Intro intro = SiegeSettingsLayout.intro(contentWidth, font.width(sectionDescription(section)));
        g.drawString(font, fit(sectionTitle(section), intro.kickerWidth()), contentX, viewportTop, SiegePaper.ink(), false);
        int rule = controlStart - 5;
        g.fill(contentX, rule, contentX + contentWidth, rule + 1, SiegePaper.rule());
        g.fill(contentX, rule, contentX + Math.min(34, contentWidth), rule + 2, SiegePaper.tint(sectionAccent(section)));
    }

    /** Descripcion de la seccion o, si hay algo que decir, el aviso que la sustituye. */
    private void renderSectionDescription(GuiGraphics g, String warning, int warningColor) {
        int y = viewportTop;
        String profile = warning.isEmpty() ? sectionDescription(section) : warning;
        SiegeSettingsLayout.Intro intro = SiegeSettingsLayout.intro(contentWidth, font.width(profile));
        String fittedDescription = fit(profile, intro.profileWidth());
        int descriptionX = intro.centerProfile() ? contentX
                : contentX + Math.max(0, contentWidth - font.width(fittedDescription));

        g.drawString(font, fittedDescription, descriptionX, y + intro.profileY(),
                warning.isEmpty() ? SiegePaper.muted() : warningColor, false);
    }

    private void renderScrollBar(GuiGraphics g, int mouseX, int mouseY) {
        if (scrollMax <= 0) return;
        int trackH = Math.max(1, viewportBottom - controlStart);
        int thumb = SiegeUiLayout.scrollThumb(trackH, trackH + scrollMax);
        int top = controlStart + (trackH - thumb) * scrollOffset / Math.max(1, scrollMax);
        scrollThumbTop = top; scrollThumbHeight = thumb;
        boolean hot = mouseX >= contentX + contentWidth - 7 && mouseX <= contentX + contentWidth
                && mouseY >= controlStart && mouseY < viewportBottom;
        int x = contentX + contentWidth - 3;
        g.fill(x + 1, controlStart, x + 2, viewportBottom, SiegePaper.rule());
        g.fill(x, top, x + 3, top + thumb, hot || draggingScrollbar ? SiegePaper.ink() : SiegePaper.tint(sectionAccent(section)));
    }

    private String copyPasteOpenKeyLabel() {
        return label("ABRIR MIS TEXTOS: ", "OPEN MY TEXTS: ")
                + SiegeCopyPasteLibrary.keyLabel(SiegeConfig.copyPasteOpenKey, spanish());
    }

    public boolean captureOpenKey(int keyCode, int modifiers) {
        if (!captureCopyPasteOpenKey) return false;
        captureCopyPasteOpenKey = false;
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            setNotice(label("Captura cancelada.", "Key capture cancelled."), false);
        } else {
            int selectedKey = keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_DELETE ? 346 : keyCode;
            if (!SiegeCopyPasteKeys.applyOpenKey(selectedKey)) {
                setNotice(label("No se pudo asignar o guardar la tecla; se conserva la anterior.",
                        "The key could not be assigned or saved; the previous binding is unchanged."), true);
            } else {
                SiegeUiSounds.confirm();
                setNotice(label("Tecla de acceso actualizada.", "Access key updated."), false);
            }
        }
        if (copyPasteOpenKeyButton != null) copyPasteOpenKeyButton.setMessage(Component.literal(copyPasteOpenKeyLabel()));
        return true;
    }

    /**
     * Teclado en Ajustes: AvPag/RePag e Inicio/Fin mueven la seccion.
     *
     * La seccion puede medir dos pantallas y la rueda era la unica forma de
     * llegar al final; con el teclado se recorre igual que el resto de SIEGE.
     * Arriba/abajo y J/K desplazan el contenido; izquierda/derecha siguen
     * ajustando sliders enfocados y Tab conserva la navegacion entre controles.
     */
    /** Teclas de la ficha, declaradas una sola vez (5.70). */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (captureOpenKey(keyCode, modifiers)) return true;
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_TAB && focusBeyondSheet((modifiers & 1) != 0)) return true;

        SiegeListKeys.Action action = SiegeListKeys.action(keyCode, modifiers);
        if (action == SiegeListKeys.Action.NONE) return super.keyPressed(keyCode, scanCode, modifiers);
        int controlH = compact ? 20 : 22;
        int rowStep = controlH + 6;
        int visibleRows = Math.max(1, (viewportBottom - controlStart) / Math.max(1, rowStep));
        SiegeSettingsScroll.Command command = switch (action) {
            case PREVIOUS -> SiegeSettingsScroll.Command.PREVIOUS;
            case NEXT -> SiegeSettingsScroll.Command.NEXT;
            case PAGE_UP -> SiegeSettingsScroll.Command.PAGE_UP;
            case PAGE_DOWN -> SiegeSettingsScroll.Command.PAGE_DOWN;
            case FIRST -> SiegeSettingsScroll.Command.FIRST;
            case LAST -> SiegeSettingsScroll.Command.LAST;
            case NONE -> SiegeSettingsScroll.Command.NONE;
        };
        int before = scrollOffset;
        scrollOffset = SiegeSettingsScroll.apply(scrollOffset, scrollMax, visibleRows, rowStep, command);
        if (scrollOffset != before) {
            SECTION_SCROLL.put(section, scrollOffset);
            layoutControls();
            SiegeUiSounds.click();
        }
        return true;
    }

    /**
     * Tab recorre toda la seccion y no solo lo que se ve: si el control siguiente
     * queda fuera de la hoja, la hoja avanza hasta el.
     */
    private boolean focusBeyondSheet(boolean back) {
        int from = -1;
        for (int i = 0; i < controlSlots.size(); i++) if (controlSlots.get(i).widget() == getFocused()) from = i;
        if (from < 0) return false;
        for (int i = from + (back ? -1 : 1); i >= 0 && i < controlSlots.size(); i += back ? -1 : 1) {
            Slot slot = controlSlots.get(i);
            if (!slot.widget().active) continue;
            int top = slot.baseY(), bottom = top + slot.widget().getHeight();
            int room = viewportBottom - controlStart;
            if (top >= scrollOffset && bottom <= scrollOffset + room) return false;
            scrollOffset = SiegeUiLayout.clampScroll(top < scrollOffset ? top - GROUP_H : bottom - room + 6, scrollMax);
            SECTION_SCROLL.put(section, scrollOffset);
            layoutControls();
            setFocused(slot.widget());
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        if (scrollMax > 0 && Double.isFinite(delta) && delta != 0.0D
                && x >= contentX && x < contentX + contentWidth
                && y >= controlStart && y < viewportBottom) {
            int next = SiegeSettingsScroll.applyWheel(scrollOffset, scrollMax, delta, 30);
            if (next != scrollOffset) {
                scrollOffset = next;
                SECTION_SCROLL.put(section, scrollOffset);
                layoutControls();
            }
            return true;
        }
        return super.mouseScrolled(x, y, delta);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && scrollMax > 0 && x >= contentX + contentWidth - 8 && x <= contentX + contentWidth
                && y >= controlStart && y < viewportBottom) {
            draggingScrollbar = true; scrollTo(y); return true;
        }
        // Lo que asoma cortado solo responde dentro de la hoja.
        if (x >= contentX && x <= contentX + contentWidth && y >= viewportTop
                && (y < controlStart || y >= viewportBottom)) return false;
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (draggingScrollbar && button == 0) { scrollTo(y); return true; }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        boolean handled = button == 0 && draggingScrollbar;
        if (button == 0) draggingScrollbar = false;
        return super.mouseReleased(x, y, button) || handled;
    }

    private void scrollTo(double y) {
        int track = Math.max(1, viewportBottom - controlStart - scrollThumbHeight);
        double fraction = (y - controlStart - scrollThumbHeight / 2.0) / track;
        scrollOffset = SiegeUiLayout.clampScroll((int)Math.round(Math.max(0, Math.min(1, fraction)) * scrollMax), scrollMax);
        SECTION_SCROLL.put(section, scrollOffset); layoutControls();
    }

    private String help(String text) {
        if (text.contains("OSCURIDAD DEL PANEL") || text.contains("PANEL DARKNESS")) return label(
                "Regula la opacidad de las placas bajo texto y controles; no oscurece toda la escena.",
                "Changes the darkness of text and control panels, not the whole background.");
        if (text.contains("FONDOS ANIMADOS") || text.contains("ANIMATED BACKGROUNDS")) return label(
                "Activa la rotación de escenas. Al apagarla, la escena actual queda fija.",
                "Enables scene rotation. Turning it off keeps the current scene in place.");
        if (text.contains("MOVIMIENTO DEL FONDO") || text.contains("BACKGROUND MOTION")) return label(
                "Define cuánto se desplaza la escena de la portada y de las previsualizaciones; dentro de una hoja la escena queda quieta para no competir con la lectura. Movimiento reducido y Reducir destellos lo anulan.",
                "Sets how much the cover scene and previews drift; inside a sheet the scene stays still so it never competes with reading. Reduced Motion and Reduce Flashes override it.");
        if (text.contains("DURACIÓN DE ESCENA") || text.contains("SCENE DURATION")) return label(
                "Tiempo que una escena permanece activa antes de pasar a la siguiente.",
                "How long a scene remains active before rotating to the next one.");
        if (text.contains("FUNDIDO") || text.contains("CROSSFADE")) return label(
                "Duración de la transición entre fondos. Movimiento reducido la suspende temporalmente; el valor guardado se conserva. En 0 s el cambio es inmediato.",
                "Duration of the transition between scenes. Reduced Motion suspends it temporarily; the saved value is preserved. At 0 s the change is immediate.");
        if (text.contains("OSCURIDAD DEL FONDO") || text.contains("BACKGROUND DARKNESS")) return label(
                "Ajusta la sombra sobre la escena completa para separar mejor el menú del fondo.",
                "Adjusts the shade over the full scene to separate the menu from the background.");
        if (text.contains("SCAN") || text.contains("ESCANEO") || text.contains("INTENSIDAD DE LAS LÍNEAS")) return label(
                "Controla las líneas sobre el fondo; la intensidad a 0 % las desactiva.",
                "Controls lines over the background; 0% intensity turns them off.");
        if (text.contains("EFECTOS TÁCTICOS") || text.contains("TACTICAL EFFECTS")) return label(
                "Activa barridos y respuestas animadas del menú. Movimiento reducido los desactiva.",
                "Enables menu sweeps and animated feedback. Reduced Motion disables them.");
        if (text.contains("INTENSIDAD DE INTERFERENCIA") || text.contains("INTERFERENCE INTENSITY")) return label(
                "Ajusta la fuerza del barrido de señal en el título; 0 % lo deja sin efecto.",
                "Sets the title signal-sweep strength; 0% removes the effect.");
        if (text.contains("INTERFERENCIA") || text.contains("INTERFERENCE")) return label(
                "Controla el efecto de señal del título. Reducir destellos tiene prioridad.",
                "Controls the title signal effect. Reduce Flashes takes priority.");
        if (text.contains("VOLUMEN DE MÚSICA") || text.contains("MUSIC VOLUME")) return label(
                "Ajusta solo la banda sonora SIEGE; los sonidos de interfaz y Minecraft tienen volumen aparte.",
                "Adjusts only the SIEGE soundtrack; interface and Minecraft sounds have separate volume controls.");
        if (text.contains("FUENTE DE MÚSICA") || text.contains("MUSIC SOURCE")) return label(
                "Alterna entre banda sonora SIEGE, pistas propias o ambas. La biblioteca propia no se borra.",
                "Switches between SIEGE tracks, personal tracks or both. The personal library is never deleted.");
        if (text.contains("AVISO DE NUEVA PISTA") || text.contains("NEW TRACK NOTICE")) return label(
                "Muestra en la portada una tarjeta temporal con el nombre cuando empieza otra pista.",
                "Shows a temporary title-screen card when another track starts.");
        if (text.contains("DURACIÓN DEL AVISO") || text.contains("NOTICE DURATION")) return label(
                "Cuánto tiempo permanece en pantalla la tarjeta de pista nueva.",
                "How long the new-track card stays on screen.");
        if (text.contains("VOLUMEN DE LA INTERFAZ") || text.contains("UI VOLUME")) return label(
                "Ajusta clics y confirmaciones de SIEGE sin cambiar la música ni el volumen general.",
                "Adjusts SIEGE clicks and confirmations without changing music or master volume.");
        if (text.contains("SONIDO AL SEÑALAR") || text.contains("HOVER SOUND")) return label(
                "Reproduce un sonido breve al entrar con el puntero en un control interactivo.",
                "Plays a short sound when the pointer enters an interactive control.");
        if (text.contains("SONIDOS DE INTERFAZ") || text.contains("UI SOUNDS")) return label(
                "Activa o silencia clics, confirmaciones y sonidos de navegación de SIEGE.",
                "Enables or mutes SIEGE clicks, confirmations and navigation sounds.");
        if (text.equals("MÚSICA") || text.equals("MUSIC")) return label(
                "Enciende o apaga la banda sonora del menú; no afecta los sonidos del mundo.",
                "Turns menu music on or off; it does not change in-world sounds.");
        if (text.contains("MODO LECTURA AL ABRIR") || text.contains("OPEN IN READING MODE")) return label(
                "Abre los expedientes en su vista de lectura en lugar de mostrar primero la imagen.",
                "Opens dossiers in their reading view instead of showing the image first.");
        if (text.contains("LECTURA CÓMODA") || text.contains("COMFORTABLE READING")) return label(
                "Aumenta el interlineado para que los párrafos largos sean más fáciles de seguir.",
                "Increases line spacing to make long paragraphs easier to follow.");
        if (text.contains("PAPEL OSCURO") || text.contains("DARK PAPER")) return label(
                "Oscurece el papel de todas las fichas: Intel, Enciclopedia, Atlas, biblioteca y partes.",
                "Darkens the paper of every file: Intel, Encyclopedia, Atlas, library and reports.");
        if (text.contains("INTEL EN PORTADA") || text.contains("HOME INTEL")) return label(
                "Muestra tarjetas de expedientes en el menú principal. Cada tarjeta abre su expediente.",
                "Shows dossier cards on the title screen. Each card opens its full record.");
        if (text.contains("ANIMACIONES DE INTEL") || text.contains("INTEL ANIMATIONS")) return label(
                "Permite el efecto animado de las fichas de jefes. Movimiento reducido o Reducir destellos prevalecen.",
                "Allows the animated boss-card effect. Reduced Motion and Reduce Flashes take priority.");
        if (text.contains("ROTACIÓN AUTOMÁTICA") || text.contains("AUTO ROTATE")) return label(
                "Avanza sola entre las tarjetas Intel de portada. Las flechas siguen cambiando la ficha manualmente.",
                "Automatically advances the title-screen Intel cards. Arrows still change them manually.");
        if (text.contains("PAUSA AL LEER") || text.contains("PAUSE WHILE READING")) return label(
                "Detiene la rotación mientras el puntero está sobre una tarjeta Intel.",
                "Pauses rotation while the pointer is over an Intel card.");
        if (text.contains("PROGRESO DE ROTACIÓN") || text.contains("ROTATION PROGRESS")) return label(
                "Muestra cuánto falta para el siguiente cambio cuando la rotación automática está activa.",
                "Shows time to the next change while automatic rotation is enabled.");
        if (text.contains("ESTADO DEL EXPEDIENTE") || text.contains("DOSSIER STATE")) return label(
                "Muestra el estado de la ficha en la tarjeta Intel de portada.",
                "Shows the dossier state on its title-screen Intel card.");
        if (text.contains("CONTRASTE AUTOMÁTICO") || text.contains("AUTO CONTRAST")) return label(
                "Aumenta la sombra detrás del texto cuando hace falta para conservar su legibilidad.",
                "Strengthens the shade behind text when needed to preserve readability.");
        if (text.contains("ALTO CONTRASTE") || text.contains("HIGH CONTRAST")) return label(
                "Refuerza contraste y bordes de la interfaz. No modifica la imagen original de los expedientes.",
                "Strengthens interface contrast and borders. It does not alter dossier artwork.");
        if (text.contains("REDUCIR DESTELLOS") || text.contains("REDUCE FLASHES")) return label(
                "Da prioridad a reducir destellos y cambios bruscos de luminancia sobre otros efectos.",
                "Prioritizes fewer flashes and abrupt luminance changes over other effects.");
        if (text.contains("MOVIMIENTO REDUCIDO") || text.contains("REDUCED MOTION")) return label(
                "Reduce movimiento y transiciones animadas en las pantallas de SIEGE.",
                "Reduces motion and animated transitions across SIEGE screens.");
        if (text.contains("ATAJOS EN PARTIDA") || text.contains("HOTKEYS IN GAME")) return label(
                "Las teclas asignadas envían los mensajes guardados durante la partida. Apagarlo no borra los textos.",
                "Assigned keys send the saved messages in-game. Turning it off does not delete them.");
        if (text.contains("CONFIRMAR AL SALIR") || text.contains("CONFIRM BEFORE QUIT")) return label(
                "Pide confirmación antes de cerrar Minecraft desde el menú de SIEGE.",
                "Asks before closing Minecraft from the SIEGE menu.");
        if (text.contains("CONTRASTE") || text.contains("CONTRAST")) return label(
                "Asegura legibilidad mínima sin reemplazar la escena seleccionada.",
                "Ensures minimum readability without replacing the selected scene.");
        if (text.contains("MÚSICA") || text.contains("MUSIC")) return label(
                "La banda sonora solo pertenece a los menús, nunca al mundo cargado.",
                "The soundtrack belongs to menus only, never a loaded world.");
        if (text.contains("ROTACIÓN") || text.contains("ROTATE")) return label(
                "Controla el cambio automático; las flechas manuales siguen disponibles.",
                "Controls automatic changes; manual arrows remain available.");
        return label("Preferencia de presentación del cliente SIEGE. Se guarda al modificarla.",
                "SIEGE client presentation preference. It is saved when changed.");
    }

    private String sectionLabel(Section value) {
        return switch (value) {
            case VISUALS -> label("APARIENCIA", "APPEARANCE");
            case AUDIO -> "AUDIO";
            case READING -> label("LECTURA", "READING");
            case HOTKEYS -> label("ATAJOS", "HOTKEYS");
            case SYSTEM -> label("SISTEMA", "SYSTEM");
        };
    }

    private String sectionKicker(Section value) {
        return switch (value) {
            case VISUALS -> label("IMAGEN Y ESCENAS", "IMAGE AND SCENES");
            case AUDIO -> label("MÚSICA Y SONIDOS", "MUSIC AND SOUNDS");
            case READING -> label("PAPEL Y CONTRASTE", "PAPER AND CONTRAST");
            case HOTKEYS -> label("TEXTOS POR TECLA", "TEXTS BY KEY");
            case SYSTEM -> label("REVISIÓN Y RESPALDO", "REVIEW AND RECOVERY");
        };
    }

    private String sectionTitle(Section value) { return sectionLabel(value) + " · SIEGE " + SiegeRuntimeStatus.version(); }

    private String sectionDescription(Section value) {
        return switch (value) {
            case VISUALS -> label("Panel, escenas, movimiento y galería.",
                    "Panel, scenes, motion and gallery.");
            case AUDIO -> label("Música, avisos de pista y sonidos de interfaz.", "Music, track notices and interface sounds.");
            case READING -> label("Expedientes, contraste, destellos y confort de lectura.",
                    "Dossiers, contrast, flashes and reading comfort.");
            case HOTKEYS -> label("CopyPasteMod: mensajes guardados en una tecla.", "CopyPasteMod: saved messages on a key.");
            case SYSTEM -> label("Diagnóstico, opciones nativas y recuperación.", "Diagnostics, native options and recovery.");
        };
    }

    private int sectionAccent(Section value) {
        return switch (value) {
            case VISUALS -> SiegeTheme.RED;
            case AUDIO -> SiegeTheme.GOLD;
            case READING -> SiegeTheme.CYAN;
            case HOTKEYS -> SiegeTheme.CYAN;
            case SYSTEM -> SiegeTheme.GREEN;
        };
    }

    private String sectionIcon(Section value) {
        return switch (value) {
            case VISUALS -> "image";
            case AUDIO -> "music";
            case READING -> "intel";
            case HOTKEYS -> "keyboard";
            case SYSTEM -> "settings";
        };
    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }

    @Override
    public void removed() {
        captureCopyPasteOpenKey = false;
        SECTION_SCROLL.put(section, scrollOffset);
        SiegeConfig.save();
        super.removed();
    }
    @Override
    public void onClose() {
        captureCopyPasteOpenKey = false;
        SECTION_SCROLL.put(section, scrollOffset);
        SiegeConfig.save();
        if (!SiegeConfig.lastSaveSucceeded && !closeAfterSaveWarning) {
            closeAfterSaveWarning = true;
            setNotice(label("No se guardó; vuelve a pulsar para salir sin guardar.",
                    "Not saved; press Back again to leave without saving."), true);
            SiegeUiSounds.warning();
            return;
        }
        SiegeUiSounds.back();
        minecraft.setScreen(parent);
    }
    @Override public boolean isPauseScreen() { return false; }

    private interface Flag { boolean get(); }
    private record Slot(AbstractWidget widget, int baseY, int relativeX, int width) {
        Slot(AbstractWidget widget, int baseY) { this(widget, baseY, 0, -1); }
    }
    /**
     * Cinco secciones en vez de ocho.
     *
     * Apariencia + Fondos -> VISUALS (una escena se elige y se ajusta en el mismo
     * lugar), Movimiento -> VISUALS, Intel + Accesibilidad -> READING (las dos
     * tratan de como se lee), Atajos ya era una sola pantalla y Sistema queda
     * como cierre. Los controles siguen existiendo todos: se movieron, no se
     * borraron.
     */
    /** Publica para que otras pantallas puedan abrir Ajustes en una seccion. */
    public enum Section { VISUALS, AUDIO, READING, HOTKEYS, SYSTEM }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
