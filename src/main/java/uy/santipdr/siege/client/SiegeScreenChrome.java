package uy.santipdr.siege.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/**
 * Shared operational chrome for SIEGE surfaces. Screen content remains
 * authoritative while navigation remains focused on the current screen.
 */
public final class SiegeScreenChrome {
    /**
     * Pantalla que sabe de qué carpeta sale aunque su clase no lo diga: una ficha
     * abierta desde otra ficha encadena el camino en el membrete.
     */
    public interface Trail {
        String trail(boolean spanish);
    }

    private static final long ENTRANCE_NS = 180_000_000L;
    /** Opacidad del folio que entra: cubre lo justo para que se lea el movimiento. */
    private static final int ENTRANCE_ALPHA = 0xDE;
    /** Entrada de una pantalla: cuando empezo y de que lado llega la hoja. */
    private record Entrance(long startNs, int direction) { }
    private static final Map<Screen, Entrance> ENTRANCES = new WeakHashMap<>();
    /** Ultima pantalla dibujada: sirve para saber si se baja o se vuelve. */
    private static Screen lastRendered;
    /** Ultimo velo dibujado y cuando: evita pintarlo dos veces en el mismo cuadro. */
    private static Screen overlayScreen;
    private static long overlayNs;

    private SiegeScreenChrome() { }

    /** Shared, low-opacity entrance transition for every custom SIEGE surface. */
    /**
     * Entrada de la hoja: sube desde el pie, como un folio que se coloca sobre la
     * mesa, con el canto de la sección marcando el borde. Antes era un velo
     * parejo y la pantalla no daba sensación de llegar de ninguna parte.
     */
    /**
     * ¿La hoja todavía se está asentando?
     *
     * Lo usa la capa de eventos para no sumar su propio velo de entrada sobre el
     * deslizamiento de la hoja: dos fundidos a la vez ensuciaban el cambio y
     * oscurecían de más. Con un solo lenguaje de entrada —la hoja que se
     * asienta— el paso entre pantallas se lee limpio.
     */
    public static boolean transitioning(Screen screen) {
        if (screen == null) return false;
        if (SiegeConfig.reducedMotion || SiegeConfig.reduceFlashes || !SiegeConfig.menuEffects) return false;
        Entrance entry = ENTRANCES.get(screen);
        return entry != null && System.nanoTime() - entry.startNs() < ENTRANCE_NS;
    }

    private static void renderEntrance(Screen screen, GuiGraphics g) {
        if (screen == null || SiegeConfig.reducedMotion || SiegeConfig.reduceFlashes || !SiegeConfig.menuEffects) {
            ENTRANCES.remove(screen);
            return;
        }
        Screen previous = lastRendered;
        lastRendered = screen;
        long now = System.nanoTime();
        Entrance entry = ENTRANCES.computeIfAbsent(screen, ignored -> new Entrance(now, direction(screen, previous)));
        float progress = Math.max(0.0F, Math.min(1.0F, (now - entry.startNs()) / (float)ENTRANCE_NS));
        // Keep the completed timestamp while this screen instance lives.
        // Removing it here would make computeIfAbsent restart the transition on
        // the next frame; weak keys still release closed screens naturally.
        if (progress >= 1.0F) return;
        float eased = progress * progress * (3.0F - 2.0F * progress);
        // El canto: una linea del color de la seccion que viaja con el borde del folio.
        int accent = SiegeVanillaChrome.accent(screen);
        int edge = (Math.min(0xFF, ENTRANCE_ALPHA + 120) << 24) | (accent & 0x00FFFFFF);
        if (entry.direction() == 0) {
            // Portada de seccion: la hoja sube desde el pie.
            int cover = Math.round(screen.height * (1.0F - eased));
            if (cover <= 0) return;
            int top = screen.height - cover;
            g.fill(0, top, screen.width, screen.height, ENTRANCE_ALPHA << 24 | 0x000C0A08);
            g.fill(0, Math.max(0, top - 1), screen.width, top, edge);
            return;
        }
        // Dentro de una seccion la hoja entra de costado —derecha al bajar a un
        // expediente, izquierda al volver—, como se pasa una hoja de una carpeta
        // encima de otra.
        int cover = Math.round(screen.width * (1.0F - eased));
        if (cover <= 0) return;
        int sheetColor = ENTRANCE_ALPHA << 24 | 0x000C0A08;
        if (entry.direction() > 0) {
            g.fill(screen.width - cover, 0, screen.width, screen.height, sheetColor);
            g.fill(screen.width - cover - 1, 0, screen.width - cover, screen.height, edge);
        } else {
            g.fill(0, 0, cover, screen.height, sheetColor);
            g.fill(cover, 0, cover + 1, screen.height, edge);
        }
    }

