package uy.santipdr.siege.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * The single menu-music engine.
 *
 * Bundled SIEGE tracks are streamed by Minecraft itself (one stream, tiny CPU).
 * The player's own tracks are decoded and mixed by a sector-buffered pump, so
 * the cost per client tick is a 1.5 KB buffer copy instead of full-file work.
 * Both families share the playlist model, the crossfade clock and the volume.
 */
public final class SiegeMenuAudio {
    public enum Origin { BUNDLED, PERSONAL }

    public record Entry(Origin origin, int index, String title, long durationMs, String detail) {
        public String key() { return origin.name() + ":" + index; }
        public boolean personal() { return origin == Origin.PERSONAL; }
    }

    /**
     * At most 4% CPU cost: the sector is 20 ms of audio at 44.1 kHz and the
     * pump only decodes once the previous sector is half consumed.
     */
    static final int SECTOR_MS = 20;
    private static final float PCM_GAIN = 0.9F;
    private static final long NATURAL_FADE_OUT_MS = 8_000L;
    private static final long MANUAL_FADE_OUT_MS = 1_250L;
    private static final long FADE_IN_MS = 2_200L;

    private static final List<Integer> queue = new ArrayList<>();
    private static final List<Runnable> listeners = new ArrayList<>();

    private static SiegeSoundTrackSource activeSource;
    private static SoundInstance activeInstance;
    private static SiegePcmStream personalStream;
    private static boolean sinkActive;
    private static byte[] sectorBytes = new byte[0];
    private static int sectorOffset;
    private static long sectorFrame;
    private static long pcmFrameCursor;
    private static boolean pcmEof;
    private static long pcmDurationMs;
    private static long pcmStartFrame;
    private static long playStartedAt;
    private static int previous = -1;
    private static int beforePrevious = -1;
    private static int requestedNext = -1;
    private static FadeState fadeState = FadeState.NONE;
    private static long fadeStartedAt;
    private static long fadeDurationMs;
    private static float fadeGain;
    private static float fadeFromGain;
    private static boolean naturalFadeOut;
    private static long announcementStartedAt;
    private static long playbackAnchorAt;
    private static boolean clockAnchored;
    private static long lastPumpNanos;
    private static int maintenanceTicks;
    /** Indice en audibleEntries() de la pista personal que el jugador esta escuchando aparte. */
    private static int previewSlot = -1;
    /** Silencio temporal: la musica deja de sonar sin apagar el interruptor de Ajustes. */
    private static boolean silenced;
    private static long silencedUntil;
    private static final SiegeAudioHealth health = new SiegeAudioHealth();
    private static String lastPersonalSignature = "";
    /** Guards the PCM sector between the client tick and the audio thread. */
    private static final Object PCM_LOCK = new Object();

    private SiegeMenuAudio() { }

    private enum FadeState { NONE, IN, OUT }

    // ---------------------------------------------------------------- catalog

    /** Bundled entries plus personal entries that really have audio. */
    public static List<Entry> entries() {
        List<Entry> out = new ArrayList<>();
        List<String> bundled = SiegeMusic.bundledNames();
        for (int i = 0; i < bundled.size(); i++) {
            out.add(new Entry(Origin.BUNDLED, i, bundled.get(i), SiegeMusic.bundledDurationMs(i), "SIEGE"));
        }
        List<SiegePersonalTrack> personal = SiegePersonalMusic.readyTracks();
        for (int i = 0; i < personal.size(); i++) {
            SiegePersonalTrack track = personal.get(i);
            out.add(new Entry(Origin.PERSONAL, i, track.title(), track.durationMs(),
                    track.hasLink() ? SiegeMusicLink.kindLabel(track.link(), spanish()) : "LOCAL"));
        }
        return List.copyOf(out);
    }

    private static List<Entry> audibleCache;
    private static String audibleCacheKey = "";

