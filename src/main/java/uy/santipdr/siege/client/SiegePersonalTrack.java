package uy.santipdr.siege.client;

import java.nio.file.Path;
import java.util.Locale;

/**
 * One player-owned menu track. A record is "ready" only when its prepared
 * OGG file exists, so the UI and the queue never advertise silent entries.
 */
public record SiegePersonalTrack(String id, String title, String link, String fileName,
                                 long durationMs, long addedAt) {
    /**
     * READY means the mixer can decode it right now. OGG is a legal file to keep
     * in the folder but the SIEGE mixer only reads PCM WAV, so an OGG sits in
     * NEEDS_CONVERSION instead of claiming to be playable.
     */
    public enum State { READY, NEEDS_CONVERSION, PENDING, MISSING_FILE, INVALID }

    public SiegePersonalTrack {
        id = clean(id, 48);
        title = clean(title, 80);
        link = SiegeMusicLink.normalize(link);
        fileName = clean(fileName, 96).toLowerCase(Locale.ROOT);
        durationMs = Math.max(0L, Math.min(30L * 60L * 1000L, durationMs));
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
        return mixableName(fileName) ? State.READY : State.NEEDS_CONVERSION;
    }

    /** Files the folder accepts (they can be converted, never discarded). */
    public static boolean playableName(String name) {
        if (name == null) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".ogg") || lower.endsWith(".wav");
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
        // El nombre se guarda en minúsculas, pero el archivo del jugador puede
        // tener mayúsculas: en Linux son archivos distintos. Se prueba el nombre
        // guardado y, si no está, una búsqueda sin distinguir mayúsculas dentro
        // de la carpeta (nunca fuera de ella).
        Path candidate = root.resolve(fileName).normalize();
        if (!candidate.startsWith(root)) return null;
        if (java.nio.file.Files.isRegularFile(candidate)) return candidate;
        if (folderSnapshot != null) {
            for (Path entry : folderSnapshot) {
                if (entry.getFileName().toString().equalsIgnoreCase(fileName)) return entry;
            }
            return null;
        }
        try (var files = java.nio.file.Files.list(root)) {
            for (Path entry : files.toList()) {
                if (!java.nio.file.Files.isRegularFile(entry)) continue;
                if (entry.getFileName().toString().equalsIgnoreCase(fileName)) return entry;
            }
        } catch (Exception ignored) {
            return null;
        }
        return null;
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
        return new SiegePersonalTrack(id, nextTitle, link, fileName, durationMs, addedAt);
    }

    private static String clean(String value, int limit) {
        if (value == null) return "";
        String out = value.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').trim();
        for (int i = 0; i < out.length(); i++) if (out.charAt(i) < 0x20) return "";
        return out.length() <= limit ? out : out.substring(0, limit).trim();
    }
}
