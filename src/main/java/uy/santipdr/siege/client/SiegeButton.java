package uy.santipdr.siege.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;

/**
 * SIEGE-owned button rendering. This intentionally bypasses Minecraft's vanilla
 * widget texture and vanilla click sound so the menu keeps one visual/audio
 * language at every GUI scale.
 */
public class SiegeButton extends Button {
    private int accent;
    private String icon = "";
    private String badge = "";
    /** Tecla que activa el boton, dibujada como pista en el borde (5.70). */
    private String shortcut = "";
    private String faceLabel;
    public SiegeButton withBadge(String value) { badge = value == null ? "" : value; return this; }

    /**
     * Tecla que hace lo mismo que este boton.
     *
     * No reemplaza la insignia de estado: se dibuja en el borde derecho del
     * boton, en letra chica, para que el atajo se descubra sin abrir la ayuda.
     */
    public SiegeButton withShortcut(String value) { shortcut = value == null ? "" : value; return this; }
    public SiegeButton withFaceLabel(String value) { faceLabel = value; return this; }

    /**
     * Copia pequeña a la izquierda de la etiqueta.
     *
     * Las listas de la biblioteca y de objetos mostraban solo texto: había que
     * abrir la ficha para saber si el registro tenía imagen. La miniatura se
     * recorta al centro del original, así que nunca deforma la proporción.
     */
    public SiegeButton withThumbnail(net.minecraft.resources.ResourceLocation texture, int sourceW, int sourceH) {
        this.thumbnail = texture;
        this.thumbnailSourceW = Math.max(1, sourceW);
        this.thumbnailSourceH = Math.max(1, sourceH);
        return this;
    }

    /**
     * Marca dibujada a la izquierda de la etiqueta, en el sitio de la miniatura.
     *
     * Algunas listas no tienen una imagen por entrada —el atlas de razas compone el
     * escudo con los datos de cada una—. El control cede el margen izquierdo y el
     * texto se acomoda a lo que queda, igual que con una copia real.
     */
    @FunctionalInterface
    public interface Emblem {
        void draw(GuiGraphics g, int x, int y, int side, int accent, boolean hot);
    }

    private Emblem emblem;

    /** Segundo renglon del control: la clase del registro, en voz baja. */
    public SiegeButton withSubLabel(String value) {
        subLabel = value == null ? "" : value;
        return this;
    }

    public SiegeButton withEmblem(Emblem value) {
        this.emblem = value;
        return this;
    }

    private String subLabel = "";

    private boolean selected;
    private boolean mainMenuStyle;
    private float hoverAmount;
    private float pressAmount;
    private long pressedUntil;
    private long lastRenderNanos, hoverStartedAt;
    private boolean wasHot;
    private boolean compactCenter;
    private boolean fullHoverFrame;
    private int textOffsetY;
    private boolean heading;
    private boolean twoLine;
    private boolean onPaper;
    private boolean form, formValue;
    private boolean primary;
    private net.minecraft.resources.ResourceLocation thumbnail;
    private int thumbnailSourceW = 1, thumbnailSourceH = 1;

    public SiegeButton(int x, int y, int width, int height, Component message, OnPress onPress, int accent) {
        super(x, y, Math.max(1, width), Math.max(1, height), message, onPress, DEFAULT_NARRATION);
        this.accent = accent;
    }

    /**
     * Acento de la fila segun su coleccion o su clase.
     *
     * Los botones se reciclan al desplazar una lista, asi que el color de la fila
     * tiene que poder cambiar con el contenido que le toca.
     */
    public SiegeButton setAccent(int value) { accent = value; return this; }

    public SiegeButton withIcon(String icon) {
        this.icon = icon == null ? "" : icon;
        return this;
    }

