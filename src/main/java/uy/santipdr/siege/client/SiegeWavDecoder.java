package uy.santipdr.siege.client;

import java.io.RandomAccessFile;
import java.nio.file.Path;

/**
 * Minimal RIFF/WAVE reader for the player's own music.
 *
 * Only uncompressed PCM (8/16/24/32-bit) is accepted. Anything else is
 * reported instead of being decoded into noise, and the caller can then hand
 * the file to ffmpeg. Seeking is index-free: chunk offsets are computed once.
 */
public final class SiegeWavDecoder {
    public enum Encoding { PCM, FLOAT, OTHER }

    public record Info(boolean valid, Encoding encoding, int channels, int sampleRate,
                       int bitsPerSample, long dataOffset, long dataBytes, long frames,
                       long durationMs, String reason) {
        public static Info invalid(String reason) {
            return new Info(false, Encoding.OTHER, 0, 0, 0, 0L, 0L, 0L, 0L, reason);
        }
        public boolean playable() {
            return valid && encoding == Encoding.PCM && channels > 0 && sampleRate > 0
                    && bitsPerSample >= 8 && bitsPerSample <= 32 && dataBytes > 0L;
        }
    }

    private SiegeWavDecoder() { }

    public static Info probe(Path file) {
        if (file == null) return Info.invalid("no file");
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r")) {
            long length = raf.length();
            if (length < 44L) return Info.invalid("too short");
            byte[] head = new byte[12];
            raf.readFully(head);
            if (!ascii(head, 0, 4).equals("RIFF") || !ascii(head, 8, 4).equals("WAVE"))
                return Info.invalid("not a RIFF/WAVE file");

            int channels = 0, rate = 0, bits = 0, format = 0;
            long dataOffset = -1L, dataBytes = 0L;
            long cursor = 12L;
            while (cursor + 8L <= length) {
                raf.seek(cursor);
                byte[] chunk = new byte[8];
                raf.readFully(chunk);
                String id = ascii(chunk, 0, 4);
                long size = uint32(chunk, 4);
                long body = cursor + 8L;
                if (size < 0L || body + size > length) {
                    // Some encoders write inaccurate chunk sizes; clamp instead of failing.
                    size = Math.max(0L, length - body);
                }
                if (id.equals("fmt ") && size >= 16L) {
                    byte[] fmt = new byte[(int) Math.min(size, 40L)];
                    raf.readFully(fmt, 0, fmt.length);
                    format = uint16(fmt, 0);
                    channels = uint16(fmt, 2);
                    rate = (int) uint32(fmt, 4);
                    bits = uint16(fmt, 14);
                    if (format == 0xFFFE && fmt.length >= 26) format = uint16(fmt, 24);
                } else if (id.equals("data")) {
                    dataOffset = body;
                    dataBytes = size;
                    break;
                }
                cursor = body + size + (size % 2);
            }

            if (dataOffset < 0L) return Info.invalid("no data chunk");
            if (channels <= 0 || rate <= 0 || bits <= 0) return Info.invalid("bad fmt chunk");
            Encoding encoding = format == 1 ? Encoding.PCM : format == 3 ? Encoding.FLOAT : Encoding.OTHER;
            long frameBytes = (long) channels * Math.max(1, bits / 8);
            long frames = frameBytes > 0L ? dataBytes / frameBytes : 0L;
            long durationMs = rate > 0 ? Math.round(frames * 1000.0D / rate) : 0L;
            String reason = switch (encoding) {
                case PCM -> "";
                case FLOAT -> "float PCM";
                case OTHER -> "unsupported encoding " + format;
            };
            return new Info(true, encoding, channels, rate, bits, dataOffset, dataBytes,
                    frames, Math.max(0L, durationMs), reason);
        } catch (Exception invalid) {
            return Info.invalid(invalid.getClass().getSimpleName());
        }
    }

    private static String ascii(byte[] bytes, int offset, int count) {
        StringBuilder out = new StringBuilder(count);
        for (int i = 0; i < count; i++) out.append((char) (bytes[offset + i] & 0xFF));
        return out.toString();
    }

    private static int uint16(byte[] bytes, int offset) {
        return (bytes[offset] & 0xFF) | ((bytes[offset + 1] & 0xFF) << 8);
    }

    private static long uint32(byte[] bytes, int offset) {
        return (bytes[offset] & 0xFFL)
                | ((bytes[offset + 1] & 0xFFL) << 8)
                | ((bytes[offset + 2] & 0xFFL) << 16)
                | ((bytes[offset + 3] & 0xFFL) << 24);
    }
}
