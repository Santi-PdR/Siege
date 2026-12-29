package uy.santipdr.siege.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.function.IntConsumer;

/** SIEGE-styled slider with integer 0-100 output and no vanilla widget texture/sound. */
public final class SiegeSlider extends AbstractSliderButton {
    private final Component label;
    private final IntConsumer consumer;
    private int lastPercent;
    private boolean dragging;
    private double dragOffsetX;
    private int themeAccent = SiegeTheme.RED;
    private java.util.function.IntFunction<String> valueText;
    private Runnable releasePreview;
    private float hoverAmount;
    private long lastRenderNanos;
    private boolean onPaper;

    public SiegeSlider(int x, int y, int width, int height, Component label, int initialPercent, IntConsumer consumer) {
        super(x, y, width, height, Component.empty(), clamp(initialPercent) / 100.0D);
        this.label = label;
        this.consumer = consumer;
        this.lastPercent = clamp(initialPercent);
        updateMessage();
    }

    @Override
    protected void updateMessage() {
        int percent = (int)Math.round(value * 100.0D);
        if (label == null) {
            setMessage(Component.literal(percent + "%"));
            return;
        }
        setMessage(label.copy().append(": " + (valueText == null ? percent + "%" : valueText.apply(percent))));
    }

    public SiegeSlider withAccent(int accent) { themeAccent = accent; return this; }

    /**
     * Qué suena al soltar el control.
     *
     * Sirve para oír el volumen recién elegido sin salir del menú: el sonido de
     * interfaz se reproduce con el valor nuevo, así que es la comprobación real.
     */
    public SiegeSlider withReleasePreview(Runnable action) { releasePreview = action; return this; }

    @Override
    public void onRelease(double mouseX, double mouseY) {
        super.onRelease(mouseX, mouseY);
        if (releasePreview != null) releasePreview.run();
    }

    /** Regla graduada impresa en la hoja en vez de una placa oscura. */
    public SiegeSlider onPaper() { onPaper = true; return this; }

    public SiegeSlider withValueText(java.util.function.IntFunction<String> formatter) {
        valueText = formatter;
        updateMessage();
        return this;
    }

    @Override
    protected void applyValue() {
        int percent = clamp((int)Math.round(value * 100.0D));
        if (percent == lastPercent) return;
        lastPercent = percent;
        if (consumer != null) consumer.accept(percent);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean handled = active && visible && button == 0 && isMouseOver(mouseX, mouseY);
        if (handled) {
            dragging = true;
            dragOffsetX = SiegeSliderGeometry.grabOffset(mouseX, getX(), getWidth(), lastPercent, 6.0D);
            // Clicking the rail still seeks immediately; grabbing the knob preserves its exact position.
            if (dragOffsetX == 0.0D) updateFromPointer(mouseX);
            SiegeUiSounds.click();
        }
        return handled;
    }

    private void updateFromPointer(double mouseX) {
        if (!Double.isFinite(mouseX)) return;
        value = SiegeSliderGeometry.percent(mouseX, getX(), getWidth(), dragOffsetX) / 100.0;
        applyValue();
        updateMessage();
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button == 0 && dragging && active && visible) {
            updateFromPointer(x);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        boolean handled = button == 0 && dragging;
        if (button == 0) {
            dragging = false;
            dragOffsetX = 0.0D;
            if (handled) SiegeConfig.save();
        }
        return super.mouseReleased(x, y, button) || handled;
    }

    @Override
    public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int left = getX();
        int top = getY();
        int right = left + getWidth();
        int bottom = top + getHeight();
        boolean hot = active && (dragging || isHovered() || isFocused());
        boolean effects = SiegeConfig.menuEffects && !SiegeConfig.reducedMotion;

        long now = System.nanoTime();
        float elapsed = lastRenderNanos == 0 ? 1.0F / 60.0F
                : Math.min(0.1F, (now - lastRenderNanos) / 1_000_000_000.0F);
        lastRenderNanos = now;
        float target = hot ? 1.0F : 0.0F;
        if (!active) hoverAmount = 0.0F;
        else if (effects) hoverAmount = settle(hoverAmount, target, 18.0F, elapsed);
        else hoverAmount = target;