    /**
     * Suelta el foco de un boton al que Intro ya no puede pedirle nada: el que quedo fuera de la
     * pantalla al reconstruirla, o la pestana o fila que ya esta elegida. Asi Intro abre la ficha.
     */
    static void releaseSpent(net.minecraft.client.gui.screens.Screen screen) {
        if (screen.getFocused() instanceof SiegeButton button
                && (button.selected || !screen.children().contains(button))) screen.setFocused(null);
    }

    public SiegeButton setSelected(boolean selected) {
        this.selected = selected;
        return this;
    }

    /** Accion principal de la portada: mas peso visual, misma rejilla. */
    public SiegeButton setPrimary(boolean value) {
        this.primary = value;
        return this;
    }

    public SiegeButton setMainMenuStyle(boolean mainMenuStyle) {
        this.mainMenuStyle = mainMenuStyle;
        return this;
    }

    public SiegeButton setCompactCenter(boolean compactCenter) {
        this.compactCenter = compactCenter;
        return this;
    }

    public SiegeButton setFullHoverFrame(boolean fullHoverFrame) {
        this.fullHoverFrame = fullHoverFrame;
        return this;
    }

    /** Epigrafe de un bloque: se lee como titulo, no como un boton apagado. */
    public SiegeButton setHeading(boolean heading) {
        this.heading = heading;
        return this;
    }

    /** Fila de indice: el nombre largo baja a un segundo renglon en vez de cortarse. */
    public SiegeButton setTwoLine(boolean twoLine) {
        this.twoLine = twoLine;
        return this;
    }

    /** Control escrito sobre una hoja: tinta, filete y sello en vez de placa oscura. */
    public SiegeButton onPaper() {
        onPaper = true;
        return this;
    }

    /** Renglon de formulario: el nombre a la izquierda y las dos casillas, SI y NO, a la derecha. */
    public SiegeButton setFormValue(boolean value) {
        form = true;
        formValue = value;
        return this;
    }

    public SiegeButton setTextOffsetY(int textOffsetY) {
        this.textOffsetY = textOffsetY;
        return this;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();
        if (heading) {
            String title = fit(font, getMessage().getString(), Math.max(1, w - 8));
            int textY = y + Math.max(0, h - font.lineHeight - 1);
            g.drawString(font, title, x + 2, textY, onPaper ? SiegePaper.tint(accent) : accent, false);
            int rule = x + font.width(title) + 9;
            if (rule < x + w) g.fill(rule, textY + 4, x + w, textY + 5, onPaper ? SiegePaper.rule() : SiegeTheme.RULE);
            return;
        }
        boolean pointerHot = active && isHovered();
        boolean focused = active && isFocused();
        boolean hot = pointerHot || focused;
        boolean effects = SiegeConfig.menuEffects && !SiegeConfig.reducedMotion && !SiegeConfig.reduceFlashes;

        long nowNanos = System.nanoTime();
        long nowMs = nowNanos / 1_000_000L;
        float elapsed = lastRenderNanos == 0 ? 1.0F / 60.0F
                : Math.min(0.1F, (nowNanos - lastRenderNanos) / 1_000_000_000.0F);
        lastRenderNanos = nowNanos;

        if (hot && !wasHot) hoverStartedAt = nowMs;
        wasHot = hot;

        float hoverTarget = hot ? 1.0F : 0.0F;
        float pressTarget = active && nowMs < pressedUntil ? 1.0F : 0.0F;
        if (!active) {
            hoverAmount = 0.0F;
            pressAmount = 0.0F;
        } else if (effects) {
            hoverAmount = settle(hoverAmount, hoverTarget, 18.0F, elapsed);
            pressAmount = settle(pressAmount, pressTarget, 24.0F, elapsed);
        } else {
            hoverAmount = hoverTarget;
            pressAmount = pressTarget;
        }

        if (onPaper) {
            renderPaperWidget(g, font, x, y, w, h, hot, focused);
            return;
        }

        if (mainMenuStyle) {
            renderMainMenuWidget(g, font, x, y, w, h, hot, focused, effects, nowMs);
            return;
        }

        boolean pressed = pressAmount > 0.03F;
        int idleBody = selected ? 0xF43A3022 : blend(0xF0231F19, 0xFA362D21, hoverAmount);
        int body = !active ? 0xE0191613 : blend(idleBody, 0xFF15120F, pressAmount);
        int edge = !active ? 0xFF3B352C : focused ? SiegeTheme.FOCUS : selected || hot ? accent : 0xFF6E624F;

        // Ficha de archivo: canto de color a la izquierda, filete fino alrededor.
        // Nada sale del recuadro, asi que las filas pueden tocarse entre si.
        g.fill(x, y, x + w, y + h, body);
        SiegeTheme.frame(g, x, y, w, h, selected ? blend(0xFF4A4236, accent, 0.55F)
                : blend(0xFF443C31, 0xFF7A6C56, hoverAmount));
        if (w > 4 && h > 4) {
            g.fill(x + 1, y + 1, x + w - 1, y + 2, blend(0x10FFF0D0, 0x24FFF0D0, hoverAmount));
            g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0x40000000);
        }
        g.fill(x, y, x + Math.min(selected ? 3 : 2, w), y + h, edge);

