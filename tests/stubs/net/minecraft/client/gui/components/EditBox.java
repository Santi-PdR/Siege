package net.minecraft.client.gui.components;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;
public class EditBox extends AbstractWidget {
    private String value = "";
    private Consumer<String> responder;
    private int maxLength = 32;
    public EditBox(Font font, int x, int y, int width, int height, Component message) {
        super(x, y, width, height, message);
    }
    public void setValue(String next) { value = next == null ? "" : next; if (responder != null) responder.accept(value); }
    public String getValue() { return value; }
    public void setResponder(Consumer<String> next) { responder = next; }
    public void setMaxLength(int length) { maxLength = length; }
    public int getMaxLength() { return maxLength; }
    public void setHint(Component hint) { }
    public void setTextColor(int color) { }
    public void setTextColorUneditable(int color) { }
}