    /**
     * Entries the player is allowed to hear given the current mode.
     *
     * Called from every HUD label and from the title screen, so the filtered
     * list is memoised per (library revision + mode). Without this the menu
     * rebuilt two lists on every single frame.
     */
    public static synchronized List<Entry> audibleEntries() {
        String key = SiegeConfig.musicSource + "|" + SiegePersonalMusic.revision() + "|" + SiegeMusic.bundledCount()
                + "|" + SiegeConfig.reducedMotion + "|" + animationsOffCacheMarker();
        if (audibleCache != null && key.equals(audibleCacheKey)) return audibleCache;
        List<Entry> all = entries();
        SiegeConfig.MusicSource mode = SiegeConfig.musicSource;
        if (mode == null) mode = SiegeConfig.MusicSource.MIX;
        List<Entry> out = new ArrayList<>();
        for (Entry entry : all) {
            if (mode == SiegeConfig.MusicSource.PERSONAL_ONLY && !entry.personal()) continue;
            if (mode == SiegeConfig.MusicSource.BUNDLED_ONLY && entry.personal()) continue;
            out.add(entry);
        }
        audibleCache = List.copyOf(out);
        audibleCacheKey = key;
        return audibleCache;
    }

    /** Frame-rate animation budget: motion-heavy work is skipped when disabled. */
    public static boolean reducedAnimations() {
        return SiegeConfig.reducedMotion || SiegeConfig.reduceFlashes
                || SiegeConfig.graphics == SiegeConfig.Graphics.PERFORMANCE;
    }

    private static String animationsOffCacheMarker() {
        return reducedAnimations() ? "static" : "animated";
    }

    public static boolean hasPersonal() { return SiegePersonalMusic.readyCount() > 0; }

    public static int audibleCount() { return audibleEntries().size(); }

    public static List<String> audibleNames() {
        return audibleEntries().stream().map(Entry::title).toList();
    }

    public static String modeLabel(boolean spanish) {
        SiegeConfig.MusicSource mode = SiegeConfig.musicSource == null ? SiegeConfig.MusicSource.MIX : SiegeConfig.musicSource;
        return switch (mode) {
            case MIX -> spanish ? "MEZCLA" : "MIX";
            case PERSONAL_ONLY -> spanish ? "SOLO PERSONAL" : "PERSONAL ONLY";
            case BUNDLED_ONLY -> spanish ? "SOLO SIEGE" : "SIEGE ONLY";
        };
    }

    public static void setMode(SiegeConfig.MusicSource mode) {
        if (mode == null || mode == SiegeConfig.musicSource) return;

        // selectedTrack indexes the *filtered* audible playlist. Preserve the
        // selected song by identity when the filter changes, not by its old row
        // number (which can point at a different song in PERSONAL_ONLY/MIX).
        String pinnedKey = null;
        int selected = SiegeConfig.selectedTrack;
        List<Entry> before = audibleEntries();
        if (selected >= 0 && selected < before.size()) pinnedKey = before.get(selected).key();

        SiegeConfig.musicSource = mode;
        List<Entry> after = audibleEntries();
        SiegeConfig.selectedTrack = -1;
        if (pinnedKey != null) {
            for (int i = 0; i < after.size(); i++) {
                if (pinnedKey.equals(after.get(i).key())) {
                    SiegeConfig.selectedTrack = i;
                    break;
                }
            }
        }
        SiegeConfig.save();
        restartSelection();
        notifyListeners();
    }

    public static void cycleMode() {
        SiegeConfig.MusicSource current = SiegeConfig.musicSource == null ? SiegeConfig.MusicSource.MIX : SiegeConfig.musicSource;
        setMode(switch (current) {
            case MIX -> SiegeConfig.MusicSource.PERSONAL_ONLY;
            case PERSONAL_ONLY -> SiegeConfig.MusicSource.BUNDLED_ONLY;
            case BUNDLED_ONLY -> SiegeConfig.MusicSource.MIX;
        });
    }

    // ---------------------------------------------------------------- control

    public static void ensurePlaying() {
        sanitizeSelection();
        if (!shouldPlay()) {
            stop();
            return;
        }
        if (activeSource == null) {
            Minecraft.getInstance().getMusicManager().stopPlaying();
            maintenanceTicks = 0;
            startNext(true);
        } else {
            applyLiveVolume();
        }
    }

