package uy.santipdr.siege.client;

import java.util.Locale;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.fml.ModList;

/**
 * SIEGE shell for vanilla title-menu screens. It only draws around native
 * controls; validation, option values, lists and vanilla navigation remain the
 * original Minecraft implementations.
 */
public final class SiegeVanillaChrome {
    private SiegeVanillaChrome() { }

    public static SiegeMenuPolicy.NativeFamily family(Screen screen) {
        return screen == null ? SiegeMenuPolicy.NativeFamily.NONE
                : SiegeMenuPolicy.nativeFamily(screen.getClass().getName());
    }

    public static int accent(Screen screen) {
        return accent(family(screen));
    }

    private static int accent(SiegeMenuPolicy.NativeFamily family) {
        return switch (family) {
            case AUDIO, PACKS -> SiegeTheme.GOLD;
            case VIDEO, LANGUAGE -> SiegeTheme.CYAN;
            case CONTROLS, MOUSE -> SiegeTheme.BLUE;
            case ACCESSIBILITY, WORLD -> SiegeTheme.GREEN;
            case NETWORK, CONFIRM -> SiegeTheme.RED;
            case SYSTEM -> SiegeTheme.ORANGE;
            default -> SiegeTheme.RED;
        };
    }

    public static String familyIcon(Screen screen) {
        return familyIcon(family(screen));
    }

    private static String familyIcon(SiegeMenuPolicy.NativeFamily family) {
        return switch (family) {
            case NETWORK -> "connect";
            case AUDIO -> "music";
            case VIDEO -> "image";
            case CONTROLS -> "keyboard";
            case MOUSE -> "mouse";
            case ACCESSIBILITY -> "eye";
            case LANGUAGE -> "globe";
            case PACKS -> "package";
            case WORLD -> "world";
            case CONFIRM -> "warning";
            case SYSTEM -> "settings";
            default -> "settings";
        };
    }

    public static String buttonIcon(Component message) {
        if (message == null) return "settings";
        String key = message.getContents() instanceof TranslatableContents tr
                ? tr.getKey().toLowerCase(Locale.ROOT)
                : message.getString().toLowerCase(Locale.ROOT);
        if (key.contains("backup")) return "package";
        if (key.contains("back") || key.contains("tomenu") || key.contains("totitle") || key.contains("cancel") || key.equals("no") || key.endsWith(".no")) return "back";
        if (key.contains("done") || key.contains("yes") || key.contains("confirm")) return "check";
        if (key.contains("sound") || key.contains("music") || key.contains("volume")) return "music";
        if (key.contains("video") || key.contains("graphics") || key.contains("fullscreen")) return "image";
        if (key.contains("mouse") || key.contains("sensitivity")) return "mouse";
        if (key.contains("language")) return "globe";
        if (key.contains("control") || key.contains("keybind") || key.contains("key.")) return "keyboard";
        if (key.contains("accessib") || key.contains("narrator") || key.contains("subtitle")) return "eye";
        if (key.contains("resource") || key.contains("pack")) return "package";
        if (key.contains("skin")) return "user";
        if (key.contains("chat")) return "chat";
        if (key.contains("server") || key.contains("connect") || key.contains("multiplayer")) return "connect";
        if (key.contains("world") || key.contains("create") || key.contains("game")) return "world";
        return "settings";
    }

    public static void renderBackground(Screen screen, GuiGraphics g) {
        SiegeMenuPolicy.NativeFamily family = family(screen);
        int accent = accent(family);
        renderScene(screen, g);

        // Un cuadro de confirmacion o la lista de opciones no llenan la ventana: la
        // carpeta se cine a sus controles en vez de dejar un tablero vacio.
        int[] sheet = compactSheet(screen, family);
        if (sheet != null) {
            if (onPaper(screen)) SiegePaper.sheet(g, sheet[0], sheet[1], sheet[2], sheet[3], accent, sheet[0] > 0);
            else SiegeTheme.panel(g, sheet[0], sheet[1], sheet[2], sheet[3], accent);
            return;
        }
        renderPlate(screen, g, accent);
    }

