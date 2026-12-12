package com.mojang.blaze3d.platform;
import net.minecraft.network.chat.Component;
/** Deterministic key/mouse code double: nothing is physically pressed in tests. */
public final class InputConstants {
    public enum Type {
        KEYSYM("keyboard"), SCANCODE("scancode"), MOUSE("mouse");
        private final String name;
        Type(String name) { this.name = name; }
        public Key getOrCreate(int code) { return new Key(this, code); }
        public String getSerializedName() { return name; }
    }
    public static final class Key {
        private final Type type;
        private final int value;
        Key(Type type, int value) { this.type = type; this.value = value; }
        public Type getType() { return type; }
        public int getValue() { return value; }
        public boolean isDown() { return false; }
        public Component getDisplayName() { return Component.literal(type.getSerializedName() + "." + value); }
        @Override public boolean equals(Object other) {
            return other instanceof Key key && key.type == type && key.value == value;
        }
        @Override public int hashCode() { return type.ordinal() * 1000 + value; }
    }
    public static Key getKey(int keyCode) { return Type.KEYSYM.getOrCreate(keyCode); }
    public static boolean isKeyDown(long window, int key) { return false; }
    public static final int MOUSE_BUTTON_LEFT = 0;
    public static final int MOUSE_BUTTON_RIGHT = 1;
    public static final int MOUSE_BUTTON_MIDDLE = 2;
    public static final int MOUSE_BUTTON_4 = 3;
    public static final int MOUSE_BUTTON_5 = 4;
    public static final int PRESS = 1;
    public static final int RELEASE = 0;
}
