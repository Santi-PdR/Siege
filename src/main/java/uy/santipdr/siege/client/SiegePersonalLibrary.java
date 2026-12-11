package uy.santipdr.siege.client;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Player-owned menu music. Deliberately Minecraft-free so the whole model —
 * ordering, healing, shuffling and persistence round-trips — is unit-testable.
 *
 * Storage is a tiny pipe-delimited file in the player's own config folder. Any
 * malformed line is dropped instead of being guessed at, and links are stored
 * URL-encoded so player text can never corrupt the format.
 */
public final class SiegePersonalLibrary {
    public static final int MAX_TRACKS = 64;
    public static final int MAX_TITLE = 80;
    public static final String HEADER = "siege-personal-music/1";
    private static final String SEPARATOR = "|";

    private final List<SiegePersonalTrack> tracks = new ArrayList<>();
    private long revision;

    public long revision() { return revision; }

    public List<SiegePersonalTrack> tracks() { return List.copyOf(tracks); }

    public int size() { return tracks.size(); }

    public boolean isEmpty() { return tracks.isEmpty(); }

    public boolean isFull() { return tracks.size() >= MAX_TRACKS; }

    public SiegePersonalTrack get(int index) {
        return index < 0 || index >= tracks.size() ? null : tracks.get(index);
    }

    public int indexOf(String id) {
        if (id == null) return -1;
        for (int i = 0; i < tracks.size(); i++) if (tracks.get(i).id().equals(id)) return i;
        return -1;
    }

    /**
     * Adds a reference. When the link already exists the existing entry is kept,
     * so pasting the same song twice never duplicates the queue.
     */
    public boolean addLink(String title, String link, long now) {
        if (isFull()) return false;
        if (!SiegeMusicLink.supported(link)) return false;
        String id = SiegeMusicLink.linkId(link);
        if (id.isEmpty() || indexOf(id) >= 0) return false;
        String safeTitle = title == null || title.isBlank() ? defaultTitle(link) : title;
        tracks.add(new SiegePersonalTrack(id, safeTitle, link, "", 0L, now));
        bump();
        return true;
    }

    /** Adds a finished local file (already copied into the personal folder). */
    public boolean addFile(String title, String fileName, long durationMs, long now) {
        if (isFull() || fileName == null || fileName.isBlank()) return false;
        String id = "file:" + SiegeMusicLink.linkId(fileName.toLowerCase(Locale.ROOT));
        if (indexOf(id) >= 0) return false;
        tracks.add(new SiegePersonalTrack(id, title == null || title.isBlank() ? fileName : title,
                "", fileName, durationMs, now));
        bump();
        return true;
    }

    /** Attaches prepared audio to an existing link entry. */
    public boolean attachFile(String id, String fileName, long durationMs) {
        int index = indexOf(id);
        if (index < 0 || fileName == null || fileName.isBlank()) return false;
        tracks.set(index, tracks.get(index).withFile(fileName, durationMs));
        bump();
        return true;
    }

    public boolean rename(String id, String title) {
        int index = indexOf(id);
        if (index < 0 || title == null || title.isBlank()) return false;
        tracks.set(index, tracks.get(index).withTitle(title));
        bump();
        return true;
    }

    public boolean remove(String id) {
        int index = indexOf(id);
        if (index < 0) return false;
        tracks.remove(index);
        bump();
        return true;
    }

    public void clear() {
        if (tracks.isEmpty()) return;
        tracks.clear();
        bump();
    }

    /** Tracks that can actually be played right now. */
    public List<SiegePersonalTrack> ready(Path musicRoot) {
        List<SiegePersonalTrack> out = new ArrayList<>();
        for (SiegePersonalTrack track : tracks) {
            if (track.state(musicRoot) == SiegePersonalTrack.State.READY) out.add(track);
        }
        return out;
    }

    public int count(SiegePersonalTrack.State state, Path musicRoot) {
        int total = 0;
        for (SiegePersonalTrack track : tracks) if (track.state(musicRoot) == state) total++;
        return total;
    }