    /**
     * Hacia donde entra la hoja nueva: 0 desde el pie (portada), 1 desde la
     * derecha (se baja a un expediente) y -1 desde la izquierda (se vuelve).
     * Se deduce de la seccion del destino y de la pantalla que se acaba de ver,
     * sin que cada pantalla tenga que declarar su intencion.
     */
    private static int direction(Screen screen, Screen previous) {
        if (screen == null) return 0;
        String current = screen.getClass().getName();
        if (previous != null && !previous.getClass().getName().equals(current)) {
            SiegeNavigationModel.Descriptor parent = SiegeNavigationModel.parentOf(previous.getClass().getName());
            SiegeNavigationModel.Descriptor here = SiegeNavigationModel.forClassName(current);
            if (parent != null && parent.section() == here.section()) return -1;
        }
        return SiegeNavigationModel.parentOf(current) != null ? 1 : 0;
    }

    /**
     * Entrada común de las hojas.
     *
     * La portada también entra así: es la cubierta del mismo archivo, no una
     * ventana aparte. El rótulo de la escena de fondo se retiró de aquí —en la
     * portada la escena se ve entera y rotando, y su nombre se lee en Fondos y
     * en la sala de medios, donde es un dato y no un adorno.
     */
    public static void renderOverlay(Screen screen, GuiGraphics g) {
        // El evento de menú y la propia pantalla pueden pedir el velo en el mismo
        // cuadro: dibujarlo dos veces oscurecía la entrada y duplicaba el pie.
        long now = System.nanoTime();
        if (screen == overlayScreen && now - overlayNs < 2_000_000L) return;
        overlayScreen = screen;
        overlayNs = now;
        renderEntrance(screen, g);
        if (screen instanceof SiegeTitleScreen && screen.width >= 520 && screen.height >= 300)
            renderCoverCaption(screen, g, spanish());
    }

    /**
     * Pie de la cubierta: qué escena está detrás, en voz baja.
     *
     * Antes este rótulo iba bajo el titular y contaba los segundos que faltaban
     * para el cambio de fondo: en la portada eso era un cronómetro, no un dato
     * del archivo. Ahora es una nota al pie —escena y nada más— en el margen
     * que el índice deja libre, y el nombre completo vive en Fondos y en la
     * sala de medios, donde se elige.
     */
    private static void renderCoverCaption(Screen screen, GuiGraphics g, boolean spanish) {
        long now = System.currentTimeMillis();
        int index = SiegeBackgrounds.currentIndex(now);
        var font = Minecraft.getInstance().font;
        String text = (spanish ? "ESCENA" : "SCENE") + " · " + SiegeBackgrounds.name(index, spanish);
        int accent = SiegeBackgrounds.isAnomaly(index) ? SiegeTheme.GOLD
                : SiegeBackgrounds.isFeatured(index) ? SiegeTheme.CYAN : SiegeTheme.MUTED;
        int x = SiegeUiLayout.density(screen.width, screen.height) == SiegeUiLayout.Density.ULTRA_COMPACT ? 8 : 12;
        int y = screen.height - 15;
        int room = Math.max(60, screen.width / 2 - x);
        g.fill(x, y + 1, x + 2, y + 8, SiegePaper.tint(accent));
        g.drawString(font, fit(text, room - 8), x + 6, y,
                SiegeConfig.highContrast ? 0xFFE9E0CE : 0xFF9C9080, false);
    }

