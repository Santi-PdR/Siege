package net.minecraftforge.event;
public class TickEvent {
    public enum Phase { START, END }
    public enum Type { CLIENT, SERVER }
    public final Type type;
    public final Phase phase;
    public TickEvent(Type type, Phase phase) { this.type = type; this.phase = phase; }
    public static class ClientTickEvent extends TickEvent {
        public ClientTickEvent(Phase phase) { super(Type.CLIENT, phase); }
    }
}
