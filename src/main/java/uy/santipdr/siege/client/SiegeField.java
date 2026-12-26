package uy.santipdr.siege.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/**
 * Renglon de escritura del archivo.
 *
 * El cuadro nativo es negro con marco blanco y no admite otro color. Aqui solo
 * cambia el papel: cursor, seleccion, portapapeles, limites y narracion siguen
 * siendo los de {@link EditBox}. Durante el dibujo se retira el borde y se
 * aplica el mismo margen interior que usa el juego, de modo que el texto queda
 * en el sitio exacto donde responde el clic.
 */
public final class SiegeField extends EditBox {
    private static final int GUIDE_INK = 0xFF8A7F70;
    private Component guide;
    private boolean onPaper;

    public SiegeField(Font font, int x, int y, int width, int height, Component message) {
        super(font, x, y, width, height, message);
        setTextColor(SiegeConfig.highContrast ? 0xFFFFFFFF : SiegeTheme.INK);
        setTextColorUneditable(SiegeConfig.highContrast ? 0xFFD5D7D8 : SiegeTheme.MUTED);
    }

    /**
     * Renglon escrito directamente sobre una hoja. En reposo se lee como tinta
     * sobre papel; al escribir en el pasa a la tira oscura de los demas campos,
     * donde el cursor y la seleccion del juego se distinguen.
     */
    public SiegeField onPaper() {
        onPaper = true;
        return this;
    }

    /** En reposo se ve el principio del texto: el clic tiene que medir desde ahi. */
    @Override
    public void onClick(double mouseX, double mouseY) {
        if (onPaper && !isFocused()) {
            setCursorPosition(0);
            setHighlightPos(0);
        }
        super.onClick(mouseX, mouseY);
    }

    private void renderWritten(GuiGraphics g, int x, int y, int width, int height) {
        Font font = Minecraft.getInstance().font;
        if (isHovered()) g.fill(x, y, x + width, y + height, SiegePaper.dark() ? 0x18FFFFFF : 0x14000000);
        g.fill(x, y + height - 1, x + width, y + height, isHovered() ? SiegePaper.muted() : SiegePaper.rule());
        boolean empty = getValue().isEmpty();
        String text = !empty ? getValue() : guide == null ? "" : guide.getString();
        g.drawString(font, SiegeTextFit.cut(font, text, Math.max(1, width - 8)), x + 4, y + (height - 8) / 2,
                empty ? SiegePaper.muted() : SiegePaper.ink(), false);
    }

    /**
     * El juego dibuja la indicacion sin recortarla y la esconde al enfocar el
     * campo. Aqui cabe siempre en el renglon y se mantiene hasta que se escribe.
     */
    @Override
    public void setHint(Component hint) { guide = hint; }

    @Override
    public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        int width = getWidth();
        int height = getHeight();
        if (onPaper && !isFocused()) {
            renderWritten(g, x, y, width, height);
            return;
        }
        SiegeScreenChrome.renderField(g, x, y, width, height, isFocused(), isHovered());
        setBordered(false);
        setX(x + 4);
        setY(y + (height - 8) / 2);
        setWidth(Math.max(1, width - 8));
        try {
            super.renderWidget(g, mouseX, mouseY, partialTick);
            if (guide != null && getValue().isEmpty()) {
                // Con el foco puesto se deja sitio al cursor del juego.
                int inset = isFocused() ? 9 : 0;
                Font font = Minecraft.getInstance().font;
                g.drawString(font, SiegeTextFit.examples(font, guide.getString(), Math.max(1, width - 8 - inset)),
                        x + 4 + inset, y + (height - 8) / 2,
                        SiegeConfig.highContrast ? 0xFFD5D7D8 : GUIDE_INK, false);
            }
        } finally {
            setX(x);
            setY(y);
            setWidth(width);
            setBordered(true);
        }
    }
}
