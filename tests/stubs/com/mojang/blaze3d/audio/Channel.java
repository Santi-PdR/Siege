package com.mojang.blaze3d.audio;

/** Doble de compilación de una fuente OpenAL del juego. */
public class Channel {
    private boolean playing;
    private boolean stopped;
    public void play() { playing = true; stopped = false; }
    public void stop() { playing = false; stopped = true; }
    public void destroy() { stop(); }
    public boolean playing() { return playing; }
    public boolean stopped() { return stopped; }
    public void setLooping(boolean looping) { }
    public void setRelative(boolean relative) { }
    public void disableAttenuation() { }
    public void attachBufferStream(net.minecraft.client.sounds.AudioStream stream) { }
    public void updateStream() { }
}
