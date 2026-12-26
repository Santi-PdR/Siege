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
 * malformed line is not guessed at: an incomplete decode prevents rewriting
 * the original file. Links are encoded so text cannot corrupt the format.
 */
public final class SiegePersonalLibrary {
    public static final int MAX_TRACKS = 64;
    public static final int MAX_TITLE = 80;
    public static final String HEADER = "siege-personal-music/1";
    private static final String SEPARATOR = "|";
    /**
     * Files the player withdrew while leaving their audio on disk. The marker is
     * a comment for older v1 readers, so the format stays compatible with them.
     */
    private static final String RETIRED_MARK = "#!retired";
    private static final int MAX_RETIRED = 512;
    private static final long ANY_VERSION = -1L;

    /** One withdrawn file; a different size or date means the player supplied a new one. */
    private record Retired(String fileName, long size, long modifiedMs) {
        boolean covers(long currentSize, long currentModifiedMs) {
            return size == ANY_VERSION || (size == currentSize && modifiedMs == currentModifiedMs);
        }
    }

    private final List<SiegePersonalTrack> tracks = new ArrayList<>();
    private long revision;
    private boolean duplicateIds;
    private boolean incompleteDecode;
    private boolean retainedArchivedSource;
    private boolean archiveScanFailed;
    private final java.util.LinkedHashMap<String, Retired> retired = new java.util.LinkedHashMap<>();
    private final java.util.Set<String> retiredOnDisk = new java.util.HashSet<>();
    private Path root;

    /** The folder removed entries refer to; known even while it cannot be listed. */
    public synchronized void bindRoot(Path musicRoot) { root = musicRoot; }

    /** Withdrawn files that are still in the folder and could be brought back. */
    public synchronized int retiredCount() { return retiredOnDisk.size(); }

    public synchronized boolean hasDuplicateIds() { return duplicateIds; }
    public synchronized boolean hasIncompleteDecode() { return incompleteDecode; }
    public synchronized boolean hasRetainedArchivedSource() { return retainedArchivedSource; }
    public synchronized boolean archiveScanFailed() { return archiveScanFailed; }

    public synchronized long revision() { return revision; }

    public synchronized List<SiegePersonalTrack> tracks() { return List.copyOf(tracks); }

    public synchronized int size() { return tracks.size(); }

    public synchronized boolean isEmpty() { return tracks.isEmpty(); }

    public synchronized boolean isFull() { return tracks.size() >= MAX_TRACKS; }

    public synchronized SiegePersonalTrack get(int index) {
        return index < 0 || index >= tracks.size() ? null : tracks.get(index);
    }

    public synchronized int indexOf(String id) {
        if (id == null) return -1;
        for (int i = 0; i < tracks.size(); i++) if (tracks.get(i).id().equals(id)) return i;
        return -1;
    }

    /** Compare source links independently from the stored, stable track ID. */
    public synchronized int indexOfLink(String link) {
        String key = SiegeMusicLink.linkId(link);
        if (key.isEmpty()) return -1;
        int found = -1;
        for (int i = 0; i < tracks.size(); i++) {
            if (!key.equals(SiegeMusicLink.linkId(tracks.get(i).link()))) continue;
            if (found >= 0) return -2; // Multiple stored rows: never guess.
            found = i;
        }
        return found;
    }

    private String newId(String prefix) {
        String id;
        do { id = prefix + java.util.UUID.randomUUID(); } while (indexOf(id) >= 0);
        return id;
    }

    /**
     * Adds a reference. When the link already exists the existing entry is kept,
     * so pasting the same song twice never duplicates the queue.
     */
    public synchronized boolean addLink(String title, String link, long now) {
        if (isFull()) return false;
        if (!SiegeMusicLink.supported(link)) return false;
        if (indexOfLink(link) != -1) return false;
        String safeTitle = title == null || title.isBlank() ? defaultTitle(link) : title;
        tracks.add(new SiegePersonalTrack(newId("link:"), safeTitle, link, "", 0L, now));
        bump();
        return true;
    }

