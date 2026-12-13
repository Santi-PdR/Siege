package net.minecraft.client.multiplayer;
import java.util.ArrayList;
import java.util.List;
/** Records what would have reached the server, so sending is testable. */
public class ClientPacketListener {
    private final List<String> chats = new ArrayList<>();
    private final List<String> commands = new ArrayList<>();
    public void sendChat(String message) { chats.add(message); }
    public void sendCommand(String command) { commands.add(command); }
    public List<String> sentChats() { return List.copyOf(chats); }
    public List<String> sentCommands() { return List.copyOf(commands); }
    public void clear() { chats.clear(); commands.clear(); }
}
