package net.minecraft.client.gui.screens;
import net.minecraft.network.chat.Component;
public class ChatScreen extends Screen {
    private static String lastText = "";
    public ChatScreen(String text) { super(Component.literal("Chat")); lastText = text; }
    public static String lastText() { return lastText; }
    public static void reset() { lastText = ""; }
}