    /**
     * Donde el juego escribe en blanco fuera de los controles, la hoja hace de
     * marco y el texto queda sobre una lamina oscura, como un negativo montado
     * en cartulina: se reconoce el archivo y Minecraft se lee igual que siempre.
     */
    private static void renderPlate(Screen screen, GuiGraphics g, int accent) {
        int margin = plateMargin(screen);
        int top = plateTop(screen);
        int panelWidth = Math.max(6, screen.width - margin * 2);
        int panelHeight = Math.max(6, screen.height - 2 - top);
        SiegePaper.sheet(g, margin, top, panelWidth, panelHeight, accent, false);
        int edge = plateEdge(screen);
        if (panelWidth > edge * 4 && panelHeight > edge * 4) {
            int x = margin + edge, y = top + edge + 1, w = panelWidth - edge * 2, h = panelHeight - edge * 2 - 1;
            g.fill(x, y, x + w, y + h, SiegeConfig.highContrast ? 0xFF070605 : 0xFF15120E);
            SiegeTheme.frame(g, x, y, w, h, SiegePaper.dark() ? 0xFF0E0C0A : 0xFF8C7F6B);
        }
    }

    // A 320 px los botones del juego van de 6 a 314: la hoja ocupa todo el ancho.
    private static int plateMargin(Screen screen) { return screen.width < 380 ? 0 : screen.width < 640 ? 6 : 10; }
    private static int plateEdge(Screen screen) { return screen.width < 380 ? 3 : 5; }

    /** La lamina empieza bajo el membrete y deja aire sobre el primer control. */
    private static int plateTop(Screen screen) {
        if (topBandBusy(screen)) return 0;
        int band = titleBand(screen);
        // Editar mundo escribe un rotulo justo encima de su campo: no queda sitio para aire.
        if (!coveredLine(screen, family(screen)).isEmpty()) return band;
        return Math.max(band, Math.min(34, firstControl(screen) - plateEdge(screen) - 3));
    }

    /** Hasta donde se cubre el titulo del juego; nunca llega al primer control ni a una lista. */
    public static int titleBand(Screen screen) {
        int first = firstControl(screen);
        int band = SiegeMenuPolicy.vanillaTitleMaskBottom(first, screen.height);
        if (SiegeMenuPolicy.titleOnlyBand(screen.getClass().getName())) return Math.min(20, band);
        return first < 44 ? Math.min(29, band) : band;
    }

    /**
     * La pantalla se compone entera sobre papel. Una confirmacion tambien, siempre
     * que se pueda volver a escribir su pregunta con tinta.
     */
    public static boolean onPaper(Screen screen) {
        if (screen == null || !SiegeMenuPolicy.paperScreen(screen.getClass().getName())) return false;
        SiegeMenuPolicy.NativeFamily family = family(screen);
        if (family == SiegeMenuPolicy.NativeFamily.CONFIRM) {
            // Una pregunta que no entra completa la escribe Minecraft: nunca se recorta.
            Component message = question(screen);
            if (message == null || questionHeight(screen, message) > firstControl(screen) - 34) return false;
            // El aviso de paquete obligatorio de un servidor llega en amarillo: sobre papel
            // claro no se lee, y esos colores son del servidor. Se queda la placa oscura.
            if (!SiegePaper.dark() && (ownColors(message) || ownColors(screen.getTitle()))) return false;
        }
        for (var child : screen.children()) if (!(child instanceof AbstractWidget)) return false;
        return true;
    }

    /**
     * Texto de una confirmacion. Minecraft no lo expone, pero lo entrega completo a
     * su narrador como titulo, separador y mensaje; si algun dia cambia esa forma,
     * la pantalla conserva la placa oscura de siempre.
     */
    private static Component question(Screen screen) {
        Component narration = screen.getNarrationMessage();
        if (narration == null || narration.getSiblings().size() != 3) return null;
        return narration.getSiblings().get(2);
    }

