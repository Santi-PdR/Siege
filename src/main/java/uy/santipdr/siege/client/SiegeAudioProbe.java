package uy.santipdr.siege.client;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Lee la duracion que declaran los formatos que todavia no se convirtieron.
 *
 * No decodifica audio: recorre cabeceras y devuelve 0 en cuanto algo no cuadra.
 * Una pista sin duracion se anota sin ella; nunca con una inventada.
 */
public final class SiegeAudioProbe {
    /** Tope razonable para una pista: un dia. Por encima, la cabecera miente. */
    static final long MAX_MS = 24L * 60L * 60L * 1000L;
    private static final int[] MPEG1_L3 = {0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320};
    private static final int[] MPEG2_L3 = {0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160};
    private static final int[] MPEG1_RATE = {44_100, 48_000, 32_000};
    private static final int[] AAC_RATE = {96_000, 88_200, 64_000, 48_000, 44_100, 32_000, 24_000,
            22_050, 16_000, 12_000, 11_025, 8_000, 7_350};

    private SiegeAudioProbe() { }

    public static long durationMs(Path file) {
        if (file == null || file.getFileName() == null) return 0L;
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".wav") || name.endsWith(".wave")) {
            SiegeWavDecoder.Info info = SiegeWavDecoder.probe(file);
            // Un WAV en coma flotante o multicanal hay que convertirlo, pero su duracion se conoce.
            boolean measured = info.playable() || info.encoding() == SiegeWavDecoder.Encoding.FLOAT
                    || info.reason().equals("unsupported PCM layout");
            return info.valid() && measured && info.durationMs() <= MAX_MS ? info.durationMs() : 0L;
        }
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r")) {
            // Manda el contenido, no la extension: un .mp3 renombrado sigue teniendo su duracion.
            long start = afterId3(raf);
            byte[] head = read(raf, start, 12);
            if (head.length < 12) return 0L;
            double ms;
            if (tag(head, 0, "OggS")) ms = ogg(raf, start);
            else if (tag(head, 0, "fLaC")) ms = flac(raf, start);
            else if (tag(head, 4, "ftyp")) ms = mp4(raf);
            else if ((head[0] & 0xFF) == 0xFF && (head[1] & 0xF6) == 0xF0) ms = adts(raf, start);
            else ms = mp3(raf, start);
            return ms >= 1.0D && ms <= MAX_MS ? Math.round(ms) : 0L;
        } catch (IOException | RuntimeException unreadable) {
            return 0L;
        }
    }

    private static long afterId3(RandomAccessFile raf) throws IOException {
        byte[] head = read(raf, 0L, 10);
        if (head.length < 10 || !tag(head, 0, "ID3")) return 0L;
        long size = (head[6] & 0x7FL) << 21 | (head[7] & 0x7FL) << 14 | (head[8] & 0x7FL) << 7 | (head[9] & 0x7FL);
        return 10L + size + ((head[5] & 0x10) != 0 ? 10L : 0L);
    }

    /** Vorbis y Opus: la ultima pagina del flujo lleva la muestra final. */
    private static double ogg(RandomAccessFile raf, long start) throws IOException {
        byte[] page = read(raf, start, 27 + 255 + 64);
        if (page.length < 60) return 0.0D;
        int body = 27 + (page[26] & 0xFF);
        long serial = le32(page, 14);
        long rate;
        long skip = 0L;
        if (body + 19 <= page.length && tag(page, body, "OpusHead")) {
            rate = 48_000L;
            skip = (page[body + 10] & 0xFFL) | (page[body + 11] & 0xFFL) << 8;
        } else if (body + 16 <= page.length && page[body] == 1 && tag(page, body + 1, "vorbis")) {
            rate = le32(page, body + 12);
        } else return 0.0D;
        if (rate < 8_000L || rate > 192_000L) return 0.0D;

        // Una pagina no pasa de 65 307 bytes: el final de archivo siempre contiene una entera.
        int window = (int) Math.min(raf.length() - start, 131_072L);
        byte[] tail = read(raf, raf.length() - window, window);
        for (int i = tail.length - 27; i >= 0; i--) {
            if (!tag(tail, i, "OggS") || le32(tail, i + 14) != serial) continue;
            long low = le32(tail, i + 6);
            long high = le32(tail, i + 10);
            if (high > 0xFFFFL) continue; // -1: ninguna muestra termina en esta pagina.
            long samples = high * 4_294_967_296L + low - skip;
            return samples * 1000.0D / rate;
        }
        return 0.0D;
    }

    private static double flac(RandomAccessFile raf, long start) throws IOException {
        byte[] info = read(raf, start + 4L, 4 + 18);
        if (info.length < 22 || (info[0] & 0x7F) != 0) return 0.0D;
        long rate = (info[14] & 0xFFL) << 12 | (info[15] & 0xFFL) << 4 | (info[16] & 0xFFL) >> 4;
        long samples = (info[17] & 0x0FL) * 4_294_967_296L + be32(info, 18);
        return rate > 0L ? samples * 1000.0D / rate : 0.0D;
    }

    /** M4A: la caja moov puede ir al principio o al final; dentro, mvhd da la duracion. */
    private static double mp4(RandomAccessFile raf) throws IOException {
        long[] moov = box(raf, 0L, raf.length(), "moov");
        long[] mvhd = moov == null ? null : box(raf, moov[0], moov[1], "mvhd");
        if (mvhd == null) return 0.0D;
        byte[] data = read(raf, mvhd[0], 32);
        if (data.length < 20) return 0.0D;
        boolean wide = data[0] == 1;
        if (wide && data.length < 32) return 0.0D;
        long scale = be32(data, wide ? 20 : 12);
        long length = wide ? be32(data, 24) * 4_294_967_296L + be32(data, 28) : be32(data, 16);
        return scale > 0L ? length * 1000.0D / scale : 0.0D;
    }

    private static long[] box(RandomAccessFile raf, long from, long to, String wanted) throws IOException {
        long cursor = from;
        for (int guard = 0; guard < 4_096 && cursor + 8L <= to; guard++) {
            byte[] head = read(raf, cursor, 16);
            if (head.length < 8) return null;
            long size = be32(head, 0);
            long header = 8L;
            if (size == 1L && head.length == 16) {
                size = be32(head, 8) * 4_294_967_296L + be32(head, 12);
                header = 16L;
            } else if (size == 0L) size = to - cursor;
            if (size < header || size > to - cursor) return null;
            if (tag(head, 4, wanted)) return new long[] {cursor + header, cursor + size};
            cursor += size;
        }
        return null;
    }

    /** Un solo cuadro de MP3: largo en bytes, muestras y frecuencia. Null si no lo es. */
    private static int[] frame(byte[] b, int at) {
        if (at + 4 > b.length || (b[at] & 0xFF) != 0xFF || (b[at + 1] & 0xE0) != 0xE0) return null;
        int version = b[at + 1] >> 3 & 3;   // 3 = MPEG1, 2 = MPEG2, 0 = MPEG2.5
        int layer = b[at + 1] >> 1 & 3;     // 1 = capa III
        int bitrate = b[at + 2] >> 4 & 15;
        int rate = b[at + 2] >> 2 & 3;
        if (version == 1 || layer != 1 || bitrate == 0 || bitrate == 15 || rate == 3) return null;
        int hz = MPEG1_RATE[rate] / (version == 3 ? 1 : version == 2 ? 2 : 4);
        int kbps = version == 3 ? MPEG1_L3[bitrate] : MPEG2_L3[bitrate];
        int samples = version == 3 ? 1152 : 576;
        int bytes = samples / 8 * kbps * 1000 / hz + (b[at + 2] >> 1 & 1);
        boolean mono = (b[at + 3] >> 6 & 3) == 3;
        int side = version == 3 ? (mono ? 17 : 32) : (mono ? 9 : 17);
        return new int[] {bytes, samples, hz, kbps, side};
    }

    private static double mp3(RandomAccessFile raf, long start) throws IOException {
        byte[] head = read(raf, start, 65_536);
        int first = -1;
        for (int i = 0; i + 4 <= head.length; i++) {
            int[] one = frame(head, i);
            if (one == null) continue;
            // Dos cuadros seguidos: un FF suelto dentro de otra cosa no alcanza.
            int[] two = frame(head, i + one[0]);
            if (two != null && two[2] == one[2]) { first = i; break; }
        }
        if (first < 0) return 0.0D;
        int[] lead = frame(head, first);
        int xing = first + 4 + lead[4];
        if (xing + 12 <= head.length && (tag(head, xing, "Xing") || tag(head, xing, "Info"))
                && (head[xing + 7] & 1) != 0) {
            double whole = be32(head, xing + 8) * (double) lead[1] * 1000.0D / lead[2];
            // El indice dice ademas cuantos bytes hay: una descarga a medias no llega.
            long written = (head[xing + 7] & 2) != 0 && xing + 16 <= head.length ? be32(head, xing + 12) : 0L;
            long present = raf.length() - start - first;
            return written > 0L && present < written * 0.98D ? whole * present / written : whole;
        }
        int vbri = first + 36;
        if (vbri + 18 <= head.length && tag(head, vbri, "VBRI"))
            return be32(head, vbri + 14) * (double) lead[1] * 1000.0D / lead[2];

        // Sin indice: si los primeros cuadros van al mismo caudal, el tamano da el tiempo.
        boolean constant = true;
        int cursor = first;
        for (int[] next = lead; next != null && constant; next = frame(head, cursor)) {
            constant = next[3] == lead[3];
            cursor += next[0];
        }
        long end = raf.length();
        byte[] trailer = read(raf, Math.max(0L, end - 128L), 3);
        if (trailer.length == 3 && tag(trailer, 0, "TAG")) end -= 128L;
        long audio = end - start - first;
        if (constant) return audio * 8.0D / lead[3];

        long samples = 0L;
        long position = start + first;
        byte[] block = new byte[0];
        long blockAt = position;
        while (position + 4L <= end) {
            int offset = (int) (position - blockAt);
            if (offset + 4 > block.length) {
                block = read(raf, position, 262_144);
                blockAt = position;
                offset = 0;
            }
            int[] next = frame(block, offset);
            if (next == null) break;
            samples += next[1];
            position += next[0];
        }
        // Una lectura que se corta a la mitad no describe la pista.
        return position >= end - 4_096L ? samples * 1000.0D / lead[2] : 0.0D;
    }

    /** AAC sin contenedor: cada cuadro trae 1024 muestras y su propio largo. */
    private static double adts(RandomAccessFile raf, long start) throws IOException {
        long end = raf.length();
        long position = start;
        long samples = 0L;
        int rate = 0;
        byte[] block = new byte[0];
        long blockAt = start;
        while (position + 7L <= end) {
            int offset = (int) (position - blockAt);
            if (offset + 7 > block.length) {
                block = read(raf, position, 262_144);
                blockAt = position;
                offset = 0;
            }
            if ((block[offset] & 0xFF) != 0xFF || (block[offset + 1] & 0xF6) != 0xF0) break;
            int index = block[offset + 2] >> 2 & 15;
            if (index >= AAC_RATE.length) return 0.0D;
            if (rate == 0) rate = AAC_RATE[index];
            int bytes = (block[offset + 3] & 3) << 11 | (block[offset + 4] & 0xFF) << 3 | (block[offset + 5] & 0xFF) >> 5;
            if (bytes < 7) return 0.0D;
            samples += 1024L * ((block[offset + 6] & 3) + 1);
            position += bytes;
        }
        return rate > 0 && position >= end - 4_096L ? samples * 1000.0D / rate : 0.0D;
    }

    private static byte[] read(RandomAccessFile raf, long at, int count) throws IOException {
        long available = raf.length() - at;
        if (at < 0L || available <= 0L) return new byte[0];
        byte[] out = new byte[(int) Math.min(count, available)];
        raf.seek(at);
        raf.readFully(out);
        return out;
    }

    private static boolean tag(byte[] bytes, int at, String text) {
        if (at < 0 || at + text.length() > bytes.length) return false;
        for (int i = 0; i < text.length(); i++) if ((bytes[at + i] & 0xFF) != text.charAt(i)) return false;
        return true;
    }

    private static long le32(byte[] b, int at) {
        return (b[at] & 0xFFL) | (b[at + 1] & 0xFFL) << 8 | (b[at + 2] & 0xFFL) << 16 | (b[at + 3] & 0xFFL) << 24;
    }

    private static long be32(byte[] b, int at) {
        return (b[at] & 0xFFL) << 24 | (b[at + 1] & 0xFFL) << 16 | (b[at + 2] & 0xFFL) << 8 | (b[at + 3] & 0xFFL);
    }
}
