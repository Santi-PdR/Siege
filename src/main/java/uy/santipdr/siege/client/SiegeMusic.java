package uy.santipdr.siege.client;

import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.RegistryObject;
import uy.santipdr.siege.SiegeMod;

import java.io.InputStream;
import java.util.List;
import java.util.Properties;

/**
 * Bundled SIEGE soundtrack catalog.
 *
 * This class used to also own playback. Since 5.63 the single playback engine is
 * {@link SiegeMenuAudio}, which mixes bundled tracks with the player's own music.
 * What remains here is the authoritative catalog of packaged tracks, their sound
 * events and measured durations, so nothing else can drift from the JAR contents.
 */
public final class SiegeMusic {
    private record TrackDef(RegistryObject<SoundEvent> sound, String key, String name,
                            long fallbackDurationMs, boolean required) { }

    /**
     * SIEGE 5.60 keeps the five existing approved tracks and accepts exactly two new
     * player-approved songs. The commercial additions only become visible when a
     * prepared OGG master is actually present in the JAR, so incomplete builds never
     * offer a silent/broken menu entry.
     */
    private static final List<TrackDef> ALL_TRACKS = List.of(
            new TrackDef(SiegeMod.TALE_CRUEL_WORLD, "tale_cruel_world", "Tale of a Cruel World", 261_534L, true),
            new TrackDef(SiegeMod.DARKEST_OF_DAYS, "darkest_of_days", "Darkest of Days", 281_934L, true),
            new TrackDef(SiegeMod.KAPTAIN_MUSIC_BOX, "kaptain_music_box", "Kaptain Music Box", 139_969L, true),
            new TrackDef(SiegeMod.HEAVENS_GIFT, "heavens_hell_sent_gift", "Heaven's Hell-Sent Gift", 217_214L, true),
            new TrackDef(SiegeMod.ARC_ENEMY, "arc_enemy", "Arc - Enemy · Potoe", 180_000L, false),
            new TrackDef(SiegeMod.A_STRANGER_I_REMAIN, "a_stranger_i_remain",
                    "A Stranger I Remain (Maniac Agenda Mix)", 145_000L, false),
            new TrackDef(SiegeMod.RECEIVE_YOU_HYPERACTIVE, "receive_you_the_hyperactive",
                    "Receive You The Hyperactive", 288_000L, false)
    );

    private static final List<TrackDef> TRACKS = ALL_TRACKS.stream()
            .filter(track -> track.required() || hasPreparedAudio(track.key()))
            .toList();
    private static final long[] TRACK_DURATIONS_MS = loadDurations();

    public static final long TRACK_ANNOUNCEMENT_MS = 8_500L;

    private SiegeMusic() { }

    private static boolean hasPreparedAudio(String key) {
        return SiegeMusic.class.getClassLoader()
                .getResource("assets/siege/sounds/music/" + key + ".ogg") != null;
    }

    // ------------------------------------------------------------ catalog API

    public static int bundledCount() { return TRACKS.size(); }

    public static List<String> bundledNames() { return TRACKS.stream().map(TrackDef::name).toList(); }

    /** Stable catalog identity; unlike the audible index it survives optional-track availability changes. */
    public static String bundledIdentity(int index) {
        return index < 0 || index >= TRACKS.size() ? "" : TRACKS.get(index).key();
    }

    public static String bundledName(int index) {
        return index < 0 || index >= TRACKS.size() ? "--" : TRACKS.get(index).name();
    }

    public static long bundledDurationMs(int index) {
        return index < 0 || index >= TRACK_DURATIONS_MS.length ? 0L : TRACK_DURATIONS_MS[index];
    }

    public static SoundEvent bundledSound(int index) {
        if (index < 0 || index >= TRACKS.size()) return SoundEvent.createVariableRangeEvent(
                new net.minecraft.resources.ResourceLocation(SiegeMod.MOD_ID, "music.tale_cruel_world"));
        RegistryObject<SoundEvent> sound = TRACKS.get(index).sound();
        if (sound.isPresent()) return sound.get();
        return SoundEvent.createVariableRangeEvent(sound.getId());
    }

    /** Track names the player can currently hear, which is what every surface shows. */
    public static List<String> trackNames() { return SiegeMenuAudio.audibleNames(); }

