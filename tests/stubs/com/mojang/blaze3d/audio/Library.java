package com.mojang.blaze3d.audio;
/** Audio device description shared by the client double. */
public final class Library {
    public static final int RATE = 44_100;
    public static final int CHANNELS = 2;
    public int sampleRate() { return RATE; }
    public int channels() { return CHANNELS; }
}