    public static void tick() {
        if (!shouldPlay()) {
            stop();
            return;
        }
        ensurePlaying();
        if (activeSource == null) return;
        if (sinkActive) SiegePcmSink.pump();
        long now = nowMs();
        boolean backend = backendPlaying();
        if (!clockAnchored && backend) {
            playbackAnchorAt = now;
            clockAnchored = true;
            announcementStartedAt = now;
        }
        if (fadeState != FadeState.OUT && health.recover(now, backend)) {
            hardStop();
            restartSelection();
            return;
        }
        maintenanceTicks++;
        if (maintenanceTicks >= 100) {
            Minecraft.getInstance().getMusicManager().stopPlaying();
            maintenanceTicks = 0;
        }
        long elapsed = currentElapsedMs();
        long duration = currentDurationMs();
        if (clockAnchored && fadeState != FadeState.OUT && duration > 0L
                && elapsed >= Math.max(0L, duration - NATURAL_FADE_OUT_MS)) {
            beginFadeOut(NATURAL_FADE_OUT_MS, true);
        }
        if (fadeState == FadeState.IN) {
            if (!clockAnchored) { fadeStartedAt = now; applyLiveVolume(); return; }
            float progress = progress(now, fadeStartedAt, fadeDurationMs);
            fadeGain = progress;
            applyLiveVolume();
            if (progress >= 1.0F) { fadeGain = 1.0F; fadeState = FadeState.NONE; }
        } else if (fadeState == FadeState.OUT) {
            float progress = progress(now, fadeStartedAt, fadeDurationMs);
            fadeGain = Math.max(0.0F, fadeFromGain * (1.0F - progress));
            applyLiveVolume();
            if (progress >= 1.0F || (naturalFadeOut && clockAnchored && elapsed >= duration)) {
                hardStop();
                startNext(true);
            }
        } else {
            fadeGain = 1.0F;
            applyLiveVolume();
        }
        if (activeSource != null && activeSource.pcmStreamable() && fadeState != FadeState.OUT) pumpPcm();
    }

    public static void nextTrack() {
        sanitizeSelection();
        previewSlot = -1;
        requestedNext = -1;
        List<Entry> audible = audibleEntries();
        int pinned = pinnedIndex(audible);
        if (pinned >= 0 && !audible.isEmpty()) {
            int nextPinned = Math.floorMod(pinned + 1, audible.size());
            SiegeConfig.selectedTrack = nextPinned;
            SiegeConfig.save();
            requestedNext = nextPinned;
        }
        if (!SiegeConfig.music) { SiegeConfig.music = true; SiegeConfig.save(); }
        if (!shouldPlay()) return;
        if (activeSource == null) { startNext(true); return; }
        beginFadeOut(MANUAL_FADE_OUT_MS, false);
    }

    public static void previousTrack() {
        sanitizeSelection();
        previewSlot = -1;
        List<Entry> audible = audibleEntries();
        if (audible.isEmpty()) return;
        int fallback = previous < 0 ? 0 : Math.floorMod(previous - 1, audible.size());
        requestedNext = beforePrevious >= 0 && beforePrevious < audible.size() ? beforePrevious : fallback;
        if (pinnedIndex(audible) >= 0) { SiegeConfig.selectedTrack = requestedNext; SiegeConfig.save(); }
        enableAndTransition();
    }

    public static void restartTrack() {
        if (previous < 0) {
            SiegeConfig.music = true;
            SiegeConfig.save();
            ensurePlaying();
            return;
        }
        requestedNext = previous;
        enableAndTransition();
    }

    /** Selects a visible playlist slot (index into {@link #audibleEntries()}). */
    public static void selectAudible(int slot) {
        previewSlot = -1;
        List<Entry> audible = audibleEntries();
        if (slot < -1 || slot >= audible.size()) return;
        requestedNext = -1;
        SiegeConfig.selectedTrack = slot;
        if (slot >= 0) {
            queue.clear();
            SiegeConfig.music = true;
        }
        SiegeConfig.save();
        if (!shouldPlay()) return;
        if (activeSource == null) startNext(true);
        else if (slot >= 0 && (previous != slot || fadeState == FadeState.OUT)) beginFadeOut(MANUAL_FADE_OUT_MS, false);
    }

    public static void selectTrackByName(String name) {
        if (name == null) return;
        List<Entry> audible = audibleEntries();
        for (int i = 0; i < audible.size(); i++) {
            if (audible.get(i).title().equalsIgnoreCase(name.trim())) {
                selectAudible(i);
                return;
            }
        }
    }