        if (effects && hoverAmount > 0.02F && w > 8 && h > 3 && nowMs - hoverStartedAt < 320L) {
            // La luz recorre la ficha una sola vez, sin texturas ni bucles.
            int reach = x + 2 + (int)((nowMs - hoverStartedAt) * (w - 4) / 320L);
            g.enableScissor(x + 2, y + 1, x + w - 1, y + h - 1);
            g.fill(Math.max(x + 2, reach - 18), y + 1, reach, y + h - 1, 0x10FFF0D0);
            g.disableScissor();
        }

        int nameWidth = font.width(faceLabel == null ? getMessage().getString() : faceLabel);
        boolean emblemShown = emblem != null && h >= 15 && w >= 56;
        // La marca cede ante el nombre y ante el escudo: el canto, el filete y el
        // fondo ya dicen que la fila está elegida.
        boolean mark = selected && badge.isEmpty() && w > 40 && h >= 13
                && nameWidth <= SiegeControlLayout.of(w, false, true, 0).labelWidth()
                        - (emblemShown ? 24 : 0);
        if (mark)
            SiegeTheme.icon(g, x + w - 13, y + (h - 9) / 2, "check", active ? accent : SiegeTheme.MUTED);

        if (focused) SiegeTheme.focusCorners(g, x, y, w, h, SiegeTheme.FOCUS);
        else if (fullHoverFrame && hot) SiegeTheme.focusCorners(g, x, y, w, h, edge);

        int underlineWidth = Math.round(Math.max(0, w - 3) * hoverAmount);
        if (underlineWidth > 0 && h >= 2) g.fill(x + 2, y + h - 1, x + 2 + underlineWidth, y + h, accent);