    /** Donde escribe Minecraft el titulo de su pregunta, o 0 si la escribe SIEGE o no se conoce. */
    private static int nativeQuestion(Screen screen) {
        if (family(screen) != SiegeMenuPolicy.NativeFamily.CONFIRM || onPaper(screen)) return 0;
        Component message = question(screen);
        return message == null ? 0 : SiegeMenuPolicy.nativeQuestionTop(screen.height,
                Minecraft.getInstance().font.split(message, screen.width - 50).size());
    }

    /** El texto trae colores propios, por estilo o por codigo, pensados para fondo oscuro. */
    private static boolean ownColors(Component text) {
        Optional<Boolean> found = text.visit((style, part) -> style.getColor() != null || part.indexOf('\u00A7') >= 0
                ? Optional.of(true) : Optional.empty(), Style.EMPTY);
        return found.isPresent();
    }

    /** Fondo de escena con su velo; sirve ademas para borrar lo que el juego escribio encima. */
    private static void renderScene(Screen screen, GuiGraphics g) {
        SiegeBackgrounds.render(g, screen.width, screen.height, System.currentTimeMillis());
        g.fill(0, 0, screen.width, screen.height, SiegeConfig.highContrast ? 0xE10A0907 : 0xC70A0907);
    }

    /** Altura del primer control. Una lista del juego no es un widget, pero tambien cuenta. */
    private static int firstControl(Screen screen) {
        int first = screen.height;
        for (var child : screen.children()) {
            if (child instanceof AbstractWidget widget && widget.visible) first = Math.min(first, widget.getY());
            else if (child instanceof AbstractSelectionList<?> list) first = Math.min(first, list.getTop());
        }
        return first;
    }

    private static int questionWidth(Screen screen) {
        return Math.min(460, screen.width - 40);
    }

    /** Alto que ocupa la pregunta escrita en la hoja, con sus margenes. */
    private static int questionHeight(Screen screen, Component message) {
        var font = Minecraft.getInstance().font;
        int w = questionWidth(screen);
        return 11 + font.split(screen.getTitle(), w).size() * 11 + 10 + font.split(message, w).size() * 11 + 9;
    }

    /**
     * Escribe con tinta la pregunta completa. El juego ya la dejo en blanco y a lo
     * ancho de la ventana: antes se devuelve la escena a su sitio y la hoja a su papel.
     */
    private static void renderQuestion(Screen screen, GuiGraphics g, int accent) {
        int[] sheet = compactSheet(screen, SiegeMenuPolicy.NativeFamily.CONFIRM);
        Component message = question(screen);
        if (sheet == null || message == null) return;
        g.enableScissor(0, 20, screen.width, firstControl(screen) - 1);
        renderScene(screen, g);
        SiegePaper.sheet(g, sheet[0], sheet[1], sheet[2], sheet[3], accent, sheet[0] > 0);
        g.disableScissor();
        var font = Minecraft.getInstance().font;
        int w = questionWidth(screen), x = (screen.width - w) / 2, y = sheet[1] + 11;
        for (var line : font.split(screen.getTitle(), w)) {
            g.drawString(font, line, x, y, SiegePaper.ink(), false);
            y += 11;
        }
        g.fill(x, y + 2, x + w, y + 3, SiegePaper.rule());
        g.fill(x, y + 2, x + Math.min(34, w), y + 4, SiegePaper.tint(accent));
        y += 10;
        for (var line : font.split(message, w)) {
            g.drawString(font, line, x, y, SiegePaper.ink(), false);
            y += 11;
        }
    }

