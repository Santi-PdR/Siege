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

/** SIEGE 5.60 settings: seven clear domains and one responsive control language. */
public final class SiegeSettingsScreen extends Screen {
    private static final int ACCENT = 0xFFE54852;
    private static final int GOLD = 0xFFD6AE65;
    private static final EnumMap<Section, Integer> SECTION_SCROLL = new EnumMap<>(Section.class);

    private final Screen parent;
    private final Section section;
    private final List<Slot> controlSlots = new ArrayList<>();
    private final List<SiegeButton> navButtons = new ArrayList<>();
    private final List<SiegeButton> musicTracks = new ArrayList<>();
    private int panelX, panelY, panelWidth, panelBottom;
    private int navX, navWidth, contentX, contentWidth;
    private int viewportTop, viewportBottom, controlStart;
    private int scrollOffset, scrollMax, contentHeight;
    private int scrollThumbTop, scrollThumbHeight;
    private boolean compact, draggingScrollbar;
    private SiegeButton shuffleButton;
    /** Aviso corto en el pie, solo cuando hay algo que decir. */
    private String notice = "";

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
        SiegeKeyHints.reset();
        controlSlots.clear(); navButtons.clear(); musicTracks.clear();
        compact = width < 680 || height < 350;
        int margin = SiegeUiLayout.safeMargin(width, height);
        panelWidth = SiegeSettingsLayout.panelWidth(width, margin);
        panelX = (width - panelWidth) / 2;
        panelY = compact ? 34 : 42;
        panelBottom = height - (compact ? 8 : 16);

        addRenderableWidget(new SiegeButton(8, 7, Math.min(88, Math.max(58, width / 7)), 19,
                Component.literal(label("VOLVER", "BACK")), b -> onClose(), ACCENT)
                .withIcon("back").setCompactCenter(true).withShortcut("Esc"));