    /** Adds a finished local file (already copied into the personal folder). */
    public synchronized boolean addFile(String title, String fileName, long durationMs, long now) {
        if (isFull() || fileName == null || fileName.isBlank()) return false;
        for (SiegePersonalTrack track : tracks)
            if (track.hasFile() && track.fileName().equals(fileName)) return false;
        SiegePersonalTrack added = new SiegePersonalTrack(newId("file:"),
                title == null || title.isBlank() ? fileName : title, "", fileName, durationMs, now);
        // A name the record cannot hold verbatim would never resolve again, and
        // every folder refresh would add one more dangling copy of it.
        if (!added.fileName().equals(fileName)) return false;
        tracks.add(added);
        unretire(fileName);
        bump();
        return true;
    }

    /** Attaches prepared audio to an existing link entry. */
    public synchronized boolean attachFile(String id, String fileName, long durationMs) {
        int index = indexOf(id);
        if (index < 0 || fileName == null || fileName.isBlank()) return false;
        tracks.set(index, tracks.get(index).withFile(fileName, durationMs));
        unretire(fileName);
        bump();
        return true;
    }

    /** Repoint existing entries after conversion, preserving their identity/title/link. */
    public synchronized int replaceFileReferences(String sourceName, String preparedName, long durationMs) {
        if (sourceName == null || sourceName.isBlank() || preparedName == null || preparedName.isBlank()) return 0;
        int changed = 0;
        for (int i = 0; i < tracks.size(); i++) {
            SiegePersonalTrack track = tracks.get(i);
            if (track.fileName().equals(sourceName)) {
                tracks.set(i, track.withFile(preparedName, durationMs));
                changed++;
            }
        }
        if (changed > 0) bump();
        return changed;
    }

    /** Repoint only the identities captured for the conversion. */
    public synchronized int replaceFileReferencesForIds(java.util.Set<String> ids, String preparedName, long durationMs) {
        if (ids == null || ids.isEmpty() || preparedName == null || preparedName.isBlank()) return 0;
        int changed = 0;
        for (int i = 0; i < tracks.size(); i++) {
            SiegePersonalTrack track = tracks.get(i);
            if (ids.contains(track.id())) {
                tracks.set(i, track.withFile(preparedName, durationMs));
                changed++;
            }
        }
        if (changed > 0) bump();
        return changed;
    }

    public synchronized boolean rename(String id, String title) {
        int index = indexOf(id);
        if (index < 0 || title == null || title.isBlank()) return false;
        tracks.set(index, tracks.get(index).withTitle(title));
        bump();
        return true;
    }

    /** Move one entry in the player's durable playlist order. */
    public synchronized boolean move(String id, int direction) {
        if (direction == 0) return false;
        int index = indexOf(id);
        if (index < 0) return false;
        int target = index + (direction < 0 ? -1 : 1);
        if (target < 0 || target >= tracks.size()) return false;
        SiegePersonalTrack current = tracks.get(index);
        tracks.set(index, tracks.get(target));
        tracks.set(target, current);
        bump();
        return true;
    }

    public synchronized boolean remove(String id) {
        int index = indexOf(id);
        if (index < 0) return false;
        SiegePersonalTrack removed = tracks.remove(index);
        retireFileOf(removed);
        bump();
        return true;
    }

    public synchronized void clear() {
        if (tracks.isEmpty()) return;
        List<SiegePersonalTrack> removed = List.copyOf(tracks);
        tracks.clear();
        for (SiegePersonalTrack track : removed) retireFileOf(track);
        bump();
    }

    /** Leave a file on disk without letting the next folder scan list it again. */
    public synchronized boolean retireFile(String fileName) {
        if (root == null || fileName == null || fileName.isBlank()
                || !SiegePersonalTrack.playableName(fileName)) return false;
        for (SiegePersonalTrack track : tracks) if (track.fileName().equals(fileName)) return false;
        Path file = root.resolve(fileName).normalize();
        if (!file.startsWith(root.normalize())) return false;
        if (!retirePath(fileName, file)) return false;
        bump();
        return true;
    }

    /** Forget every withdrawal; the next folder scan may list those files again. */
    public synchronized boolean restoreRetired() {
        if (retired.isEmpty()) return false;
        retired.clear();
        retiredOnDisk.clear();
        bump();
        return true;
    }