    /** Recuadro que cine los controles de una pantalla corta, o null si ocupa la ventana. */
    private static int[] compactSheet(Screen screen, SiegeMenuPolicy.NativeFamily family) {
        if (family != SiegeMenuPolicy.NativeFamily.CONFIRM && family != SiegeMenuPolicy.NativeFamily.SYSTEM) return null;
        int left = screen.width, top = screen.height, right = 0, bottom = 0;
        for (var child : screen.children()) {
            // Con listas o pestanas propias no se puede deducir el contorno.
            if (!(child instanceof AbstractWidget widget)) return null;
            if (!widget.visible) continue;
            left = Math.min(left, widget.getX());
            top = Math.min(top, widget.getY());
            right = Math.max(right, widget.getX() + widget.getWidth());
            bottom = Math.max(bottom, widget.getY() + widget.getHeight());
        }
        if (right <= left || bottom <= top) return null;
        if (family == SiegeMenuPolicy.NativeFamily.CONFIRM) {
            Component message = question(screen);
            boolean fits = message != null && onPaper(screen);
            int asked = nativeQuestion(screen);
            // El juego escribe a 25 px de cada borde; la placa cubre todo ese ancho.
            int half = Math.max((right - left) / 2, (asked > 0 ? screen.width - 50 : questionWidth(screen)) / 2);
            left = screen.width / 2 - half;
            right = screen.width / 2 + half;
            // Con tinta propia la hoja se cine a la pregunta. Si no entra, escribe
            // Minecraft: a 80 px como mucho, o desde arriba cuando el texto es largo.
            top = fits ? top - questionHeight(screen, message) + 16
                    : asked > 0 ? asked + 4 : top > screen.height / 6 + 97 ? 34 : Math.min(top, 80) - 2;
            if (asked > 0 && asked < 36) {
                int side = left < 14 ? 0 : 4;
                int x = Math.max(side, left - 16);
                return new int[]{x, 3, Math.min(screen.width - side, right + 16) - x,
                        Math.min(screen.height - 4, bottom + 16) - 3};
            }
        }
        // A 320 px los botones nativos llegan casi al borde: la hoja ocupa todo el ancho.
        int side = left < 14 ? 0 : 4;
        int x = Math.max(side, left - 16);
        int y = Math.max(Math.min(34, Math.max(22, top - 6)), top - 16);
        return new int[]{x, y, Math.min(screen.width - side, right + 16) - x,
                Math.min(screen.height - 4, bottom + 16) - y};
    }

    public static void renderOverlay(Screen screen, GuiGraphics g) {
        Minecraft minecraft = Minecraft.getInstance();
        var font = minecraft.font;
        SiegeMenuPolicy.NativeFamily family = family(screen);
        int accent = accent(family);
        int width = screen.width;

        int maskBottom = titleBand(screen);

        g.pose().pushPose();
        g.pose().translate(0, 0, 430);

        // Una pantalla con controles propios en la banda superior (las pestañas de
        // crear mundo, por ejemplo) manda: no se borra nada arriba y la identidad
        // de SIEGE va como etiqueta de esquina, fuera del camino.
        if (topBandBusy(screen)) {
            renderCornerTag(g, screen, family, accent);
            g.pose().popPose();
            return;
        }

        if (family == SiegeMenuPolicy.NativeFamily.CONFIRM && onPaper(screen)) renderQuestion(screen, g, accent);

        // Las filas se deslizan hasta el borde de su lista: el canto de la hoja va encima.
        int rim = plateTop(screen) + plateEdge(screen) + 1;
        if (!onPaper(screen) && compactSheet(screen, family) == null && (listAbove(screen, rim) || !coveredLine(screen, family).isEmpty())) {
            g.enableScissor(0, 0, width, rim);
            renderPlate(screen, g, accent);
            g.disableScissor();
        }

        // Screen.render() ya escribio su titulo arriba: se cubre esa banda y se
        // escribe una sola vez, con el mismo membrete que las pantallas propias.
        if (maskBottom > 20)
            g.fill(0, 20, width, maskBottom, SiegeConfig.highContrast ? 0xFF0B0A08 : 0xF20E0D0A);
        String lost = coveredLine(screen, family);
        String note = !lost.isEmpty() ? lost : SiegeConfig.highContrast && width >= 620
                ? (spanish() ? "ALTO CONTRASTE" : "HIGH CONTRAST") : width < 420 ? "" : contextNote(family);
        if (maskBottom >= 29) {
            SiegeScreenChrome.renderLetterhead(g, screen, width, 10, width - 10, heading(screen, family), note, accent);
        } else if (width >= 50) {
            // Con un control pegado arriba solo cabe un renglon.
            g.fill(0, 0, width, 20, SiegeConfig.highContrast ? 0xFF0B0A08 : 0xFC100E0B);
            g.fill(0, 19, width, 20, SiegeTheme.RULE);
            g.fill(10, 5, 12, 15, accent);
            g.drawString(font, SiegeTextFit.cutPlain(heading(screen, family), width - 30), 19, 6,
                    SiegeConfig.highContrast ? 0xFFFFFFFF : SiegeTheme.INK, false);
        }

        g.pose().popPose();
    }

