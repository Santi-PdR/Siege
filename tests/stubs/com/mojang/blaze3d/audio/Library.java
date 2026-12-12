package com.mojang.blaze3d.audio;

/** Doble de compilación del dispositivo OpenAL del juego. */
public class Library {
    public enum Pool { STATIC, STREAMING }

    public Channel acquireChannel(Pool pool) { return null; }

    public void releaseChannel(Channel channel) { }
}
