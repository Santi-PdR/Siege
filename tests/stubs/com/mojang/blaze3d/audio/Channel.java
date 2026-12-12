package com.mojang.blaze3d.audio;

/** Doble de compilación de una fuente OpenAL del juego. */
public class Channel {
    public void play() { }
    public void stop() { }
    public void destroy() { }
    public boolean stopped() { return true; }
    public void setLooping(boolean looping) { }
    public void setRelative(boolean relative) { }
    public void disableAttenuation() { }
    public void attachBufferStream(net.minecraft.client.sounds.AudioStream stream) { }
    public void updateStream() { }
}