    /**
     * La banda superior ya tiene controles del juego: SIEGE no la pinta.
     *
     * Se miran los widgets visibles y, ademas, cualquier otro elemento de la
     * pantalla que no sea un widget: Crear mundo compone sus pestanas con una
     * barra de navegacion propia y, si solo se contaran los widgets, la banda
     * parecia libre y la cabecera de SIEGE las tapaba.
     */
    public static boolean topBandBusy(Screen screen) {
        // El membrete taparia el titulo de una pregunta larga, que es lo que hay que leer.
        int asked = nativeQuestion(screen);
        if (asked > 0 && asked < 36) return true;
        java.util.List<Integer> xs = new java.util.ArrayList<>();
        java.util.List<Integer> ys = new java.util.ArrayList<>();
        boolean foreignRenderable = false;
        for (var child : screen.children()) {
            if (child instanceof AbstractWidget widget) {
                if (!widget.visible) continue;
                xs.add(widget.getX());
                ys.add(widget.getY());
            } else if (!(child instanceof AbstractSelectionList<?>)
                    || !SiegeMenuPolicy.titleOnlyBand(screen.getClass().getName())) {
                foreignRenderable = true;
            }
        }
        int[] wx = new int[xs.size()];
        int[] wy = new int[ys.size()];
        for (int i = 0; i < wx.length; i++) { wx[i] = xs.get(i); wy[i] = ys.get(i); }
        if (SiegeMenuPolicy.topBandOccupied(screen.width, wx, wy)) return true;
        // Una pantalla con elementos propios fuera de los widgets conserva su
        // banda: es preferible una marca de esquina a perder controles.
        return foreignRenderable && family(screen) == SiegeMenuPolicy.NativeFamily.WORLD;
    }

    /**
     * Identidad de SIEGE sin barra: una etiqueta abajo a la izquierda.
     *
     * Se usa cuando la banda superior pertenece al juego. Antes la alternativa
     * era tapar las pestañas; ahora la marca se mueve y la pantalla nativa queda
     * entera.
     */
    public static void renderCornerTag(GuiGraphics g, Screen screen, SiegeMenuPolicy.NativeFamily family, int accent) {
        var font = Minecraft.getInstance().font;
        if (screen.width < 150 || screen.height < 60) return;
        String tag = SiegeTextFit.cutPlain("SIEGE · " + familyLabel(family),
                Math.max(40, screen.width / 3));
        int w = font.width(tag) + 16;
        int x = 5;
        int y = screen.height - 16;
        // La marca cede ante cualquier control: en ventanas chicas la botonera llega al borde.
        for (var child : screen.children())
            if (child instanceof AbstractWidget widget && widget.visible && widget.getX() < x + w + 2
                    && widget.getX() + widget.getWidth() > x && widget.getY() + widget.getHeight() > y) return;
        g.fill(x, y, x + w, y + 13, SiegeConfig.highContrast ? 0xF20B0A08 : 0xE60E0D0A);
        g.fill(x, y, x + 2, y + 13, accent);
        g.drawString(font, tag, x + 7, y + 3, SiegeConfig.highContrast ? 0xFFFFFFFF : 0xFFD2C5B4, false);
    }