        int accent = !active ? 0xFF686259 : onPaper ? SiegePaper.tint(themeAccent) : themeAccent;
        int rail = onPaper ? SiegePaper.rule() : 0xFF6E624F;
        if (onPaper) {
            int wash = Math.round(hoverAmount * 26) << 24 | (SiegePaper.dark() ? 0xF1E2CF : 0x5A4630);
            g.fill(left, top, right, bottom, wash);
            if (isFocused() && active) SiegeTheme.frame(g, left, top, getWidth(), getHeight(), SiegePaper.ink());
        } else {
            // Misma ficha que los botones: cuerpo, filete y canto de color.
            g.fill(left, top, right, bottom, active && hoverAmount > 0.5F ? 0xFA2E261C : 0xF0231F19);
            SiegeTheme.frame(g, left, top, getWidth(), getHeight(), hot ? 0xFF7A6C56 : 0xFF443C31);
            g.fill(left, top, Math.min(right, left + 2), bottom, hot ? accent : 0xFF6E624F);
            if (isFocused() && active) SiegeTheme.focusCorners(g, left, top, getWidth(), getHeight(), SiegeTheme.FOCUS);
        }

        // Regla graduada: marcas cada cuarto y un cursor recto sobre el valor.
        int trackLeft = Math.min(right, left + 9);
        int trackRight = Math.max(trackLeft, right - 9);
        int trackY = Math.max(top, bottom - 5);
        int fillRight = trackLeft + (int)Math.round((trackRight - trackLeft) * value);
        if (trackY + 1 <= bottom) {
            g.fill(trackLeft, trackY, trackRight, trackY + 1, rail);
            g.fill(trackLeft, trackY, fillRight, trackY + 1, accent);
        }
        if (getHeight() >= 10) for (int i = 0; i <= 4; i++) {
            int tick = Math.min(trackRight - 1, trackLeft + (trackRight - trackLeft) * i / 4);
            g.fill(tick, trackY - (i % 2 == 0 ? 2 : 1), tick + 1, trackY, tick < fillRight ? accent : rail);
        }
        if (getHeight() >= 8) {
            int knobX = Math.max(left, Math.min(right - 3, fillRight - 1));
            if (!onPaper) g.fill(knobX - 1, Math.max(top, trackY - 4), knobX + 4, Math.min(bottom, trackY + 4), 0xFF15120F);
            g.fill(knobX, Math.max(top, trackY - 3), knobX + 3, Math.min(bottom, trackY + 3),
                    onPaper ? hot ? accent : SiegePaper.ink()
                            : !active ? SiegeTheme.MUTED : hot ? SiegeTheme.FOCUS : SiegeTheme.INK);
        }

        var font = Minecraft.getInstance().font;
        String amount = valueText == null ? lastPercent + "%" : valueText.apply(lastPercent);
        int amountWidth = font.width(amount);
        if (amountWidth > Math.max(1, getWidth() - 18)) {
            amount = SiegeTextFit.cutPlain(amount, Math.max(1, getWidth() - 18));
            amountWidth = font.width(amount);
        }

        String labelText = label == null ? "" : label.getString();
        int textWidth = Math.max(0, getWidth() - amountWidth - 26);
        String clipped = SiegeTextFit.cutPlain(labelText, textWidth);
        if (!clipped.equals(labelText) && textWidth >= font.width("…"))
            clipped = SiegeTextFit.cutPlain(labelText, textWidth - font.width("…")) + "…";

        int textColor = onPaper ? active ? SiegePaper.ink() : SiegePaper.muted() : !active ? SiegeTheme.MUTED : hot ? SiegeTheme.INK : 0xFFE7D9C6;
        int textY = Math.min(Math.max(top, bottom - font.lineHeight), top + 4);
        g.drawString(font, clipped, Math.min(right, left + (onPaper ? 6 : 9)), textY, textColor, false);
        g.drawString(font, amount, Math.max(left, right - amountWidth - (onPaper ? 6 : 9)), textY, accent, false);
    }

    @Override
    public void playDownSound(SoundManager soundManager) {
        // Custom UI audio is handled by SiegeUiSounds; never play the vanilla slider/button click.
    }

    public int percent() {
        return lastPercent;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!active || !visible || !isFocused()) return false;
        int before = lastPercent;
        if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_RIGHT) {
            // Un ajuste de 0 a 100 a un punto por pulsación obligaba a cien teclas
            // para cruzar la escala; con Mayús se avanza de diez en diez.
            int step = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? 10 : 1;
            value = clamp(lastPercent + (keyCode == GLFW.GLFW_KEY_LEFT ? -step : step)) / 100.0;
            applyValue();
            updateMessage();
            if (before != lastPercent) {
                SiegeUiSounds.click();
                SiegeConfig.save();
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private static float settle(float current, float target, float speed, float elapsed) {
        if (Math.abs(target - current) < 0.0015F) return target;
        return current + (target - current) * (1.0F - (float)Math.exp(-speed * elapsed));
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(100, value));
    }
}
