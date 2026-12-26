package uy.santipdr.siege.client;

import java.io.RandomAccessFile;
import java.nio.file.Path;

/**
 * Minimal RIFF/WAVE reader for the player's own music.
 *
 * Only uncompressed PCM (8/16/24/32-bit) is accepted. Container bounds,
 * frame alignment and PCM format metadata are checked before a file is offered
 * as playable. Unsupported but well-formed audio can be sent through ffmpeg.
 */
public final class SiegeWavDecoder {
    public enum Encoding { PCM, FLOAT, OTHER }

    public record Info(boolean valid, Encoding encoding, int channels, int sampleRate,
                       int bitsPerSample, long dataOffset, long dataBytes, long frames,
                       long durationMs, String reason) {
        public static Info invalid(String reason) {
            return new Info(false, Encoding.OTHER, 0, 0, 0, 0L, 0L, 0L, 0L, reason);
        }

        /** Formats handled by the real-time mixer without silently changing pitch/layout. */
        public boolean playable() {
            boolean supportedDepth = bitsPerSample == 8 || bitsPerSample == 16
                    || bitsPerSample == 24 || bitsPerSample == 32;
            int bytesPerSample = bitsPerSample / 8;
            long bytesPerFrame = (long) channels * bytesPerSample;
            return valid && encoding == Encoding.PCM && reason.isEmpty()
                    && (channels == 1 || channels == 2)
                    && sampleRate >= 8_000 && sampleRate <= 192_000 && supportedDepth
                    && dataBytes > 0L && bytesPerFrame > 0L && dataBytes % bytesPerFrame == 0L;
        }
    }

    private static final byte[] PCM_SUBFORMAT_GUID = {
            0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x10, 0x00,
            (byte) 0x80, 0x00, 0x00, (byte) 0xAA, 0x00, 0x38, (byte) 0x9B, 0x71
    };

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

            long riffEnd = 8L + uint32(head, 4);
            if (riffEnd < 12L || riffEnd > length) return Info.invalid("truncated RIFF container");

            int channels = 0, rate = 0, bits = 0, format = 0, blockAlign = 0;
            long byteRate = 0L, dataOffset = -1L, dataBytes = 0L;
            boolean badPcmMetadata = false;
            long cursor = 12L;
            while (cursor <= riffEnd - 8L) {
                raf.seek(cursor);
                byte[] chunk = new byte[8];
                raf.readFully(chunk);
                String id = ascii(chunk, 0, 4);
                long size = uint32(chunk, 4);
                long body = cursor + 8L;
                if (size > riffEnd - body) return Info.invalid("truncated " + id + " chunk");

                if (id.equals("fmt ")) {
                    if (size < 16L) return Info.invalid("short fmt chunk");
                    byte[] fmt = new byte[(int) Math.min(size, 64L)];
                    raf.readFully(fmt);
                    format = uint16(fmt, 0);
                    channels = uint16(fmt, 2);
                    rate = (int) uint32(fmt, 4);
                    byteRate = uint32(fmt, 8);
                    blockAlign = uint16(fmt, 12);
                    bits = uint16(fmt, 14);

                    if (format == 0xFFFE) {
                        // WAVEFORMATEXTENSIBLE has a 22-byte extension, exact
                        // subformat GUID, and valid-bits count. The mixer does
                        // not shift packed samples, so padded valid-bit formats
                        // are rejected rather than misdecoded as ordinary PCM.
                        if (size < 40L || fmt.length < 40 || uint16(fmt, 16) < 22
                                || uint16(fmt, 18) != bits || !matchesPcmGuid(fmt, 24)) {
                            badPcmMetadata = true;
                            format = 0;
                        } else {
                            format = 1;
                        }
                    }
                } else if (id.equals("data")) {
                    dataOffset = body;
                    dataBytes = size;
                    break;
                }
                long paddedSize = size + (size & 1L);
                if (paddedSize > riffEnd - body) {
                    // The missing pad byte is a truncated chunk, not a playable WAV.
                    return Info.invalid("truncated chunk padding");
                }
                cursor = body + paddedSize;
            }

            if (dataOffset < 0L) return Info.invalid("no data chunk");
            if (channels <= 0 || rate <= 0 || bits <= 0) return Info.invalid("bad fmt chunk");
            Encoding encoding = format == 1 ? Encoding.PCM : format == 3 ? Encoding.FLOAT : Encoding.OTHER;
            long expectedAlign = (long) channels * ((bits + 7L) / 8L);
            if (encoding == Encoding.PCM && (badPcmMetadata || expectedAlign > 0xFFFFL
                    || blockAlign != expectedAlign || byteRate != (long) rate * blockAlign)) {
                badPcmMetadata = true;
            }
            long frameBytes = (long) channels * Math.max(1, bits / 8);
            long frames = frameBytes > 0L ? dataBytes / frameBytes : 0L;
            long durationMs = rate > 0 ? Math.round(frames * 1000.0D / rate) : 0L;
            String reason = switch (encoding) {
                case PCM -> "";
                case FLOAT -> "float PCM";
                case OTHER -> "unsupported encoding " + format;
            };
            if (encoding == Encoding.PCM) {
                boolean supportedDepth = bits == 8 || bits == 16 || bits == 24 || bits == 32;
                if (badPcmMetadata) reason = "inconsistent PCM format metadata";
                else if ((channels != 1 && channels != 2) || rate < 8_000 || rate > 192_000 || !supportedDepth)
                    reason = "unsupported PCM layout";
                else if (dataBytes % ((long) channels * (bits / 8)) != 0L)
                    reason = "partial PCM frame";
            }
            return new Info(true, encoding, channels, rate, bits, dataOffset, dataBytes,
                    frames, Math.max(0L, durationMs), reason);
        } catch (Exception invalid) {
            return Info.invalid(invalid.getClass().getSimpleName());
        }
    }

    private static boolean matchesPcmGuid(byte[] bytes, int offset) {
        for (int i = 0; i < PCM_SUBFORMAT_GUID.length; i++)
            if (bytes[offset + i] != PCM_SUBFORMAT_GUID[i]) return false;
        return true;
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