        boolean showIcon = !icon.isEmpty() && w >= 96 && h >= 11;
        int stateWidth = h >= 8 && !badge.isEmpty() ? font.width(badge) : 0;
        SiegeControlLayout positions = SiegeControlLayout.of(w, showIcon, mark, stateWidth);
        // Si el nombre solo cabe sin el simbolo, sobra el simbolo.
        if (nameWidth > positions.labelWidth()) {
            SiegeControlLayout bare = SiegeControlLayout.of(w, false, mark, stateWidth);
            if (compactCenter && !mark && stateWidth == 0 && nameWidth > bare.labelWidth())
                bare = new SiegeControlLayout(6, Math.max(0, w - 11), 0, 0);
            if (nameWidth <= bare.labelWidth()) {
                showIcon = false;
                positions = bare;
            }
        }
        int left = positions.labelX();
        int badgeWidth = positions.badgeWidth();
        int usable = positions.labelWidth();
        if (thumbnail != null && h >= 14 && w >= 64) {
            // El simbolo generico cede su sitio a la copia real del registro.
            showIcon = false;
            int side = Math.max(10, Math.min(h - 6, 18));
            int thumbX = x + 4;
            renderThumbnail(g, thumbX, y + (h - side) / 2, side);
            left = Math.max(left, thumbX + side + 5);
            usable = Math.max(8, x + w - 6 - left);
        }
        if (emblemShown) {
            showIcon = false;
            int side = Math.max(12, Math.min(h - 8, 20));
            int ex = x + 4;
            emblem.draw(g, ex, y + (h - side) / 2, side, accent, hot);
            left = Math.max(left, ex + side + 6);
            usable = Math.max(8, x + w - 6 - left);
        }
        String text = fit(font, faceLabel == null ? getMessage().getString() : faceLabel, usable);
        if (badgeWidth > 0) {
            int bx = x + positions.badgeX();
            int badgeEdge = active && selected ? accent : hot ? 0xFF9A8B72 : 0xFF6E624F;
            SiegeTheme.frame(g, bx, y + 3, badgeWidth, Math.max(2, h - 6), badgeEdge);
            String state = fit(font, badge, Math.max(1, badgeWidth - 6));
            g.drawString(font, state, bx + (badgeWidth - font.width(state)) / 2, y + Math.max(1, (h - font.lineHeight) / 2),
                    active && selected ? SiegeTheme.INK : SiegeTheme.MUTED, false);
        }
        if (w <= 40 || compactCenter)
            left = Math.max(positions.labelX(), positions.labelX() + (positions.labelWidth() - font.width(text)) / 2);

        // Filas de indice: todas arrancan en el mismo margen, tengan uno o dos renglones.
        if (twoLine && !showIcon && !compactCenter) left = Math.min(left, 8);