    public static void renderHeader(GuiGraphics g, Screen screen, int x, int y, int width, String detail) {
        renderHeaderWithAction(g, screen, x, y, width, detail, 0);
    }

    /**
     * Encabezado que deja un hueco a la derecha para un boton.
     *
     * Antes el "detalle" se dibujaba alineado a la derecha del todo y sin saber
     * que la pantalla ponia un boton ahi arriba: el texto y el boton se pisaban
     * (se leia "ABRIR: ALT GRHRT"). Con {@code actionWidth} el detalle y el
     * titulo se recortan antes del hueco, y el boton va encima sin peleas.
     */
    public static void renderHeaderWithAction(GuiGraphics g, Screen screen, int x, int y, int width,
                                              String detail, int actionWidth) {
        if (screen == null || width < 24) return;
        var font = Minecraft.getInstance().font;
        boolean spanish = spanish();
        SiegeNavigationModel.Descriptor descriptor = SiegeNavigationModel.forClassName(screen.getClass().getName());
        int accent = descriptor.accent();
        String left = "SIEGE // " + descriptor.label(spanish);
        String right = detail == null ? "" : detail;
        int reserved = actionWidth <= 0 ? 8 : Math.min(width / 2, actionWidth + 8);
        int usable = Math.max(1, width - reserved);
        int ink = SiegeConfig.highContrast ? 0xFFFFFFFF : SiegeTheme.INK;
        int panel = SiegeConfig.highContrast ? 0xF70A0907 : 0xE70E0D0A;
        // A quiet document tab rather than a floating software toolbar. Keep
        // all marks inside the header and preserve the full-contrast surface.
        g.fill(x, y, x + width, y + 18, panel);
        g.fill(x, y, x + Math.min(3, width), y + 18, accent);
        g.fill(x + 7, y + 16, x + width - 5, y + 17, 0xFF49443E);
        g.fill(x + 7, y + 16, x + Math.min(width - 5, 27), y + 17, accent);
        // Alcance a la izquierda del detalle: el titulo se recorta ahi y nunca
        // se dibuja debajo de el, tenga el largo que tenga.
        int leftRoom = usable;
        if (!right.isBlank()) {
            // El detalle se recorta a la mitad del ancho disponible: si fuera
            // mas largo se comeria el titulo y volveriamos al texto encimado.
            String clipped = fit(right, Math.max(1, usable / 2));
            int rightStart = x + usable - font.width(clipped);
            g.drawString(font, clipped, rightStart, y + 4, accent, false);
            leftRoom = Math.max(1, rightStart - 10 - (x + 9));
        }
        // 5.70: si el nombre completo no entra, en lugar de dejarlo cortado a la
        // mitad ("SIEGE // BIBLIOTECA DE…") se muestra la sigla de la seccion,
        // que identifica el destino igual y nunca miente sobre donde se esta.
        String title = left;
        if (font.width(title) > leftRoom) {
            String acronym = "SIEGE // " + descriptor.acronym();
            if (font.width(acronym) <= leftRoom) title = acronym;
        }
        g.drawString(font, fit(title, leftRoom), x + 9, y + 4, ink, false);
    }

    /**
     * Escritorio de una hoja: la escena de su sección, quieta y encuadrada, bajo
     * el velo de lectura, con el pie que la apoya en la mesa.
     *
     * El encuadre sale de la sección —`SiegeBackgrounds.framingFor`—, así que dos
     * pantallas no muestran el mismo recorte de la misma escena. Adentro de una
     * hoja el fondo no deriva: el movimiento lento se queda en la portada y en
     * las previsualizaciones, donde la escena es lo que se mira.
     */
    public static void renderDesk(GuiGraphics g, int width, int height, Screen screen) {
        String code = "";
        if (screen != null) {
            SiegeNavigationModel.Descriptor descriptor =
                    SiegeNavigationModel.forClassName(screen.getClass().getName());
            if (descriptor != null) code = descriptor.acronym();
        }
        SiegeBackgrounds.renderDeskScene(g, width, height, System.currentTimeMillis(),
                SiegeBackgrounds.framingFor(code), code);
        renderDeskSurface(g, width, height);
    }