    /**
     * A stored entry may point at a file the player deleted by hand. Rewriting it
     * to "no audio" keeps the link and the title instead of silently dropping the
     * player's work.
     */
    public boolean heal(Path musicRoot) {
        boolean changed = false;
        for (int i = 0; i < tracks.size(); i++) {
            SiegePersonalTrack track = tracks.get(i);
            if (track.state(musicRoot) == SiegePersonalTrack.State.MISSING_FILE) {
                tracks.set(i, track.withFile("", 0L));
                changed = true;
            }
        }
        if (changed) bump();
        return changed;
    }

    /** Accepts files the player dropped straight into the folder. */
    public int adoptOrphans(Path musicRoot, long now) {
        if (musicRoot == null || !java.nio.file.Files.isDirectory(musicRoot)) return 0;
        List<String> known = new ArrayList<>();
        for (SiegePersonalTrack track : tracks) if (track.hasFile()) known.add(track.fileName());
        int added = 0;
        try (var files = java.nio.file.Files.list(musicRoot)) {
            for (Path file : files.toList()) {
                String name = file.getFileName().toString();
                if (!SiegePersonalTrack.playableName(name)) continue;
                if (known.contains(name.toLowerCase(Locale.ROOT))) continue;
                if (isFull()) break;
                String title = name.substring(0, name.lastIndexOf('.')).replace('_', ' ');
                if (addFile(title, name, 0L, now)) added++;
            }
        } catch (Exception ignored) {
            return added;
        }
        return added;
    }

    public String encode() {
        StringBuilder out = new StringBuilder(HEADER).append('\n');
        out.append("# title | link | file | durationMs | addedAt | id").append('\n');
        for (SiegePersonalTrack track : tracks) {
            out.append(esc(track.title())).append(SEPARATOR)
                    .append(encodeLink(track.link())).append(SEPARATOR)
                    .append(esc(track.fileName())).append(SEPARATOR)
                    .append(track.durationMs()).append(SEPARATOR)
                    .append(track.addedAt()).append(SEPARATOR)
                    .append(esc(track.id())).append('\n');
        }
        return out.toString();
    }

    /** Never throws: a corrupt personal file must not break the whole client. */
    public void decode(String content) {
        tracks.clear();
        if (content == null || content.isBlank()) { bump(); return; }
        String[] lines = content.split("\r?\n");
        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("siege-personal-music/")) continue;
            if (isFull()) break;
            String[] parts = line.split("\\|", -1);
            if (parts.length < 6) continue;
            try {
                String title = unesc(parts[0]);
                String link = decodeLink(parts[1]);
                String fileName = unesc(parts[2]);
                long duration = Long.parseLong(parts[3].trim());
                long addedAt = Long.parseLong(parts[4].trim());
                String id = unesc(parts[5]);
                if (title.isEmpty() || id.isEmpty()) continue;
                if (indexOf(id) >= 0) continue;
                tracks.add(new SiegePersonalTrack(id, title, link, fileName, duration, addedAt));
            } catch (NumberFormatException ignored) {
                // Malformed entry: drop it, never guess.
            }
        }
        bump();
    }

    private void bump() { revision++; }

    private static String defaultTitle(String link) {
        SiegeMusicLink.Kind kind = SiegeMusicLink.kind(link);
        String base = link;
        int cut = base.indexOf('?');
        if (cut >= 0) base = base.substring(0, cut);
        cut = base.lastIndexOf('/');
        if (cut >= 0 && cut + 1 < base.length()) base = base.substring(cut + 1);
        base = base.replace('-', ' ').replace('_', ' ').trim();
        if (base.isEmpty()) base = kind == SiegeMusicLink.Kind.SOUNDCLOUD ? "SoundCloud" : "YouTube";
        return base.length() > MAX_TITLE ? base.substring(0, MAX_TITLE).trim() : base;
    }

    private static String esc(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\").replace("|", "\\p");
    }

    private static String unesc(String value) {
        if (value == null) return "";
        return value.replace("\\p", "|").replace("\\\\", "\\");
    }

    private static String encodeLink(String value) {
        if (value == null || value.isEmpty()) return "";
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String decodeLink(String value) {
        if (value == null || value.isEmpty()) return "";
        try {
            return SiegeMusicLink.normalize(URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8));
        } catch (Exception invalid) {
            return "";
        }
    }
}
