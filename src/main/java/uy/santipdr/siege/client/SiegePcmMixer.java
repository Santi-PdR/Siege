package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;

/** Minecraft-free PCM helpers: conversion, resampling and clipping-safe mixing. */
public final class SiegePcmMixer {
    /** Single output rate shared with Minecraft's audio device. */
    public static final int SAMPLE_RATE = 44_100;
    public static final int CHANNELS = 2;
    private static final float[] SINE = buildSine();

    private SiegePcmMixer() { }

    /** Converts interleaved little-endian PCM at the given bit depth into floats in [-1, 1]. */
    public static float[] toFloat(byte[] bytes, int bitsPerSample) {
        if (bytes == null || bytes.length == 0) return new float[0];
        int bytesPerSample = Math.max(1, bitsPerSample / 8);
        if (bytesPerSample == 1) {
            float[] out = new float[bytes.length];
            for (int i = 0; i < bytes.length; i++) out[i] = ((bytes[i] & 0xFF) - 128) / 128.0F;
            return out;
        }
        int count = bytes.length / bytesPerSample;
        float[] out = new float[count];
        float scale = 1.0F / (float) (1L << (bitsPerSample - 1));
        for (int i = 0; i < count; i++) {
            int offset = i * bytesPerSample;
            int sample;
            switch (bytesPerSample) {
                case 2 -> sample = (short) ((bytes[offset] & 0xFF) | (bytes[offset + 1] << 8));
                case 3 -> sample = (bytes[offset] & 0xFF) | ((bytes[offset + 1] & 0xFF) << 8)
                        | (bytes[offset + 2] << 16);
                case 4 -> sample = (bytes[offset] & 0xFF) | ((bytes[offset + 1] & 0xFF) << 8)
                        | ((bytes[offset + 2] & 0xFF) << 16) | (bytes[offset + 3] << 24);
                default -> sample = 0;
            }
            out[i] = sample * scale;
        }
        return out;
    }

    /** Converts mono to dual-mono for Minecraft's fixed stereo OpenAL stream. */
    public static float[] toStereo(float[] input, int channels) {
        if (input == null || input.length == 0 || (channels != 1 && channels != 2)
                || input.length % channels != 0) return new float[0];
        if (channels == 2) return input;
        float[] stereo = new float[Math.multiplyExact(input.length, 2)];
        for (int frame = 0; frame < input.length; frame++) {
            stereo[frame * 2] = input[frame];
            stereo[frame * 2 + 1] = input[frame];
        }
        return stereo;
    }

    /**
     * Linear-interpolating resampler. Returns the input unchanged when no
     * conversion is needed, and never explodes on tiny/empty buffers.
     */
    public static float[] resample(float[] input, int channels, int fromRate, int toRate) {
        if (input == null || input.length == 0) return new float[0];
        if (fromRate == toRate || channels <= 0 || fromRate <= 0 || toRate <= 0) return input;
        int inFrames = input.length / channels;
        if (inFrames <= 1) return input;
        int outFrames = Math.max(1, (int) Math.round(inFrames * (double) toRate / fromRate));
        float[] out = new float[outFrames * channels];
        double step = (inFrames - 1) / (double) Math.max(1, outFrames - 1);
        for (int frame = 0; frame < outFrames; frame++) {
            double position = frame * step;
            int base = (int) Math.floor(position);
            int next = Math.min(inFrames - 1, base + 1);
            float fraction = (float) (position - base);
            for (int channel = 0; channel < channels; channel++) {
                float a = input[base * channels + channel];
                float b = input[next * channels + channel];
                out[frame * channels + channel] = a + (b - a) * fraction;
            }
        }
        return out;
    }

    /**
     * Remuestreo continuo para una pista que se lee por tramos.
     *
     * Convertir cada tramo por separado reinicia la posicion y repite el cuadro
     * del borde: con un WAV de 48 kHz eso deja una costura cada 50 ms. Aqui el
     * ultimo cuadro y la fraccion pendiente pasan al tramo siguiente.
     */
    public static final class Resampler {
        private final int channels;
        private final double step;
        private final boolean direct;
        private float[] tail;
        private double position;