    /** Titulo de la pantalla tal como lo nombra Minecraft; una pregunta no cabe en el membrete. */
    private static String heading(Screen screen, SiegeMenuPolicy.NativeFamily family) {
        String title = screen.getTitle() == null ? "" : screen.getTitle().getString().strip();
        return family == SiegeMenuPolicy.NativeFamily.CONFIRM || title.isEmpty()
                ? familyLabel(family) : title.toUpperCase(Locale.ROOT);
    }

    /** El membrete tapa un renglon que el juego escribe bajo dos titulos: se repite a su derecha. */
    private static String coveredLine(Screen screen, SiegeMenuPolicy.NativeFamily family) {
        if (family == SiegeMenuPolicy.NativeFamily.PACKS)
            return spanish() ? "SE AGREGAN ARRASTRANDO ARCHIVOS" : "DROP FILES HERE TO ADD PACKS";
        if (screen.getClass().getName().endsWith(".EditWorldScreen"))
            return Component.translatable("selectWorld.enterName").getString().toUpperCase(Locale.ROOT);
        return "";
    }

    private static String contextNote(SiegeMenuPolicy.NativeFamily family) {
        boolean es = spanish();
        return switch (family) {
            case AUDIO -> es ? "NIVEL GENERAL Y POR CATEGORÍA" : "MASTER AND CATEGORY LEVELS";
            // Solo se nombra a Embeddium si esta instalado; si no, la nota seria falsa.
            case VIDEO -> ModList.get().isLoaded("embeddium")
                    ? (es ? "EMBEDDIUM GUARDA SUS PROPIOS AJUSTES" : "EMBEDDIUM KEEPS ITS OWN SETTINGS")
                    : (es ? "DISTANCIA, CALIDAD Y RENDIMIENTO" : "DISTANCE, QUALITY AND PERFORMANCE");
            case MOUSE -> es ? "SENSIBILIDAD, RUEDA Y PUNTERO" : "SENSITIVITY, WHEEL AND POINTER";
            case ACCESSIBILITY -> es ? "NARRACIÓN, SUBTÍTULOS Y EFECTOS" : "NARRATION, SUBTITLES AND EFFECTS";
            case CONTROLS -> es ? "TECLAS Y RATÓN" : "KEYS AND MOUSE";
            // Crear mundo: las pestanas son del juego y SIEGE se limita a la marca.
            case WORLD -> es ? "ARCHIVOS DE MUNDO · OPCIONES DE MINECRAFT SIN CAMBIOS"
                    : "WORLD FILES · MINECRAFT OPTIONS UNCHANGED";
            case LANGUAGE -> es ? "IDIOMA DE MINECRAFT Y DEL ARCHIVO" : "LANGUAGE OF MINECRAFT AND THE ARCHIVE";
            case PACKS -> es ? "RECURSOS INSTALADOS" : "INSTALLED RESOURCES";
            case SYSTEM -> es ? "PREFERENCIAS GENERALES DE MINECRAFT" : "GENERAL MINECRAFT PREFERENCES";
            default -> "";
        };
    }