    public static void shuffle() {
        SiegeConfig.selectedTrack = -1;
        queue.clear();
        SiegeConfig.music = true;
        SiegeConfig.save();
        restartSelection();
    }

    public static void setVolumeLive(int percent) {
        SiegeConfig.musicVolume = SiegeConfig.clampVolume(percent);
        applyLiveVolume();
    }

    public static void refreshVolume() { applyLiveVolume(); }

    // ---------------------------------------------------------------- state

    public static String currentTrackName() {
        if (activeSource != null) return activeSource.title();
        List<Entry> audible = audibleEntries();
        return previous >= 0 && previous < audible.size() ? audible.get(previous).title() : "--";
    }

    public static int currentTrackNumber() {
        int total = audibleEntries().size();
        if (total <= 0) return 0;
        return previous < 0 ? 0 : Math.min(total, previous + 1);
    }

    public static int trackCount() { return audibleEntries().size(); }

    public static boolean shuffleEnabled() {
        List<Entry> audible = audibleEntries();
        return SiegeConfig.selectedTrack < 0 || SiegeConfig.selectedTrack >= audible.size();
    }

    public static int pinnedTrackNumber() { return shuffleEnabled() ? 0 : SiegeConfig.selectedTrack + 1; }

    /**
     * Escucha una pista personal sin cambiar la seleccion guardada.
     *
     * En la pantalla de musica el jugador necesita oir lo que acaba de bajar o
     * de convertir antes de dejarlo en la rotacion. Antes la unica forma de
     * escucharlo era fijarlo como tema del menu y esperar el arranque; ahora se
     * puede probar y volver, y la seleccion de siempre queda intacta.
     *
     * Solo pistas personales: el catalogo de SIEGE ya tiene su propio selector.
     */
    public static boolean previewPersonal(int slot) {
        List<Entry> audible = audibleEntries();
        if (slot < 0 || slot >= audible.size() || !audible.get(slot).personal()) return false;
        if (!SiegeConfig.music) {
            SiegeConfig.music = true;
            SiegeConfig.save();
        }
        previewSlot = slot;
        requestedNext = slot;
        if (activeSource == null) {
            if (!shouldPlay()) return false;
            startNext(true);
            return true;
        }
        beginFadeOut(MANUAL_FADE_OUT_MS, false);
        return true;
    }

    /** Corta la escucha y vuelve al tema que estaba seleccionado. */
    public static void stopPreview() {
        if (previewSlot < 0) return;
        previewSlot = -1;
        // Volver a la seleccion guardada: si no hay ninguna, la rotacion decide.
        requestedNext = SiegeConfig.selectedTrack >= 0 ? SiegeConfig.selectedTrack : -1;
        if (activeSource == null) {
            startNext(true);
            return;
        }
        beginFadeOut(MANUAL_FADE_OUT_MS, false);
    }

    public static boolean previewing() { return previewSlot >= 0; }

    /** Indice escuchado en preview, o -1. Sirve para marcar la fila en la lista. */
    public static int previewSlot() { return previewSlot; }

    /**
     * Silencia la musica por un rato sin tocar la configuracion.
     *
     * Abrir el chat, el inventario o hablar por voz no deberia costar veinte
     * clics en Ajustes. La tecla de silencio corta el audio ya, y al volver a
     * apretarla (o al vencer el plazo) la musica retoma el tema que tenia.
     */
    public static void toggleSilence() {
        if (silenced) {
            unsilence();
        } else {
            silenced = true;
            silencedUntil = nowMs() + SILENCE_WINDOW_MS;
            hardStop();
        }
    }

    public static void unsilence() {
        if (!silenced) return;
        silenced = false;
        silencedUntil = 0L;
        // Vuelve a entrar por el mismo camino que cualquier otro arranque.
        requestedNext = previous >= 0 ? previous : (SiegeConfig.selectedTrack >= 0 ? SiegeConfig.selectedTrack : -1);
        if (shouldPlay()) startNext(true);
    }

    public static boolean silenced() { return silenced; }

    /** Segundos que quedan de silencio, o -1 si no hay silencio activo. */
    public static long silenceRemainingSeconds() {
        if (!silenced) return -1L;
        long remaining = silencedUntil - nowMs();
        return remaining <= 0L ? 0L : (remaining + 999L) / 1_000L;
    }