        public Resampler(int channels, int fromRate, int toRate) {
            this.channels = Math.max(1, channels);
            this.direct = fromRate <= 0 || toRate <= 0 || fromRate == toRate;
            this.step = direct ? 1.0D : fromRate / (double) toRate;
        }

        public float[] process(float[] input) {
            if (input == null || input.length < channels) return new float[0];
            if (direct) return input;
            int fresh = input.length / channels;
            int held = tail == null ? 0 : 1;
            int last = fresh + held - 1;
            int count = position >= last ? 0 : (int) Math.ceil((last - position) / step);
            float[] out = new float[count * channels];
            int written = 0;
            while (written < count && position < last) {
                int base = (int) position;
                float fraction = (float) (position - base);
                for (int channel = 0; channel < channels; channel++) {
                    float a = sample(input, held, base, channel);
                    float b = sample(input, held, base + 1, channel);
                    out[written * channels + channel] = a + (b - a) * fraction;
                }
                written++;
                position += step;
            }
            position -= last;
            if (tail == null) tail = new float[channels];
            System.arraycopy(input, (fresh - 1) * channels, tail, 0, channels);
            return written == count ? out : java.util.Arrays.copyOf(out, written * channels);
        }

        private float sample(float[] input, int held, int frame, int channel) {
            return frame < held ? tail[channel] : input[(frame - held) * channels + channel];
        }
    }

    /**
     * Mixes a chunk into an accumulator. The accumulator keeps float precision
     * between ticks, so overlapping fades never clip mid-buffer.
     */
    public static void mixInto(float[] accumulator, int offset, float[] source, float gain) {
        if (accumulator == null || source == null || gain == 0.0F) return;
        int limit = Math.min(source.length, accumulator.length - offset);
        if (limit <= 0) return;
        for (int i = 0; i < limit; i++) accumulator[offset + i] += source[i] * gain;
    }

    /** Interleaved float buffer to signed 16-bit little-endian, softly clipped. */
    public static byte[] toPcm16(float[] input) {
        if (input == null || input.length == 0) return new byte[0];
        byte[] out = new byte[input.length * 2];
        for (int i = 0; i < input.length; i++) {
            float value = input[i];
            if (!Float.isFinite(value)) value = 0.0F;
            value = Math.max(-1.0F, Math.min(1.0F, value));
            int sample = Math.round(value * 32767.0F);
            out[i * 2] = (byte) (sample & 0xFF);
            out[i * 2 + 1] = (byte) ((sample >> 8) & 0xFF);
        }
        return out;
    }

    /** Picks a representative peak (0..1) for meters; ignores lone spikes above 1. */
    public static float peak(float[] input) {
        if (input == null || input.length == 0) return 0.0F;
        float peak = 0.0F;
        for (float value : input) if (Float.isFinite(value)) peak = Math.max(peak, Math.abs(value));
        return Math.min(1.0F, peak);
    }

    /** Splits interleaved stereo into per-channel buffers (used by the meter). */
    public static float[][] split(float[] input, int channels) {
        if (input == null || channels <= 0) return new float[0][];
        int frames = input.length / channels;
        float[][] out = new float[channels][frames];
        for (int frame = 0; frame < frames; frame++) {
            for (int channel = 0; channel < channels; channel++) {
                out[channel][frame] = input[frame * channels + channel];
            }
        }
        return out;
    }

    public static List<String> describe(float[] input, int channels, int rate) {
        List<String> out = new ArrayList<>();
        out.add("channels=" + channels);
        out.add("rate=" + rate);
        out.add("samples=" + (input == null ? 0 : input.length));
        return out;
    }

    static float toneSample(int index, int period) {
        return SINE[Math.floorMod(index, period) * SINE.length / period];
    }

    private static float[] buildSine() {
        float[] values = new float[4096];
        for (int i = 0; i < values.length; i++) {
            values[i] = (float) Math.sin(2.0D * Math.PI * i / values.length);
        }
        return values;
    }
}