    /** Escritorio sin sección conocida: encuadre neutro, mismo velo y mismo pie. */
    public static void renderDesk(GuiGraphics g, int width, int height) {
        SiegeBackgrounds.renderDeskScene(g, width, height, System.currentTimeMillis(),
                SiegeBackgrounds.Framing.COVER);
        renderDeskSurface(g, width, height);
    }

    private static void renderDeskSurface(GuiGraphics g, int width, int height) {
        g.fill(0, 0, width, height, SiegeConfig.highContrast ? 0xE0070605 : 0xB40D0A07);
        renderVignette(g, width, height);
        int band = Math.min(64, height / 4);
        g.fillGradient(0, height - band, width, height, 0x00070504, 0x90070504);
    }

    /**
     * Viñeteado del escritorio.
     *
     * Oscurece los cantos para que la escena se hunda en la mesa y el papel del
     * centro gane profundidad. Son cuatro velos suaves —arriba y los dos
     * costados—, no un marco: con contraste alto suben un punto para no perder
     * los bordes de los paneles.
     */
    public static void renderVignette(GuiGraphics g, int width, int height) {
        if (width < 48 || height < 48) return;
        int edge = SiegeConfig.highContrast ? 0x5C000000 : 0x3A000000;
        int alpha = (edge >>> 24);
        int top = Math.max(14, height / 10);
        g.fillGradient(0, 0, width, top, edge, 0x00000000);
        // Los costados van en columnas escalonadas: el degradado de Minecraft es
        // vertical y aquí hace falta uno horizontal.
        int side = Math.max(18, width / 7);
        int steps = 6;
        for (int i = 0; i < steps; i++) {
            int shade = Math.round(alpha * (1.0F - i / (float)steps) * 0.55F) << 24;
            if (shade == 0) continue;
            int from = i * side / steps;
            int to = (i + 1) * side / steps;
            g.fill(from, 0, to, height, shade);
            g.fill(width - to, 0, width - from, height, shade);
        }
    }

    /**
     * Membrete de la pantalla: titulo del archivo a la izquierda, junto al
     * regreso, y el recuento de registros a la derecha.
     *
     * {@code left} y {@code right} son los limites libres entre los botones de la
     * banda superior; el titulo se reduce o se recorta antes de tocarlos.
     */
    public static void renderLetterhead(GuiGraphics g, int width, int left, int right,
                                        String title, String detail, int accent) {
        renderLetterhead(g, null, width, left, right, title, detail, accent);
    }

    /** La misma cabecera con la pantalla al final, para no alterar llamadas ya fijadas. */
    public static void renderLetterhead(GuiGraphics g, int width, int left, int right,
                                        String title, String detail, int accent, Screen screen) {
        renderLetterhead(g, screen, width, left, right, title, detail, accent);
    }

