package net.minecraft.client.player;
import net.minecraft.client.multiplayer.ClientPacketListener;
public class LocalPlayer {
    public ClientPacketListener connection;
    private final java.util.List<String> actionBar = new java.util.ArrayList<>();
    public LocalPlayer(ClientPacketListener connection) { this.connection = connection; }
    public void displayClientMessage(net.minecraft.network.chat.Component message, boolean actionBar) {
        if (actionBar) this.actionBar.add(message.getString());
    }
    public java.util.List<String> actionBarMessages() { return java.util.List.copyOf(actionBar); }
}
