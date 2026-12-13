package net.minecraft.client.gui.screens;
import net.minecraft.network.chat.Component;
public class ConfirmScreen extends Screen {
    public interface Listener { void accept(boolean accepted); }
    public ConfirmScreen(Listener listener, Component title, Component message) { super(title); }
}
