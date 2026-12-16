package uy.santipdr.siege.client;

import java.net.URI;
import java.util.Locale;

/**
 * Strict, Minecraft-independent validation for player-supplied music links.
 *
 * SIEGE never downloads anything by itself: this class only decides whether a
 * pasted link is a supported reference that the player's own local toolchain
 * may resolve. Keeping it dependency-free also keeps it unit-testable.
 */
public final class SiegeMusicLink {
    public enum Kind { NONE, YOUTUBE, YOUTUBE_MUSIC, SOUNDCLOUD, OTHER }

    private static final String[] YOUTUBE_HOSTS = {"youtube.com", "www.youtube.com", "m.youtube.com"};
    private static final String[] YOUTUBE_MUSIC_HOSTS = {"music.youtube.com"};
    private static final String[] SOUNDCLOUD_HOSTS = {"soundcloud.com", "www.soundcloud.com",
            "m.soundcloud.com", "on.soundcloud.com", "w.soundcloud.com"};

    private SiegeMusicLink() { }

    public static String normalize(String raw) {
        if (raw == null) return "";
        String value = raw.trim();
        if (value.length() > 512) value = value.substring(0, 512);
        // Reject control characters outright; links are shown in the UI and handed to
        // a local process, so they must never smuggle anything else along.
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < 0x20 || c == 0x7f) return "";
        }
        return value;
    }

    public static boolean isHttpUrl(String raw) {
        String value = normalize(raw);
        if (value.isEmpty()) return false;
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            return ("http".equals(scheme) || "https".equals(scheme)) && host(uri) != null;
        } catch (Exception invalid) {
            return false;
        }
    }

    public static Kind kind(String raw) {
        String value = normalize(raw);
        if (value.isEmpty()) return Kind.NONE;
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!"http".equals(scheme) && !"https".equals(scheme)) return Kind.NONE;
            String host = host(uri);
            if (host == null) return Kind.NONE;
            if (matches(host, YOUTUBE_MUSIC_HOSTS)) return Kind.YOUTUBE_MUSIC;
            if (matches(host, YOUTUBE_HOSTS) || "youtu.be".equals(host)) return Kind.YOUTUBE;
            if (matches(host, SOUNDCLOUD_HOSTS)) return Kind.SOUNDCLOUD;
            return Kind.OTHER;
        } catch (Exception invalid) {
            return Kind.NONE;
        }
    }

    /** Only the two families the player asked for are accepted for import. */
    public static boolean supported(String raw) {
        Kind kind = kind(raw);
        return kind == Kind.YOUTUBE || kind == Kind.YOUTUBE_MUSIC || kind == Kind.SOUNDCLOUD;
    }

    public static String kindLabel(String raw, boolean spanish) {
        return switch (kind(raw)) {
            case YOUTUBE -> "YOUTUBE";
            case YOUTUBE_MUSIC -> spanish ? "YOUTUBE MUSIC" : "YOUTUBE MUSIC";
            case SOUNDCLOUD -> "SOUNDCLOUD";
            case OTHER -> spanish ? "NO COMPATIBLE" : "UNSUPPORTED";
            case NONE -> spanish ? "ENLACE INVÁLIDO" : "INVALID LINK";
        };
    }

    /**
     * Deterministic, filesystem-safe identity for a link. Two pasted variants of
     * the same track (with tracking parameters, mobile host, etc.) share an id.
     *
     * Ojo: no alcanza con tirar la query. En YouTube el tema vive justamente en
     * {@code v=}, asi que dos videos distintos quedaban con el mismo id y el
     * segundo se rechazaba como duplicado. Se conserva el identificador real del
     * tema y se descarta todo lo decorativo (listas, tiempos, utm, etc.).
     */
    public static String linkId(String raw) {
        String value = normalize(raw);
        if (value.isEmpty()) return "";
        String key = value;
        int cut = key.indexOf('#');
        if (cut >= 0) key = key.substring(0, cut);
        String track = trackKey(key);
        if (!track.isEmpty()) {
            // La familia y el tema, nada mas: el mismo video llega como
            // youtu.be/<id>, watch?v=<id> o music.youtube.com/watch?v=<id>.
            Kind kind = kind(key);
            String family = (kind == Kind.YOUTUBE || kind == Kind.YOUTUBE_MUSIC) ? "youtube" : "soundcloud";
            return Integer.toHexString((family + "/" + track).hashCode());
        }
        key = key.toLowerCase(Locale.ROOT).replace("https://", "").replace("http://", "");
        key = key.replace("www.", "").replace("m.", "");
        cut = key.indexOf('?');
        if (cut >= 0) key = key.substring(0, cut);
        return Integer.toHexString(key.hashCode());
    }

    /** El identificador del tema, si el enlace lo trae; vacio si no aplica. */
    private static String trackKey(String link) {
        try {
            URI uri = new URI(link);
            String query = uri.getQuery();
            Kind kind = kind(link);
            if (kind == Kind.YOUTUBE || kind == Kind.YOUTUBE_MUSIC) {
                String id = queryParameter(query, "v");
                if (!id.isEmpty()) return id.toLowerCase(Locale.ROOT);
                String path = uri.getPath() == null ? "" : uri.getPath();
                // youtu.be/<id> — el identificador es el primer segmento del camino.
                String trimmed = path.startsWith("/") ? path.substring(1) : path;
                int slash = trimmed.indexOf('/');
                return (slash >= 0 ? trimmed.substring(0, slash) : trimmed).toLowerCase(Locale.ROOT);
            }
        } catch (Exception ignored) {
            return "";
        }
        return "";
    }

    private static String queryParameter(String query, String name) {
        if (query == null || query.isEmpty()) return "";
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            String key = eq >= 0 ? pair.substring(0, eq) : pair;
            if (key.equalsIgnoreCase(name)) return eq >= 0 ? pair.substring(eq + 1) : "";
        }
        return "";
    }

    private static String host(URI uri) {
        String host = uri.getHost();
        if (host == null) return null;
        host = host.toLowerCase(Locale.ROOT);
        return host.isBlank() ? null : host;
    }

    private static boolean matches(String host, String[] allowed) {
        for (String candidate : allowed) if (candidate.equals(host)) return true;
        return false;
    }
}