        int textColor = !active ? 0xFF7F766A : hot || selected ? 0xFFFBF4E4 : 0xFFDDD4C3;
        if (pressed && w > 3 && h > 3) {
            int pressedEdge = blend(edge, 0xFFFFFFFF, Math.min(0.35F, pressAmount * 0.35F));
            g.fill(x + 2, y + 1, x + w - 1, y + 2, pressedEdge);
            g.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, 0xFF0E0C0A);
        }

        int pressOffset = pressAmount >= 0.45F ? 1 : 0;
        int textY = y + Math.max(1, (h - font.lineHeight) / 2) + textOffsetY;
        if (showIcon)
            SiegeTheme.icon(g, x + 11, y + Math.max(0, (h - 9) / 2) + pressOffset, icon,
                    !active ? 0xFF6E6557 : hot ? blend(accent, 0xFFFFFFFF, 0.18F) : accent);
        if (!subLabel.isEmpty() && h >= 20 && faceLabel == null) {
            int room = badgeWidth > 0 ? positions.badgeX() - left - 6 : x + w - 6 - left;
            String sub = fit(font, subLabel, Math.max(8, room));
            int top = y + Math.max(2, (h - 19) / 2) + pressOffset;
            g.drawString(font, text, x + left, top, textColor, false);
            g.drawString(font, sub, x + left, top + 9,
                    !active ? 0xFF6E6557 : hot || selected ? SiegeTheme.FOCUS : SiegeTheme.MUTED, false);
            return;
        }
        if (twoLine && h >= 19 && nameWidth > usable && faceLabel == null) {
            int room = badgeWidth > 0 ? positions.badgeX() - left - 3 : w - left - 3;
            String[] lines = SiegeTextFit.twoLines(font, getMessage().getString(), room);
            int top = y + (h - lines.length * 9 + 1) / 2 + pressOffset;
            for (int i = 0; i < lines.length; i++)
                g.drawString(font, lines[i], compactCenter ? x + left + Math.max(0, room - font.width(lines[i])) / 2 : x + left,
                        top + i * 9, textColor, false);
            return;
        }
        g.drawString(font, text, x + left, textY + pressOffset, textColor, false);

        // Hints share the right edge with state badges and the selection mark.
        // Omit them when there is no genuinely clear space, rather than obscuring
        // the label or drawing over a status indicator on compact controls.
        if (!shortcut.isEmpty() && h >= 13 && w > 44 && badgeWidth == 0 && !selected) {
            String hint = fit(font, shortcut, Math.max(8, w / 3));
            int hx = x + w - 6 - font.width(hint);
            if (!hint.isEmpty() && hx - 3 >= x + left + font.width(text) + pressOffset + 3) {
                g.fill(hx - 3, y + 2, hx + font.width(hint) + 2, y + 3 + font.lineHeight, 0x8C0E0C0A);
                g.drawString(font, hint, hx, y + 3, hot ? SiegeTheme.FOCUS : 0xFFA89C88, false);
            }
        }
    }

    /** Copia en miniatura: region central cuadrada, sin deformar el original. */
    private void renderThumbnail(GuiGraphics g, int x, int y, int side) {
        if (thumbnail == null || side < 6) return;
        int crop = Math.min(thumbnailSourceW, thumbnailSourceH);
        float u = (thumbnailSourceW - crop) / 2.0F;
        float v = (thumbnailSourceH - crop) / 2.0F;
        g.fill(x, y, x + side, y + side, 0xFF0E0C0A);
        g.blit(thumbnail, x, y, side, side, u, v, crop, crop, thumbnailSourceW, thumbnailSourceH);
        SiegeTheme.frame(g, x, y, side, side, 0xFF6E624F);
    }

    /**
     * El mismo control sobre papel. Una preferencia es un renglon del impreso
     * con sus casillas; una accion es un recuadro sellado.
     */
    private void renderPaperWidget(GuiGraphics g, Font font, int x, int y, int w, int h, boolean hot, boolean focused) {
        int ink = active ? SiegePaper.ink() : SiegePaper.muted();
        int tone = active ? SiegePaper.tint(accent) : SiegePaper.rule();
        int wash = SiegePaper.dark() ? 0xFFF1E2CF : 0xFF5A4630;
        String name = faceLabel == null ? getMessage().getString() : faceLabel;
        int press = pressAmount >= 0.45F ? 1 : 0;
        int textY = y + Math.max(1, (h - 8) / 2) + press;
        int alpha = Math.round((form ? 0 : 12) + hoverAmount * 26);
        if (alpha > 0) g.fill(x, y, x + w, y + h, alpha << 24 | wash & 0xFFFFFF);

        if (form) {
            g.fill(x, y + h - 1, x + w, y + h, hot ? SiegePaper.muted() : SiegePaper.rule());
            if (focused) SiegeTheme.frame(g, x, y, w, h, SiegePaper.ink());
            String yes = SiegeUiText.of("SÍ", "YES"), no = "NO";
            int noBox = x + w - 15;
            int noText = noBox - 4 - font.width(no);
            int yesBox = noText - 20;
            int yesText = yesBox - 4 - font.width(yes);
            String label = fit(font, name, Math.max(1, yesText - x - 14));
            g.drawString(font, label, x + 6, textY, ink, false);
            int dots = x + 6 + font.width(label) + 6;
            for (int i = dots + (4 - dots % 4) % 4; i < yesText - 5; i += 4) g.fill(i, textY + 6, i + 1, textY + 7, SiegePaper.rule());
            formBox(g, yesBox, textY - 1, formValue, tone);
            formBox(g, noBox, textY - 1, !formValue, SiegePaper.muted());
            g.drawString(font, yes, yesText, textY, formValue ? ink : SiegePaper.muted(), false);
            g.drawString(font, no, noText, textY, formValue ? SiegePaper.muted() : ink, false);
            return;
        }

        SiegeTheme.frame(g, x, y, w, h, focused ? SiegePaper.ink() : hot || selected ? tone : SiegePaper.rule());
        if (selected) g.fill(x, y, x + Math.min(3, w), y + h, tone);
        int right = x + w - 6;
        if (!badge.isEmpty()) {
            String state = fit(font, badge, Math.max(1, w / 2));
            int width = font.width(state) + 8;
            right -= width;
            SiegeTheme.frame(g, right, y + 3, width, Math.max(2, h - 6), selected ? tone : SiegePaper.rule());
            g.drawString(font, state, right + 4, textY, selected ? tone : SiegePaper.muted(), false);
            right -= 5;
        }
        int left = x + 8;
        boolean symbol = !icon.isEmpty() && w >= 96 && font.width(name) <= right - left - 15;
        if (symbol) {
            SiegeTheme.icon(g, left, y + Math.max(0, (h - 9) / 2) + press, icon, tone);
            left += 15;
        }
        if (twoLine && h >= 19 && !symbol && faceLabel == null && font.width(name) > right - left) {
            int room = right - x - 4;
            String[] lines = SiegeTextFit.twoLines(font, name, room);
            int top = y + (h - lines.length * 9 + 1) / 2 + press;
            for (int i = 0; i < lines.length; i++)
                g.drawString(font, lines[i], x + 4 + (compactCenter ? Math.max(0, room - font.width(lines[i])) / 2 : 4),
                        top + i * 9, ink, false);
            return;
        }
        String text = fit(font, name, Math.max(1, right - left));
        if (compactCenter || w <= 40) left += Math.max(0, (right - left - font.width(text)) / 2);
        g.drawString(font, text, left, textY, ink, false);
    }

    /** Casilla de impreso con su aspa. */
    private static void formBox(GuiGraphics g, int x, int y, boolean marked, int tone) {
        SiegeTheme.frame(g, x, y, 9, 9, marked ? tone : SiegePaper.rule());
        if (!marked) return;
        for (int i = 2; i < 7; i++) {
            g.fill(x + i, y + i, x + i + 1, y + i + 1, tone);
            g.fill(x + 8 - i, y + i, x + 9 - i, y + i + 1, tone);
        }
    }

    private void renderMainMenuWidget(GuiGraphics g, Font font, int x, int y, int w, int h,
                                      boolean hot, boolean focused, boolean effects, long nowMs) {
        // Separador de carpeta: la portada es el indice del archivo.
        int idle = primary ? 0xF02A2219 : 0xE6211D17;
        int face = !active ? 0xD81A1714 : blend(selected ? 0xF0372D20 : idle, 0xF44A3B27, hoverAmount);
        g.fill(x, y, x + w, y + h, blend(face, 0xFF120F0C, pressAmount));
        SiegeTheme.frame(g, x, y, w, h, !active ? 0xFF38322A
                : blend(0xFF5A4F40, accent, Math.max(selected ? 0.5F : 0.0F, hoverAmount * 0.7F)));
        if (w > 4 && h > 4) {
            g.fill(x + 1, y + 1, x + w - 1, y + 2, blend(0x18FFF0D0, 0x30FFF0D0, hoverAmount));
            g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0x55000000);
        }
        int spine = Math.min(w, (primary ? 4 : 2) + Math.round(3 * hoverAmount));
        g.fill(x, y, x + spine, y + h, !active ? 0xFF4A4236 : hot || selected ? accent : 0xFF8C7D64);
        if (focused && active) SiegeTheme.focusCorners(g, x, y, w, h, SiegeTheme.FOCUS);
        if (effects && w > 12 && h > 6 && hoverAmount > 0.05F && nowMs - hoverStartedAt < 320L) {
            int reach = x + 4 + (int)((nowMs - hoverStartedAt) * (w - 6) / 320L);
            g.enableScissor(x + 3, y + 1, x + w - 1, y + h - 1);
            g.fill(Math.max(x + 3, reach - 24), y + 1, reach, y + h - 1, 0x12FFF0D0);
            g.disableScissor();
        }

        int pressOffset = pressAmount >= 0.45F ? 1 : 0;
        boolean showIcon = !icon.isEmpty() && w >= 60 && h >= 11;
        // Portada: el boton principal lleva su destino debajo del nombre. La
        // fila del indice conserva un solo renglon; solo la accion que abre el
        // servidor crece para decir a donde va y como esta ese destino.
        boolean caption = !subLabel.isEmpty() && h >= 22 && w >= 96;
        if (showIcon)
            SiegeTheme.icon(g, x + 10, y + Math.max(0, (h - 9) / 2) + pressOffset, icon,
                    !active ? 0xFF6E6557 : hot ? blend(accent, 0xFFFFFFFF, 0.18F) : 0xFFB9A684);

        // El numero de atajo ocupa siempre el mismo canto derecho, como el
        // numero de folio de un indice; el texto se ajusta a lo que queda.
        String hint = !shortcut.isEmpty() && h >= 13 && w >= 72 ? fit(font, shortcut, Math.max(8, w / 4)) : "";
        int hintRoom = hint.isEmpty() ? 6 : font.width(hint) + 14;
        int labelLeft = showIcon ? 25 : primary ? 15 : 11;
        String label = getMessage().getString();
        int labelWidth = Math.max(1, w - labelLeft - hintRoom);
        float labelScale = Math.max(0.8F, Math.min(1.0F, labelWidth / (float)Math.max(1, font.width(label))));
        String text = fit(font, label, (int)(labelWidth / labelScale));
        int textColor = !active ? 0xFF857B6C : hot || selected ? 0xFFFFF8E8 : 0xFFE9E0CE;

        int labelTop = caption ? y + Math.max(2, (h - 21) / 2) + pressOffset
                : y + Math.max(1, (h - Math.round((font.lineHeight - 1) * labelScale)) / 2) + pressOffset;
        g.pose().pushPose();
        g.pose().translate(x + labelLeft + pressOffset, labelTop, 0);
        g.pose().scale(labelScale, labelScale, 1);
        g.drawString(font, text, 0, 0, textColor, false);
        g.pose().popPose();
        if (caption) {
            String sub = fit(font, subLabel, Math.max(8, w - labelLeft - hintRoom - 2));
            g.drawString(font, sub, x + labelLeft + pressOffset,
                    labelTop + Math.max(font.lineHeight, 9) + 1,
                    !active ? 0xFF6E6557 : hot || selected ? SiegeTheme.FOCUS : 0xFFAC9F8B, false);
        }

        int labelRight = x + labelLeft + Math.round(font.width(text) * labelScale) + pressOffset;
        int hx = x + w - 6 - font.width(hint);
        if (!hint.isEmpty() && hx - 3 >= labelRight + 4) {
            g.fill(hx - 5, y + 4, hx - 4, y + h - 4, 0x60A08F70);
            g.drawString(font, hint, hx, y + Math.max(1, (h - font.lineHeight + 1) / 2) + pressOffset,
                    !active ? 0xFF6E6557 : hot ? SiegeTheme.FOCUS : 0xFFA89C88, false);
        }
    }

    @Override
    public void onPress() {
        if (!active || !visible) return;
        pressedUntil = System.nanoTime() / 1_000_000L + 145L;
        super.onPress();
    }

    private static float settle(float current, float target, float speed, float elapsed) {
        if (Math.abs(target - current) < 0.0015F) return target;
        return current + (target - current) * (1.0F - (float)Math.exp(-speed * elapsed));
    }

    private static int blend(int from, int to, float amount) {
        float t = Math.max(0, Math.min(1, amount));
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int start = (from >>> shift) & 255;
            int end = (to >>> shift) & 255;
            result |= Math.round(start + (end - start) * t) << shift;
        }
        return result;
    }

    private static String fit(Font font, String value, int width) {
        return SiegeTextFit.cut(font, value, width);
    }

    /** Vanilla's Button would add its own click sound; SIEGE callbacks own audio. */
    @Override
    public void playDownSound(SoundManager soundManager) { }
}
