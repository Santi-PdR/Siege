package uy.santipdr.siege.client;

import java.io.Closeable;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Path;

/**
 * Random-access PCM reader for player WAV files.
 *
 * Seeking is exact and constant-time (RIFF offsets are known up front), which
 * lets the menu mixer start playback at any position without decoding the
 * whole file.
 */
public final class SiegePcmStream implements Closeable {
    private final RandomAccessFile file;
    private final SiegeWavDecoder.Info info;

    private SiegePcmStream(RandomAccessFile file, SiegeWavDecoder.Info info) {
        this.file = file;
        this.info = info;
    }

    public static SiegePcmStream open(Path path, long frameOffset) throws IOException {
        SiegeWavDecoder.Info info = SiegeWavDecoder.probe(path);
        if (!info.playable()) throw new IOException("Unsupported WAV: " + info.reason());
        RandomAccessFile raf = new RandomAccessFile(path.toFile(), "r");
        try {
            long frameBytes = (long) info.channels() * Math.max(1, info.bitsPerSample() / 8);
            long startFrame = Math.max(0L, Math.min(info.frames(), frameOffset));
            // Seeking exactly to EOF must not silently restart the track.
            raf.seek(info.dataOffset() + startFrame * frameBytes);
            return new SiegePcmStream(raf, info);
        } catch (IOException | RuntimeException failure) {
            try { raf.close(); } catch (IOException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    public SiegeWavDecoder.Info info() { return info; }

    public int channels() { return info.channels(); }

    public int rate() { return info.sampleRate(); }

    public long durationMs() { return info.durationMs(); }

    /** Reads up to {@code frames} frames and converts them to interleaved floats. */
    public float[] readFrames(int frames) throws IOException {
        if (frames <= 0) return new float[0];
        int bytesPerFrame = info.channels() * Math.max(1, info.bitsPerSample() / 8);
        long maxBytes = (long)frames * bytesPerFrame;
        long remaining = (info.dataOffset() + info.dataBytes()) - file.getFilePointer();
        if (remaining <= 0L) return new float[0];
        int toRead = (int) Math.min(Integer.MAX_VALUE, Math.min(maxBytes, remaining));
        toRead -= toRead % bytesPerFrame;
        if (toRead <= 0) return new float[0];
        byte[] buffer = new byte[toRead];
        file.readFully(buffer);
        return SiegePcmMixer.toFloat(buffer, info.bitsPerSample());
    }

    @Override
    public void close() {
        try { file.close(); } catch (IOException ignored) { SiegeFaults.record("PCM", ignored); }
    }
}