    /**
     * Records what the entry actually pointed at. A file another entry still uses
     * stays listed, and a file that is already gone needs no record: copying it
     * back later is a new request from the player.
     */
    private void retireFileOf(SiegePersonalTrack track) {
        if (root == null || track == null || !track.hasFile()) return;
        if (!java.nio.file.Files.isDirectory(root)) {
            // The folder is unreachable, not empty: keep the decision by name.
            remember(new Retired(track.fileName(), ANY_VERSION, ANY_VERSION));
            return;
        }
        if (!track.legacyFileName()) {
            Path file = track.resolve(root);
            if (file != null && !referenced(file)) retirePath(track.fileName(), root.resolve(track.fileName()));
            return;
        }
        // Old rows lost the original casing: withdraw every variant they covered.
        try (var files = java.nio.file.Files.list(root)) {
            for (Path file : files.toList()) {
                String name = file.getFileName().toString();
                if (name.equalsIgnoreCase(track.fileName()) && !referenced(file)) retirePath(name, file);
            }
        } catch (java.io.IOException | SecurityException unavailable) {
            remember(new Retired(track.fileName(), ANY_VERSION, ANY_VERSION));
        }
    }

    private boolean referenced(Path file) {
        for (SiegePersonalTrack track : tracks) {
            Path other = track.hasFile() ? track.resolve(root) : null;
            try { if (other != null && java.nio.file.Files.isSameFile(other, file)) return true; }
            catch (java.io.IOException | SecurityException unavailable) { /* Not provably shared. */ }
        }
        return false;
    }

    private boolean retirePath(String fileName, Path file) {
        try {
            if (!java.nio.file.Files.isRegularFile(file)) return false;
            remember(new Retired(fileName, java.nio.file.Files.size(file),
                    java.nio.file.Files.getLastModifiedTime(file).toMillis()));
        } catch (java.io.IOException | SecurityException unavailable) {
            remember(new Retired(fileName, ANY_VERSION, ANY_VERSION));
        }
        retiredOnDisk.add(fileName);
        return true;
    }

    private void remember(Retired entry) {
        retired.remove(entry.fileName());
        retired.put(entry.fileName(), entry);
        while (retired.size() > MAX_RETIRED) {
            String oldest = retired.keySet().iterator().next();
            unretire(oldest);
        }
    }

    private void unretire(String fileName) {
        retired.remove(fileName);
        retiredOnDisk.remove(fileName);
    }

    private boolean isRetired(String name, Path file) {
        Retired entry = retired.get(name);
        if (entry == null) return false;
        try {
            return entry.covers(java.nio.file.Files.size(file),
                    java.nio.file.Files.getLastModifiedTime(file).toMillis());
        } catch (java.io.IOException | SecurityException unavailable) {
            return true; // Never undo a removal because the file could not be inspected.
        }
    }

    /** Tracks that can actually be played right now. */
    public synchronized List<SiegePersonalTrack> ready(Path musicRoot) {
        List<SiegePersonalTrack> out = new ArrayList<>();
        for (SiegePersonalTrack track : tracks) {
            if (track.state(musicRoot) == SiegePersonalTrack.State.READY) out.add(track);
        }
        return out;
    }

    public synchronized int count(SiegePersonalTrack.State state, Path musicRoot) {
        int total = 0;
        for (SiegePersonalTrack track : tracks) if (track.state(musicRoot) == state) total++;
        return total;
    }

