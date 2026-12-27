package uy.santipdr.siege.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public final class SiegeTitleScreen extends Screen {
    private static final int ACCENT = 0xFF93B7B0;
    private int menuX;
    private int menuWidth;
    private int menuTop;
    private int menuBottom;
    /** Margen del indice: la columna de siglas a la izquierda de las puertas. */
    private int indexX = -1;
    private List<SiegeMainMenu.Slot> slots = List.of();
    private final SiegePreviewClock previewClock = new SiegePreviewClock();
    private long manualIntelPreviewUntil;
    private int previewX = -1;
    private int previewY = -1;
    private int previewW;
    private int previewH;
    private int previewCardHeight;
    private int previewGap;
    private boolean previewDual;
    private IntelEntry primaryPreviewEntry;
    private IntelEntry secondaryPreviewEntry;
    private int lastRenderedPreview = -1;
    private int previewTransitionDirection = 1;
    private long previewTransitionStarted;
    private boolean previewReading;
    private long previewCycleStartedAt;
    private SiegeButton musicButton;
    private String musicTooltipState;
    /** Placa de Despliegue: el destino se refresca sin reconstruir la portada. */
    private SiegeButton deploymentButton;
    private String deploymentCaption;

    public SiegeTitleScreen() {
        super(Component.literal("Eternal Craft: SIEGE"));
    }

    @Override
    protected void init() {
        SiegeUiSounds.resetHover();
        boolean compact = SiegeUiLayout.compactTitle(width, height);
        int margin = compact ? 9 : Math.max(14, width / 55);
        // La portada es el indice del archivo: cada puerta lleva al margen la
        // sigla con la que su seccion encabeza sus propias hojas. La sigla sale
        // de SiegeNavigationModel, asi que la portada y las pantallas nunca
        // dicen dos cosas distintas sobre la misma seccion.
        indexX = margin;
        // One geometry source for every row: no post-hoc listener surgery.
        SiegeMainMenu.Layout layout = SiegeMainMenu.layout(width, height, margin, compact);
        slots = layout.slots();
        menuX = layout.x();
        menuWidth = layout.width();
        menuTop = layout.top();
        menuBottom = layout.bottom();

        SiegeButton first = null;
        for (SiegeMainMenu.Slot slot : layout.slots()) {
            SiegeButton button = addRenderableWidget(menuButton(slot, compact));
            if (first == null) first = button;
        }
        if (first != null) setInitialFocus(first);

        int trackWidth = compact ? 104 : 116;
        int musicY = SiegeUiLayout.musicButtonY(height, compact);
        musicButton = addRenderableWidget(new SiegeButton(width - trackWidth - 9, musicY, trackWidth, compact ? 18 : 20,
                Component.literal(musicButtonLabel()), b -> changeTrack(), 0xFFD64B4B).setCompactCenter(true).withIcon("music"));
        musicTooltipState = null;
        refreshMusicTooltip();
    }

    /** Builds one home button from the shared menu table. */
    private SiegeButton menuButton(SiegeMainMenu.Slot slot, boolean compact) {
        SiegeMainMenu.Item item = slot.item();
        String text = SiegeMainMenu.labelFor(item, slot.width(), spanish(), value -> font.width(value));
        SiegeButton button = new SiegeButton(slot.x(), slot.y(), slot.width(), slot.height(),
                Component.literal(text), b -> {
                    SiegeUiSounds.click();
                    openMenuAction(item.action());
                }, item.accent()).setMainMenuStyle(true).setCompactCenter(true).withIcon(compact ? "" : item.icon())
                // Only actions actually activated by the row key display its hint.
                .withShortcut(compact ? "" : SiegeMainMenu.shortcutFor(item));
        // La portada ya no ofrece "Retomar seccion": la accion principal es
        // Despliegue y el resto son destinos, no un historial interno.
        if (SiegeMainMenu.isPrimary(item)) {
            button.setPrimary(true);
            // Despliegue no solo es la puerta mas grande: dice a donde lleva y
            // como esta ese destino antes de que el jugador la abra.
            deploymentCaption = deploymentHint();
            deploymentButton = button;
            button.withSubLabel(deploymentCaption);
        }
        button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
                Component.literal(menuHint(item.action(), compact))));
        return button;
    }

    /** The only place where a home action turns into a screen. */
    private void openMenuAction(SiegeMainMenu.Action action) {
        switch (action) {
            case BRIEFING -> minecraft.setScreen(new SiegeGuideScreen(this, SiegeGuideData.Category.BRIEFING));
            case DEPLOYMENT -> minecraft.setScreen(new SiegeMultiplayerScreen(this));
            case MINECRAFT_SETTINGS -> minecraft.setScreen(new net.minecraft.client.gui.screens.OptionsScreen(this, minecraft.options));
            case INTEL -> minecraft.setScreen(new IntelScreenV3(this));
            case RESUME -> resumeRecentRoute();
            case LIBRARY -> minecraft.setScreen(new SiegeGuideScreen(this));
            case MEDIA -> minecraft.setScreen(new SiegeMediaRoomScreen(this));
            case COPYPE -> minecraft.setScreen(new SiegeCopyPasteScreen(this));
            case SETTINGS -> minecraft.setScreen(new SiegeSettingsScreen(this));
            case QUIT -> requestQuit();
        }
    }

    private String routeTitle(SiegeOperationsIndex.Route route) {
        return switch (route) {
            case BRIEFING -> label("Briefing", "Briefing");
            case ATLAS -> label("Atlas", "Atlas");
            case KNOWLEDGE -> label("Enciclopedia", "Encyclopedia");
            case RACES -> label("Razas", "Races");
            case PROGRESSION -> label("Progresión", "Progression");
            case THREATS -> label("Amenazas", "Threats");
            case MEDIA -> label("Sala Multimedia", "Media Room");
            case DEPLOYMENT -> label("Despliegue", "Deployment");
            case INTEL -> "Intel";
            case ARCHIVE, FIELD_MANUAL -> label("Manual de campo", "Field Manual");
            case ARMORY -> label("Biblioteca", "Library");
            case COMMAND -> label("Sistema", "System");
            case DIAGNOSTICS -> label("Diagnóstico", "Diagnostics");
            case SETTINGS -> label("Configuración", "Settings");
            case BACKGROUNDS -> label("Fondos", "Backgrounds");
        };
    }

    private void resumeRecentRoute() {
        SiegeOperationsIndex.Route route = SiegeRouteHistory.latest();
        if (route == null) { SiegeUiSounds.back(); return; }
        SiegeUiSounds.confirm();
        switch (route) {
            case BRIEFING -> minecraft.setScreen(new SiegeGuideScreen(this, SiegeGuideData.Category.BRIEFING));
            case ATLAS -> minecraft.setScreen(new SiegeAtlasScreen(this));
            case KNOWLEDGE -> minecraft.setScreen(new SiegeKnowledgeScreen(this));
            case RACES -> minecraft.setScreen(new SiegeRaceAtlasScreen(this));
            case PROGRESSION -> minecraft.setScreen(new SiegeProgressionMapScreen(this));
            case THREATS -> minecraft.setScreen(new SiegeThreatBoardScreen(this));
            case MEDIA -> minecraft.setScreen(new SiegeMediaRoomScreen(this));
            case DEPLOYMENT -> minecraft.setScreen(new SiegeMultiplayerScreen(this));
            case INTEL -> minecraft.setScreen(new IntelScreenV3(this));
            case ARCHIVE, FIELD_MANUAL -> minecraft.setScreen(new SiegeArchiveScreen(this));
            case ARMORY -> minecraft.setScreen(new SiegeGuideScreen(this));
            case COMMAND -> minecraft.setScreen(new SiegeSystemScreen(this, SiegeSystemScreen.Area.ACTIONS));
            case DIAGNOSTICS -> minecraft.setScreen(new SiegeDiagnosticsScreen(this));
            case SETTINGS -> minecraft.setScreen(new SiegeSettingsScreen(this));
            case BACKGROUNDS -> minecraft.setScreen(new SiegeSceneScreen(this));
        }
    }

    /**
     * Despliegue es la interfaz principal: el subtitulo dice el destino y su
     * estado ahora mismo, no una descripcion generica. Sin destino guardado lo
     * dice en vez de inventar un servidor.
     */
    private String deploymentHint() {
        // El cliente expone el ultimo servidor elegido mientras no haya una
        // conexion activa; es el destino probable del siguiente despliegue.
        net.minecraft.client.multiplayer.ServerData last = minecraft == null ? null : minecraft.getCurrentServer();
        if (last == null) {
            return label("Sin destino registrado · abrir despliegue",
                    "No target recorded · open deployment");
        }
        String named = SiegeDeploymentStatus.plain(last.name);
        String destination = named.isEmpty() ? last.ip : named;
        if (destination == null || destination.isBlank()) destination = label("DESTINO", "TARGET");
        return destination + "  ·  " + SiegeDeploymentStatus.label(last, spanish());
    }

    private String menuHint(SiegeMainMenu.Action action, boolean compact) {
        return switch (action) {
            case BRIEFING -> label("Entrada al frente: lo esencial antes de sistemas peligrosos.",
                    "Front entry: the essentials before dangerous systems.");
            case DEPLOYMENT -> deploymentHint();
            case MINECRAFT_SETTINGS -> label("Configuración original de Minecraft.",
                    "Minecraft settings.");
            case INTEL -> label("Expedientes de unidades, avanzados, tanques, jefes, élites y super-unidades.",
                    "Dossiers for units, advanced, tanks, bosses, elites and super-units.");
            case RESUME -> {
                SiegeOperationsIndex.Route recent = SiegeRouteHistory.latest();
                yield recent == null ? label("Sin una sección reciente en esta sesión.", "No recent SIEGE section in this session.")
                        : label("Retoma " + routeTitle(recent) + " · última sección abierta en esta sesión.",
                                "Resume " + routeTitle(recent) + " · last section opened this session.");
            }
            case LIBRARY -> label("Entrada, archivo, dificultad, crónicas, inspiración y objetos.",
                    "Entry, archive, difficulty, chronicles, inspiration and items.");
            case MEDIA -> label("Reproductor, biblioteca musical, ambientes y dirección de escenas.",
                    "Player, personal music, moods and scene direction.");
            case COPYPE -> label("CopyPasteMod: textos guardados y atados a cualquier tecla.",
                    "CopyPasteMod: save text and bind it to any key.");
            case SETTINGS -> label("Apariencia, audio, lectura, atajos y sistema.",
                    "Appearance, audio, reading, hotkeys and system.");
            case QUIT -> label("Cierra Minecraft.", "Closes Minecraft.");
        };
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        SiegeMusic.ensurePlaying();
        // La cubierta usa su propio encuadre —un poco más cerca que el archivo—
        // y conserva la deriva lenta que le da vida; las hojas usan el suyo y se
        // quedan quietas.
        SiegeBackgrounds.renderFramed(graphics, width, height, System.currentTimeMillis(),
                SiegeBackgrounds.framingFor("HOME"));

        boolean compact = SiegeUiLayout.compactTitle(width, height);
        int panelRight = Math.min(width, menuX + menuWidth + (compact ? 12 : 18));
        // Neutral photographic shade from the original menu: no blue plate or hard divider.
        SiegeBackgrounds.renderPanel(graphics, 0, 0, panelRight, height);
        // El velo se deshace en la escena en vez de terminar en un corte vertical.
        int veil = SiegeBackgrounds.effectivePanelDarkness() * 255 / 100;
        int bands = Math.min(24, Math.max(0, (width - panelRight) / 3));
        for (int band = 0; band < bands; band++) {
            float left = 1.0F - (band + 1) / (float)(bands + 1);
            graphics.fill(panelRight + band * 3, 0, panelRight + band * 3 + 3, height,
                    (Math.round(veil * left * left) << 24) | 0x00060504);
        }
        graphics.fill(0, 0, width, 1, 0x681E1B16);
        // El viñeteado común hunde los cantos de la escena en la mesa; la portada
        // es la cubierta del mismo archivo, así que comparte esa profundidad.
        SiegeScreenChrome.renderVignette(graphics, width, height);
        // El mismo pie de escritorio que las hojas: la portada se apoya en la
        // mesa como el resto del archivo en vez de terminar en un corte seco.
        int deskBand = Math.min(72, height / 4);
        graphics.fillGradient(0, height - deskBand, width, height, 0x00070504, 0x7A070504);

        renderTitle(graphics, compact, panelRight);

        previewX = -1;
        primaryPreviewEntry = null;
        secondaryPreviewEntry = null;
        if (SiegeConfig.mainMenuIntel) renderIntelPreview(graphics, panelRight, mouseX, mouseY);
        else {
            previewReading = false;
        }
        renderIndex(graphics, compact, mouseX, mouseY);
        renderTrackAnnouncement(graphics, compact);
        // Sin chip de estado en la portada: los fallos de la sesion y los avisos
        // internos del cliente no son informacion del jugador. Ese detalle vive
        // en el informe de diagnostico, adonde se entra a proposito.
        // Volver de Despliegue no reconstruye la portada: el destino se relee
        // para que la placa no siga anunciando el estado anterior.
        if (deploymentButton != null) {
            String caption = deploymentHint();
            if (!caption.equals(deploymentCaption)) {
                deploymentCaption = caption;
                deploymentButton.withSubLabel(caption);
            }
        }
        String musicLabel = musicButtonLabel();
        if (musicButton != null && !musicButton.getMessage().getString().equals(musicLabel)) {
            musicButton.setMessage(Component.literal(musicLabel));
            refreshMusicTooltip();
        }

        super.render(graphics, mouseX, mouseY, partialTick);
        SiegeUiSounds.updateHover(children());
        // La cubierta entra como las demás hojas: la portada es la primera hoja
        // del archivo, no una pantalla de otro programa.
        SiegeScreenChrome.renderOverlay(this, graphics);

    }

    private void renderTitle(GuiGraphics g, boolean compact, int panelRight) {
        String main = "ETERNAL CRAFT";
        String sub = "S I E G E";
        int headerWidth = SiegeUiLayout.centeredTitleWidth(width, compact, menuWidth);
        int center = width / 2;
        float scale = Math.min(compact ? 2.05F : 2.75F, (headerWidth - 12F) / font.width(main));
        int mainWidth = Math.round(font.width(main) * scale);
        int x = center - mainWidth / 2;
        int y = compact ? 17 : 21;

        g.pose().pushPose();
        g.pose().translate(x, y, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, main, 2, 2, 0xB8000000, false);
        g.drawString(font, main, 1, 0, 0xFFD53842, false);
        g.drawString(font, main, 0, 0, 0xFFF1E9D8, false);
        g.pose().popPose();

        int interference = Math.max(0, Math.min(100, SiegeConfig.interferenceIntensity));
        if (SiegeConfig.titleInterference && SiegeConfig.menuEffects && !SiegeConfig.reducedMotion && !SiegeConfig.reduceFlashes
                && interference > 0) {
            long phase = System.currentTimeMillis() / 110L;
            int cycle = Math.max(13, 58 - Math.round(interference * 45.0F / 100.0F));
            int burst = 1 + Math.round(interference * 3.0F / 100.0F);
            if (phase % cycle < burst) {
                int minSlice = Math.max(12, mainWidth / 10);
                int extraSlice = Math.round(mainWidth * 0.12F * interference / 100.0F);
                int sliceWidth = Math.min(mainWidth, minSlice + extraSlice);
                int sliceX = x + (int) ((phase * 37L) % Math.max(1, mainWidth - sliceWidth + 1));
                int sliceY = y + 4 + (int) ((phase * 5L) % Math.max(5, Math.round(7 * scale)));
                int shift = 1 + Math.round(interference * 3.0F / 100.0F);
                int alpha = 105 + Math.round(interference * 150.0F / 100.0F);
                int glitchColor = (Math.min(255, alpha) << 24) | 0x00D85A4A;
                g.enableScissor(sliceX, sliceY, sliceX + sliceWidth, sliceY + 2);
                g.pose().pushPose();
                g.pose().translate(x + ((phase & 1L) == 0L ? shift : -shift), y, 0.0F);
                g.pose().scale(scale, scale, 1.0F);
                g.drawString(font, main, 0, 0, glitchColor, false);
                g.pose().popPose();
                g.disableScissor();
            }
        }

        float subScale = compact ? 1.25F : 1.55F;
        int subWidth = Math.round(font.width(sub) * subScale);
        int subX = center - subWidth / 2;
        int subY = y + Math.round(font.lineHeight * scale) + (compact ? 7 : 9);
        g.pose().pushPose();
        g.pose().translate(subX, subY, 0.0F);
        g.pose().scale(subScale, subScale, 1.0F);
        g.drawString(font, sub, 1, 1, 0xB8000000, false);
        g.drawString(font, sub, 0, 0, 0xFFFF4C55, false);
        g.pose().popPose();

        int dividerY = subY + Math.round(font.lineHeight * subScale) + 5;
        int dividerHalf = Math.min(110, Math.max(34, mainWidth / 2));
        g.fill(center - dividerHalf, dividerY, center + dividerHalf, dividerY + 1, 0x80655E56);
        g.fill(center - 12, dividerY, center + 12, dividerY + 2, 0xFFD85A4A);
    }

    /**
     * Margen del índice.
     *
     * Cada puerta lleva al margen la sigla con la que su sección encabeza sus
     * propias hojas, una regla de margen y el rótulo del bloque. Es lo que
     * convierte seis botones en el índice de un archivo —y lo que ata la
     * portada a las hojas que abre: la sigla de aquí es la pestaña de allí—.
     * Con la ventana baja el rótulo se retira y quedan las siglas: el índice
     * sigue diciendo qué es cada fila sin pisar el titular.
     */
    private void renderIndex(GuiGraphics g, boolean compact, int mouseX, int mouseY) {
        if (indexX < 0 || slots.isEmpty()) return;
        int rule = SiegeConfig.highContrast ? 0x66EFE2C8 : 0x3AEFE2C8;
        if (menuTop >= (compact ? 68 : 90)) {
            String legend = label("ÍNDICE DE OPERACIONES", "OPERATIONS INDEX");
            int legendY = menuTop - (compact ? 10 : 12);
            g.drawString(font, legend, indexX + 3, legendY,
                    SiegeConfig.highContrast ? 0xFFE9E0CE : 0xFFB4A78F, false);
            int from = indexX + font.width(legend) + 9;
            int right = menuX + menuWidth;
            if (from < right - 8) g.fill(from, legendY + 4, right, legendY + 5, rule);
        }
        g.fill(indexX, slots.get(0).y() + 1, indexX + 1, menuBottom - 1, rule);
        int codeRight = menuX - 5;
        for (int i = 0; i < slots.size(); i++) {
            SiegeMainMenu.Slot slot = slots.get(i);
            String code = sectionCode(slot.item().action());
            if (code.isEmpty()) continue;
            int x = codeRight - font.width(code);
            if (x <= indexX + 1) continue;
            int y = slot.y() + (slot.height() - font.lineHeight) / 2 + 1;
            boolean primary = SiegeMainMenu.isPrimary(slot.item());
            // La sigla del renglón señalado se enciende con el color de su
            // sección: el índice responde al puntero igual que sus puertas.
            boolean hot = mouseX >= slot.x() && mouseX < slot.x() + slot.width()
                    && mouseY >= slot.y() && mouseY < slot.y() + slot.height();
            // El teclado también enciende la sigla de la puerta enfocada.
            if (!hot && i < children().size()) hot = getFocused() == children().get(i);
            if (hot) g.fill(x - 3, y - 1, x - 2, y + font.lineHeight - 1, slot.item().accent());
            g.drawString(font, code, x, y,
                    hot ? slot.item().accent()
                            : primary ? 0xFFD85A4A
                            : SiegeConfig.highContrast ? 0xFFE9E0CE : 0xFF9C9080, false);
        }
    }

    /**
     * Sigla de la sección que abre una puerta.
     *
     * No se escribe aquí una segunda tabla: se pregunta a SiegeNavigationModel
     * por la pantalla de destino, que es la que después encabeza su propia hoja.
     * Salir no abre ninguna hoja del archivo y lleva su propia sigla.
     */
    private String sectionCode(SiegeMainMenu.Action action) {
        String screen = switch (action) {
            case DEPLOYMENT -> "SiegeMultiplayerScreen";
            case BRIEFING -> "SiegeBriefingScreen";
            case LIBRARY -> "SiegeGuideScreen";
            case INTEL -> "IntelScreenV3";
            case MEDIA -> "SiegeMediaRoomScreen";
            case MINECRAFT_SETTINGS -> "OptionsScreen";
            case COPYPE -> "SiegeCopyPasteScreen";
            case SETTINGS -> "SiegeSettingsScreen";
            case RESUME -> "SiegeTitleScreen";
            case QUIT -> "";
        };
        return screen.isEmpty() ? label("SAL", "EXT") : SiegeNavigationModel.forClassName(screen).acronym();
    }

    private void renderTrackAnnouncement(GuiGraphics g, boolean compact) {
        if (!SiegeConfig.trackAnnouncements) return;
        long age = SiegeMusic.trackAnnouncementAgeMs();
        if (age < 0L) return;

        long noticeDuration = SiegeMusic.trackAnnouncementDurationMs();
        long fadeStart = Math.max(0L, noticeDuration - 1_700L);
        int alpha = age <= fadeStart ? 255 : Math.max(0, 255 - (int) ((age - fadeStart) * 255L / Math.max(1L, noticeDuration - fadeStart)));
        // El anuncio ocupa el ancho del índice —margen incluido—, no sólo el de
        // las puertas: se apoya en el mismo bloque en vez de colgar de él.
        int x = indexX >= 0 ? indexX : menuX;
        int boxWidth = menuX + menuWidth - x;
        int boxHeight = compact ? 30 : 34;
        int y = menuBottom + 8;
        // Keep music clear of the centered title, right-hand dossiers and footer.
        if (y + boxHeight + 18 > height) return;
        g.fill(x + 2, y + 2, x + boxWidth + 2, y + boxHeight + 2, (Math.min(150, alpha) << 24));
        g.fill(x, y, x + boxWidth, y + boxHeight, (Math.min(222, alpha) << 24) | 0x000B0908);
        g.fill(x, y, x + 2, y + boxHeight, (alpha << 24) | 0x00D85A4A);

        String rec = label("● EN EL AIRE", "● ON AIR");
        g.drawString(font, rec, x + 8, y + 6, (alpha << 24) | 0x00FF5555, false);
        String track = SiegeTextFit.cutPlain(SiegeMusic.currentTrackName(), boxWidth - 16);
        g.drawString(font, track, x + 8, y + (compact ? 17 : 20), (alpha << 24) | 0x00F0D28A, false);

        int progress = Math.min(boxWidth - 4, Math.max(0,
                (int) ((boxWidth - 4L) * age / noticeDuration)));
        g.fill(x + 2, y + boxHeight - 2, x + 2 + progress, y + boxHeight - 1,
                (Math.min(190, alpha) << 24) | 0x00D85A4A);
    }

    /**
     * Small operational Intel cards. GUI scale 1-2 gets one Unit and one Advanced
     * card at the same time; scale 3 gets a single alternating card; GUI scale 4
     * deliberately hides the feed so the command menu keeps enough room.
     */
    private void renderIntelPreview(GuiGraphics g, int leftPanelRight, int mouseX, int mouseY) {
        if (minecraft == null) return;
        double guiScale = minecraft.getWindow().getGuiScale();
        if (guiScale >= 3.75D || width < 460 || height < 248) return;

        List<IntelEntry> previewable = IntelCatalog.previewable();
        if (previewable.isEmpty()) return;

        boolean dual = guiScale < 2.75D && width >= 650 && height >= 390 && previewable.size() > 1;
        int cardWidth = dual ? Math.min(310, Math.max(240, width / 4)) : Math.min(300, Math.max(220, width / 3));
        int cardHeight = dual ? 112 : 122;
        int x = width - cardWidth - 14;
        if (x <= leftPanelRight + 16) {
            x = leftPanelRight + 16;
            cardWidth = width - x - 14;
        }
        if (cardWidth < 196) return;

        if (dual) {
            int totalHeight = cardHeight * 2 + 8;
            int y = Math.max(100, Math.min(height - totalHeight - 28, (height - totalHeight) / 2));
            setPreviewBounds(x, y, cardWidth, totalHeight, cardHeight, 8, true);
            int currentPreview = currentIntelPreview(previewable.size(), isInsidePreview(mouseX, mouseY));
            int slide = previewSlide(currentPreview);
            int first = currentPreview;
            IntelEntry firstEntry = previewable.get(first);
            IntelEntry secondEntry = previewable.get((first + 1) % previewable.size());
            primaryPreviewEntry = firstEntry;
            secondaryPreviewEntry = secondEntry;
            renderIntelCard(g, firstEntry, first, previewable.size(), x + slide, y, cardWidth, cardHeight, mouseX, mouseY);
            renderIntelCard(g, secondEntry, (first + 1) % previewable.size(), previewable.size(),
                    x + slide, y + cardHeight + 8, cardWidth, cardHeight, mouseX, mouseY);
        } else {
            int y = Math.max(100, height - cardHeight - 31);
            setPreviewBounds(x, y, cardWidth, cardHeight, cardHeight, 0, false);
            int currentPreview = currentIntelPreview(previewable.size(), isInsidePreview(mouseX, mouseY));
            IntelEntry entry = previewable.get(currentPreview);
            primaryPreviewEntry = entry;
            renderIntelCard(g, entry, currentPreview, previewable.size(), x + previewSlide(currentPreview), y,
                    cardWidth, cardHeight, mouseX, mouseY);
        }
    }

    private void renderIntelCard(GuiGraphics g, IntelEntry entry, int entryIndex, int entryCount,
                                 int x, int y, int w, int h,
                                 int mouseX, int mouseY) {
        int accent = IntelPresentation.accent(entry.category());
        String type = switch (entry.category()) {
            case "ADVANCED" -> label("AVANZADO", "ADVANCED");
            case "TANK" -> label("TANQUE", "TANK");
            case "BOSS" -> label("JEFE", "BOSS");
            default -> label("UNIDAD", "UNIT");
        };

        g.fill(x + 3, y + 3, x + w + 3, y + h + 3, 0x5A000000);
        g.fill(x, y, x + w, y + h, 0xEA0D0C0A);
        g.fill(x, y, x + w, y + 2, accent);
        g.fill(x, y, x + 2, y + h, accent);
        g.fill(x + 8, y + 23, x + w - 8, y + 24, 0xFF373027);

        boolean cardHot = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        String header = type + " " + String.format("%02d/%02d", entryIndex + 1, entryCount) + " · " + entry.code();
        boolean showOpen = cardHot && mouseY < y + h - 18;
        String rightLabel = showOpen ? label("ABRIR EXPEDIENTE ↗", "OPEN DOSSIER ↗") : SiegeConfig.showIntelState ? intelStateLabel() : "";
        int reserved = rightLabel.isEmpty() ? 0 : Math.min(font.width(rightLabel), showOpen ? w / 2 : w / 3) + 8;
        int headerWidth = Math.max(1, w - 18 - reserved);
        g.drawString(font, SiegeTextFit.cutPlain(header, headerWidth), x + 9, y + 7, 0xFFAFA496, false);
        if (cardHot && mouseY < y + h - 18) {
            String open = label("ABRIR EXPEDIENTE ↗", "OPEN DOSSIER ↗");
            open = SiegeTextFit.cutPlain(open, Math.max(40, w / 2));
            g.drawString(font, open, x + w - 9 - font.width(open), y + 7, 0xFFA5C4BD, false);
        } else if (SiegeConfig.showIntelState) {
            String state = intelStateLabel();
            state = SiegeTextFit.cutPlain(state, Math.max(38, w / 3));
            g.drawString(font, state, x + w - 9 - font.width(state), y + 7,
                    previewReading ? 0xFFF0D28A : 0xFF847C71, false);
        }
        // La ficha del menú enseñaba el expediente sin su imagen, aunque el catálogo
        // tenga retrato para casi todas las unidades: la copia montada entra a la
        // izquierda y el texto se compone a su lado.
        int textX = x + 9;
        int textW = w - 18;
        int plateW = 0;
        if (w >= 232 && h >= 104) {
            ResourceLocation portrait = SiegePortraits.resolve(entry.image());
            if (!SiegePortraits.isPlaceholder(portrait)) {
                plateW = Math.min(96, Math.max(60, w * 32 / 100));
                // Sin banda de pie: a este tamaño el pie se comía la mitad de la copia.
                SiegePlate.portrait(g, x + 9, y + 29, plateW, plateW * 9 / 16, portrait, "", accent);
                textX = x + 9 + plateW + 8;
                textW = x + w - 9 - textX;
            }
        }
        g.drawString(font, SiegeTextFit.cutPlain(entry.name(), textW), textX, y + 29, 0xFFFAEBD6, false);

        String threat = entry.threat() > 0 ? entry.threat() + "/5" : label("SIN DATOS", "NO DATA");
        String meta = label("AMENAZA ", "THREAT ") + threat + " · HP " + IntelPresentation.hpLabel(entry.hp(), spanish());
        if (!"N/D".equals(entry.defense())) meta += "  DEF " + entry.defense();
        g.drawString(font, SiegeTextFit.cutPlain(meta, textW), textX, y + 41, accent, false);

        int textY = y + 54;
        int footerY = y + h - 12;
        int maxLines = Math.max(1, (footerY - textY - 2) / 10);
        List<FormattedCharSequence> summaryLines = font.split(
                Component.literal(fitCompleteSummary(previewSummary(entry), textW, maxLines)), textW);
        for (int line = 0; line < summaryLines.size(); line++) {
            g.drawString(font, summaryLines.get(line), textX, textY + line * 10, 0xFFCCBFAF, false);
        }
        if (plateW > 0) {
            // El pie de la copia no cabe en 11 px de tarjeta: el código va debajo.
            String code = SiegeTextFit.cutPlain(entry.code(), plateW);
            g.drawString(font, code, x + 9, y + 29 + plateW * 9 / 16 + 3, 0xFF847C71, false);
        }

        String footer = label("← ANTERIOR  ·  SIGUIENTE →", "← PREVIOUS  ·  NEXT →");
        boolean footerHot = mouseX >= x && mouseX < x + w && mouseY >= footerY - 3 && mouseY < y + h;
        if (footerHot) {
            int half = x + w / 2;
            if (mouseX < half) g.fill(x + 4, footerY - 4, half, y + h - 3, 0x2893B7B0);
            else g.fill(half, footerY - 4, x + w - 4, y + h - 3, 0x2893B7B0);
        }
        if (SiegeConfig.showIntelProgress && SiegeConfig.autoRotateIntel) {
            int progressWidth = Math.round((w - 8) * intelCycleProgress());
            if (progressWidth > 0) g.fill(x + 4, y + h - 3, x + 4 + progressWidth, y + h - 2, 0xAA93B7B0);
        }
        g.drawString(font, SiegeTextFit.cutPlain(footer, w - 18), x + 9, footerY, 0xFFA5C4BD, false);
    }

    private String previewSummary(IntelEntry entry) {
        if (spanish()) return switch (entry.name()) {
            case "INFANTRY" -> "Unidad básica que comparte información y coordina ataques en grupo. Su fuerza aumenta cuando logra formar una escuadra.";
            case "SHIELDER" -> "Emboscador blindado con escopeta y dos escudos frontales. Es vulnerable cuando se lo obliga a girar.";
            case "SABOTEUR" -> "Infiltrado invisible equipado con C4 y sabotaje electrónico. Puede inutilizar defensas y marcar estructuras.";
            case "STALKER" -> "Espía camuflado que observa bases y coloca rastreadores GPS. Suele operar dentro de escuadras de infiltración.";
            case "NATZUKA" -> "Cuadrúpedo armado capaz de cruzar terrenos difíciles. Puede terminar el ataque con una carga explosiva.";
            case "SNIPER" -> "Francotirador nusiano que amenaza desde gran distancia. Su láser revela brevemente la línea de tiro.";
            case "GRENADIER" -> "Unidad de retaguardia equipada con gas y granadas. Obliga a abandonar coberturas y espacios cerrados.";
            case "GUNNER" -> "Tanque común de fuego sostenido con gran reserva de munición. Conviene atacarlo desde cobertura sólida.";
            case "JETPACKER" -> "Unidad aérea explosiva capaz de alcanzar velocidad sónica. Su trayectoria debe cortarse antes del impacto.";
            case "PATRIOT" -> "Solo se recuperó un boceto de Patriot y su vínculo con Nusia. Sus capacidades continúan clasificadas.";
            case "SPECIALIST" -> "Estratega invisible que dirige escuadras y prepara trampas complejas. Puede teletransportarse y cambiar de plan.";
            case "DEMOMAN" -> "Kamikaze avanzado con rifle y una carga corporal extrema. Su demora de detonación permite una breve retirada.";
            case "ARTILLER" -> "Especialista oculto que solicita bombardeos mediante radio. Debe interrumpirse antes de completar la transmisión.";
            case "CLOAKER" -> "Cazador de velocidad extrema cuyo impacto ignora armaduras. El chillido anuncia el inicio de la carga.";
            case "APU" -> "Mech pesado con lanzallamas que ignora la invulnerabilidad temporal. Su defensa disminuye dentro del agua.";
            case "MISSILER" -> "Francotirador invisible que dispara misiles guiados. Un destello amarillo concede cinco segundos para escapar.";
            case "ZAPPER" -> "Tanque eléctrico con bastón y bobinas Tesla recargables. Sus impactos pueden encadenar aturdimientos prolongados.";
            case "COMBATANT" -> "Tanque de asalto pesado con M48 Tomahawk. Su carga causa daño devastador y puede ignorar defensas.";
            case "AGREEMENT" -> "Vinculado a Secure Contain Protect. Un reporte sin verificar menciona Rifts, Gates y saturación de sus visores.";
            case "JAGANT" -> "La captura y sus valores de resistencia son los únicos datos recuperados. Su método de ataque sigue desconocido.";
            case "STRIDER" -> "Se recuperó el render de una estructura mecánica de patas largas. Su origen y comportamiento siguen desconocidos.";
            case "TEMPEST" -> "Jefe eléctrico que castiga a grupos y objetivos cercanos. También puede sabotear habilidades durante el combate.";
            case "FUSILIER" -> "Jefe lento que bombardea a distancia con seis granadas. Usa una pala para defenderse a corta distancia.";
            case "ACHILLES" -> "Francotirador lento cuyo Armour Peeler atraviesa toda armadura. Las líneas de visión son su principal ventaja.";
            case "TRIDENT" -> "Jefe blindado que atrae víctimas con un gancho y las ejecuta con machete. También carga contra objetivos lejanos.";
            case "PROMETHEUS" -> "Jefe incendiario armado con el FAHRENNEIT-3000. Sus tanques de combustible constituyen su punto vulnerable.";
            case "DAEDALUS" -> "Jefe minero que excava a velocidad supersónica para emboscar. Puede derrotar sin armadura con un solo golpe.";
            case "HERMES" -> "El video y una resistencia de 45.000 HP son los únicos datos confirmados. Sus capacidades permanecen desconocidas.";
            case "LELANTOS" -> "Solo existen un video y una resistencia estimada de 8.000 HP. El resto del expediente sigue sin confirmar.";
            case "GAIA" -> "El archivo contiene metraje parcial y una resistencia estimada de 20.000 HP. No hay capacidades verificadas.";
            default -> "Expediente operativo disponible.";
        };
        return switch (entry.name()) {
            case "INFANTRY" -> "A basic unit that shares information and coordinates group attacks. Its strength rises after forming a squad.";
            case "SHIELDER" -> "An armoured ambusher with a shotgun and two frontal shields. It is vulnerable when forced to turn.";
            case "SABOTEUR" -> "An invisible infiltrator carrying C4 and electronic sabotage gear. It can disable defences and mark structures.";
            case "STALKER" -> "A camouflaged spy that watches bases and plants GPS trackers. It usually operates in infiltration squads.";
            case "NATZUKA" -> "An armed quadruped designed to cross difficult terrain. It can finish an attack with an explosive charge.";
            case "SNIPER" -> "A Nusian marksman that threatens targets from long range. Its laser briefly reveals the firing line.";
            case "GRENADIER" -> "A rear-line unit equipped with gas and grenades. It forces targets out of cover and enclosed spaces.";
            case "GUNNER" -> "A common tank built for sustained fire with a large ammunition reserve. Solid cover is essential.";
            case "JETPACKER" -> "An airborne explosive unit capable of sonic speed. Its trajectory must be broken before impact.";
            case "PATRIOT" -> "Only a Patriot sketch and a connection to Nusia were recovered. Its capabilities remain classified.";
            case "SPECIALIST" -> "An invisible strategist that commands squads and prepares complex traps. It can teleport and change plans.";
            case "DEMOMAN" -> "An advanced kamikaze carrying a rifle and an extreme body charge. Its delay leaves a brief escape window.";
            case "ARTILLER" -> "A hidden specialist that calls bombardments by radio. The transmission must be interrupted before completion.";
            case "CLOAKER" -> "An extreme-speed hunter whose impact ignores armour. Its screech announces the beginning of a charge.";
            case "APU" -> "A heavy flamethrower mech that ignores temporary invulnerability. Its defence drops while submerged.";
            case "MISSILER" -> "An invisible marksman that launches guided missiles. A yellow flash grants five seconds to escape.";
            case "ZAPPER" -> "An electric tank with a staff and rechargeable Tesla coils. Its hits can chain prolonged stuns.";
            case "COMBATANT" -> "A heavy assault tank carrying an M48 Tomahawk. Its charge deals devastating damage and may ignore defence.";
            case "AGREEMENT" -> "Linked to Secure Contain Protect. An unverified report mentions Rifts, Gates and visor overload.";
            case "JAGANT" -> "The image and durability values are the only recovered data. Its attack method remains unknown.";
            case "STRIDER" -> "A render of a long-legged mechanical structure was recovered. Its origin and behaviour remain unknown.";
            case "TEMPEST" -> "An electric boss that punishes groups and nearby targets. It can also sabotage abilities during combat.";
            case "FUSILIER" -> "A slow boss that bombards targets with six grenades. It uses a shovel for close-range defence.";
            case "ACHILLES" -> "A slow sniper whose Armour Peeler bypasses all armour. Dangerous sight lines are its main advantage.";
            case "TRIDENT" -> "An armoured boss that hooks victims and executes them with a machete. It also charges distant targets.";
            case "PROMETHEUS" -> "An incendiary boss armed with the FAHRENNEIT-3000. Its fuel tanks are the critical weak point.";
            case "DAEDALUS" -> "A mining boss that tunnels at supersonic speed to ambush targets. One hit can defeat an unarmoured victim.";
            case "HERMES" -> "The video and an estimated 45,000 HP are the only confirmed data. Its capabilities remain unknown.";
            case "LELANTOS" -> "Only a video and an estimated 8,000 HP are available. The rest of the dossier remains unconfirmed.";
            case "GAIA" -> "The file contains partial footage and an estimated 20,000 HP. No capabilities are verified.";
            default -> "Operational dossier available.";
        };
    }

    private String fitCompleteSummary(String summary, int width, int maxLines) {
        String best = "";
        for (String sentence : summary.split("(?<=[.!?])\\s+")) {
            String candidate = best.isEmpty() ? sentence : best + " " + sentence;
            if (font.split(Component.literal(candidate), width).size() > maxLines) break;
            best = candidate;
        }
        return best.isEmpty() ? label("Expediente disponible.", "Dossier available.") : best;
    }

    private void changeTrack() {
        SiegeUiSounds.nextTrack();
        SiegeMusic.nextTrack();
        if (musicButton != null) musicButton.setMessage(Component.literal(musicButtonLabel()));
        refreshMusicTooltip();
    }

    private void refreshMusicTooltip() {
        if (musicButton == null) return;
        String tooltip = musicButtonTooltip();
        if (tooltip.equals(musicTooltipState)) return;
        musicTooltipState = tooltip;
        musicButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(tooltip)));
    }

    private String musicButtonTooltip() {
        String current = SiegeMusic.currentTrackName();
        return label("Avanza a la siguiente pista de la música de menú.",
                "Advance to the next menu music track.")
                + "\n" + label("Reproduciendo: ", "Now playing: ")
                + (current == null || current.isBlank() ? label("Sin pista", "No track") : current);
    }

    private String musicButtonLabel() {
        int number = SiegeMusic.currentTrackNumber();
        return label("MÚSICA", "MUSIC") + (number > 0 ? " " + number + "/" + SiegeMusic.trackNames().size() : "");
    }

    private int currentIntelPreview(int size, boolean hovered) {
        if (size <= 0) return 0;
        long now = System.currentTimeMillis();
        int result = previewClock.update(size, now, hovered, SiegeConfig.pauseIntelOnHover, SiegeConfig.autoRotateIntel);
        previewReading = previewClock.reading;
        previewCycleStartedAt = previewClock.started;
        manualIntelPreviewUntil = previewClock.deadline;
        return result;
    }

    private void stepIntelPreview(int direction) {
        List<IntelEntry> previewable = IntelCatalog.previewable();
        if (previewable.isEmpty()) return;
        previewTransitionDirection = direction < 0 ? -1 : 1;
        currentIntelPreview(previewable.size(), false);
        previewClock.step(previewable.size(), System.currentTimeMillis(), direction);
        previewCycleStartedAt = previewClock.started;
        manualIntelPreviewUntil = previewClock.deadline;
        SiegeUiSounds.click();
    }

    private void setPreviewBounds(int x, int y, int w, int h, int cardHeight, int gap, boolean dual) {
        previewX = x;
        previewY = y;
        previewW = w;
        previewH = h;
        previewCardHeight = cardHeight;
        previewGap = gap;
        previewDual = dual;
    }

    private boolean isInsidePreview(double mouseX, double mouseY) {
        return previewX >= 0 && mouseX >= previewX && mouseX < previewX + previewW
                && mouseY >= previewY && mouseY < previewY + previewH;
    }

    private boolean isInsidePreviewFooter(double mouseY) {
        if (previewX < 0) return false;
        double localY = mouseY - previewY;
        if (localY < 0 || localY >= previewH) return false;
        if (!previewDual) return localY >= previewCardHeight - 18;
        if (localY < previewCardHeight) return localY >= previewCardHeight - 18;
        double secondY = localY - previewCardHeight - previewGap;
        return secondY >= previewCardHeight - 18 && secondY < previewCardHeight;
    }

    private int previewSlide(int index) {
        if (lastRenderedPreview != index) {
            if (lastRenderedPreview >= 0) previewTransitionStarted = System.currentTimeMillis();
            lastRenderedPreview = index;
        }
        if (SiegeConfig.reducedMotion || !SiegeConfig.menuEffects || previewTransitionStarted <= 0L) return 0;
        float progress = Math.min(1.0F, (System.currentTimeMillis() - previewTransitionStarted) / 220.0F);
        float eased = 1.0F - (1.0F - progress) * (1.0F - progress);
        return Math.round(previewTransitionDirection * (1.0F - eased) * 12.0F);
    }

    private IntelEntry previewEntryAt(double mouseY) {
        if (!isInsidePreview(previewX + 1, mouseY)) return null;
        if (!previewDual) return primaryPreviewEntry;
        double localY = mouseY - previewY;
        if (localY < previewCardHeight) return primaryPreviewEntry;
        if (localY >= previewCardHeight + previewGap) return secondaryPreviewEntry;
        return null;
    }

    private void openPreviewEntry(IntelEntry entry) {
        if (entry == null) return;
        SiegeUiSounds.click();
        minecraft.setScreen(new IntelScreenV3(this, entry));
    }

    private String intelStateLabel() {
        if (!SiegeConfig.autoRotateIntel) return label("FIJO", "FIXED");
        if (previewReading) return label("LEYENDO", "READING");
        long seconds = Math.max(0L, (manualIntelPreviewUntil - System.currentTimeMillis() + 999L) / 1_000L);
        return "AUTO " + seconds + "s";
    }

    private float intelCycleProgress() {
        if (previewReading) return 0.0F;
        long now = System.currentTimeMillis();
        long duration = Math.max(1L, manualIntelPreviewUntil - previewCycleStartedAt);
        return Math.max(0.0F, Math.min(1.0F, (now - previewCycleStartedAt) / (float) duration));
    }

    private void requestQuit() {
        if (!SiegeConfig.confirmQuit) {
            minecraft.stop();
            return;
        }
        minecraft.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) minecraft.stop();
            else minecraft.setScreen(this);
        }, Component.literal(label("¿SALIR DE SIEGE?", "LEAVE SIEGE?")),
                Component.literal(label("La sesión de Minecraft se cerrará.", "Minecraft will close."))));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && isInsidePreview(mouseX, mouseY)
                && isInsidePreviewFooter(mouseY)) {
            stepIntelPreview(mouseX < previewX + previewW / 2.0D ? -1 : 1);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && isInsidePreview(mouseX, mouseY)) {
            IntelEntry entry = previewEntryAt(mouseY);
            if (entry != null) {
                openPreviewEntry(entry);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (Double.isFinite(delta) && delta != 0.0D && previewX >= 0
                && mouseX >= previewX && mouseX < previewX + previewW
                && mouseY >= previewY && mouseY < previewY + previewH) {
            stepIntelPreview(delta > 0.0D ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /**
     * Teclas de la portada, declaradas una sola vez (5.70).
     *
     * Las siete puertas se abren con el teclado: Tab ya recorria los botones,
     * pero nadie lo sabia, y cambiar la ficha de Intel obligaba a apuntar a las
     * flechitas de la esquina.
     */

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {

        if (previewX >= 0 && keyCode == GLFW.GLFW_KEY_LEFT) {
            stepIntelPreview(-1);
            return true;
        }
        if (previewX >= 0 && keyCode == GLFW.GLFW_KEY_RIGHT) {
            stepIntelPreview(1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_S && Screen.hasControlDown()) {
            minecraft.setScreen(new SelectWorldScreen(this));
            return true;
        }
        // Numero de fila: la puerta se abre sin mirar donde quedo el puntero.
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_6
                && (modifiers & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_ALT)) == 0) {
            SiegeMainMenu.Item first = SiegeMainMenu.firstOfRow(keyCode - GLFW.GLFW_KEY_1);
            if (first != null) {
                SiegeUiSounds.click();
                openMenuAction(first.action());
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private boolean spanish() { return SiegeUiText.spanish(); }
    private String label(String es, String en) { return SiegeUiText.of(es, en); }
}