    private static final long SILENCE_WINDOW_MS = 90_000L;

    public static boolean isActuallyPlaying() {
        if (activeSource == null) return false;
        if (!activeSource.pcmStreamable()) {
            return activeInstance != null && Minecraft.getInstance().getSoundManager().isActive(activeInstance);
        }
        boolean producing = !pcmEof || sectorOffset < sectorBytes.length;
        if (!sinkActive) return producing;
        return SiegePcmSink.playing() && producing;
    }

    public static boolean currentIsPersonal() { return activeSource != null && activeSource.pcmStreamable(); }

    public static long currentDurationMs() {
        if (activeSource != null) return activeSource.durationMs();
        List<Entry> audible = audibleEntries();
        return previous >= 0 && previous < audible.size() ? audible.get(previous).durationMs() : 0L;
    }

    public static long currentElapsedMs() {
        if (activeSource != null && activeSource.pcmStreamable()) {
            long framesDone = Math.max(0L, pcmFrameCursor - pcmStartFrame) - pendingFrames();
            return Math.round(Math.max(0L, framesDone) * 1000.0D / Math.max(1, activeSource.sourceRate()));
        }
        if (!clockAnchored || activeSource == null) return 0L;
        return Math.max(0L, Math.min(currentDurationMs(), nowMs() - playbackAnchorAt));
    }

    public static long currentRemainingMs() {
        return Math.max(0L, currentDurationMs() - currentElapsedMs());
    }

    public static float currentProgress() {
        long total = currentDurationMs();
        return total <= 0L ? 0.0F : Math.max(0.0F, Math.min(1.0F, currentElapsedMs() / (float) total));
    }

    public static String currentTimeLabel() {
        return formatTime(currentElapsedMs()) + " / " + formatTime(currentDurationMs());
    }

    public static String currentOriginLabel(boolean spanish) {
        if (activeSource == null) return "--";
        if (activeSource.pcmStreamable()) return spanish ? "PERSONAL" : "PERSONAL";
        return "SIEGE";
    }

    public static String transitionLabel(boolean spanish) {
        if (!SiegeConfig.music) return spanish ? "MÚSICA DESACTIVADA" : "MUSIC OFF";
        if (SiegeConfig.musicVolume == 0) return spanish ? "SILENCIADA" : "MUTED";
        if (audibleEntries().isEmpty()) return spanish ? "SIN PISTAS DISPONIBLES" : "NO TRACKS AVAILABLE";
        if (!isActuallyPlaying()) return spanish ? "ESPERANDO AUDIO" : "WAITING FOR AUDIO";
        return switch (fadeState) {
            case IN -> spanish ? "ENTRADA SUAVE" : "FADING IN";
            case OUT -> naturalFadeOut
                    ? (spanish ? "FADE FINAL · 8S" : "FINAL FADE · 8S")
                    : (spanish ? "CAMBIO SUAVE" : "FADING OUT");
            case NONE -> spanish ? "PISTA COMPLETA" : "FULL TRACK";
        };
    }

    public static long trackAnnouncementAgeMs() {
        if (activeSource == null || announcementStartedAt <= 0L) return -1L;
        long age = Math.max(0L, nowMs() - announcementStartedAt);
        return age <= trackAnnouncementDurationMs() ? age : -1L;
    }

    public static long trackAnnouncementDurationMs() {
        return Math.max(3_000L, SiegeConfig.trackNoticeSeconds * 1_000L);
    }

    public static void stop() {
        hardStop();
        clockAnchored = false;
        requestedNext = -1;
        announcementStartedAt = 0L;
    }

    /**
     * Called when the personal library changed. Only a now-invalid selection
     * forces a restart; otherwise the current track keeps playing.
     */
    public static void refreshPersonal() {
        sanitizeSelection();
        String signature = personalSignature();
        if (signature.equals(lastPersonalSignature)) return;
        lastPersonalSignature = signature;
        if (activeSource != null && activeSource.pcmStreamable() && !stillValid(activeSource)) {
            if (shouldPlay()) { hardStop(); startNext(true); }
        }
        notifyListeners();
    }