        if (compact) initCompactNavigation(); else initWideNavigation();
        buildSectionControls();
        scrollOffset = SiegeUiLayout.clampScroll(SECTION_SCROLL.getOrDefault(section, 0), scrollMax);
        layoutControls();
    }

    private void initCompactNavigation() {
        navX = panelX + 8;
        navWidth = panelWidth - 16;
        int gap = SiegeSettingsLayout.NAV_GAP;
        int columns = SiegeSettingsLayout.navigationColumns(navWidth);
        int h = SiegeSettingsLayout.NAV_BUTTON_HEIGHT;
        int cellW = SiegeSettingsLayout.navigationCellWidth(navWidth, columns);
        Section[] values = Section.values();
        for (int i = 0; i < values.length; i++) {
            Section value = values[i];
            int row = i / columns, col = i % columns;
            int x = navX + col * (cellW + gap);
            int w = col == columns - 1 ? navX + navWidth - x : cellW;
            int navTop = SiegeSettingsLayout.compactNavigationTop(panelY);
            SiegeButton button = new SiegeButton(x, navTop + row * (h + gap), w, h,
                    Component.literal(sectionLabel(value)), b -> switchSection(value), sectionAccent(value))
                    .setCompactCenter(true).setSelected(value == section);
            button.setTooltip(Tooltip.create(Component.literal(sectionDescription(value))));
            navButtons.add(addRenderableWidget(button));
        }
        int rows = (values.length + columns - 1) / columns;
        contentX = panelX + 9;
        contentWidth = panelWidth - 18;
        viewportTop = SiegeSettingsLayout.compactIntroTop(panelY, rows);
        viewportBottom = panelBottom - 9;
        controlStart = viewportTop + 34;
    }

    private void initWideNavigation() {
        navX = panelX + 10;
        navWidth = Math.min(170, Math.max(132, panelWidth / 5));
        int y = panelY + 33;
        int h = 20;
        for (Section value : Section.values()) {
            SiegeButton button = new SiegeButton(navX, y, navWidth, h, Component.literal(sectionLabel(value)),
                    b -> switchSection(value), sectionAccent(value)).withIcon(sectionIcon(value)).setSelected(value == section);
            button.setTooltip(Tooltip.create(Component.literal(sectionDescription(value))));
            navButtons.add(addRenderableWidget(button));
            y += h + 5;
        }
        contentX = navX + navWidth + 17;
        contentWidth = panelX + panelWidth - 11 - contentX;
        viewportTop = panelY + 32;
        viewportBottom = panelBottom - 10;
        controlStart = viewportTop + 42;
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
                add(profileRow(gap), y); y += h + gap;
                add(graphicsButton(h), y); y += h + gap;
                add(group(label("PANEL", "PANEL")), y); y += GROUP_H;
                add(toggle(label("MOSTRAR BUILD", "SHOW BUILD LABEL"), () -> SiegeConfig.showBuildLabel,
                        () -> SiegeConfig.showBuildLabel = !SiegeConfig.showBuildLabel, SiegeTheme.RED, h), y); y += h + gap;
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
                        .withAccent(SiegeTheme.BLUE).withValueText(p -> (12 + Math.round(p * 48.0F / 100.0F)) + "s"), y); y += sliderH + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("FUNDIDO ENTRE ESCENAS", "SCENE CROSSFADE")),
                        SiegeConfig.backgroundCrossfadeSeconds * 10,
                        p -> SiegeConfig.backgroundCrossfadeSeconds = Math.round(p * 10.0F / 100.0F))
                        .withAccent(SiegeTheme.CYAN).withValueText(p -> Math.round(p * 10.0F / 100.0F) + "s"), y); y += sliderH + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("OSCURIDAD DEL FONDO", "BACKGROUND DARKNESS")),
                        Math.round(SiegeConfig.backgroundDarkness * 100.0F / 70.0F),
                        p -> SiegeConfig.backgroundDarkness = Math.round(p * 70.0F / 100.0F))
                        .withAccent(SiegeTheme.BLUE).withValueText(p -> Math.round(p * 70.0F / 100.0F) + "%"), y); y += sliderH + gap;
                add(toggle(label("LÍNEAS DE ESCANEO", "SCANLINES"), () -> SiegeConfig.scanlines,
                        () -> { SiegeConfig.scanlines = !SiegeConfig.scanlines; if (SiegeConfig.scanlines && SiegeConfig.scanlineIntensity == 0) SiegeConfig.scanlineIntensity = 45; }, SiegeTheme.BLUE, h), y); y += h + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("INTENSIDAD DE SCANLINES", "SCANLINE INTENSITY")), SiegeConfig.scanlineIntensity,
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
                add(new SiegeButton(0, 0, contentWidth, h, Component.literal(label("GALERÍA DE FONDOS", "BACKGROUND GALLERY")),
                        b -> { SECTION_SCROLL.put(section, scrollOffset); SiegeUiSounds.confirm(); minecraft.setScreen(new SiegeSceneScreen(this)); }, SiegeTheme.BLUE)
                        .withIcon("image"), y); y += h + gap;
                add(new SiegeButton(0, 0, contentWidth, h, Component.literal(label("REACTIVAR ROTACIÓN", "RESUME ROTATION")),
                        b -> { SiegeConfig.selectedScene = -1; SiegeConfig.animatedBackgrounds = true; SiegeConfig.save(); SiegeUiSounds.confirm(); }, SiegeTheme.BLUE)
                        .withIcon("play"), y); y += h + gap;
            }
            case AUDIO -> {
                add(toggle(label("MÚSICA", "MUSIC"), () -> SiegeConfig.music,
                        () -> SiegeConfig.music = !SiegeConfig.music, GOLD, h), y); y += h + gap;
                // 5.63: which families of tracks may play, then the personal library.
                add(new SiegeButton(0, 0, contentWidth, h, Component.literal(sourceModeText()),
                        b -> { SiegeMenuAudio.cycleMode(); b.setMessage(Component.literal(sourceModeText())); SiegeUiSounds.selection(); }, SiegeTheme.CYAN)
                        .withIcon("music").withFaceLabel(sourceModeText()), y); y += h + gap;
                SiegeButton personal = new SiegeButton(0, 0, contentWidth, h,
                        Component.literal(label("MIS MÚSICAS · AGREGAR POR ENLACE", "MY MUSIC · ADD BY LINK")),
                        b -> { SiegeUiSounds.confirm(); minecraft.setScreen(new SiegePersonalMusicScreen(SiegeSettingsScreen.this)); },
                        SiegeTheme.GREEN).withIcon("music").withBadge(personalBadge()).setCompactCenter(true);
                personal.setTooltip(Tooltip.create(Component.literal(label(
                        "Admite enlaces de YouTube/SoundCloud o archivos .ogg/.wav. La selección decide entre sólo SIEGE, sólo pistas propias o una mezcla.",
                        "Paste YouTube/SoundCloud links or copy .ogg/.wav files. Choose SIEGE only, your tracks only, or a mix."))));
                add(personal, y); y += h + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("VOLUMEN DE MÚSICA", "MUSIC VOLUME")), SiegeConfig.musicVolume,
                        SiegeMusic::setVolumeLive).withAccent(GOLD), y); y += sliderH + gap;
                int third = Math.max(46, (contentWidth - gap * 2) / 3);
                SiegeButton prev = new SiegeButton(0, 0, third, h, Component.literal("← " + label("ANT.", "PREV")), b -> { SiegeMusic.previousTrack(); SiegeUiSounds.nextTrack(); }, GOLD).setCompactCenter(true);
                SiegeButton restart = new SiegeButton(0, 0, third, h, Component.literal(label("REINICIAR", "RESTART")), b -> { SiegeMusic.restartTrack(); SiegeUiSounds.confirm(); }, GOLD).setCompactCenter(true);
                SiegeButton next = new SiegeButton(0, 0, third, h, Component.literal(label("SIG. →", "NEXT →")), b -> { SiegeMusic.nextTrack(); SiegeUiSounds.nextTrack(); }, GOLD).setCompactCenter(true);
                addRow(List.of(prev, restart, next), y, gap); y += h + gap;
                add(toggle(label("AVISO DE NUEVA PISTA", "NEW TRACK NOTICE"), () -> SiegeConfig.trackAnnouncements,
                        () -> SiegeConfig.trackAnnouncements = !SiegeConfig.trackAnnouncements, GOLD, h), y); y += h + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("DURACIÓN DEL AVISO", "NOTICE DURATION")),
                        Math.round((SiegeConfig.trackNoticeSeconds - 3) * 100.0F / 12.0F),
                        p -> SiegeConfig.trackNoticeSeconds = 3 + Math.round(p * 12.0F / 100.0F))
                        .withAccent(GOLD).withValueText(p -> (3 + Math.round(p * 12.0F / 100.0F)) + "s"), y); y += sliderH + gap;
                shuffleButton = new SiegeButton(0, 0, contentWidth, h, Component.literal(label("ORDEN ALEATORIO SIN REPETIR", "SHUFFLE WITHOUT REPEATS")),
                        b -> { SiegeMusic.selectTrack(-1); SiegeUiSounds.confirm(); refreshMusicStates(); }, GOLD).withIcon("music");
                add(shuffleButton, y); y += h + gap;
                // 5.63: only the packaged soundtrack is listed inline. Personal tracks
                // are managed in "MIS MÚSICAS"; a player with 64 of them must not turn
                // this tab into an endless scroll.
                List<String> tracks = SiegeMusic.trackNames();
                int inlineTracks = Math.min(tracks.size(), SiegeMusic.bundledCount());
                for (int i = 0; i < inlineTracks; i++) {
                    int index = i;
                    SiegeButton track = new SiegeButton(0, 0, contentWidth, h, Component.literal((i + 1) + "  " + tracks.get(i)),
                            b -> { SiegeMusic.selectTrack(index); SiegeUiSounds.selection(); refreshMusicStates(); }, GOLD).withIcon("music");
                    musicTracks.add(track); add(track, y); y += h + gap;
                }
                if (tracks.size() > inlineTracks) {
                    add(new SiegeButton(0, 0, contentWidth, h, Component.literal(label(
                            "PISTAS PROPIAS: " + SiegePersonalMusic.readyCount() + " · ADMINISTRAR",
                            "YOUR TRACKS: " + SiegePersonalMusic.readyCount() + " · MANAGE")),
                            b -> { SiegeUiSounds.confirm(); minecraft.setScreen(new SiegePersonalMusicScreen(SiegeSettingsScreen.this)); },
                            SiegeTheme.GREEN).withIcon("music"), y); y += h + gap;
                }
                add(group(label("SONIDOS DE INTERFAZ", "INTERFACE SOUNDS")), y); y += GROUP_H;
                add(toggle(label("SONIDOS DE INTERFAZ", "UI SOUNDS"), () -> SiegeConfig.uiSounds,
                        () -> SiegeConfig.uiSounds = !SiegeConfig.uiSounds, SiegeTheme.CYAN, h), y); y += h + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("VOLUMEN UI", "UI VOLUME")), SiegeConfig.uiVolume,
                        p -> SiegeConfig.uiVolume = p).withAccent(SiegeTheme.CYAN), y); y += sliderH + gap;
                add(toggle(label("SONIDO AL SEÑALAR", "HOVER SOUND"), () -> SiegeConfig.hoverSounds,
                        () -> SiegeConfig.hoverSounds = !SiegeConfig.hoverSounds, SiegeTheme.CYAN, h), y); y += h + gap;
            }
            case READING -> {
                add(group(label("EXPEDIENTES", "DOSSIERS")), y); y += GROUP_H;
                add(toggle(label("MODO LECTURA AL ABRIR", "OPEN IN READING MODE"), () -> SiegeConfig.intelReadingMode,
                        () -> SiegeConfig.intelReadingMode = !SiegeConfig.intelReadingMode, GOLD, h), y); y += h + gap;
                add(toggle(label("LECTURA CÓMODA", "COMFORTABLE READING"), () -> SiegeConfig.comfortableReading,
                        () -> SiegeConfig.comfortableReading = !SiegeConfig.comfortableReading, GOLD, h), y); y += h + gap;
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
                add(toggle(label("ESTADO DEL DOSSIER", "DOSSIER STATE"), () -> SiegeConfig.showIntelState,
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
                // Un solo boton para la tecla de apertura: antes habia dos que
                // hacian exactamente lo mismo y una frase larga que se cortaba.
                add(new SiegeButton(0, 0, contentWidth, h, Component.literal(label(
                        "ABRIR: ", "OPEN: ") + SiegeCopyPasteLibrary.keyLabel(
                        SiegeCopyPasteKeys.openKeyBinding(), spanish()) + label(" · CAMBIAR", " · CHANGE")),
                        b -> captureCopyPasteOpenKey(b), SiegeTheme.GOLD).withIcon("settings"), y);
                y += h + gap;
                add(toggle(label("AYUDA DE TECLAS EN PANTALLA", "ON-SCREEN KEY HINTS"), () -> SiegeConfig.keyHints,
                        () -> { SiegeConfig.keyHints = !SiegeConfig.keyHints; SiegeConfig.save(); },
                        SiegeTheme.CYAN, h), y); y += h + gap;
                add(toggle(label("ESCRIBIR PARA BUSCAR", "TYPE TO SEARCH"), () -> SiegeConfig.typeToSearch,
                        () -> { SiegeConfig.typeToSearch = !SiegeConfig.typeToSearch; SiegeConfig.save(); },
                        SiegeTheme.CYAN, h), y); y += h + gap;
                add(new SiegeButton(0, 0, contentWidth, h, Component.literal(label(
                        "CONTROLES NATIVOS DE MINECRAFT", "MINECRAFT CONTROLS")),
                        b -> { SiegeUiSounds.click(); minecraft.setScreen(new net.minecraft.client.gui.screens.controls.ControlsScreen(this, minecraft.options)); },
                        SiegeTheme.ORANGE).withIcon("settings"), y);
                y += h + gap;
            }
            case SYSTEM -> {
                // 5.63: the Command Center added a second door to profiles, diagnostics and
                // native options. Its priority toggles now live here, so only diagnostics
                // keeps a dedicated entry.
                // El centro de comando deja de ser una ventana: sus dos bloques se
                // abren desde aqui y Tab pasa de uno a otro.
                add(new SiegeButton(0, 0, contentWidth, h, Component.literal(label(
                        "PERFILES DEL CLIENTE  ·  " + SiegeClientProfile.label(SiegeClientProfile.detect(), spanish()),
                        "CLIENT PROFILES  ·  " + SiegeClientProfile.label(SiegeClientProfile.detect(), false))),
                        b -> { SiegeUiSounds.confirm(); minecraft.setScreen(
                                new SiegeSystemScreen(this, SiegeSystemScreen.Area.PROFILES)); },
                        SiegeClientProfile.accent(SiegeClientProfile.detect())).withIcon("shield"), y); y += h + gap;
                add(new SiegeButton(0, 0, contentWidth, h, Component.literal(label(
                        "ESTADO Y ACCIONES DEL CLIENTE", "CLIENT STATUS AND ACTIONS")),
                        b -> { SiegeUiSounds.confirm(); minecraft.setScreen(
                                new SiegeSystemScreen(this, SiegeSystemScreen.Area.ACTIONS)); },
                        SiegeRuntimeStatus.healthAccent()).withIcon("overview"), y); y += h + gap;
                add(new SiegeButton(0, 0, contentWidth, h, Component.literal(label("DIAGNÓSTICO Y RECUPERACIÓN", "DIAGNOSTICS & RECOVERY")),
                        b -> { SiegeUiSounds.confirm(); minecraft.setScreen(new SiegeDiagnosticsScreen(this)); }, SiegeRuntimeStatus.healthAccent()).withIcon("overview"), y); y += h + gap;
                add(new SiegeButton(0, 0, contentWidth, h, Component.literal(label("AJUSTES NATIVOS DE MINECRAFT", "MINECRAFT OPTIONS")),
                        b -> { SiegeUiSounds.click(); minecraft.setScreen(new OptionsScreen(this, minecraft.options)); }, SiegeTheme.ORANGE).withIcon("settings"), y); y += h + gap;
                add(new SiegeButton(0, 0, contentWidth, h, Component.literal(label("GUÍA OPERATIVA", "OPERATIONAL GUIDE")),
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
                Component.literal("— " + text), b -> { }, SiegeTheme.MUTED).setCompactCenter(true);
        marker.active = false;
        marker.setTooltip(Tooltip.create(Component.literal(label(
                "Bloque de ajustes relacionados.", "Related settings block."))));
        return marker;
    }

    /**
     * Los seis perfiles en una sola fila.
     *
     * Antes cada perfil era un boton de ancho completo repartido en tres
     * secciones (Apariencia y Accesibilidad): ocupaban seis filas para una sola
     * decision. Ahora se eligen en una fila y se aplican ahi mismo.
     */
    private SiegeButton profileRow(int gap) {
        SiegeButton row = new SiegeButton(0, 0, contentWidth, compact ? 20 : 22,
                Component.literal(profileRowText()), b -> cycleProfile(), GOLD).withIcon("shield");
        row.setTooltip(Tooltip.create(Component.literal(label(
                "Perfil completo activo. Clic para pasar al siguiente; cada perfil fija contraste, movimiento, audio y lectura de una vez.",
                "Active complete profile. Click to move to the next; each profile sets contrast, motion, audio and reading at once."))));
        return row;
    }

    private String profileRowText() {
        SiegeClientProfile.Profile active = SiegeClientProfile.detect();
        String name = active == SiegeClientProfile.Profile.CUSTOM
                ? label("PERSONALIZADO", "CUSTOM")
                : SiegeClientProfile.label(active, spanish());
        return label("PERFIL: ", "PROFILE: ") + name + label("  ·  CAMBIAR", "  ·  CHANGE");
    }

    private void cycleProfile() {
        SiegeClientProfile.Profile[] all = SiegeProfileSpec.presets();
        SiegeClientProfile.Profile active = SiegeClientProfile.detect();
        int index = 0;
        for (int i = 0; i < all.length; i++) if (all[i] == active) index = i;
        SiegeClientProfile.Profile next = all[(index + 1) % all.length];
        SiegeClientProfile.apply(next);
        SiegeUiSounds.confirm();
        SECTION_SCROLL.put(section, scrollOffset);
        minecraft.setScreen(new SiegeSettingsScreen(parent, section));
    }

    private void add(AbstractWidget widget, int baseY) {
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
            addRenderableWidget(widget);
            controlSlots.add(new Slot(widget, baseY, x - contentX, w));
        }
    }

    private SiegeButton graphicsButton(int h) {
        SiegeButton button = new SiegeButton(0, 0, contentWidth, h, Component.literal(graphicsText()), b -> {
            SiegeConfig.graphics = SiegeConfig.graphics.next(); SiegeConfig.save(); SiegeUiSounds.selection(); b.setMessage(Component.literal(graphicsText()));
        }, SiegeTheme.ORANGE).withIcon("image");
        button.setTooltip(Tooltip.create(Component.literal(label(
                "Rendimiento reduce trabajo visual; Equilibrado mantiene identidad; Cinemático activa la presentación completa.",
                "Performance reduces visual work; Balanced keeps the identity; Cinematic enables the full presentation."))));
        return button;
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
        button.setMessage(Component.literal(text));
        button.setSelected(enabled).withBadge(label(enabled ? "SÍ" : "NO", enabled ? "ON" : "OFF"));
    }

    private void confirmReset() {
        minecraft.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) {
                // El texto de la confirmacion dice que las preferencias se
                // restauran; ahora tambien dice donde quedo la copia, para que
                // deshacer no dependa de acordarse de la carpeta.
                SiegeConfig.resetDefaults();
                SiegeUiSounds.confirm();
                notice = label("Restablecido. Copia anterior: " + SiegeConfig.lastBackupName(),
                        "Reset. Previous copy: " + SiegeConfig.lastBackupName());
                minecraft.setScreen(new SiegeSettingsScreen(parent, Section.VISUALS));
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
            widget.setWidth(slot.width() <= 0 ? contentWidth : slot.width());
            widget.visible = y >= controlStart && y + widget.getHeight() <= viewportBottom;
        }
        refreshMusicStates();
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
        if (shuffleButton != null) shuffleButton.setSelected(SiegeConfig.selectedTrack < 0)
                .withBadge(SiegeConfig.selectedTrack < 0 ? label("ACTIVO", "ACTIVE") : "");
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
        SiegeBackgrounds.render(g, width, height, System.currentTimeMillis());
        g.fill(0, 0, width, height, SiegeConfig.highContrast ? 0xD008090B : 0xB008090B);
        SiegeTheme.panel(g, panelX, panelY, panelWidth, panelBottom - panelY, sectionAccent(section));

        String detail = sectionLabel(section) + " · " + SiegeClientProfile.shortLabel(SiegeClientProfile.detect(), spanish());
        SiegeScreenChrome.renderHeader(g, this, panelX + 10, panelY + 7, panelWidth - 20, detail);
        if (!compact) {
            g.drawString(font, label("// SECCIONES", "// SECTIONS"), navX, panelY + 20, SiegeTheme.MUTED, false);
            g.fill(contentX - 9, panelY + 29, contentX - 8, panelBottom - 8, 0xFF343A3F);
        }
        renderSectionIntro(g);
        renderScrollBar(g, mouseX, mouseY);
        // El aviso del restablecimiento se muestra mientras siga siendo cierto:
        // esta pantalla se acaba de abrir y ya no hay nada mas que avisar.
        if (!notice.isEmpty()) {
            g.drawString(font, fit(notice, contentWidth), contentX, viewportTop - 11, SiegeTheme.GREEN, false);
            notice = "";
        }

        super.render(g, mouseX, mouseY, partialTick);
        SiegeKeyHints.renderScreen(this, g, keys(), false);
        SiegeUiSounds.updateHover(children());
        refreshMusicStates();
    }

    private void renderSectionIntro(GuiGraphics g) {
        int y = viewportTop;
        String kicker = sectionKicker(section);
        String profile = SiegeClientProfile.detect() == SiegeClientProfile.Profile.CUSTOM
                ? "CUSTOM → " + SiegeClientProfile.shortLabel(SiegeProfileMetrics.nearest(), spanish()) + " " + SiegeProfileMetrics.fitPercent(SiegeProfileMetrics.nearest()) + "%"
                : SiegeClientProfile.label(SiegeClientProfile.detect(), spanish());
        SiegeSettingsLayout.Intro intro = SiegeSettingsLayout.intro(contentWidth, font.width(profile));
        String visibleKicker = fit(kicker, intro.kickerWidth());
        String visibleProfile = fit(profile, intro.profileWidth());
        g.drawString(font, visibleKicker, contentX, y, sectionAccent(section), false);
        g.drawString(font, fit(sectionTitle(section), contentWidth), contentX, y + 12,
                SiegeConfig.highContrast ? 0xFFFFFFFF : SiegeTheme.INK, false);
        int profileX = intro.centerProfile()
                ? contentX + Math.max(0, (contentWidth - font.width(visibleProfile)) / 2)
                : contentX + contentWidth - font.width(visibleProfile);
        g.drawString(font, visibleProfile, profileX, y + intro.profileY(),
                SiegeClientProfile.accent(SiegeClientProfile.detect()), false);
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
        g.fill(x, controlStart, x + 3, viewportBottom, 0xFF252A2E);
        g.fill(x, top, x + 3, top + thumb, hot || draggingScrollbar ? SiegeTheme.FOCUS : sectionAccent(section));
    }

    /**
     * Teclado en Ajustes: AvPag/RePag e Inicio/Fin mueven la seccion.
     *
     * La seccion puede medir dos pantallas y la rueda era la unica forma de
     * llegar al final; con el teclado se recorre igual que el resto de SIEGE.
     * Las flechas quedan libres para los sliders y los campos que tengan foco.
     */
        /** Teclas de la ficha, declaradas una sola vez (5.70). */
    private SiegeKeyHints.Keys keys() {
        return new SiegeKeyHints.Keys()
                .add("Re Pág / Av Pág", label("recorrer los ajustes", "scroll the settings"))
                .add("Inicio / Fin", label("arriba y abajo del todo", "top and bottom"))
                .add("Tab", label("pasar de un control al siguiente", "go to the next control"))
                .add("F1", label("ver esta ayuda", "show this help"));
    }
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (SiegeKeyHints.handle(keyCode)) return true;
        SiegeListKeys.Action action = SiegeListKeys.action(keyCode);
        if (action == SiegeListKeys.Action.NONE) return super.keyPressed(keyCode, scanCode, modifiers);
        // 5.70: arriba/abajo mueven de a un control. Antes solo respondian las
        // teclas de pagina completa y en una lista de treinta ajustes cada salto
        // se pasaba de largo.
        int rowStep = compact ? 20 : 22;
        if (action == SiegeListKeys.Action.PREVIOUS || action == SiegeListKeys.Action.NEXT) {
            int delta = (action == SiegeListKeys.Action.NEXT ? 1 : -1) * (rowStep + 6);
            int before = scrollOffset;
            scrollOffset = SiegeUiLayout.clampScroll(scrollOffset + delta, scrollMax);
            if (scrollOffset != before) {
                SECTION_SCROLL.put(section, scrollOffset);
                layoutControls();
                SiegeUiSounds.click();
            }
            return true;
        }
        int controlH = compact ? 20 : 22;
        int visibleRows = Math.max(1, (viewportBottom - controlStart) / Math.max(1, controlH + 6));
        scrollOffset = SiegeListKeys.apply(scrollOffset, scrollMax, action, visibleRows) * Math.max(1, controlH + 6);
        scrollOffset = SiegeUiLayout.clampScroll(scrollOffset, scrollMax);
        SECTION_SCROLL.put(section, scrollOffset);
        layoutControls();
        SiegeUiSounds.click();
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        if (delta != 0.0D && x >= contentX && x <= contentX + contentWidth && y >= viewportTop && y < viewportBottom) {
            scrollOffset = SiegeUiLayout.clampScroll(scrollOffset - (int)Math.round(delta * 30), scrollMax);
            SECTION_SCROLL.put(section, scrollOffset); layoutControls(); return true;
        }
        return super.mouseScrolled(x, y, delta);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && scrollMax > 0 && x >= contentX + contentWidth - 8 && x <= contentX + contentWidth
                && y >= controlStart && y < viewportBottom) {
            draggingScrollbar = true; scrollTo(y); return true;
        }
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
        SiegeConfig.save();
        return super.mouseReleased(x, y, button) || handled;
    }

    private void scrollTo(double y) {
        int track = Math.max(1, viewportBottom - controlStart - scrollThumbHeight);
        double fraction = (y - controlStart - scrollThumbHeight / 2.0) / track;
        scrollOffset = SiegeUiLayout.clampScroll((int)Math.round(Math.max(0, Math.min(1, fraction)) * scrollMax), scrollMax);
        SECTION_SCROLL.put(section, scrollOffset); layoutControls();
    }

    private String graphicsText() {
        String value = switch (SiegeConfig.graphics) {
            case PERFORMANCE -> label("RENDIMIENTO", "PERFORMANCE");
            case BALANCED -> label("EQUILIBRADO", "BALANCED");
            case CINEMATIC -> label("CINEMÁTICO", "CINEMATIC");
        };
        return label("PERFIL DE RENDER: ", "RENDER PROFILE: ") + value;
    }

    private String help(String text) {
        if (text.contains("INTERFERENCIA") || text.contains("INTERFERENCE")) return label(
                "Controla el efecto de señal del título. Reducir destellos tiene prioridad.",
                "Controls the title signal effect. Reduce Flashes takes priority.");
        if (text.contains("MOVIMIENTO DEL FONDO") || text.contains("BACKGROUND MOTION")) return label(
                "Define cuánto se desplazan lentamente las escenas. Movimiento reducido y Rendimiento lo anulan.",
                "Sets how much scenes drift slowly. Reduced Motion and Performance override it.");
        if (text.contains("DURACIÓN DE ESCENA") || text.contains("SCENE DURATION")) return label(
                "Tiempo que una escena permanece activa antes de pasar a la siguiente.",
                "How long a scene remains active before rotating to the next one.");
        if (text.contains("FUNDIDO") || text.contains("CROSSFADE")) return label(
                "Duración de la transición entre fondos. En 0 s el cambio es inmediato.",
                "Duration of the transition between scenes. At 0 s the change is immediate.");
        if (text.contains("SCAN") || text.contains("ESCANEO")) return label(
                "Líneas discretas sobre el fondo; Rendimiento las desactiva.", "Subtle lines over the background; Performance disables them.");
        if (text.contains("CONTRASTE") || text.contains("CONTRAST")) return label(
                "Asegura legibilidad mínima sin reemplazar la escena seleccionada.", "Ensures minimum readability without replacing the selected scene.");
        if (text.contains("MÚSICA") || text.contains("MUSIC")) return label(
                "La banda sonora solo pertenece a los menús, nunca al mundo cargado.", "The soundtrack belongs to menus only, never a loaded world.");
        if (text.contains("ROTACIÓN") || text.contains("ROTATE")) return label(
                "Controla el cambio automático; las flechas manuales siguen disponibles.", "Controls automatic changes; manual arrows remain available.");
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
            case VISUALS -> label("PRESENTACIÓN Y ESCENAS", "PRESENTATION AND SCENES");
            case AUDIO -> label("CANAL DE AUDIO", "AUDIO CHANNEL");
            case READING -> label("EXPEDIENTES Y CONFORT", "DOSSIERS AND COMFORT");
            case HOTKEYS -> label("TEXTOS EN UNA TECLA", "TEXT ON ONE KEY");
            case SYSTEM -> label("CLIENTE Y RECUPERACIÓN", "CLIENT AND RECOVERY");
        };
    }

    private String sectionTitle(Section value) { return sectionLabel(value) + " // SIEGE " + SiegeRuntimeStatus.version(); }

    private String sectionDescription(Section value) {
        return switch (value) {
            case VISUALS -> label("Perfiles, render, panel, escena, movimiento y galería.",
                    "Profiles, render, panel, scene, motion and gallery.");
            case AUDIO -> label("Música, transiciones, avisos y sonidos UI.", "Music, transitions, notices and UI sounds.");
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
            case HOTKEYS -> "intel";
            case SYSTEM -> "settings";
        };
    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }

    // CopyPasteMod: desde Ajustes se puede reasignar la tecla de apertura sin
    // pasar por el archivo ni reiniciar. La captura vive aqui y no en el widget
    // para que tambien funcione cuando el foco esta en un campo de texto.
    private boolean awaitingOpenKey;

    /** Avisa si Ajustes esta esperando una tecla, para que el listener la entregue. */
    public boolean captureOpenKey(int keyCode, int modifiers) {
        if (!awaitingOpenKey) return false;
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            awaitingOpenKey = false;
            SiegeKeyCapture.end(captureListener);
            return true;
        }
        if (SiegeCopyPasteLibrary.isModifierKey(keyCode)) return true;
        SiegeCopyPaste.library().setOpenKey(keyCode);
        SiegeCopyPasteKeys.applyOpenKey(keyCode);
        SiegeCopyPaste.save();
        awaitingOpenKey = false;
        SiegeKeyCapture.end(captureListener);
        SiegeUiSounds.confirm();
        rebuildWidgets();
        return true;
    }

    private final SiegeKeyCapture.Listener captureListener = this::captureOpenKey;

    private void captureCopyPasteOpenKey(AbstractWidget button) {
        awaitingOpenKey = true;
        SiegeKeyCapture.begin(captureListener);
        // El primer botón avisa en su propio texto; el segundo solo reusa el
        // gesto y no debe quedar mudo.
        if (button != null) {
            button.setMessage(Component.literal(label("TECLA A ASIGNAR…", "KEY TO ASSIGN…")));
        }
    }

    @Override
    public void removed() { SiegeKeyCapture.end(captureListener); SECTION_SCROLL.put(section, scrollOffset); SiegeConfig.save(); super.removed(); }
    @Override
    public void onClose() { SECTION_SCROLL.put(section, scrollOffset); SiegeConfig.save(); SiegeUiSounds.back(); minecraft.setScreen(parent); }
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