    /**
     * Membrete de expediente: pestaña de la sección, camino desde el índice y
     * título de la ficha, con el recuento a la derecha.
     *
     * Con {@code screen} se dibuja además el camino —«ENCICLOPEDIA / INFIERNO»—
     * que dice de qué carpeta sale la hoja. Cuando la ventana es estrecha se
     * retira en este orden: el camino, el recuento, la pestaña y el cuerpo
     * grande, para que nunca falte el nombre de la ficha.
     */
    public static void renderLetterhead(GuiGraphics g, Screen screen, int width, int left, int right,
                                        String title, String detail, int accent) {
        var font = Minecraft.getInstance().font;
        g.fill(0, 0, width, 29, SiegeConfig.highContrast ? 0xFF0A0806 : 0xD8120F0B);
        // Un degradado corto da el relieve de una carpeta abierta sin cargar la banda.
        g.fillGradient(0, 1, width, 28, 0x14FFFFFF, 0x00000000);
        g.fill(0, 28, width, 29, SiegeTheme.RULE);
        int room = right - left;
        if (room < 24) return;
        // El membrete de un archivo va en versales: los nombres de ficha llegan en
        // minusculas y al lado de un camino en mayusculas parecian otro programa.
        String heading = title == null ? "" : title.toUpperCase(java.util.Locale.ROOT);
        String note = detail == null ? "" : detail;
        SiegeNavigationModel.Descriptor own = screen == null ? null
                : SiegeNavigationModel.forClassName(screen.getClass().getName());
        SiegeNavigationModel.Descriptor parent = screen == null ? null
                : SiegeNavigationModel.parentOf(screen.getClass().getName());
        boolean spanish = spanish();
        String chained = screen instanceof Trail linked ? linked.trail(spanish) : "";
        String acronym = own == null ? "" : own.acronym();
        String trail = chained != null && !chained.isBlank() ? chained.toUpperCase(java.util.Locale.ROOT)
                : parent == null ? "" : parent.label(spanish).toUpperCase(java.util.Locale.ROOT);

        int tabWidth = acronym.isEmpty() || room < 150 ? 0 : 8 + font.width(acronym);
        int trailWidth = trail.isEmpty() ? 0 : font.width(trail) + font.width(" / ");
        int noteWidth = note.isBlank() ? 0 : font.width(note);
        int beside = noteWidth == 0 ? 0 : noteWidth + 12;
        int titleBig = font.width(heading) * 3 / 2;
        int lead = 2 + 5 + tabWidth + (tabWidth > 0 ? 6 : 0);
        // 1) camino, 2) recuento, 3) pestaña, 4) cuerpo grande: en ese orden se cede.
        boolean large = lead + trailWidth + titleBig + beside <= room;
        if (!large) {
            trailWidth = 0;
            large = lead + titleBig + beside <= room;
        }
        // El recuento se repite en la lista; la pestaña dice dónde estamos. Antes cae el
        // recuento, aunque la regla de abajo quede como última garantía.
        if (!large && lead + titleBig > room - beside) {
            noteWidth = 0;
            beside = 0;
            large = lead + titleBig <= room;
        }
        // Sin sitio para ambos manda el titulo: el recuento se repite en la lista.
        if (!large && 10 + font.width(heading) + beside > room) {
            noteWidth = 0;
            beside = 0;
        }
        if (lead + titleBig + beside > room && tabWidth > 0) {
            tabWidth = 0;
            lead = 2 + 5;
        }
        boolean big = lead + titleBig + beside <= room;

        int ink = SiegeConfig.highContrast ? 0xFFFFFFFF : SiegeTheme.INK;
        int x = left;
        g.fill(x, 9, x + 2, 23, accent);
        x += 7;
        if (tabWidth > 0) {
            int tabFill = (accent & 0x00FFFFFF) | (SiegeConfig.highContrast ? 0x66000000 : 0x40000000);
            g.fill(x, 7, x + tabWidth, 22, tabFill);
            SiegeTheme.frame(g, x, 7, tabWidth, 15, accent);
            g.drawString(font, acronym, x + 4, 11, accent, false);
            x += tabWidth + 6;
        }
        int titleWidth = big ? titleBig : font.width(heading);
        int reserved = noteWidth == 0 ? 0 : noteWidth + 12;
        // El camino solo se dibuja si el titulo conserva su cuerpo grande: en
        // cuerpo pequeno se leia como una sola frase larga y el nombre de la
        // ficha perdia peso frente a la carpeta de la que viene.
        if (trailWidth > 0 && big && x + trailWidth + titleWidth + reserved <= right) {
            g.drawString(font, trail, x, 11, SiegePaper.dark() ? SiegeTheme.MUTED : 0xFF8A7A62, false);
            g.drawString(font, " / ", x + font.width(trail), 11,
                    SiegePaper.dark() ? SiegeTheme.MUTED : 0xFFB0A38E, false);
            x += trailWidth;
        }
        if (noteWidth > 0) g.drawString(font, note, right - noteWidth, 13, accent, false);
        if (big) {
            g.pose().pushPose();
            g.pose().translate(x, 10, 0);
            g.pose().scale(1.5F, 1.5F, 1.0F);
            g.drawString(font, heading, 0, 0, ink, false);
            g.pose().popPose();
        } else {
            g.drawString(font, fit(heading, Math.max(1, right - x - reserved)), x, 12, ink, false);
        }
    }