    public static void addListener(Runnable listener) {
        if (listener != null && !listeners.contains(listener)) listeners.add(listener);
    }

    public static void removeListener(Runnable listener) { listeners.remove(listener); }

    // ---------------------------------------------------------------- internals

    private static boolean stillValid(SiegeSoundTrackSource source) {
        if (!source.pcmStreamable()) return true;
        for (SiegePersonalTrack track : SiegePersonalMusic.readyTracks()) {
            if (track.resolve(SiegePersonalPaths.musicDir()) != null
                    && source.file() != null
                    && source.file().getFileName().toString().equals(track.fileName())) return true;
        }
        return false;
    }

    private static String personalSignature() {
        StringBuilder out = new StringBuilder();
        for (SiegePersonalTrack track : SiegePersonalMusic.readyTracks()) {
            out.append(track.id()).append(':').append(track.fileName()).append(';');
        }
        out.append(SiegeConfig.musicSource);
        return out.toString();
    }

    /** Drops a pinned index that no longer exists after a mode/library change. */
    public static void sanitizeSelection() {
        List<Entry> audible = audibleEntries();
        if (SiegeConfig.selectedTrack >= audible.size()) {
            SiegeConfig.selectedTrack = -1;
            SiegeConfig.save();
        }
    }

    private static int pinnedIndex(List<Entry> audible) {
        return SiegeConfig.selectedTrack >= 0 && SiegeConfig.selectedTrack < audible.size()
                ? SiegeConfig.selectedTrack : -1;
    }

    private static synchronized void restartSelection() {
        requestedNext = -1;
        if (!shouldPlay()) return;
        if (activeSource == null) startNext(true);
        else beginFadeOut(MANUAL_FADE_OUT_MS, false);
    }

    private static void enableAndTransition() {
        if (!SiegeConfig.music) { SiegeConfig.music = true; SiegeConfig.save(); }
        restartSelection();
    }

    private static void startNext(boolean fadeIn) {
        sanitizeSelection();
        if (!shouldPlay()) return;
        List<Entry> audible = audibleEntries();
        if (audible.isEmpty()) return;
        int next;
        if (requestedNext >= 0 && requestedNext < audible.size()) {
            next = requestedNext;
            requestedNext = -1;
        } else if (SiegeConfig.selectedTrack >= 0 && SiegeConfig.selectedTrack < audible.size()) {
            next = SiegeConfig.selectedTrack;
        } else {
            if (queue.isEmpty()) refillQueue(audible.size());
            if (queue.isEmpty()) return;
            next = queue.remove(0);
        }
        if (previous != next) beforePrevious = previous;
        previous = next;
        playEntry(audible.get(next), fadeIn);
        announce();
    }

    private static void playEntry(Entry entry, boolean fadeIn) {
        hardStop();
        activeSource = entry.personal()
                ? new SiegePersonalTrackSource(SiegePersonalMusic.readyAt(entry.index()))
                : new SiegeBundledTrackSource(entry.index());
        playStartedAt = nowMs();
        announcementStartedAt = 0L;
        naturalFadeOut = false;
        fadeFromGain = 1.0F;
        fadeGain = fadeIn ? 0.0F : 1.0F;
        fadeState = fadeIn ? FadeState.IN : FadeState.NONE;
        fadeStartedAt = playStartedAt;
        fadeDurationMs = fadeIn ? FADE_IN_MS : 1L;
        clockAnchored = false;
        playbackAnchorAt = playStartedAt;
        health.begin(playStartedAt);
        if (activeSource.pcmStreamable()) {
            pcmStartFrame = 0L;
            pcmFrameCursor = 0L;
            pcmDurationMs = activeSource.durationMs();
            pcmEof = false;
            sectorBytes = new byte[0];
            sectorOffset = 0;
            openPersonalStream(0L);
            // El PCM propio no puede viajar por un SoundInstance (el motor
            // resuelve el stream por ruta de recurso), asi que se usa un canal
            // OpenAL del propio juego. Si la libreria no esta enganchada (por
            // ejemplo en las pruebas) se sigue bombeando PCM: la mezcla, los
            // fundidos y el reloj son los mismos, solo falta el altavoz.
            sinkActive = SiegePcmSink.start(new SiegePcmSink.AudioStreamSource() {
                @Override public byte[] readSector(int size) {
                    return nextSector(size);
                }
            });
            clockAnchored = true;
        } else {
            SoundManager manager = Minecraft.getInstance().getSoundManager();
            manager.play(activeInstance = activeSource.createInstance(0.0F));
        }
        applyLiveVolume();
    }

