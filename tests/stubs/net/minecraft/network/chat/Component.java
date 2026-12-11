package net.minecraft.network.chat;
import net.minecraft.network.chat.contents.TranslatableContents;
import java.util.Objects;
/** Minimal text component used by the navigation tests. */
public class Component {
    private final Object contents;
    private final String text;
    private Component(Object contents, String text) { this.contents = contents; this.text = text; }
    public static Component literal(String value) { return new Component(value, value); }
    public static Component translatable(String key) { return new Component(new TranslatableContents(key), key); }
    public static Component empty() { return new Component("", ""); }
    public String getString() { return text; }
    public Object getContents() { return contents; }
    @Override public String toString() { return "Component[" + text + "]"; }
    @Override public boolean equals(Object other) { return other instanceof Component c && Objects.equals(c.text, text); }
    @Override public int hashCode() { return Objects.hashCode(text); }
}
