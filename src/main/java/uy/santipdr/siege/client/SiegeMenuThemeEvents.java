package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import uy.santipdr.siege.SiegeMod;

/**
 * Applies the common SIEGE 2.0 presentation layer to owned and approved native
 * menu flows while Minecraft retains validation, state and navigation logic.
 */
@Mod.EventBusSubscriber(modid = SiegeMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SiegeMenuThemeEvents {
    private static Screen confirmedDialog;
    private static Screen transitionScreen;
    private static long openedAt;
    private static Screen boundScreen;
    /** Pantalla que ya pidio su fondo al juego; las demas lo reciben antes de dibujarse. */
    private static Screen backgroundSource;
    private static final List<NativeButton> buttons = new ArrayList<>();
    private SiegeMenuThemeEvents() { }

    private static boolean owned(Screen s) {
        return s instanceof SiegeTitleScreen || s instanceof SiegeMultiplayerScreen
                || s instanceof SiegeSettingsScreen || s instanceof SiegeSystemScreen || s instanceof SiegeDiagnosticsScreen
                || s instanceof IntelScreenV3 || s instanceof SiegeArchiveScreen || s instanceof IntelPortraitScreen
                || s instanceof SiegeSceneScreen || s instanceof SiegeGuideScreen || s instanceof SiegeGuideImageScreen;
    }

    private static boolean nativeDialog(Screen s) {
        if (s == null) return false;
        return SiegeMenuPolicy.nativeDialog(s.getClass().getName(), Minecraft.getInstance().level != null, s == confirmedDialog);
    }

    /** All client-owned screens share readable EditBox text, including surfaces
     * that paint their own navigation chrome rather than using this event layer. */
    private static boolean siegeClientScreen(Screen s) {
        return s != null && s.getClass().getName().startsWith("uy.santipdr.siege.client.");
    }

    private static boolean menuClientSurface(Screen s) {
        return Minecraft.getInstance().level == null && siegeClientScreen(s);
    }

    private static boolean themed(Screen s) {
        return Minecraft.getInstance().level == null && (owned(s) || nativeDialog(s));
    }

    private static String translationKey(Component component) {
        return component != null && component.getContents() instanceof TranslatableContents tr ? tr.getKey() : "";
    }

    private static boolean spanish() {
        return SiegeUiText.spanish();
    }

    private static String compactVersion(String full) {
        if (full == null || full.isBlank()) return "DEV";
        int firstDot = full.indexOf('.');
        if (firstDot < 0) return full;
        int secondDot = full.indexOf('.', firstDot + 1);
        return secondDot < 0 ? full : full.substring(0, secondDot);
    }

    @SubscribeEvent
    public static void opening(ScreenEvent.Opening event) {
        Screen next = event.getNewScreen();
        boolean fromMenu = themed(event.getCurrentScreen()) || menuClientSurface(event.getCurrentScreen());
        confirmedDialog = next != null && next.getClass() == ConfirmScreen.class && fromMenu ? next : null;
        // Una pregunta tapa el menu: la musica baja mientras se lee y vuelve sola.
        SiegeMenuAudio.duck(next != null && SiegeMenuPolicy.nativeFamily(next.getClass().getName())
                == SiegeMenuPolicy.NativeFamily.CONFIRM);
        boundScreen = null;
        backgroundSource = null;
        buttons.clear();
        transitionScreen = next;
        openedAt = System.nanoTime() / 1_000_000L;
        SiegeUiSounds.resetHover();
    }

    @SubscribeEvent
    public static void initialized(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        boolean menuClientScreen = menuClientSurface(screen);
        if (themed(screen) || menuClientScreen) {
            for (var listener : event.getListenersList()) if (listener instanceof EditBox field) {
                field.setTextColor(SiegeConfig.highContrast ? 0xFFFFFFFF : SiegeTheme.INK);
                field.setTextColorUneditable(SiegeConfig.highContrast ? 0xFFD5D7D8 : SiegeTheme.MUTED);
            }
        }
        if (!themed(screen)) return;
        if (!nativeDialog(screen)) return;
        boundScreen = screen;
        buttons.clear();
        int accent = SiegeVanillaChrome.accent(screen);
        String screenName = screen.getClass().getName();
        boolean paper = SiegeVanillaChrome.onPaper(screen);
        for (var listener : event.getListenersList()) if (listener instanceof EditBox field) {
            int fieldY = SiegeMenuPolicy.adjustedFieldY(screenName, field.getY());
            if (fieldY != field.getY()) field.setY(fieldY);
        }
        // Las listas del juego traen su tierra de fondo a todo lo ancho; sin ella
        // quedan sobre la lamina de SIEGE. Filas, seleccion y barra no cambian.
        for (var listener : event.getListenersList()) if (listener instanceof AbstractSelectionList<?> list) {
            list.setRenderBackground(false);
            list.setRenderTopAndBottom(false);
        }
        for (var listener : List.copyOf(event.getListenersList())) {
            if (listener instanceof AbstractButton original && !(original instanceof SiegeButton)) {
                String key = translationKey(original.getMessage());

                if (SiegeMenuPolicy.hideNativeButton(screenName, key)) {
                    original.active = false;
                    original.visible = false;
                    if (screen.getFocused() == original) screen.setFocused(null);
                    event.removeListener(original);
                    continue;
                }

                int adjustedY = SiegeMenuPolicy.adjustedButtonY(screenName, key, original.getY());
                if (adjustedY != original.getY()) original.setY(adjustedY);

                NativeButton replacement = new NativeButton(original, accent);
                if (paper) replacement.onPaper();
                boolean focused = screen.getFocused() == original;
                event.removeListener(original);
                event.addListener(replacement);
                if (focused) screen.setFocused(replacement);
                buttons.add(replacement);
            }
        }
    }

    @SubscribeEvent
    public static void background(ScreenEvent.BackgroundRendered event) {
        Screen screen = event.getScreen();
        if (!nativeDialog(screen)) return;
        backgroundSource = screen;
        SiegeVanillaChrome.renderBackground(screen, event.getGuiGraphics());
    }

    @SubscribeEvent
    public static void beforeRender(ScreenEvent.Render.Pre event) {
        if (!themed(event.getScreen())) return;
        // Mundos e Idioma no piden fondo: contaban con la tierra de su lista, que aqui se
        // retira. Sin esto quedaban sobre el color de borrado de la ventana.
        if (nativeDialog(event.getScreen()) && backgroundSource != event.getScreen())
            SiegeVanillaChrome.renderBackground(event.getScreen(), event.getGuiGraphics());
        if (boundScreen == event.getScreen()) for (NativeButton button : buttons) button.sync();
    }

    @SubscribeEvent
    public static void afterRender(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        boolean eventThemed = themed(screen);
        boolean clientMenuSurface = menuClientSurface(screen);
        if (!eventThemed && !clientMenuSurface) return;
        GuiGraphics g = event.getGuiGraphics();

        if (nativeDialog(screen)) {
            int maskBottom = SiegeVanillaChrome.titleBand(screen);
            // Con controles propios en la banda superior (pestañas de crear mundo)
            // no se borra nada: taparlas era lo que dejaba la pantalla sin opciones.
            if (maskBottom > 0 && !SiegeVanillaChrome.topBandBusy(screen)) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 425);
                g.fill(0, 0, screen.width, maskBottom, SiegeConfig.highContrast ? 0xFF0B0A08 : 0xF2100E0B);
                g.pose().popPose();
            }

            SiegeVanillaChrome.decorateWidgets(screen, g);
            SiegeUiSounds.updateHover(screen.children());
            SiegeVanillaChrome.renderOverlay(screen, g);
        } else if (eventThemed) {
            for (var child : screen.children()) if (child instanceof EditBox field && field.visible
                    && !(field instanceof SiegeField)) {
                int x = Math.max(0, field.getX());
                int y = Math.max(0, field.getY());
                int right = Math.min(screen.width, field.getX() + field.getWidth());
                int bottom = Math.min(screen.height, field.getY() + field.getHeight());
                if (right - x >= 2 && bottom - y >= 2) {
                    SiegeScreenChrome.renderFieldFrame(g, x, y, right - x, bottom - y, field.isFocused(), false);
                }
            }
        }

        // These menu surfaces paint their own chrome in render(); repeating the
        // shared overlay here would draw their header/status a second time.
        if (eventThemed) SiegeScreenChrome.renderOverlay(screen, g);
        // La tira de mando es de las pantallas de SIEGE. En un flujo nativo de
        // Minecraft ensuciaba Crear mundo y ademas se montaba sobre sus botones.
        if (owned(screen)) SiegeCommandStrip.render(screen, g);

        if (transitionScreen != screen) {
            transitionScreen = screen;
            openedAt = System.nanoTime() / 1_000_000L;
        }
        // Una sola entrada por cambio de pantalla: si la hoja ya se está asentando
        // con su propio deslizamiento, no se suma encima el velo de la capa de
        // eventos (era el doble fundido que oscurecía la entrada).
        int alpha = SiegeScreenChrome.transitioning(screen) ? 0
                : SiegeMenuPolicy.entryShade(System.nanoTime() / 1_000_000L - openedAt,
                        SiegeConfig.menuEffects && !SiegeConfig.reduceFlashes, SiegeConfig.reducedMotion);
        if (alpha > 0) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 500);
            g.fill(0, 0, screen.width, screen.height, alpha << 24);
            g.pose().popPose();
        }
    }

    private static String version() { return SiegeRuntimeStatus.version(); }

    @SubscribeEvent
    public static void tooltip(RenderTooltipEvent.Color event) {
        Screen screen = Minecraft.getInstance().screen;
        if (!themed(screen) && !menuClientSurface(screen)) return;
        int accent = nativeDialog(screen) ? SiegeVanillaChrome.accent(screen) : SiegeTheme.CYAN;
        event.setBackgroundStart(SiegeConfig.highContrast ? 0xFF0A0907 : 0xFA1B1813);
        event.setBackgroundEnd(SiegeConfig.highContrast ? 0xFF0A0907 : 0xFA12100D);
        event.setBorderStart(accent);
        event.setBorderEnd(SiegeConfig.highContrast ? SiegeTheme.INK : 0xFF49443E);
    }

    @SubscribeEvent
    public static void nativeClick(net.minecraftforge.client.event.sound.PlaySoundEvent event) {
        if (!nativeDialog(Minecraft.getInstance().screen) || event.getSound() == null) return;
        var location = event.getSound().getLocation();
        if (!location.getNamespace().equals("minecraft") || !location.getPath().equals("ui.button.click")) return;
        if (!SiegeConfig.uiSounds || SiegeConfig.uiVolume <= 0) {
            event.setSound(null);
            return;
        }
        var sound = net.minecraft.sounds.SoundEvent.createVariableRangeEvent(SiegeMod.UI_CLICK.getId());
        event.setSound(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(sound, 1.0F,
                SiegeConfig.clampVolume(SiegeConfig.uiVolume) / 100.0F));
    }

    private static final class NativeButton extends SiegeButton {
        private final AbstractButton source;
        private String visualKey = "";
        private Tooltip cachedTooltip;

        NativeButton(AbstractButton source, int accent) {
            super(source.getX(), source.getY(), source.getWidth(), source.getHeight(), source.getMessage(), b -> {}, accent);
            this.source = source;
            setCompactCenter(true);
            // Los nombres largos del juego bajan a un segundo renglon, no pierden el final.
            setTwoLine(true);
            setFullHoverFrame(true);
            sync();
        }

        void sync() {
            active = source.active;
            visible = source.visible;
            setX(source.getX());
            setY(source.getY());
            setWidth(Math.max(1, source.getWidth()));
            setHeight(Math.max(1, source.getHeight()));

            Component message = source.getMessage();
            String key = message.getContents() instanceof TranslatableContents tr
                    ? tr.getKey() + '\u0000' + message.getString() : message.getString();
            if (!key.equals(visualKey)) {
                visualKey = key;
                setMessage(message);
                withIcon(SiegeVanillaChrome.buttonIcon(message));
            }

            Tooltip tooltip = source.getTooltip();
            if (tooltip != cachedTooltip) {
                cachedTooltip = tooltip;
                setTooltip(tooltip);
            }
        }

        @Override public void onPress() {
            sync();
            if (!active || !visible) return;
            super.onPress();
            String key = translationKey(source.getMessage());
            if (key.equals("gui.cancel") || key.equals("gui.back") || key.equals("gui.no")) SiegeUiSounds.back();
            else SiegeUiSounds.confirm();
            source.onPress();
        }

        @Override public boolean mouseClicked(double x, double y, int button) {
            sync();
            if (button == 1 && active && visible) return source.mouseClicked(x, y, button);
            return super.mouseClicked(x, y, button);
        }

        @Override public boolean mouseScrolled(double x, double y, double delta) {
            sync();
            return active && visible && source.isMouseOver(x, y) && source.mouseScrolled(x, y, delta);
        }

        @Override public boolean keyPressed(int key, int scan, int modifiers) {
            sync();
            return super.keyPressed(key, scan, modifiers);
        }
    }

    /** Idioma de la interfaz: una sola fuente en {@link SiegeUiText}. */
    private static String label(String es, String en) { return SiegeUiText.of(es, en); }
}