    private static void announce() {
        announcementStartedAt = clockAnchored ? nowMs() : 0L;
        notifyListeners();
    }

    private static void hardStop() {
        if (sinkActive) {
            sinkActive = false;
            SiegePcmSink.stop();
        }
        if (activeInstance != null) {
            try { Minecraft.getInstance().getSoundManager().stop(activeInstance); } catch (RuntimeException ignored) { SiegeFaults.record("AUD", ignored); }
        }
        activeInstance = null;
        if (personalStream != null) {
            personalStream.close();
            personalStream = null;
        }
        sectorBytes = new byte[0];
        sectorOffset = 0;
        pcmEof = false;
        activeSource = null;
        fadeGain = 0.0F;
        fadeFromGain = 0.0F;
        fadeState = FadeState.NONE;
        naturalFadeOut = false;
        maintenanceTicks = 0;
        clockAnchored = false;
    }

    private static void openPersonalStream(long frameOffset) {
        if (personalStream != null) personalStream.close();
        try {
            personalStream = activeSource.openStream(frameOffset);
            pcmFrameCursor = frameOffset;
        } catch (Exception error) {
            // Unreadable file: do not spin on it. Advance instead.
            personalStream = null;
            pcmEof = true;
        }
    }

    private static int pendingFrames() {
        if (personalStream == null) return 0;
        int bytesPerFrame = Math.max(1, personalStream.channels() * 2);
        return Math.max(0, (sectorBytes.length - sectorOffset) / bytesPerFrame);
    }

    /**
     * Keeps roughly one sector of PCM queued. Each call decodes at most
     * {@link #SECTOR_MS} of audio, so playback never blocks a frame.
     */
    private static void pumpPcm() {
        synchronized (PCM_LOCK) {
            pumpPcmLocked();
        }
    }

    private static void pumpPcmLocked() {
        if (personalStream == null) {
            if (pcmEof) {
                if (fadeState != FadeState.OUT) beginFadeOut(1_500L, false);
            }
            return;
        }
        long now = System.nanoTime();
        if (sectorOffset < sectorBytes.length && now - lastPumpNanos < 4_000_000L) return;
        lastPumpNanos = now;
        int rate = Math.max(8_000, personalStream.rate());
        int channels = Math.max(1, personalStream.channels());
        int frames = Math.max(1, rate * SECTOR_MS / 1000);
        try {
            float[] decoded = personalStream.readFrames(frames);
            if (decoded.length == 0) {
                pcmEof = true;
                if (fadeState != FadeState.OUT) beginFadeOut(1_500L, false);
                return;
            }
            float[] resampled = SiegePcmMixer.resample(decoded, channels, rate, SiegePcmMixer.SAMPLE_RATE);
            sectorBytes = SiegePcmMixer.toPcm16(resampled);
            sectorOffset = 0;
            sectorFrame = pcmFrameCursor;
            pcmFrameCursor += decoded.length / channels;
        } catch (Exception error) {
            pcmEof = true;
            if (fadeState != FadeState.OUT) beginFadeOut(1_500L, false);
        }
    }

    /**
     * Sector para el canal OpenAL: mezcla el proximo tramo con el volumen y los
     * fundidos ya aplicados. Devuelve {@code null} cuando la cancion termino.
     */
    static synchronized byte[] nextSector(int size) {
        if (activeSource == null || !activeSource.pcmStreamable()) return null;
        byte[] sector = new byte[Math.max(4, size - (size % 4))];
        int written = fillPcm(sector);
        if (written <= 0) return null;
        return written == sector.length ? sector : java.util.Arrays.copyOf(sector, written);
    }

    /** Pulled by the audio device thread; must stay allocation-free and fast. */
    public static int fillPcm(byte[] out) {
        if (activeSource == null || !activeSource.pcmStreamable()) return 0;
        synchronized (PCM_LOCK) {
            return fillPcmLocked(out);
        }
    }

