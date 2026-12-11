package net.minecraft.client.player;
import net.minecraft.client.multiplayer.ClientPacketListener;
public class LocalPlayer {
    public ClientPacketListener connection;
    public LocalPlayer(ClientPacketListener connection) { this.connection = connection; }
}