    public static void decorateWidgets(Screen screen, GuiGraphics g) {
        SiegeMenuPolicy.NativeFamily family = family(screen);
        int accent = accent(family);
        for (var child : screen.children()) {
            if (child instanceof EditBox field && field.visible) {
                int left = Math.max(0, field.getX());
                int top = Math.max(0, field.getY());
                int right = Math.min(screen.width, field.getX() + field.getWidth());
                int bottom = Math.min(screen.height, field.getY() + field.getHeight());
                SiegeScreenChrome.renderFieldFrame(g, left, top, right - left, bottom - top, field.isFocused(), false);
            } else if (child instanceof AbstractSliderButton slider && slider.visible) {
                int color = slider.isFocused() ? SiegeTheme.FOCUS : accent;
                frameWithin(screen, g, slider.getX(), slider.getY(), slider.getWidth(), slider.getHeight(), color, slider.isFocused());
                int left = Math.max(0, slider.getX());
                int top = Math.max(0, slider.getY() + 2);
                int bottom = Math.min(screen.height, slider.getY() + slider.getHeight() - 2);
                if (bottom > top && left < screen.width)
                    g.fill(left, top, Math.min(screen.width, left + 2), bottom, accent);
            } else if (child instanceof AbstractWidget widget && widget.visible && widget.isFocused()
                    && !(widget instanceof SiegeButton)) {
                frameWithin(screen, g, widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight(), SiegeTheme.FOCUS, true);
            }
        }

        // Las dos listas de Paquetes llegan casi al borde: sin sitio, las marcas estorban.
        if (SiegeMenuPolicy.listRail(screen.getClass().getName())
                && screen.width >= (family == SiegeMenuPolicy.NativeFamily.PACKS ? 450 : 120) && screen.height >= 96) {
            // Dos marcas en el canto de la lamina acotan la lista real del juego: ni el
            // buscador ni la botonera quedan entre ellas.
            int inset = plateMargin(screen) + plateEdge(screen) + 1;
            int top = screen.height, bottom = 0;
            for (var child : screen.children()) if (child instanceof AbstractSelectionList<?> list) {
                top = Math.min(top, list.getTop() + 3);
                bottom = Math.max(bottom, list.getBottom() - 3);
            }
            top = Math.max(top, plateTop(screen) + plateEdge(screen) + 4);
            if (bottom > top + 8) {
                g.fill(inset, top, inset + 2, Math.min(bottom, top + 22), accent);
                g.fill(screen.width - inset - 2, Math.max(top, bottom - 22), screen.width - inset, bottom, accent);
            }
        }
    }

    private static boolean listAbove(Screen screen, int y) {
        for (var child : screen.children()) if (child instanceof AbstractSelectionList<?> list && list.getTop() < y) return true;
        return false;
    }

    private static void frameWithin(Screen screen, GuiGraphics g, int x, int y, int w, int h,
                                    int color, boolean focus) {
        int left = Math.max(0, x);
        int top = Math.max(0, y);
        int right = Math.min(screen.width, x + Math.max(0, w));
        int bottom = Math.min(screen.height, y + Math.max(0, h));
        if (right - left < 2 || bottom - top < 2) return;
        SiegeTheme.frame(g, left, top, right - left, bottom - top, color);
        if (focus) SiegeTheme.focusCorners(g, left, top, right - left, bottom - top, SiegeTheme.FOCUS);
    }

    public static String familyLabel(Screen screen) {
        return familyLabel(family(screen));
    }

    private static String familyLabel(SiegeMenuPolicy.NativeFamily family) {
        boolean es = spanish();
        return switch (family) {
            case NETWORK -> es ? "CONEXIÓN" : "CONNECTION";
            case AUDIO -> es ? "AUDIO" : "AUDIO";
            case VIDEO -> es ? "IMAGEN" : "IMAGE";
            case CONTROLS -> es ? "CONTROLES" : "CONTROLS";
            case MOUSE -> es ? "RATÓN" : "MOUSE";
            case ACCESSIBILITY -> es ? "ACCESIBILIDAD" : "ACCESSIBILITY";
            case LANGUAGE -> es ? "IDIOMA" : "LANGUAGE";
            case PACKS -> es ? "PAQUETES" : "PACKS";
            case WORLD -> es ? "MUNDOS" : "WORLDS";
            case CONFIRM -> es ? "CONFIRMACIÓN" : "CONFIRMATION";
            case SYSTEM -> es ? "SISTEMA" : "SYSTEM";
            default -> "SIEGE";
        };
    }

    private static boolean spanish() {
        return SiegeUiText.spanish();
    }
}