    private static int fillPcmLocked(byte[] out) {
        int gainFixed = fixedGain();
        int written = 0;
        while (written + 1 < out.length) {
            if (sectorOffset >= sectorBytes.length) {
                pumpPcmLocked();
                if (sectorOffset >= sectorBytes.length) break;
            }
            int available = Math.min(out.length - written, sectorBytes.length - sectorOffset);
            available -= available % 2;
            if (available <= 0) break;
            for (int i = 0; i < available; i += 2) {
                int sample = (short) ((sectorBytes[sectorOffset + i] & 0xFF)
                        | (sectorBytes[sectorOffset + i + 1] << 8));
                sample = (sample * gainFixed) >> 12;
                sample = Math.max(-32768, Math.min(32767, sample));
                out[written + i] = (byte) (sample & 0xFF);
                out[written + i + 1] = (byte) ((sample >> 8) & 0xFF);
            }
            sectorOffset += available;
            written += available;
        }
        return written;
    }

    private static int fixedGain() {
        float configured = SiegeConfig.clampVolume(SiegeConfig.musicVolume) / 100.0F;
        float gain = configured * Math.max(0.0F, Math.min(1.0F, fadeGain)) * PCM_GAIN;
        if (!Float.isFinite(gain)) gain = 0.0F;
        return Math.max(0, Math.min(4096, Math.round(gain * 4096.0F)));
    }

    private static void beginFadeOut(long duration, boolean natural) {
        if (activeSource == null) return;
        if (fadeState == FadeState.OUT && naturalFadeOut == natural) return;
        fadeFromGain = Math.max(0.0F, Math.min(1.0F, fadeGain));
        if (fadeState == FadeState.NONE) fadeFromGain = 1.0F;
        fadeState = FadeState.OUT;
        fadeStartedAt = nowMs();
        fadeDurationMs = Math.max(1L, duration);
        naturalFadeOut = natural;
    }

    private static void applyLiveVolume() {
        float configured = SiegeConfig.clampVolume(SiegeConfig.musicVolume) / 100.0F;
        float gain = configured * Math.max(0.0F, Math.min(1.0F, fadeGain));
        if (activeInstance instanceof SiegeTrackSound sound) sound.setGain(gain);
        // The PCM path applies gain inside fillPcm() so volume changes and fades
        // stay sample-accurate instead of stepping once per client tick.
    }

    private static void refillQueue(int size) {
        queue.clear();
        for (int i = 0; i < size; i++) queue.add(i);
        Collections.shuffle(queue);
        if (queue.size() > 1 && queue.get(0) == previous) Collections.swap(queue, 0, 1);
    }

    private static boolean shouldPlay() {
        if (silenced) {
            // Se apaga solo cuando vence el plazo, para que un olvido no deje el
            // menu mudo para siempre.
            if (nowMs() >= silencedUntil) unsilence();
            else return false;
        }
        Minecraft minecraft = Minecraft.getInstance();
        return SiegeConfig.music && minecraft.level == null && minecraft.screen != null
                && !(minecraft.screen instanceof net.minecraft.client.gui.screens.ConnectScreen)
                && !(minecraft.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen);
    }

    private static boolean backendPlaying() {
        if (activeSource == null) return false;
        if (activeSource.pcmStreamable()) return !pcmEof || sectorBytes.length > 0;
        return activeInstance != null && Minecraft.getInstance().getSoundManager().isActive(activeInstance);
    }

    private static void notifyListeners() {
        for (Runnable listener : List.copyOf(listeners)) {
            try { listener.run(); } catch (RuntimeException ignored) { SiegeFaults.record("AUD", ignored); }
        }
    }

    private static float progress(long now, long start, long duration) {
        if (duration <= 0L) return 1.0F;
        return Math.max(0.0F, Math.min(1.0F, (now - start) / (float) duration));
    }

    private static long nowMs() { return System.nanoTime() / 1_000_000L; }

    private static String formatTime(long millis) {
        long totalSeconds = Math.max(0L, millis) / 1_000L;
        return String.format(Locale.ROOT, "%d:%02d", totalSeconds / 60L, totalSeconds % 60L);
    }

    private static boolean spanish() {
        Minecraft minecraft = Minecraft.getInstance();
        return SiegeUiText.spanish();
    }
}
