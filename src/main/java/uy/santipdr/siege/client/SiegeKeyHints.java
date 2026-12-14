package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Ayuda de teclas de una pantalla, escrita una sola vez.
 *
 * El problema que resuelve: cada ficha tiene sus atajos, pero nadie los
 * descubria. La ayuda vivia en un pie de una linea, en tooltips sueltos y en la
 * memoria del jugador que ya la habia usado. En una lista de veinte mensajes o
 * en un articulo largo, saber que "Re Pag" cambia de pagina era una loteria.
 *
 * Reglas:
 *
 *  - Cada pantalla declara sus teclas en un {@link Keys}, en el orden en que
 *    conviene leerlas, con el nombre visible de la tecla.
 *  - {@link #hint} las resume en una linea corta: tres o cuatro, las que caben.
 *  - {@link #toggle()} abre el panel completo, que se dibuja con las mismas
 *    entradas y resalta las que estan apretadas en ese momento.
 *  - El panel no se acopla a ninguna geometria de pantalla: se centra sobre el
 *    area util y se recorta a lo que entra, asi sirve igual a una ficha de
 *    veinte filas que a un visor de imagenes.
 *
 * Nada de esto dibuja texto que pueda ser nulo: las entradas sin etiqueta se
 * descartan al construirlas.
 */
public final class SiegeKeyHints {
    /** Alto de una fila del panel completo. */
    private static final int ROW_H = 12;
    /** Teclas que se resumen en la linea de ayuda. */
    private static final int INLINE = 4;
    private static final long FLASH_MS = 1_350L;

    /**
     * Una entrada de ayuda.
     *
     * @param key nombre visible de la tecla ("Enter", "Re Pag", "Flechas")
     * @param what que hace, en minuscula y sin punto final
     */
    public record Entry(String key, String what) { }

    /** Lista ordenada de entradas de una pantalla. */
    public static final class Keys {
        private final Map<String, Entry> entries = new LinkedHashMap<>();

        public Keys add(String key, String what) {
            if (key == null || what == null) return this;
            String cleanKey = key.trim();
            String cleanWhat = what.trim();
            if (cleanKey.isEmpty() || cleanWhat.isEmpty()) return this;
            // Una tecla repartida en dos pantallas distintas se escribe una vez:
            // la primera descripcion gana y no se duplica la fila.
            entries.putIfAbsent(cleanKey, new Entry(cleanKey, cleanWhat));
            return this;
        }

        /** Agrega solo si la condicion se cumple: las teclas que no aplican no se anuncian. */
        public Keys add(boolean when, String key, String what) {
            return when ? add(key, what) : this;
        }

        public List<Entry> list() { return List.copyOf(entries.values()); }

        public int size() { return entries.size(); }

        public boolean isEmpty() { return entries.isEmpty(); }

        /** Resumen de una linea: "Enter abre · Re/Av Pag pagina · F1 ayuda". */
        public String summary(boolean spanish, int maxEntries) {
            List<Entry> list = list();
            if (list.isEmpty()) return "";
            int limit = Math.max(1, Math.min(maxEntries, list.size()));
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < limit; i++) {
                if (i > 0) text.append(" · ");
                text.append(list.get(i).key()).append(' ').append(list.get(i).what());
            }
            if (list.size() > limit) text.append(" · F1 ").append(spanish ? "ayuda" : "help");
            return text.toString();
        }
    }

    private static boolean open;
    private static long openedAt;
    /** Teclas que se iluminan en el panel: las que la pantalla esta escuchando ahora. */
    private static final List<String> active = new ArrayList<>();

    private SiegeKeyHints() { }

    /** Estado por pantalla: abierto o no. Se reinicia al cambiar de ficha. */
    public static void reset() {
        open = false;
        openedAt = 0L;
        active.clear();
    }

    public static boolean visible() { return open; }

    /** Alterna el panel completo. */
    public static boolean toggle() {
        open = !open;
        openedAt = System.currentTimeMillis();
        SiegeUiSounds.click();
        return open;
    }

    public static void close() {
        if (!open) return;
        open = false;
        SiegeUiSounds.back();
    }

    /** Marca las teclas que estan "vivas" ahora mismo (foco, escucha, seleccion). */
    public static void markActive(String... keys) {
        active.clear();
        if (keys == null) return;
        for (String key : keys) if (key != null && !key.isBlank()) active.add(key);
    }

    /** La linea corta que cada pantalla puede dibujar donde le convenga. */
    public static String hint(Keys keys, boolean spanish, int width, int reserved) {
        if (keys == null || keys.isEmpty() || width <= 0 || width <= reserved) return "";
        return SiegeTextFit.cutPlain(keys.summary(spanish, INLINE), Math.max(12, width - reserved));
    }

    /**
     * Panel completo centrado sobre el area util.
     *
     * @param x area util donde vive la pantalla (no la ventana entera)
     * @param y arriba del area util
     * @param w ancho del area util
     * @param h alto del area util
     */
    public static void render(GuiGraphics g, Keys keys, boolean spanish, int x, int y, int w, int h) {
        if (!open || keys == null || keys.isEmpty() || w < 80 || h < 60) return;
        var font = net.minecraft.client.Minecraft.getInstance().font;
        if (font == null) return;
        List<Entry> list = keys.list();
        int width = Math.min(360, Math.max(150, w - 24));
        int rows = Math.min(list.size(), Math.max(3, (h - 62) / ROW_H));
        int height = 34 + rows * ROW_H + 12;
        int left = x + (w - width) / 2;
        int top = y + Math.max(4, (h - height) / 2);

        g.fill(left, top, left + width, top + height, 0xF20B0D10);
        SiegeTheme.frame(g, left, top, width, height, SiegeTheme.CYAN);
        g.fill(left, top, left + 3, top + height, SiegeTheme.CYAN);
        g.fill(left + 3, top, left + width, top + 1, 0x66273036);

        String title = spanish ? "TECLAS DE ESTA PANTALLA" : "KEYS ON THIS SCREEN";
        g.drawString(font, SiegeTextFit.cutPlain(title, width - 20), left + 10, top + 8,
                SiegeTheme.INK, false);

        int keyColumn = 0;
        for (Entry entry : list.subList(0, rows))
            keyColumn = Math.max(keyColumn, font.width(entry.key()));
        keyColumn = Math.min(Math.max(34, keyColumn), Math.max(34, width / 2 - 6));

        int rowY = top + 26;
        for (int i = 0; i < rows; i++) {
            Entry entry = list.get(i);
            boolean live = active.contains(entry.key());
            int rowTop = rowY + i * ROW_H;
            if (live) g.fill(left + 6, rowTop - 1, left + width - 6, rowTop + ROW_H - 1, 0x33233840);
            int keyColor = live ? SiegeTheme.FOCUS : SiegeTheme.CYAN;
            // La tecla va sobre su propia placa: se lee como una tecla fisica y
            // no se confunde con la descripcion de al lado.
            g.fill(left + 8, rowTop, left + 10 + keyColumn, rowTop + ROW_H - 2, 0xFF14181C);
            SiegeTheme.frame(g, left + 8, rowTop, keyColumn + 2, ROW_H - 2, live ? keyColor : 0xFF3A4248);
            g.drawString(font, SiegeTextFit.cutPlain(entry.key(), keyColumn - 2),
                    left + 10, rowTop + 2, keyColor, false);
            g.drawString(font, SiegeTextFit.cutPlain(entry.what(),
                            width - keyColumn - 26), left + 16 + keyColumn, rowTop + 2,
                    live ? SiegeTheme.INK : SiegeTheme.MUTED, false);
        }

        String footer = spanish
                ? "F1 o / cierra esta ayuda"
                : "F1 or / closes this help";
        g.drawString(font, SiegeTextFit.cutPlain(footer, width - 20), left + 10,
                top + height - 12, 0xFF6E767C, false);
    }

    /**
     * Atiende la tecla de ayuda y el cierre del panel.
     *
     * Se llama al principio de {@code keyPressed} de cada ficha: asi la ayuda
     * manda sobre cualquier otra tecla y Esc cierra la ayuda antes que la
     * pantalla, que es lo que un panel emergente debe hacer.
     */
    public static boolean handle(int keyCode) {
        if (open) {
            if (help(keyCode) || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
                close();
                return true;
            }
            return false;
        }
        if (help(keyCode)) {
            toggle();
            return true;
        }
        return false;
    }

    /**
     * Tecla de ayuda.
     *
     * F1 es el valor de fabrica, pero manda la entrada de Controles: si el
     * jugador la cambia, la ayuda la sigue. La barra inclinada funciona siempre
     * como atajo fijo dentro de una ficha (ahi no se escribe texto).
     */
    public static boolean help(int keyCode) {
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_SLASH) return true;
        int configured = SiegeCopyPasteKeys.helpBinding();
        return configured != org.lwjgl.glfw.GLFW.GLFW_KEY_UNKNOWN && keyCode == configured;
    }

    /**
     * Dibuja la ayuda de una ficha entera: la linea del pie y, si esta abierta,
     * el panel completo sobre toda la ventana.
     *
     * @param withLine false en las fichas que ya tienen su propio pie de texto
     */
    private static void renderHintLine(net.minecraft.client.gui.screens.Screen screen,
                                      GuiGraphics g, String hint) {
        if (screen.width < 320 || screen.height < 200 || hint == null || hint.isBlank()) return;
        var font = net.minecraft.client.Minecraft.getInstance().font;
        if (font == null) return;
        int room = Math.max(1, screen.width - screen.width / 3 - 22);
        String text = SiegeTextFit.cutPlain(hint, room);
        int w = font.width(text) + 12;
        int x = 5;
        int y = screen.height - 15;
        g.fill(x, y, x + w, y + 12, 0xD80B0D10);
        g.fill(x, y, x + 2, y + 12, SiegeTheme.MUTED);
        g.drawString(font, text, x + 6, y + 2, SiegeTheme.MUTED, false);
    }

    public static void renderScreen(net.minecraft.client.gui.screens.Screen screen,
                                    GuiGraphics g, Keys keys, boolean withLine) {
        if (screen == null || g == null || keys == null || keys.isEmpty()) return;
        boolean spanish = SiegeUiText.spanish();
        // El jugador puede quedarse con las teclas funcionando y sin la linea al
        // pie: el panel completo sigue disponible con la tecla de ayuda.
        if (!SiegeConfig.keyHints) {
            render(g, keys, spanish, 0, 0, screen.width, screen.height);
            return;
        }
        if (withLine) {
            String line = hint(keys, spanish, screen.width, screen.width / 3 + 26);
            renderHintLine(screen, g, line);
            // Sin la tecla de ayuda la linea nunca explica como ver el resto.
            if (!open) {
                String tail = spanish ? "F1 ayuda" : "F1 help";
                var font = net.minecraft.client.Minecraft.getInstance().font;
                if (font != null) {
                    int w = font.width(tail) + 12;
                    int x = 5 + font.width(SiegeTextFit.cutPlain(line, Math.max(1, screen.width - screen.width / 3 - 36))) + 2;
                    if (x + w < screen.width - 6) {
                        g.fill(x, screen.height - 15, x + w, screen.height - 3, 0xD80B0D10);
                        g.fill(x, screen.height - 15, x + 2, screen.height - 3, SiegeTheme.CYAN);
                        g.drawString(font, tail, x + 6, screen.height - 13, SiegeTheme.CYAN, false);
                    }
                }
            }
        }
        else {
            // Sin linea de ayuda la ficha igual tiene que avisar que la ayuda
            // existe: un chip de tres letras abajo a la izquierda alcanza.
            String tail = spanish ? "F1 AYUDA" : "F1 HELP";
            var font = net.minecraft.client.Minecraft.getInstance().font;
            if (font != null) {
                int w = font.width(tail) + 12;
                int x = 5;
                int y = screen.height - 15;
                g.fill(x, y, x + w, y + 12, 0xD80B0D10);
                g.fill(x, y, x + 2, y + 12, SiegeTheme.CYAN);
                g.drawString(font, tail, x + 6, y + 2, SiegeTheme.CYAN, false);
            }
        }
        render(g, keys, spanish, 0, 0, screen.width, screen.height);
    }

    /** Cuanto duro el abrir/cerrar, para el brillo de entrada. Solo cosmetico. */
    public static long ageMillis() {
        return openedAt == 0L ? Long.MAX_VALUE : System.currentTimeMillis() - openedAt;
    }

    public static boolean flashing() {
        return open && ageMillis() < FLASH_MS;
    }
}
