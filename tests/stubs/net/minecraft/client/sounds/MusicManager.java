package net.minecraft.client.sounds;
public class MusicManager {
    private int stops;
    public void stopPlaying() { stops++; }
    public int stopCount() { return stops; }
}
