package net.minecraft.client;
import com.mojang.blaze3d.audio.Library;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.LanguageManager;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.client.sounds.SoundManager;
import java.util.Locale;
/** Deterministic client double: no window, no GL, fixed 44.1 kHz audio device. */
public class Minecraft {
    public static final int DEVICE_RATE = 44_100;
    public static final int DEVICE_CHANNELS = 2;
    private boolean paused;
    private static Minecraft instance;
    public Font font = new Font();
    public Screen screen;
    public ClientLevel level;
    public net.minecraft.client.player.LocalPlayer player;
    public Options options = new Options();
    private final SoundManager soundManager = new SoundManager();
    private final MusicManager musicManager = new MusicManager();
    private final LanguageManager languageManager = new LanguageManager();

    public static Minecraft getInstance() {
        if (instance == null) instance = new Minecraft();
        return instance;
    }
    public SoundManager getSoundManager() { return soundManager; }
    public MusicManager getMusicManager() { return musicManager; }
    public LanguageManager getLanguageManager() { return languageManager; }
    public Window getWindow() { return new Window(); }
    public void setScreen(Screen screen) { this.screen = screen; }
    public Screen getScreen() { return screen; }
    public boolean isSameThread() { return true; }
    public void execute(Runnable task) { task.run(); }
    public void stop() { }
    public boolean isPaused() { return paused; }
    public void setPaused(boolean value) { paused = value; }
    public static final class Window {
        public double getGuiScale() { return 2.0D; }
        public long getWindow() { return 1L; }
    }
    public static final class Options {
        /** Volumen general, como en el juego real. Los tests lo bajan a 0. */
        public float masterVolume = 1.0F;
        public float getSoundSourceVolume(net.minecraft.sounds.SoundSource source) { return masterVolume; }
    }
    public static String defaultLanguage() { return "es_uy"; }
    public static String languageOverride() { return System.getProperty("siege.test.language", defaultLanguage()); }
    public static String normalizedLanguage() { return languageOverride().toLowerCase(Locale.ROOT); }
}
