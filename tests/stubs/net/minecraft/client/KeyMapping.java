package net.minecraft.client;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.network.chat.Component;
/** Minimal KeyMapping double: registration, rebinding and click consumption. */
public class KeyMapping implements Comparable<KeyMapping> {
    private final String name;
    private final net.minecraftforge.client.settings.KeyConflictContext context;
    private final String category;
    private final InputConstants.Key defaultKey;
    private InputConstants.Key key;
    private boolean down;
    private int clickCount;
    private static final java.util.List<KeyMapping> ALL = new java.util.ArrayList<>();
    public KeyMapping(String name, net.minecraftforge.client.settings.KeyConflictContext context,
                      InputConstants.Type type, int code, String category) {
        this.name = name; this.context = context; this.category = category;
        this.defaultKey = type.getOrCreate(code);
        this.key = defaultKey;
        ALL.add(this);
    }
    public KeyMapping(String name, InputConstants.Type type, int code, String category) {
        this(name, net.minecraftforge.client.settings.KeyConflictContext.UNIVERSAL, type, code, category);
    }
    public static void releaseAll() { ALL.clear(); }
    public static java.util.List<KeyMapping> all() { return java.util.List.copyOf(ALL); }
    public static void resetMapping() { /* vanilla rebuilds its key index; nothing to do here */ }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public net.minecraftforge.client.settings.KeyConflictContext getKeyConflictContext() { return context; }
    public InputConstants.Key getKey() { return key; }
    public void setKey(InputConstants.Key key) { this.key = key; }
    public InputConstants.Key getDefaultKey() { return defaultKey; }
    public boolean isDown() { return down; }
    public void setDown(boolean down) { this.down = down; }
    public int getClickCount() { return clickCount; }
    public void click(InputConstants.Key key) { if (key.equals(this.key)) clickCount++; }
    public boolean consumeClick() {
        if (clickCount == 0) return false;
        clickCount--;
        return true;
    }
    public boolean matches(int keyCode, int scanCode) { return key.getValue() == keyCode; }
    public boolean same(KeyMapping other) { return other != null && other.key.equals(key); }
    public Component getTranslatedKeyMessage() { return key.getDisplayName(); }
    public boolean isUnbound() { return key.getValue() == -1; }
    public void setKeyConflictContext(net.minecraftforge.client.settings.KeyConflictContext context) { }
    @Override public int compareTo(KeyMapping other) { return name.compareTo(other.name); }
}