    /** Asiento de registro: concepto al margen, linea de puntos y dato. Devuelve el alto usado. */
    public static int renderLedger(GuiGraphics g, int x, int y, int width, String concept, String value, int accent) {
        return renderLedger(g, x, y, width, concept, value, accent, false);
    }

    /** Con {@code wrap}, un dato largo baja a un segundo renglon en vez de perder el final. */
    public static int renderLedger(GuiGraphics g, int x, int y, int width, String concept, String value, int accent,
                                   boolean wrap) {
        var font = Minecraft.getInstance().font;
        int margin = Math.min(118, Math.max(78, width * 26 / 100));
        String left = fit(concept, margin - 10);
        int right = x + margin;
        g.drawString(font, left, x, y, SiegePaper.tint(accent), false);
        for (int dot = x + font.width(left) + 4; dot < right - 4; dot += 4)
            g.fill(dot, y + 7, dot + 1, y + 8, SiegePaper.rule());
        if (wrap && font.width(value) > width - margin) {
            String[] lines = SiegeTextFit.twoLines(font, value, width - margin);
            for (int i = 0; i < lines.length; i++)
                g.drawString(font, lines[i], right, y + i * 10, SiegePaper.ink(), false);
            return font.lineHeight + 4 + (lines.length - 1) * 10;
        }
        g.drawString(font, SiegeTextFit.records(value, width - margin), right, y, SiegePaper.ink(), false);
        return font.lineHeight + 4;
    }

    /** Cinta de avance: solo aparece cuando queda texto o filas fuera de la hoja. */
    public static void renderScroll(GuiGraphics g, int x, int y, int height, int offset,
                                    int visible, int total, int accent) {
        if (total <= visible || height < 14 || visible <= 0) return;
        g.fill(x, y, x + 1, y + height, SiegeTheme.RULE);
        int thumb = Math.max(10, height * visible / total);
        int travel = Math.max(0, height - thumb);
        int top = y + travel * Math.max(0, Math.min(total - visible, offset)) / Math.max(1, total - visible);
        g.fill(x - 1, top, x + 2, top + thumb, accent);
    }

    /** Renglon de escritura: papel oscuro, filete y una linea de base al enfocarlo. */
    public static void renderField(GuiGraphics g, int x, int y, int width, int height,
                                   boolean focused, boolean hovered) {
        if (width < 2 || height < 2) return;
        g.fill(x, y, x + width, y + height, SiegeConfig.highContrast ? 0xFF050403 : focused ? 0xF6161209 : 0xF0120F0B);
        g.fill(x + 1, y + 1, x + width - 1, y + 2, 0x50000000);
        renderFieldFrame(g, x, y, width, height, focused, hovered);
    }

    /** Solo el filete: sirve tambien para los campos nativos, que ya pintan su fondo. */
    public static void renderFieldFrame(GuiGraphics g, int x, int y, int width, int height,
                                        boolean focused, boolean hovered) {
        if (width < 2 || height < 2) return;
        int edge = focused ? 0xFFA88A55 : SiegeConfig.highContrast ? 0xFFB9AF9D : hovered ? 0xFF7A6C56 : 0xFF534838;
        SiegeTheme.frame(g, x, y, width, height, edge);
        if (focused) g.fill(x, y + height - 1, x + width, y + height, SiegeTheme.FOCUS);
    }

    private static String fit(String value, int width) { return SiegeTextFit.cut(value, width); }

    private static boolean spanish() {
        return SiegeUiText.spanish();
    }
}