    private static long[] loadDurations() {
        long[] values = new long[TRACKS.size()];
        for (int i = 0; i < TRACKS.size(); i++) values[i] = TRACKS.get(i).fallbackDurationMs();

        Properties props = new Properties();
        try (InputStream in = SiegeMusic.class.getClassLoader()
                .getResourceAsStream("assets/siege/music_durations.properties")) {
            if (in == null) return values;
            props.load(in);
            for (int i = 0; i < TRACKS.size(); i++) {
                String raw = props.getProperty(TRACKS.get(i).key());
                if (raw == null) continue;
                try {
                    long parsed = Long.parseLong(raw.trim());
                    if (parsed > 1_000L && parsed <= 3_600_000L) values[i] = parsed;
                } catch (NumberFormatException ignored) { SiegeFaults.record("MUS", ignored); }
            }
        } catch (Exception ignored) { SiegeFaults.record("MUS", ignored); }
        return values;
    }

    public static void stop() { SiegeMenuAudio.stop(); }

    /** Kept so existing call sites never fork the engine. */
    public static void ensurePlaying() { SiegeMenuAudio.ensurePlaying(); }

    public static void tick() {
        SiegePersonalMusic.tick();
        SiegeMenuAudio.tick();
    }

    // ------------------------------------------------- playback facade (5.63)
    // Every screen keeps talking to SiegeMusic; the engine itself lives in
    // SiegeMenuAudio. These one-liners exist so navigation and audio never fork.

    /** Keeps the persisted pin valid after the audible list changes size. */
    public static void sanitizeSelection() { SiegeMenuAudio.sanitizeSelection(); }

    public static boolean shuffleEnabled() { return SiegeMenuAudio.shuffleEnabled(); }
    public static int pinnedTrackNumber() { return SiegeMenuAudio.pinnedTrackNumber(); }
    public static boolean musicEnabled() { return SiegeConfig.music; }
    public static void setMusicEnabled(boolean enabled) {
        SiegeConfig.music = enabled;
        SiegeConfig.save();
        SiegeMenuAudio.ensurePlaying();
        SiegeMenuAudio.refreshVolume();
    }
    public static void nextTrack() { SiegeMenuAudio.nextTrack(); }
    public static void previousTrack() { SiegeMenuAudio.previousTrack(); }
    public static void restartTrack() { SiegeMenuAudio.restartTrack(); }
    public static void selectTrack(int index) {
        if (index < 0) { SiegeMenuAudio.shuffle(); return; }
        SiegeMenuAudio.selectAudible(index);
    }
    public static boolean selectTrackByName(String name) {
        return SiegeMenuAudio.selectTrackByName(name);
    }
    public static void setVolumeLive(int percent) { SiegeMenuAudio.setVolumeLive(percent); }
    public static void refreshVolume() { SiegeMenuAudio.refreshVolume(); }
    public static String currentTrackName() { return SiegeMenuAudio.currentTrackName(); }
    public static int currentTrackNumber() { return SiegeMenuAudio.currentTrackNumber(); }
    public static float currentProgress() { return SiegeMenuAudio.currentProgress(); }
    public static long currentElapsedMs() { return SiegeMenuAudio.currentElapsedMs(); }
    public static long currentDurationMs() { return SiegeMenuAudio.currentDurationMs(); }
    public static long currentRemainingMs() { return SiegeMenuAudio.currentRemainingMs(); }
    public static String currentTimeLabel() { return SiegeMenuAudio.currentTimeLabel(); }
    /** Las próximas pistas de la cola, para mostrarlas en la sala. */
    public static List<String> upcomingNames(int count) { return SiegeMenuAudio.upcomingNames(count); }

    public static boolean isActuallyPlaying() { return SiegeMenuAudio.isActuallyPlaying(); }
    public static String transitionLabel(boolean spanish) { return SiegeMenuAudio.transitionLabel(spanish); }
    public static long trackAnnouncementAgeMs() { return SiegeMenuAudio.trackAnnouncementAgeMs(); }
    public static long trackAnnouncementDurationMs() { return SiegeMenuAudio.trackAnnouncementDurationMs(); }
    public static int trackCount() { return SiegeMenuAudio.trackCount(); }
}
