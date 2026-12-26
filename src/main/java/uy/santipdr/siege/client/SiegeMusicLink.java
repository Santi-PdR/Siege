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
        if (value.length() > 512) return ""; // Never turn two different long URLs into the same prefix.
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

    /** Full comparison key, separate from the durable per-track identifier.
     * YouTube video IDs are case-sensitive; only well-known video URL forms
     * are coalesced. Other URLs retain path and query to avoid guessing that
     * distinct private links or playlists refer to the same item.
     */
    public static String linkId(String raw) {
        String value = normalize(raw);
        if (value.isEmpty() || !supported(value)) return "";
        try {
            URI uri = new URI(value);
            String host = host(uri);
            String path = uri.getRawPath() == null ? "" : uri.getRawPath();
            if ((kind(value) == Kind.YOUTUBE || kind(value) == Kind.YOUTUBE_MUSIC)
                    && uri.getPort() < 0 && uri.getRawUserInfo() == null) {
                String video = "";
                boolean watch = "/watch".equals(path) && !"youtu.be".equals(host);
                if ("youtu.be".equals(host) && path.startsWith("/")) {
                    video = path.substring(1);
                } else if (watch) {
                    video = queryParameter(uri.getRawQuery(), "v");
                } else if (path.startsWith("/shorts/") || path.startsWith("/embed/") || path.startsWith("/live/")) {
                    video = path.substring(path.indexOf('/', 1) + 1);
                }
                // Only recognize an unambiguous video path. Never drop a second
                // path segment, duplicate v parameter, playlist, or private token.
                if (video.matches("[A-Za-z0-9_-]+")) {
                    StringBuilder extra = new StringBuilder();
                    String query = uri.getRawQuery();
                    if (query != null) for (String pair : query.split("&", -1)) {
                        int eq = pair.indexOf('=');
                        String key = eq < 0 ? pair : pair.substring(0, eq);
                        if ((watch && "v".equals(key)) || "t".equals(key)
                                || "si".equals(key) || "feature".equals(key)) continue;
                        if (extra.length() > 0) extra.append('&');
                        extra.append(pair);
                    }
                    return "youtube:" + video + (extra.length() == 0 ? "" : "?" + extra)
                            + (uri.getRawFragment() == null ? "" : "#" + uri.getRawFragment());
                }
            }
            String canonicalHost = host;
            if ("www.soundcloud.com".equals(host) || "m.soundcloud.com".equals(host))
                canonicalHost = "soundcloud.com";
            else if ("www.youtube.com".equals(host) || "m.youtube.com".equals(host)
                    || "music.youtube.com".equals(host)) canonicalHost = "youtube.com";
            return "url:" + (uri.getRawUserInfo() == null ? "" : uri.getRawUserInfo() + "@")
                    + canonicalHost + (uri.getPort() < 0 ? "" : ":" + uri.getPort())
                    + path + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery())
                    + (uri.getRawFragment() == null ? "" : "#" + uri.getRawFragment());
        } catch (Exception invalid) {
            return "";
        }
    }

    private static String queryParameter(String query, String name) {
        if (query == null || query.isEmpty()) return "";
        String found = "";
        boolean seen = false;
        for (String pair : query.split("&", -1)) {
            int eq = pair.indexOf('=');
            String key = eq >= 0 ? pair.substring(0, eq) : pair;
            if (!key.equals(name)) continue;
            if (seen) return "";
            seen = true;
            found = eq >= 0 ? pair.substring(eq + 1) : "";
        }
        return found;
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
