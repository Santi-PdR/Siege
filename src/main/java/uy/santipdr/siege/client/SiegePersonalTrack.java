package uy.santipdr.siege.client;

import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * One player-owned menu track. A record is "ready" only when its prepared
 * OGG file exists, so the UI and the queue never advertise silent entries.
 */
public record SiegePersonalTrack(String id, String title, String link, String fileName,
                                 long durationMs, long addedAt, boolean legacyFileName) {
    public SiegePersonalTrack(String id, String title, String link, String fileName, long durationMs, long addedAt) {
        this(id, title, link, fileName, durationMs, addedAt, false);
    }
    /**
     * READY means the mixer can decode it right now. OGG is a legal file to keep
     * in the folder but the SIEGE mixer only reads PCM WAV, so an OGG sits in
     * NEEDS_CONVERSION instead of claiming to be playable.
     */
    public enum State { READY, NEEDS_CONVERSION, PENDING, MISSING_FILE, INVALID }

    private record WavStamp(long size, java.nio.file.attribute.FileTime modified, Object fileKey,
                            boolean streamable) { }
    private static final Map<Path, WavStamp> WAV_PROBES = new LinkedHashMap<>(32, 0.75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Path, WavStamp> eldest) {
            return size() > 128;
        }
    };

    public SiegePersonalTrack {
        id = clean(id, 48);
        title = clean(title, 80);
        link = SiegeMusicLink.normalize(link);
        // The common filesystem limit: a shortened name would point at nothing.
        fileName = clean(fileName, 255);
        durationMs = Math.max(0L, Math.min(SiegeAudioProbe.MAX_MS, durationMs));
        addedAt = Math.max(0L, addedAt);
    }

    public boolean hasLink() { return !link.isEmpty(); }
    public boolean hasFile() { return !fileName.isEmpty(); }

    public State state(Path musicRoot) {
        return state(musicRoot, null);
    }

    public State state(Path musicRoot, java.util.List<Path> folderSnapshot) {
        if (id.isEmpty() || title.isEmpty()) return State.INVALID;
        if (fileName.isEmpty()) return hasLink() ? State.PENDING : State.INVALID;
        Path resolved = resolve(musicRoot, folderSnapshot);
        if (resolved == null) return State.MISSING_FILE;
        return mixableName(fileName) && streamableWav(resolved) ? State.READY : State.NEEDS_CONVERSION;
    }

    /** Inspect WAV headers once per file revision; screens can ask for state every frame. */
    private static synchronized boolean streamableWav(Path path) {
        try {
            Path key = path.toAbsolutePath().normalize();
            BasicFileAttributes before = Files.readAttributes(key, BasicFileAttributes.class);
            WavStamp cached = WAV_PROBES.get(key);
            if (cached != null && before.fileKey() != null && cached.size() == before.size()
                    && cached.modified().equals(before.lastModifiedTime())
                    && java.util.Objects.equals(cached.fileKey(), before.fileKey())) return cached.streamable();

            boolean playable = SiegeWavDecoder.probe(key).playable();
            BasicFileAttributes after = Files.readAttributes(key, BasicFileAttributes.class);
            if (before.size() != after.size() || !before.lastModifiedTime().equals(after.lastModifiedTime())
                    || !java.util.Objects.equals(before.fileKey(), after.fileKey())) {
                WAV_PROBES.remove(key);
                return false; // Never cache a result for a file that changed during probing.
            }
            // Some filesystems cannot identify an inode. A replacement with the
            // same size and timestamp must not inherit an old format verdict.
            if (after.fileKey() != null)
                WAV_PROBES.put(key, new WavStamp(after.size(), after.lastModifiedTime(), after.fileKey(), playable));
            else WAV_PROBES.remove(key);
            return playable;
        } catch (Exception invalid) {
            return false;
        }
    }

    /** Audio files accepted from the personal folder; non-WAV formats are normalized first. */
    public static boolean playableName(String name) {
        if (name == null) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".wav") || lower.endsWith(".ogg") || lower.endsWith(".mp3")
                || lower.endsWith(".m4a") || lower.endsWith(".flac") || lower.endsWith(".opus")
                || lower.endsWith(".aac");
    }

    /** Files the built-in mixer can decode with no external tool at all. */
    public static boolean mixableName(String name) {
        return name != null && name.toLowerCase(Locale.ROOT).endsWith(".wav");
    }

    /** Resolves inside the personal music folder only; never escapes it. */
    public Path resolve(Path musicRoot) {
        return resolve(musicRoot, null);
    }

    /**
     * Igual que {@link #resolve(Path)} pero reciclando el listado de la carpeta
     * del cuadro de ese momento.
     *
     * Sin el listado, cada tema que no coincide exacto lista la carpeta entera
     * para buscar por mayusculas; con 20 filas dibujadas son decenas de listados
     * por segundo dentro del dibujo. La pantalla arma el listado una vez por
     * cuadro y lo pasa aca.
     */
    public Path resolve(Path musicRoot, java.util.List<Path> folderSnapshot) {
        if (musicRoot == null || fileName.isEmpty() || !playableName(fileName)) return null;
        Path root = musicRoot.normalize();
        Path candidate = root.resolve(fileName).normalize();
        if (!candidate.startsWith(root)) return null;
        // Old v1 rows lost the original casing. Even an exact lowercase match
        // is unsafe if another case variant exists on a case-sensitive volume.
        if (!legacyFileName) {
            Path exact = containedRegularFile(root, candidate);
            if (exact != null) return exact;
            // El nombre guardado no coincide exacto: en un volumen sensible a
            // mayúsculas el archivo puede estar escrito de otra forma (el jugador
            // lo renombró fuera del juego) y el tema seguiría siendo reproducible.
            // Se busca sin distinguir mayúsculas antes de darlo por perdido; la
            // ambigüedad de dos variantes sigue rechazándose más abajo.
        }
        try {
            java.util.List<Path> files;
            if (folderSnapshot != null) files = folderSnapshot;
            else try (var listed = Files.list(root)) { files = listed.toList(); }
            Path match = null;
            for (Path entry : files) {
                if (!entry.getFileName().toString().equalsIgnoreCase(fileName)) continue;
                Path safe = containedRegularFile(root, entry);
                // A matching name that cannot be verified could be a different
                // file or an escaping/broken link. Do not silently choose the
                // other case variant while it remains unresolved.
                if (safe == null) return null;
                if (match != null && !Files.isSameFile(match, safe)) return null;
                match = safe;
            }
            return match;
        } catch (Exception unavailable) {
            return null;
        }
    }

    /** Whether an old case-folded reference could refer to multiple actual files. */
    public boolean ambiguousLegacyFile(Path root, java.util.List<Path> snapshot) {
        if (!legacyFileName || root == null || fileName.isEmpty()) return false;
        try {
            java.util.List<Path> files;
            if (snapshot != null) files = snapshot;
            else try (var listed = Files.list(root)) { files = listed.toList(); }
            Path match = null;
            for (Path file : files) {
                if (!file.getFileName().toString().equalsIgnoreCase(fileName)) continue;
                Path safe = containedRegularFile(root, file);
                if (safe == null) return true;
                if (match != null && !Files.isSameFile(match, safe)) return true;
                match = safe;
            }
        } catch (Exception unavailable) { return true; }
        return false;
    }

    /** Reject symbolic links that resolve outside the personal library directory. */
    private static Path containedRegularFile(Path root, Path candidate) {
        try {
            Path realRoot = root.toRealPath();
            Path realCandidate = candidate.toRealPath();
            return realCandidate.startsWith(realRoot) && Files.isRegularFile(realCandidate)
                    ? realCandidate : null;
        } catch (Exception unavailable) {
            return null;
        }
    }

    public String stateLabel(Path musicRoot, boolean spanish) {
        return switch (state(musicRoot)) {
            case READY -> spanish ? "LISTA" : "READY";
            case NEEDS_CONVERSION -> spanish ? "CONVERTIR" : "CONVERT";
            case PENDING -> spanish ? "SIN AUDIO" : "NO AUDIO";
            case MISSING_FILE -> spanish ? "ARCHIVO AUSENTE" : "FILE MISSING";
            case INVALID -> spanish ? "INVÁLIDA" : "INVALID";
        };
    }

    public SiegePersonalTrack withFile(String nextFileName, long nextDurationMs) {
        return new SiegePersonalTrack(id, title, link, nextFileName, nextDurationMs, addedAt);
    }

    public SiegePersonalTrack withTitle(String nextTitle) {
        return new SiegePersonalTrack(id, nextTitle, link, fileName, durationMs, addedAt, legacyFileName);
    }

    private static String clean(String value, int limit) {
        if (value == null) return "";
        String out = value.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').trim();
        for (int i = 0; i < out.length(); i++) if (out.charAt(i) < 0x20) return "";
        if (out.length() <= limit) return out;
        // Never cut a surrogate pair in half: UTF-8 storage would reject it.
        int end = Character.isHighSurrogate(out.charAt(limit - 1)) ? limit - 1 : limit;
        return out.substring(0, end).trim();
    }
}
