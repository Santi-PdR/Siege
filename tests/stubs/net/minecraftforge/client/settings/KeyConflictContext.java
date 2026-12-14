package net.minecraftforge.client.settings;
public enum KeyConflictContext {
    UNIVERSAL, GUI, IN_GAME, GUILESS;
    public boolean isActive() { return this != GUI; }
}