    /**
     * A stored entry may point at a file the player deleted by hand. Rewriting it
     * to "no audio" keeps the link and the title instead of silently dropping the
     * player's work.
     */
    public synchronized boolean heal(Path musicRoot) {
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

    /** Duracion que declara la cabecera del archivo, convertido o no; 0 si no se conoce. */
    private static long measuredDuration(Path file) {
        return SiegeAudioProbe.durationMs(file);
    }

    /**
     * Las pistas copiadas a mano por versiones anteriores quedaron sin duracion,
     * y un archivo reemplazado con el mismo nombre conservaba la del anterior.
     */
    private void measureKnown(SiegePersonalTrack track, Path file) {
        if (track.legacyFileName()) return;
        long duration = measuredDuration(file);
        // La cabecera manda; menos de un segundo es solo redondeo de la descarga.
        if (track.durationMs() > 0L && Math.abs(duration - track.durationMs()) < 1_000L) return;
        int index = duration > 0L ? indexOf(track.id()) : -1;
        if (index < 0) return;
        tracks.set(index, track.withFile(track.fileName(), duration));
        bump();
    }

    /** Accepts files the player dropped straight into the folder. */
    public synchronized int adoptOrphans(Path musicRoot, long now) {
        retainedArchivedSource = false;
        archiveScanFailed = false;
        root = musicRoot;
        retiredOnDisk.clear();
        if (musicRoot == null || !java.nio.file.Files.isDirectory(musicRoot)) return 0;
        int added = 0;
        try (var files = java.nio.file.Files.list(musicRoot)) {
            Path realRoot = musicRoot.toRealPath();
            Path archive = musicRoot.resolve("originals");
            List<Path> archivedFiles = List.of();
            if (!java.nio.file.Files.notExists(archive)) {
                if (!java.nio.file.Files.isDirectory(archive) || !archive.toRealPath().startsWith(realRoot)) {
                    archiveScanFailed = true;
                    return 0;
                }
                try (var originals = java.nio.file.Files.list(archive)) { archivedFiles = originals.toList(); }
            }
            for (Path file : files.toList()) {
                String name = file.getFileName().toString();
                if (!SiegePersonalTrack.playableName(name)) continue;
                try {
                    if (!java.nio.file.Files.isRegularFile(file) || !file.toRealPath().startsWith(realRoot)) continue;
                } catch (java.io.IOException | SecurityException inaccessible) {
                    continue;
                }
                boolean alreadyKnown = false;
                for (Path archived : archivedFiles) {
                    try {
                        if (java.nio.file.Files.isSameFile(file, archived)) {
                            retainedArchivedSource = true;
                            alreadyKnown = true;
                            break;
                        }
                    } catch (java.io.IOException | SecurityException inaccessible) {
                        // Never adopt when an archived file cannot be compared.
                        archiveScanFailed = true;
                        alreadyKnown = true;
                        break;
                    }
                }
                if (alreadyKnown) continue;
                for (SiegePersonalTrack track : tracks) {
                    if (!track.hasFile()) continue;
                    // Preserve unresolved old references rather than adopting a
                    // possibly different case variant as a new track.
                    if (track.legacyFileName() && track.fileName().equalsIgnoreCase(name)) { alreadyKnown = true; break; }
                    Path resolved = track.resolve(musicRoot);
                    try {
                        if (resolved != null && java.nio.file.Files.isSameFile(resolved, file)) {
                            alreadyKnown = true;
                            measureKnown(track, file);
                            break;
                        }
                    } catch (java.io.IOException | SecurityException inaccessible) { alreadyKnown = true; break; }
                }
                if (alreadyKnown) continue;
                // Removing an entry keeps its audio on disk; listing that same file
                // again would undo the player's decision on every refresh.
                if (isRetired(name, file)) { retiredOnDisk.add(name); continue; }
                if (isFull()) continue;
                String title = name.substring(0, name.lastIndexOf('.')).replace('_', ' ');
                if (addFile(title, name, measuredDuration(file), now)) added++;
            }
        } catch (Exception ignored) {
            archiveScanFailed = true;
            return added;
        }
        return added;
    }

    public synchronized String encode() {
        StringBuilder out = new StringBuilder(HEADER).append('\n');
        out.append("# title | link | file | durationMs | addedAt | id").append('\n');
        for (Retired entry : retired.values()) {
            out.append(RETIRED_MARK).append(SEPARATOR).append(esc(entry.fileName())).append(SEPARATOR)
                    .append(entry.size()).append(SEPARATOR).append(entry.modifiedMs()).append('\n');
        }
        for (SiegePersonalTrack track : tracks) {
            out.append(escTitle(track.title())).append(SEPARATOR)
                    .append(encodeLink(track.link())).append(SEPARATOR)
                    .append(esc(track.fileName())).append(SEPARATOR)
                    .append(track.durationMs()).append(SEPARATOR)
                    .append(track.addedAt()).append(SEPARATOR)
                    .append(esc(track.id())).append(SEPARATOR)
                    .append(track.legacyFileName() ? "legacy" : "exact").append('\n');
        }
        return out.toString();
    }

    /** Never throws: a corrupt personal file must not break the whole client. */
    public synchronized void decode(String content) {
        tracks.clear();
        retired.clear();
        retiredOnDisk.clear();
        duplicateIds = false;
        incompleteDecode = false;
        if (content == null || content.isBlank()) { bump(); return; }
        String[] lines = content.split("\r?\n");
        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.startsWith(RETIRED_MARK + SEPARATOR)) {
                decodeRetired(line);
                continue;
            }
            if (line.isEmpty() || line.equals(HEADER) || (line.startsWith("#") && !unescapedHashRow(line))) continue;
            // Do not silently discard whitespace around an old row on rewrite.
            if (!rawLine.equals(line)) incompleteDecode = true;
            if (line.startsWith("siege-personal-music/") && !line.contains(SEPARATOR)) { incompleteDecode = true; continue; }
            if (isFull()) { incompleteDecode = true; continue; }
            String[] parts = line.split("\\|", -1);
            if (parts.length < 6 || parts.length > 7
                    || (parts.length == 7 && !parts[6].equals("legacy") && !parts[6].equals("exact"))) {
                incompleteDecode = true;
                continue;
            }
            try {
                String title = unesc(parts[0]);
                String rawLink = URLDecoder.decode(parts[1].replace("+", "%2B"), StandardCharsets.UTF_8);
                String link = decodeLink(parts[1]);
                String fileName = unesc(parts[2]);
                long duration = Long.parseLong(parts[3].trim());
                long addedAt = Long.parseLong(parts[4].trim());
                String id = unesc(parts[5]);
                if (title.isEmpty() || id.isEmpty()) { incompleteDecode = true; continue; }
                // A malformed URL or ambiguous backslash escape can otherwise
                // decode to a different value and be silently rewritten.
                if (!(escTitle(title).equals(parts[0]) || esc(title).equals(parts[0])) || !esc(fileName).equals(parts[2])
                        || !esc(id).equals(parts[5]) || !rawLink.equals(link)
                        || parts[1].contains("+") || rawLink.indexOf('\uFFFD') >= 0) incompleteDecode = true;
                SiegePersonalTrack track = new SiegePersonalTrack(id, title, link, fileName, duration, addedAt,
                        parts.length < 7 || !"exact".equals(parts[6]));
                if (!track.id().equals(id) || !track.title().equals(title)
                        || !track.link().equals(link) || !track.fileName().equals(fileName)
                        || track.durationMs() != duration || track.addedAt() != addedAt) incompleteDecode = true;
                if (indexOf(track.id()) >= 0) { duplicateIds = true; continue; }
                tracks.add(track);
            } catch (IllegalArgumentException ignored) {
                // Keep the original file read-only; do not rewrite a partial decode.
                incompleteDecode = true;
            }
        }
        findRetiredOnDisk();
        bump();
    }

    private void findRetiredOnDisk() {
        if (root == null) return;
        for (String name : retired.keySet()) {
            try {
                Path file = root.resolve(name);
                if (java.nio.file.Files.isRegularFile(file) && isRetired(name, file)) retiredOnDisk.add(name);
            } catch (java.nio.file.InvalidPathException foreign) { /* Written on another system. */ }
        }
    }

    /** A withdrawal that cannot be read is dropped alone; it never locks the playlist. */
    private void decodeRetired(String line) {
        String[] parts = line.split("\\|", -1);
        if (parts.length != 4) return;
        String fileName = unesc(parts[1]);
        if (fileName.isBlank() || !esc(fileName).equals(parts[1])) return;
        try { remember(new Retired(fileName, Long.parseLong(parts[2]), Long.parseLong(parts[3]))); }
        catch (NumberFormatException damaged) { /* Same as an absent withdrawal. */ }
    }

    /** Earlier 5.77 builds wrote "#title" rows verbatim and then read them as comments. */
    private static boolean unescapedHashRow(String line) {
        String[] parts = line.split("\\|", -1);
        return parts.length == 7 && (parts[6].equals("exact") || parts[6].equals("legacy"))
                && parts[3].matches("[0-9]{1,18}") && parts[4].matches("[0-9]{1,18}");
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

    /** A row may not start with '#': that is how the format marks a comment. */
    private static String escTitle(String value) {
        String escaped = esc(value);
        return escaped.startsWith("#") ? "\\h" + escaped.substring(1) : escaped;
    }

    /**
     * Single pass: replacing one escape after another confused a literal "\\p" in
     * a title with an escaped pipe and left the whole library read-only.
     */
    private static String unesc(String value) {
        if (value == null) return "";
        if (value.indexOf('\\') < 0) return value;
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            char next = current == '\\' && i + 1 < value.length() ? value.charAt(i + 1) : 0;
            if (next == 'p') { out.append('|'); i++; }
            else if (next == '\\') { out.append('\\'); i++; }
            else if (next == 'h' && i == 0) { out.append('#'); i++; }
            else out.append(current);
        }
        return out.toString();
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
