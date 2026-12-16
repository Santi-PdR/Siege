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
        controlStart = SiegeSettingsLayout.compactControlTop(panelY, rows);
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
        controlStart = viewportTop + 28;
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
                add(group(label("INTERFAZ", "INTERFACE")), y); y += GROUP_H;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("SOMBRA DE INTERFAZ", "INTERFACE SHADE")),
                        Math.round((SiegeConfig.panelDarkness - 20) * 100.0F / 70.0F),
                        p -> SiegeConfig.panelDarkness = 20 + Math.round(p * 70.0F / 100.0F))
                        .withValueText(p -> (20 + Math.round(p * 70.0F / 100.0F)) + "%"), y); y += sliderH + gap;
                add(group(label("ESCENA Y FONDOS", "SCENE AND BACKGROUNDS")), y); y += GROUP_H;
                add(toggle(label("FONDOS ANIMADOS", "ANIMATED BACKGROUNDS"), () -> SiegeConfig.animatedBackgrounds,
                        () -> SiegeConfig.animatedBackgrounds = !SiegeConfig.animatedBackgrounds, SiegeTheme.BLUE, h), y); y += h + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("DERIVA DE ESCENA", "SCENE DRIFT")),
                        SiegeConfig.backgroundMotionIntensity,
                        p -> SiegeConfig.backgroundMotionIntensity = p)
                        .withAccent(SiegeTheme.CYAN).withValueText(p -> p + "%"), y); y += sliderH + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("TIEMPO ENTRE ESCENAS", "TIME BETWEEN SCENES")),
                        Math.round((SiegeConfig.backgroundSceneSeconds - 12) * 100.0F / 48.0F),
                        p -> SiegeConfig.backgroundSceneSeconds = 12 + Math.round(p * 48.0F / 100.0F))
                        .withAccent(SiegeTheme.BLUE).withValueText(p -> (12 + Math.round(p * 48.0F / 100.0F)) + "s"), y); y += sliderH + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("TRANSICIÓN ENTRE ESCENAS", "SCENE TRANSITION")),
                        SiegeConfig.backgroundCrossfadeSeconds * 10,
                        p -> SiegeConfig.backgroundCrossfadeSeconds = Math.round(p * 10.0F / 100.0F))
                        .withAccent(SiegeTheme.CYAN).withValueText(p -> Math.round(p * 10.0F / 100.0F) + "s"), y); y += sliderH + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("SOMBRA DE ESCENA", "SCENE SHADE")),
                        Math.round(SiegeConfig.backgroundDarkness * 100.0F / 70.0F),
                        p -> SiegeConfig.backgroundDarkness = Math.round(p * 70.0F / 100.0F))
                        .withAccent(SiegeTheme.BLUE).withValueText(p -> Math.round(p * 70.0F / 100.0F) + "%"), y); y += sliderH + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("LÍNEAS DE BARRIDO", "SCAN LINES")), SiegeConfig.scanlineIntensity,
                        p -> SiegeConfig.scanlineIntensity = p)
                        .withAccent(SiegeTheme.BLUE).withValueText(p -> p == 0 ? label("INACTIVAS", "OFF") : p + "%"), y); y += sliderH + gap;
                add(group(label("EFECTOS DE SEÑAL", "SIGNAL EFFECTS")), y); y += GROUP_H;
                add(toggle(label("AMBIENTACIÓN TÁCTICA", "TACTICAL ATMOSPHERE"), () -> SiegeConfig.menuEffects,
                        () -> SiegeConfig.menuEffects = !SiegeConfig.menuEffects, SiegeTheme.RED, h), y); y += h + gap;
                add(toggle(label("SEÑAL DEL TÍTULO", "TITLE SIGNAL"), () -> SiegeConfig.titleInterference,
                        () -> SiegeConfig.titleInterference = !SiegeConfig.titleInterference, SiegeTheme.RED, h), y); y += h + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("FUERZA DE SEÑAL", "SIGNAL STRENGTH")),
                        SiegeConfig.interferenceIntensity, p -> SiegeConfig.interferenceIntensity = p)
                        .withValueText(p -> p + "%"), y); y += sliderH + gap;
                SiegeButton gallery = new SiegeButton(0, 0, contentWidth, h,
                        Component.literal(label("GALERÍA DE FONDOS", "BACKGROUND GALLERY")),
                        b -> { SECTION_SCROLL.put(section, scrollOffset); SiegeUiSounds.confirm(); minecraft.setScreen(new SiegeSceneScreen(this)); },
                        SiegeTheme.BLUE).withIcon("image");
                gallery.setTooltip(Tooltip.create(Component.literal(label(
                        "Elige una escena, fíjala o vuelve a la rotación automática.",
                        "Choose a scene, pin it, or return to automatic rotation."))));
                add(gallery, y); y += h + gap;
                SiegeButton resume = new SiegeButton(0, 0, contentWidth, h,
                        Component.literal(label("REACTIVAR ROTACIÓN", "RESUME ROTATION")),
                        b -> { SiegeConfig.selectedScene = -1; SiegeConfig.animatedBackgrounds = true; SiegeConfig.save(); SiegeUiSounds.confirm(); },
                        SiegeTheme.BLUE).withIcon("play");
                resume.setTooltip(Tooltip.create(Component.literal(label(
                        "Quita la escena fijada y retoma el cambio automático de fondos.",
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
                    if (b instanceof SiegeButton siegeButton) siegeButton.withFaceLabel(updated);
                    SiegeUiSounds.selection();
                }, SiegeTheme.CYAN).withIcon("music").withFaceLabel(sourceModeText());
                sourceMode.setTooltip(Tooltip.create(Component.literal(help(sourceModeText()))));
                add(sourceMode, y); y += h + gap;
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
                        .withAccent(GOLD).withValueText(p -> (3 + Math.round(p * 12.0F / 100.0F)) + "s"), y); y += sliderH + gap;
                shuffleButton = new SiegeButton(0, 0, contentWidth, h, Component.literal(label("ORDEN ALEATORIO SIN REPETIR", "SHUFFLE WITHOUT REPEATS")),
                        b -> { SiegeMusic.selectTrack(-1); SiegeUiSounds.confirm(); refreshMusicStates(); }, GOLD).withIcon("music");
                shuffleButton.setTooltip(Tooltip.create(Component.literal(label(
                        "Elige pistas al azar sin repetir hasta completar el ciclo.",
                        "Picks tracks at random without repeating until the cycle completes."))));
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
                add(group(label("SEÑALES", "CUES")), y); y += GROUP_H;
                add(toggle(label("SEÑALES DE SIEGE", "SIEGE CUES"), () -> SiegeConfig.uiSounds,
                        () -> SiegeConfig.uiSounds = !SiegeConfig.uiSounds, SiegeTheme.CYAN, h), y); y += h + gap;
                add(new SiegeSlider(0, 0, 100, sliderH,
                        Component.literal(label("VOLUMEN DE AVISOS", "CUE VOLUME")), SiegeConfig.uiVolume,
                        p -> SiegeConfig.uiVolume = p).withAccent(SiegeTheme.CYAN), y); y += sliderH + gap;
                add(toggle(label("SONIDO DE SELECCIÓN", "SELECTION SOUND"), () -> SiegeConfig.hoverSounds,
                        () -> SiegeConfig.hoverSounds = !SiegeConfig.hoverSounds, SiegeTheme.CYAN, h), y); y += h + gap;
            }
            case READING -> {
                add(group(label("EXPEDIENTES", "DOSSIERS")), y); y += GROUP_H;
                add(toggle(label("ABRIR EN LECTURA", "OPEN IN READING MODE"), () -> SiegeConfig.intelReadingMode,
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
            }
            case ACCESSIBILITY -> {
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
                add(toggle(label("TECLAS DE MENSAJES", "MESSAGE KEYS"), () -> SiegeConfig.copyPasteEnabled,
                        () -> { SiegeConfig.copyPasteEnabled = !SiegeConfig.copyPasteEnabled; SiegeConfig.save(); },
                        SiegeTheme.CYAN, h), y); y += h + gap;
            }
            case SYSTEM -> {
                // El informe ofrece recuperación guiada para fallos habituales.
                SiegeButton report = new SiegeButton(0, 0, contentWidth, h,
                        Component.literal(label("INFORME DE ESTADO", "STATUS REPORT")),
                        b -> { SiegeUiSounds.confirm(); minecraft.setScreen(new SiegeDiagnosticsScreen(this)); },
                        SiegeRuntimeStatus.healthAccent()).withIcon("overview");
                report.setTooltip(Tooltip.create(Component.literal(label(
                        "Consulta el estado del cliente y las acciones de recuperación disponibles.",
                        "Review client status and available recovery actions."))));
                add(report, y); y += h + gap;
                SiegeButton minecraftOptions = new SiegeButton(0, 0, contentWidth, h,
                        Component.literal(label("OPCIONES DE MINECRAFT", "MINECRAFT OPTIONS")),
                        b -> { SiegeUiSounds.click(); minecraft.setScreen(new OptionsScreen(this, minecraft.options)); },
                        SiegeTheme.ORANGE).withIcon("settings");
                minecraftOptions.setTooltip(Tooltip.create(Component.literal(label(
                        "Abre las opciones generales de Minecraft.", "Open Minecraft's general options."))));
                add(minecraftOptions, y); y += h + gap;
                add(toggle(label("CONFIRMAR AL SALIR", "CONFIRM BEFORE QUIT"), () -> SiegeConfig.confirmQuit,
                        () -> SiegeConfig.confirmQuit = !SiegeConfig.confirmQuit, SiegeTheme.RED, h), y); y += h + gap;
                SiegeButton reset = new SiegeButton(0, 0, contentWidth, h,
                        Component.literal(label("RESTABLECER AJUSTES DE SIEGE", "RESET SIEGE PREFERENCES")),
                        b -> confirmReset(), SiegeTheme.RED).withIcon("warning");
                reset.setTooltip(Tooltip.create(Component.literal(label(
                        "Guarda una copia y restaura los ajustes de SIEGE.",
                        "Saves a backup, then resets SIEGE preferences."))));
                add(reset, y); y += h + gap;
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
        return marker;
    }

    private void add(AbstractWidget widget, int baseY) {
        if (widget instanceof SiegeSlider)
            widget.setTooltip(Tooltip.create(Component.literal(help(widget.getMessage().getString()))));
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
                Component.literal(label("Se restaurarán los ajustes de SIEGE. Antes se guardará una copia con fecha para poder recuperarlos.",
                        "SIEGE preferences will be reset. A dated copy is saved first so they can be restored."))));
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
        return label("REPERTORIO: ", "MUSIC SELECTION: ") + SiegeMenuAudio.modeLabel(spanish());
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

        String detail = sectionLabel(section);
        SiegeScreenChrome.renderHeader(g, this, panelX + 10, panelY + 7, panelWidth - 20, detail);
        if (!compact) {
            g.drawString(font, label("ÁREAS", "AREAS"), navX, panelY + 20, SiegeTheme.MUTED, false);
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

        SiegeUiSounds.updateHover(children());
        refreshMusicStates();
    }

    private void renderSectionIntro(GuiGraphics g) {
        int y = viewportTop;
        g.drawString(font, fit(sectionLabel(section), contentWidth), contentX, y,
                sectionAccent(section), false);
        g.drawString(font, fit(sectionDescription(section), contentWidth), contentX, y + 12,
                SiegeConfig.highContrast ? 0xFFD5D7D8 : SiegeTheme.MUTED, false);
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
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {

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

    private String help(String text) {
        if (text.contains("SOMBRA DE INTERFAZ") || text.contains("INTERFACE SHADE")) return label(
                "Ajusta la sombra detrás de los controles.",
                "Adjusts the shade behind the controls.");
        if (text.contains("FONDOS ANIMADOS") || text.contains("ANIMATED BACKGROUNDS")) return label(
                "Activa la rotación de escenas. Al apagarla, la escena actual queda fija.",
                "Enables scene rotation. Turning it off keeps the current scene in place.");
        if (text.contains("DERIVA DE ESCENA") || text.contains("SCENE DRIFT")) return label(
                "Regula el desplazamiento lento del fondo. Movimiento reducido lo detiene.",
                "Sets the scene's slow drift. Reduced Motion stops it.");
        if (text.contains("TIEMPO ENTRE ESCENAS") || text.contains("TIME BETWEEN SCENES")) return label(
                "Cuánto permanece cada escena antes de dar paso a la siguiente.",
                "How long each scene stays before the next one appears.");
        if (text.contains("TRANSICIÓN ENTRE ESCENAS") || text.contains("SCENE TRANSITION")) return label(
                "A 0 s, el cambio de escena es inmediato.",
                "At 0 seconds, scenes change immediately.");
        if (text.contains("SOMBRA DE ESCENA") || text.contains("SCENE SHADE")) return label(
                "Ajusta la sombra de fondo para mantener los textos legibles.",
                "Adjusts the scene shade to keep text legible.");
        if (text.contains("LÍNEAS DE BARRIDO") || text.contains("SCAN LINES")) return label(
                "Líneas finas sobre el fondo; 0 % las oculta.",
                "Fine lines over the scene; 0% hides them.");
        if (text.contains("AMBIENTACIÓN TÁCTICA") || text.contains("TACTICAL ATMOSPHERE")) return label(
                "Activa los detalles animados del menú. Movimiento reducido los detiene.",
                "Enables subtle menu movement. Reduced Motion stops it.");
        if (text.contains("FUERZA DE SEÑAL") || text.contains("SIGNAL STRENGTH")) return label(
                "Ajusta la intensidad del pulso visual del título; 0 % lo oculta.",
                "Sets the title's visual signal strength; 0% hides it.");
        if (text.contains("SEÑAL DEL TÍTULO") || text.contains("TITLE SIGNAL")) return label(
                "Activa o retira el pulso del título. Reducir destellos lo mantiene apagado.",
                "Shows or hides the title signal. Reduce Flashes keeps it off.");
        if (text.contains("VOLUMEN DE MÚSICA") || text.contains("MUSIC VOLUME")) return label(
                "Ajusta solo la banda sonora SIEGE; los sonidos de interfaz y Minecraft tienen volumen aparte.",
                "Adjusts only the SIEGE soundtrack; interface and Minecraft sounds have separate volume controls.");
        if (text.contains("REPERTORIO") || text.contains("MUSIC SELECTION")) return label(
                "Elige entre la banda sonora de SIEGE, tus pistas o ambas.",
                "Choose SIEGE tracks, your own music or both.");
        if (text.contains("AVISO DE NUEVA PISTA") || text.contains("NEW TRACK NOTICE")) return label(
                "Muestra en la portada una tarjeta temporal con el nombre cuando empieza otra pista.",
                "Shows a temporary title-screen card when another track starts.");
        if (text.contains("DURACIÓN DEL AVISO") || text.contains("NOTICE DURATION")) return label(
                "Cuánto tiempo permanece en pantalla la tarjeta de pista nueva.",
                "How long the new-track card stays on screen.");
        if (text.contains("VOLUMEN DE AVISOS") || text.contains("CUE VOLUME")) return label(
                "Ajusta el volumen de las señales de SIEGE, aparte de la música.",
                "Adjusts SIEGE cue volume separately from music.");
        if (text.contains("SONIDO DE SELECCIÓN") || text.contains("SELECTION SOUND")) return label(
                "Reproduce un tono breve al recorrer los controles.",
                "Plays a short tone as you move across controls.");
        if (text.contains("SEÑALES DE SIEGE") || text.contains("SIEGE CUES")) return label(
                "Activa o silencia las señales de selección, navegación y confirmación.",
                "Enables or mutes selection, navigation and confirmation cues.");
        if (text.equals("MÚSICA") || text.equals("MUSIC")) return label(
                "Enciende o apaga la banda sonora del menú; no afecta los sonidos del mundo.",
                "Turns menu music on or off; it does not change in-world sounds.");
        if (text.contains("ABRIR EN LECTURA") || text.contains("OPEN IN READING MODE")) return label(
                "Abre los dossiers en su vista de lectura en lugar de mostrar primero la imagen.",
                "Opens dossiers in their reading view instead of showing the image first.");
        if (text.contains("LECTURA CÓMODA") || text.contains("COMFORTABLE READING")) return label(
                "Aumenta el interlineado para que los párrafos largos sean más fáciles de seguir.",
                "Increases line spacing to make long paragraphs easier to follow.");
        if (text.contains("PAPEL OSCURO") || text.contains("DARK PAPER")) return label(
                "Usa papel oscuro en los dossiers Intel; no cambia las escenas ni otros paneles.",
                "Uses dark paper for Intel dossiers; it does not change scenes or other panels.");
        if (text.contains("INTEL EN PORTADA") || text.contains("HOME INTEL")) return label(
                "Muestra tarjetas de dossiers en el menú principal. Puedes abrir una para ver su ficha.",
                "Shows dossier cards on the title screen. Open one to view its full record.");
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
        if (text.contains("ESTADO DEL DOSSIER") || text.contains("DOSSIER STATE")) return label(
                "Muestra el estado de la ficha en la tarjeta Intel de portada.",
                "Shows the dossier state on its title-screen Intel card.");
        if (text.contains("CONTRASTE AUTOMÁTICO") || text.contains("AUTO CONTRAST")) return label(
                "Aumenta la sombra detrás del texto cuando hace falta para conservar su legibilidad.",
                "Strengthens the shade behind text when needed to preserve readability.");
        if (text.contains("ALTO CONTRASTE") || text.contains("HIGH CONTRAST")) return label(
                "Refuerza contraste y bordes de la interfaz. No modifica la imagen original de los dossiers.",
                "Strengthens interface contrast and borders. It does not alter dossier artwork.");
        if (text.contains("REDUCIR DESTELLOS") || text.contains("REDUCE FLASHES")) return label(
                "Da prioridad a reducir destellos y cambios bruscos de luminancia sobre otros efectos.",
                "Prioritizes fewer flashes and abrupt luminance changes over other effects.");
        if (text.contains("MOVIMIENTO REDUCIDO") || text.contains("REDUCED MOTION")) return label(
                "Reduce movimiento y transiciones animadas en las pantallas de SIEGE.",
                "Reduces motion and animated transitions across SIEGE screens.");
        if (text.contains("TECLAS DE MENSAJES") || text.contains("MESSAGE KEYS")) return label(
                "Permite enviar los mensajes guardados durante la partida. No borra tus textos.",
                "Lets you send saved messages in-game. Your texts are never deleted.");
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
        return label("El cambio se aplica al instante.", "The change takes effect immediately.");
    }

    private String sectionLabel(Section value) {
        return switch (value) {
            case VISUALS -> label("APARIENCIA", "APPEARANCE");
            case AUDIO -> "AUDIO";
            case READING -> label("EXPEDIENTES", "DOSSIERS");
            case ACCESSIBILITY -> label("ACCESIBILIDAD", "ACCESSIBILITY");
            case HOTKEYS -> label("COMUNICACIONES", "COMMUNICATIONS");
            case SYSTEM -> label("SISTEMA", "SYSTEM");
        };
    }

    private String sectionDescription(Section value) {
        return switch (value) {
            case VISUALS -> label("Escenas, luz y movimiento.", "Scenes, lighting and motion.");
            case AUDIO -> label("Banda sonora y señales acústicas.", "Soundtrack and audible signals.");
            case READING -> label("Intel y expedientes de campo.", "Intel and field dossiers.");
            case ACCESSIBILITY -> label("Contraste, destellos y movimiento.", "Contrast, flashes and motion.");
            case HOTKEYS -> label("Mensajes guardados para la partida.", "Saved messages for the field.");
            case SYSTEM -> label("Estado, opciones del juego y recuperación.", "Status, game options and recovery.");
        };
    }

    private int sectionAccent(Section value) {
        return switch (value) {
            case VISUALS -> SiegeTheme.RED;
            case AUDIO -> SiegeTheme.GOLD;
            case READING -> SiegeTheme.CYAN;
            case ACCESSIBILITY -> SiegeTheme.GREEN;
            case HOTKEYS -> SiegeTheme.CYAN;
            case SYSTEM -> SiegeTheme.GREEN;
        };
    }

    private String sectionIcon(Section value) {
        return switch (value) {
            case VISUALS -> "image";
            case AUDIO -> "music";
            case READING -> "intel";
            case ACCESSIBILITY -> "eye";
            case HOTKEYS -> "chat";
            case SYSTEM -> "settings";
        };
    }

    private String fit(String value, int width) { return SiegeTextFit.cut(value, width); }

    @Override
    public void removed() { SECTION_SCROLL.put(section, scrollOffset); SiegeConfig.save(); super.removed(); }
    @Override
    public void onClose() { SECTION_SCROLL.put(section, scrollOffset); SiegeConfig.save(); SiegeUiSounds.back(); minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    private interface Flag { boolean get(); }
    private record Slot(AbstractWidget widget, int baseY, int relativeX, int width) {
        Slot(AbstractWidget widget, int baseY) { this(widget, baseY, 0, -1); }
    }
    /** Publica para que otras pantallas puedan abrir Ajustes en una sección. */
    public enum Section { VISUALS, AUDIO, READING, ACCESSIBILITY, HOTKEYS, SYSTEM }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
