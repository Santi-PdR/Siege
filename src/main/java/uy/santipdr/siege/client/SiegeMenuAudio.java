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

    public record Entry(Origin origin, int index, String title, long durationMs, String detail, String identity) {
        /** Stable identity survives playlist reorder; index remains the current audible slot. */
        public String key() {
            String stable = identity == null || identity.isBlank() ? Integer.toString(index) : identity;
            return origin.name() + ":" + stable;
        }
        public boolean personal() { return origin == Origin.PERSONAL; }
    }

    /** Snapshot used by library mutations to keep a pinned song attached to its identity. */
    public record SelectionAnchor(SiegeConfig.MusicSource mode, String key, boolean pinned) { }

    /**
     * Four 50 ms sectors give the engine roughly 200 ms of queued audio,
     * reducing starvation on 50 ms client ticks without seconds of gain lag.
     * Actual continuity still depends on device and scheduling and needs testing.
     */
    static final int SECTOR_MS = 50;
    private static final float PCM_GAIN = 0.9F;
    private static final long NATURAL_FADE_OUT_MS = 8_000L;
    private static final long MANUAL_FADE_OUT_MS = 1_250L;
    private static final long FADE_IN_MS = 2_200L;

    private static final List<String> queue = new ArrayList<>();
    private static final List<Runnable> listeners = new ArrayList<>();
    /** Pico medido del ultimo bloque propio, para el medidor de la sala. */
    private static volatile float meterPeak;
    private static volatile long meterPeakAtMs;
    /** Ganancia de salida realmente aplicada (volumen x fundido x atenuacion). */
    private static volatile float outputGain;

    private static SiegeSoundTrackSource activeSource;
    private static String activeEntryKey = "";
    private static SoundInstance activeInstance;
    private static SiegePcmStream personalStream;
    private static boolean sinkActive;
    private static byte[] sectorBytes = new byte[0];
    private static int sectorOffset;
    private static long sectorFrame;
    private static long pcmFrameCursor;
    private static volatile boolean pcmEof;
    private static long pcmDurationMs;
    private static long pcmStartFrame;
    private static long playStartedAt;
    private static int requestedNext = -1;
    private static String requestedNextKey = "";
    private static String previousKey = "", beforePreviousKey = "";
    /**
     * Atenuacion mientras hay un dialogo del juego encima: la musica no compite
     * con la pregunta. Se aplica con una rampa corta para que no se note el salto.
     */
    private static final float DUCK_GAIN = 0.32F;
    private static volatile float duckTarget = 1.0F;
    private static float duckLevel = 1.0F;
    private static FadeState fadeState = FadeState.NONE;
    private static long fadeStartedAt;
    private static long fadeDurationMs;
    private static volatile float fadeGain;
    private static volatile int pcmFixedGain;
    private static float fadeFromGain;
    private static boolean naturalFadeOut;
    private static long announcementStartedAt;
    private static long playbackAnchorAt;
    private static boolean clockAnchored;
    private static int maintenanceTicks;
    /** Stable identity of the personal track requested for preview. */
    private static String previewKey = "";
    /** Silencio temporal: la musica deja de sonar sin apagar el interruptor de Ajustes. */
    private static boolean silenced;
    private static String silencedEntryKey = "";
    private static long silencedUntil;
    private static final SiegeAudioHealth health = new SiegeAudioHealth();
    private static String lastPersonalSignature = "";
    private static boolean pinIdentityAmbiguous;
    /** Guards the PCM sector between the client tick and the audio thread. */
    private static final Object PCM_LOCK = new Object();
    private static long pcmGeneration;
    /** Lleva la fase del remuestreo de un tramo al siguiente; nace con cada flujo. */
    private static SiegePcmMixer.Resampler pcmResampler;
    /** Ultima ganancia entregada al canal, para que un fundido no avance a escalones. */
    private static int pcmDeliveredGain = -1;

    private SiegeMenuAudio() { }

    private enum FadeState { NONE, IN, OUT }

    // ---------------------------------------------------------------- catalog

    /** Bundled entries plus personal entries that really have audio. */
    public static List<Entry> entries() {
        List<Entry> out = new ArrayList<>();
        List<String> bundled = SiegeMusic.bundledNames();
        for (int i = 0; i < bundled.size(); i++) {
            out.add(new Entry(Origin.BUNDLED, i, bundled.get(i), SiegeMusic.bundledDurationMs(i), "SIEGE",
                    "track:" + SiegeMusic.bundledIdentity(i)));
        }
        List<SiegePersonalTrack> personal = SiegePersonalMusic.readyTracks();
        for (int i = 0; i < personal.size(); i++) {
            SiegePersonalTrack track = personal.get(i);
            out.add(new Entry(Origin.PERSONAL, i, track.title(), track.durationMs(),
                    track.hasLink() ? SiegeMusicLink.kindLabel(track.link(), spanish()) : "LOCAL", track.id()));
        }
        return List.copyOf(out);
    }

    private static List<Entry> audibleCache;
    private static String audibleCacheKey = "";
    private static long audibleCacheRevision = -1L;
    private static SiegeConfig.MusicSource audibleCacheMode;

    /**
     * Entries the player is allowed to hear given the current mode.
     *
     * Called from every HUD label and from the title screen, so the filtered
     * list is memoised per (library revision + mode). Without this the menu
     * rebuilt two lists on every single frame.
     */
    public static synchronized List<Entry> audibleEntries() {
        SiegeConfig.MusicSource mode = SiegeConfig.musicSource == null
                ? SiegeConfig.MusicSource.MIX : SiegeConfig.musicSource;
        long revision = SiegePersonalMusic.revision();
        String key = mode + "|" + revision + "|" + SiegeMusic.bundledCount()
                + "|" + SiegeConfig.reducedMotion + "|" + animationsOffCacheMarker();
        if (audibleCache != null && key.equals(audibleCacheKey)) return audibleCache;
        List<Entry> all = entries();
        List<Entry> out = new ArrayList<>();
        for (Entry entry : all) {
            if (mode == SiegeConfig.MusicSource.PERSONAL_ONLY && !entry.personal()) continue;
            if (mode == SiegeConfig.MusicSource.BUNDLED_ONLY && entry.personal()) continue;
            out.add(entry);
        }
        audibleCache = List.copyOf(out);
        audibleCacheKey = key;
        audibleCacheRevision = revision;
        audibleCacheMode = mode;
        return audibleCache;
    }

    /** Frame-rate animation budget: motion-heavy work is skipped when disabled. */
    public static boolean reducedAnimations() {
        return SiegeConfig.reducedMotion || SiegeConfig.reduceFlashes;
    }

    private static String animationsOffCacheMarker() {
        return reducedAnimations() ? "static" : "animated";
    }

    /** Snapshot for callers that already synchronize UI/audio refreshes. */
    public static synchronized SelectionAnchor anchorSelection() {
        SiegeConfig.MusicSource mode = SiegeConfig.musicSource == null
                ? SiegeConfig.MusicSource.MIX : SiegeConfig.musicSource;
        String key = SiegeConfig.selectedTrackKey;
        return new SelectionAnchor(mode, key == null ? "" : key, key != null && !key.isEmpty());
    }

    /** Resolve the persisted key again; never infer a key from a stale slot. */
    public static synchronized void remapSelection(SelectionAnchor anchor) {
        sanitizeSelection();
    }

    private static int uniqueIndex(List<Entry> entries, String key) {
        if (key == null || key.isEmpty()) return -1;
        int found = -1;
        for (int i = 0; i < entries.size(); i++) if (key.equals(entries.get(i).key())) {
            if (found >= 0) return -2;
            found = i;
        }
        return found;
    }

    /** Explain why a saved selection cannot safely be resolved. */
    public static String selectionWarning(boolean spanish) {
        String key = SiegeConfig.selectedTrackKey;
        if (!SiegeConfig.lastSaveSucceeded) return spanish ? "No se pudieron guardar los ajustes."
                : "Settings could not be saved.";
        if (pinIdentityAmbiguous) return spanish ? "Identidad musical duplicada o incompleta; no se fijó la pista."
                : "Duplicate or incomplete music identity; track was not pinned.";
        if (key == null) return spanish ? "Selección antigua sin identidad: vuelve a elegir la pista."
                : "Legacy selection has no identity: select the track again.";
        if (key.isEmpty()) return "";
        int index = uniqueIndex(audibleEntries(), key);
        if (index == -2) return spanish ? "Identidad musical duplicada; selección desactivada."
                : "Duplicate music identity; selection disabled.";
        if (index < 0) return spanish ? "Pista fijada no disponible en este modo."
                : "Pinned track unavailable in this mode.";
        return "";
    }

    private static boolean pin(List<Entry> entries, int slot) {
        if (slot < 0) {
            pinIdentityAmbiguous = false;
            SiegeConfig.selectedTrackKey = "";
            SiegeConfig.legacySelectedTrack = -1;
            SiegeConfig.selectedTrack = -1;
            return true;
        }
        if (slot >= entries.size()) return false;
        String key = entries.get(slot).key();
        if (entries.get(slot).identity() == null || entries.get(slot).identity().isBlank()
                || uniqueIndex(entries, key) != slot) {
            pinIdentityAmbiguous = true;
            return false;
        }
        pinIdentityAmbiguous = false;
        SiegeConfig.selectedTrackKey = key;
        SiegeConfig.legacySelectedTrack = -1;
        SiegeConfig.selectedTrack = slot;
        return true;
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

        SiegeConfig.MusicSource previousMode = SiegeConfig.musicSource;
        SiegeConfig.musicSource = mode;
        sanitizeSelection();
        SiegeConfig.save();
        if (!SiegeConfig.lastSaveSucceeded) {
            SiegeConfig.musicSource = previousMode;
            sanitizeSelection();
            notifyListeners();
            return;
        }
        clearPreview();
        queue.clear();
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
        easeDuck();
        ensurePlaying();
        if (activeSource == null) return;
        if (sinkActive) SiegePcmSink.pump();
        if (pcmEof && activeSource.pcmStreamable() && fadeState != FadeState.OUT)
            beginFadeOut(1_500L, false);
        long now = nowMs();
        boolean backend = backendPlaying();
        if (!clockAnchored && backend) {
            playbackAnchorAt = now;
            clockAnchored = true;
            announcementStartedAt = now;
        }
        if (fadeState != FadeState.OUT && health.recover(now, backend)) {
            // Retry the same durable identity, not the next shuffle slot. Keep
            // the health budget across retries so a dead backend stays bounded.
            String retryKey = activeEntryKey;
            hardStop();
            List<Entry> candidates = audibleEntries();
            int retry = uniqueIndex(candidates, retryKey);
            if (retry >= 0) {
                previousKey = retryKey;
                if (playEntry(candidates.get(retry), true, true)) announce();
            }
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
        if (activeSource != null && activeSource.pcmStreamable() && sinkActive && fadeState != FadeState.OUT) pumpPcm();
    }

    public static void nextTrack() {
        sanitizeSelection();
        clearPreview();
        clearRequestedNext();
        List<Entry> audible = audibleEntries();
        int pinned = pinnedIndex(audible);
        if (pinned >= 0 && !audible.isEmpty()) {
            int nextPinned = Math.floorMod(pinned + 1, audible.size());
            if (!pin(audible, nextPinned)) return;
            SiegeConfig.save();
            requestNext(audible, nextPinned);
        }
        if (!SiegeConfig.music) { SiegeConfig.music = true; SiegeConfig.save(); }
        if (!shouldPlay()) return;
        if (activeSource == null) { startNext(true); return; }
        beginFadeOut(MANUAL_FADE_OUT_MS, false);
    }

    public static void previousTrack() {
        sanitizeSelection();
        clearPreview();
        List<Entry> audible = audibleEntries();
        if (audible.isEmpty()) return;
        int previousSlot = uniqueIndex(audible, activeEntryKey);
        if (previousSlot < 0) previousSlot = uniqueIndex(audible, previousKey);
        int remembered = uniqueIndex(audible, beforePreviousKey);
        int fallback = previousSlot < 0 ? 0 : Math.floorMod(previousSlot - 1, audible.size());
        requestNext(audible, remembered >= 0 ? remembered : fallback);
        if (pinnedIndex(audible) >= 0) { if (!pin(audible, requestedNext)) return; SiegeConfig.save(); }
        enableAndTransition();
    }

    public static void restartTrack() {
        if (activeEntryKey.isEmpty() && previousKey.isEmpty()) {
            SiegeConfig.music = true;
            SiegeConfig.save();
            ensurePlaying();
            return;
        }
        List<Entry> audible = audibleEntries();
        int current = uniqueIndex(audible, activeEntryKey);
        if (current < 0) current = uniqueIndex(audible, previousKey);
        if (current < 0) return;
        requestNext(audible, current);
        enableAndTransition();
    }

    /** Selects a visible playlist slot (index into {@link #audibleEntries()}). */
    public static boolean selectAudible(int slot) {
        List<Entry> audible = audibleEntries();
        if (slot < -1 || slot >= audible.size()) return false;
        String oldKey = SiegeConfig.selectedTrackKey;
        int oldSlot = SiegeConfig.selectedTrack;
        int oldLegacy = SiegeConfig.legacySelectedTrack;
        boolean oldMusic = SiegeConfig.music;
        if (!pin(audible, slot)) return false;
        if (slot >= 0) SiegeConfig.music = true;
        SiegeConfig.save();
        if (!SiegeConfig.lastSaveSucceeded) {
            SiegeConfig.selectedTrackKey = oldKey;
            SiegeConfig.selectedTrack = oldSlot;
            SiegeConfig.legacySelectedTrack = oldLegacy;
            SiegeConfig.music = oldMusic;
            return false;
        }
        clearPreview();
        clearRequestedNext();
        if (slot >= 0) queue.clear();
        if (shouldPlay()) {
            if (activeSource == null) startNext(true);
            else if (slot >= 0 && (!audible.get(slot).key().equals(activeEntryKey) || fadeState == FadeState.OUT))
                beginFadeOut(MANUAL_FADE_OUT_MS, false);
        }
        return true;
    }

    public static boolean selectTrackByName(String name) {
        if (name == null) return false;
        List<Entry> audible = audibleEntries();
        int found = -1;
        for (int i = 0; i < audible.size(); i++) if (audible.get(i).title().equalsIgnoreCase(name.trim())) {
            if (found >= 0) { pinIdentityAmbiguous = true; return false; }
            found = i;
        }
        return found >= 0 && selectAudible(found);
    }

    public static void shuffle() {
        String oldKey = SiegeConfig.selectedTrackKey;
        int oldSlot = SiegeConfig.selectedTrack;
        int oldLegacy = SiegeConfig.legacySelectedTrack;
        boolean oldMusic = SiegeConfig.music;
        pin(audibleEntries(), -1);
        SiegeConfig.music = true;
        SiegeConfig.save();
        if (!SiegeConfig.lastSaveSucceeded) {
            SiegeConfig.selectedTrackKey = oldKey;
            SiegeConfig.selectedTrack = oldSlot;
            SiegeConfig.legacySelectedTrack = oldLegacy;
            SiegeConfig.music = oldMusic;
            return;
        }
        clearPreview();
        queue.clear();
        restartSelection();
    }

    public static void setVolumeLive(int percent) {
        SiegeConfig.musicVolume = SiegeConfig.clampVolume(percent);
        applyLiveVolume();
    }

    public static void refreshVolume() { applyLiveVolume(); }

    // ---------------------------------------------------------------- state

    public static String currentTrackName() {
        return activeSource != null ? activeSource.title() : "--";
    }

    public static int currentTrackNumber() {
        if (activeSource == null) return 0;
        int current = uniqueIndex(audibleEntries(), activeEntryKey);
        return current < 0 ? 0 : current + 1;
    }

    public static int trackCount() { return audibleEntries().size(); }

    public static boolean shuffleEnabled() {
        sanitizeSelection();
        return SiegeConfig.selectedTrack < 0;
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
        return previewPersonal(audibleEntries(), slot);
    }

    public static boolean previewPersonalById(String trackId) {
        List<Entry> audible = audibleEntries();
        int slot = uniqueIndex(audible, "PERSONAL:" + trackId);
        return previewPersonal(audible, slot);
    }

    private static boolean previewPersonal(List<Entry> audible, int slot) {
        if (slot < 0 || slot >= audible.size() || !audible.get(slot).personal()) return false;
        if (!SiegeConfig.music) {
            SiegeConfig.music = true;
            SiegeConfig.save();
            if (!SiegeConfig.lastSaveSucceeded) { SiegeConfig.music = false; return false; }
        }
        previewKey = audible.get(slot).key();
        requestNext(audible, slot);
        if (activeSource == null) {
            if (!shouldPlay()) { clearPreview(); clearRequestedNext(); return false; }
            startNext(true);
            if (activeSource == null) { clearPreview(); clearRequestedNext(); return false; }
            return true;
        }
        beginFadeOut(MANUAL_FADE_OUT_MS, false);
        return true;
    }

    /** Corta la escucha y vuelve al tema que estaba seleccionado. */
    public static void stopPreview() {
        if (previewKey.isEmpty()) return;
        clearPreview();
        // Volver a la seleccion guardada: si no hay ninguna, la rotacion decide.
        requestNext(audibleEntries(), SiegeConfig.selectedTrack);
        if (activeSource == null) {
            startNext(true);
            return;
        }
        beginFadeOut(MANUAL_FADE_OUT_MS, false);
    }

    public static boolean previewing() { return !previewKey.isEmpty(); }

    /** The slot is a transient projection of the stable preview identity. */
    public static int previewSlot() { return uniqueIndex(audibleEntries(), previewKey); }
    public static boolean previewingPersonal(String id) { return ("PERSONAL:" + id).equals(previewKey); }
    public static boolean currentPersonal(String id) { return ("PERSONAL:" + id).equals(activeEntryKey); }

    private static void clearPreview() { previewKey = ""; }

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
            silencedEntryKey = activeEntryKey;
            silencedUntil = nowMs() + SILENCE_WINDOW_MS;
            hardStop();
        }
    }

    public static void unsilence() {
        if (!silenced) return;
        silenced = false;
        silencedUntil = 0L;
        // Vuelve a entrar por el mismo camino que cualquier otro arranque.
        List<Entry> audible = audibleEntries();
        int resume = uniqueIndex(audible, silencedEntryKey);
        silencedEntryKey = "";
        requestNext(audible, resume >= 0 ? resume : pinnedIndex(audible));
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
        if (activeSource == null || SiegeConfig.musicVolume <= 0
                || Minecraft.getInstance().options.getSoundSourceVolume(net.minecraft.sounds.SoundSource.MASTER) <= 0.0F)
            return false;
        if (!activeSource.pcmStreamable()) {
            return fadeGain > 0.0F && activeInstance != null
                    && Minecraft.getInstance().getSoundManager().isActive(activeInstance);
        }
        // The backend can still drain queued buffers after the decoder reaches EOF.
        // This is observed source state, not a guarantee that speakers are audible.
        return sinkActive && pcmFixedGain > 0 && SiegePcmSink.playing();
    }

    public static boolean currentIsPersonal() { return activeSource != null && activeSource.pcmStreamable(); }

    public static long currentDurationMs() {
        return activeSource != null ? activeSource.durationMs() : 0L;
    }

    public static long currentElapsedMs() {
        if (activeSource != null && activeSource.pcmStreamable()) {
            if (!sinkActive || !clockAnchored) return 0L;
            synchronized (PCM_LOCK) {
                long framesDone = Math.max(0L, pcmFrameCursor - pcmStartFrame) - pendingFrames();
                int sourceRate = personalStream == null ? activeSource.sourceRate() : personalStream.rate();
                return Math.round(Math.max(0L, framesDone) * 1000.0D / Math.max(1, sourceRate));
            }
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
        clearRequestedNext();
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
        // Queued slots came from the previous projection; never let a late
        // transition play whatever now occupies an old index.
        queue.clear();
        clearRequestedNext();
        clearPreview();
        previousKey = beforePreviousKey = "";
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
            // Two entries can refer to the same file. Removing the active
            // identity must not make a different entry inherit its playback.
            if (!("PERSONAL:" + track.id()).equals(activeEntryKey)) continue;
            java.nio.file.Path resolved = track.resolve(SiegePersonalPaths.musicDir());
            try {
                if (resolved != null && source.file() != null
                        && java.nio.file.Files.isSameFile(resolved, source.file())) return true;
            } catch (java.io.IOException | SecurityException ignored) { /* File disappeared. */ }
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

    /** Derive the runtime slot from the durable key, without selecting a substitute. */
    public static void sanitizeSelection() {
        List<Entry> audible = audibleEntries();
        // The pin's numeric slot is transient; requested transitions have their
        // own stable key and must not be discarded just because this slot shrank.
        if (SiegeConfig.selectedTrack >= audible.size()) {
            SiegeConfig.selectedTrack = -1;
        }
        int index = uniqueIndex(audible, SiegeConfig.selectedTrackKey);
        SiegeConfig.selectedTrack = index >= 0 ? index : -1;
    }

    private static int pinnedIndex(List<Entry> audible) {
        int index = uniqueIndex(audible, SiegeConfig.selectedTrackKey);
        return index >= 0 ? index : -1;
    }

    private static synchronized void restartSelection() {
        clearRequestedNext();
        if (!shouldPlay()) return;
        if (activeSource == null) startNext(true);
        else beginFadeOut(MANUAL_FADE_OUT_MS, false);
    }

    private static void enableAndTransition() {
        if (!SiegeConfig.music) { SiegeConfig.music = true; SiegeConfig.save(); }
        // Unlike changing mode, Previous/Restart already chose a target.
        if (!shouldPlay()) return;
        if (activeSource == null) startNext(true);
        else beginFadeOut(MANUAL_FADE_OUT_MS, false);
    }

    private static void requestNext(List<Entry> audible, int slot) {
        requestedNext = slot >= 0 && slot < audible.size() ? slot : -1;
        requestedNextKey = requestedNext < 0 ? "" : audible.get(requestedNext).key();
    }

    private static void clearRequestedNext() {
        requestedNext = -1;
        requestedNextKey = "";
    }

    private static void startNext(boolean fadeIn) {
        sanitizeSelection();
        if (!shouldPlay()) return;
        List<Entry> audible = audibleEntries();
        if (audible.isEmpty()) return;
        int next;
        if (requestedNext >= 0) {
            next = uniqueIndex(audible, requestedNextKey);
            clearRequestedNext();
            if (next < 0) { clearPreview(); return; }
        } else if (SiegeConfig.selectedTrack >= 0 && SiegeConfig.selectedTrack < audible.size()) {
            next = SiegeConfig.selectedTrack;
        } else {
            if (queue.isEmpty()) refillQueue(audible);
            next = -1;
            while (next < 0 && !queue.isEmpty()) next = uniqueIndex(audible, queue.remove(0));
            if (next < 0) return;
        }
        String nextKey = audible.get(next).key();
        if (!nextKey.equals(previousKey)) {
            beforePreviousKey = previousKey;
        }
        previousKey = nextKey;
        if (playEntry(audible.get(next), fadeIn, false)) announce();
    }

    private static boolean playEntry(Entry entry, boolean fadeIn, boolean recovering) {
        hardStop();
        if (entry.personal()) {
            SiegePersonalTrack track = SiegePersonalMusic.readyAt(entry.index());
            if (track == null || !track.id().equals(entry.identity())) {
                // The projection changed between selection and opening. Never
                // play whatever happened to move into the old numeric slot.
                invalidatePersonalProjection();
                return false;
            }
            SiegePersonalTrackSource source = new SiegePersonalTrackSource(track);
            if (!source.pcmStreamable()) {
                // The file disappeared after the ready-list snapshot. This is
                // a personal PCM source, not a bundled SoundInstance source.
                invalidatePersonalProjection();
                SiegeFaults.record("AUD", "personal track is no longer available: " + entry.title());
                return false;
            }
            activeSource = source;
        } else {
            activeSource = new SiegeBundledTrackSource(entry.index());
        }
        activeEntryKey = entry.key();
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
        if (!recovering) health.begin(playStartedAt);
        if (activeSource.pcmStreamable()) {
            final long generation;
            synchronized (PCM_LOCK) {
                generation = ++pcmGeneration;
                pcmStartFrame = 0L;
                pcmFrameCursor = 0L;
                pcmDurationMs = activeSource.durationMs();
                pcmEof = false;
                sectorBytes = new byte[0];
                sectorOffset = 0;
                openPersonalStream(0L);
            }
            if (personalStream == null) {
                // The file can vanish or become unreadable after it was listed.
                hardStop();
                invalidatePersonalProjection();
                SiegeFaults.record("AUD", "unable to open personal track: " + entry.title());
                return false;
            }
            // Publish gain before the audio executor can pull the first buffer.
            applyLiveVolume();
            // El PCM propio necesita un canal OpenAL del juego; sin ese canal
            // no se debe anunciar reproducción ni avanzar un reloj ficticio.
            sinkActive = SiegePcmSink.start(new SiegePcmSink.AudioStreamSource() {
                @Override public byte[] readSector(int size) {
                    return nextSector(size, generation);
                }
            });
            clockAnchored = sinkActive && SiegePcmSink.playing();
            if (!sinkActive) {
                // Retain the identity for bounded backend recovery, but never
                // announce a track that could not acquire an output channel.
                SiegeFaults.record("AUD", "personal audio output unavailable: " + entry.title());
                return false;
            }
        } else {
            SoundManager manager = Minecraft.getInstance().getSoundManager();
            manager.play(activeInstance = activeSource.createInstance(0.0F));
        }
        applyLiveVolume();
        return true;
    }

    private static void invalidatePersonalProjection() {
        SiegePersonalMusic.invalidateReadyTracks();
        audibleCache = null;
        queue.clear();
        clearRequestedNext();
        clearPreview();
        previousKey = beforePreviousKey = "";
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
        synchronized (PCM_LOCK) {
            // An older handle may still have an enqueued read after a track switch.
            ++pcmGeneration;
            if (personalStream != null) {
                personalStream.close();
                personalStream = null;
            }
            sectorBytes = new byte[0];
            sectorOffset = 0;
            pcmEof = false;
        }
        activeSource = null;
        activeEntryKey = "";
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
            pcmResampler = null;
            pcmDeliveredGain = -1;
            personalStream = activeSource.openStream(frameOffset);
            pcmFrameCursor = frameOffset;
        } catch (Exception error) {
            // Unreadable file: do not spin on it. Advance instead, but leave a trace
            // for the inspection report: a silently skipped track looked like a bug.
            SiegeFaults.record("PCM", error);
            personalStream = null;
            pcmEof = true;
        }
    }

    private static int pendingFrames() {
        if (personalStream == null) return 0;
        // sectorBytes is always resampled stereo PCM16, even for a mono or
        // non-44.1 kHz source. Convert queued output frames back to source frames.
        int bytesPerOutputFrame = SiegePcmMixer.CHANNELS * 2;
        int pendingOutput = Math.max(0, (sectorBytes.length - sectorOffset) / bytesPerOutputFrame);
        return (int)Math.ceil(pendingOutput * (double)personalStream.rate() / SiegePcmMixer.SAMPLE_RATE);
    }

    /**
     * Keeps roughly one decoded sector ready. Each call decodes at most
     * {@link #SECTOR_MS} of audio; file I/O may still delay the calling thread.
     */
    private static void pumpPcm() {
        synchronized (PCM_LOCK) {
            pumpPcmLocked();
        }
    }

    private static void pumpPcmLocked() {
        if (personalStream == null) return;
        // A client tick may arrive before the audio channel consumed this
        // sector. Never overwrite its unread frames, regardless of tick timing.
        if (sectorOffset < sectorBytes.length) return;
        int rate = Math.max(8_000, personalStream.rate());
        int channels = Math.max(1, personalStream.channels());
        int frames = Math.max(1, rate * SECTOR_MS / 1000);
        try {
            float[] decoded = personalStream.readFrames(frames);
            if (decoded.length == 0) {
                pcmEof = true;
                return;
            }
            // OpenAL's custom SIEGE stream is always stereo. Mono WAVs are
            // duplicated to dual-mono before resampling; writing mono samples
            // into this stream interleaved L/R at half the frame rate.
            float[] stereo = SiegePcmMixer.toStereo(decoded, channels);
            if (stereo.length == 0) throw new java.io.IOException("Unsupported channel layout");
            if (pcmResampler == null)
                pcmResampler = new SiegePcmMixer.Resampler(SiegePcmMixer.CHANNELS, rate, SiegePcmMixer.SAMPLE_RATE);
            float[] resampled = pcmResampler.process(stereo);
            // Medir la senal antes de convertirla: es el unico punto donde el mod
            // tiene las muestras en la mano, sin adivinar por el canal del juego.
            float peak = SiegePcmMixer.peak(resampled);
            if (peak > 0.002F) { meterPeak = peak; meterPeakAtMs = nowMs(); }
            sectorBytes = SiegePcmMixer.toPcm16(resampled);
            sectorOffset = 0;
            sectorFrame = pcmFrameCursor;
            pcmFrameCursor += decoded.length / channels;
        } catch (Exception error) {
            // Decoding errors otherwise look exactly like a normal end of file.
            // Log once: stop retrying this stream until it is opened again.
            SiegeFaults.record("PCM", error);
            personalStream.close();
            personalStream = null;
            pcmEof = true;
        }
    }

    /**
     * Sector para el canal OpenAL: mezcla el proximo tramo con el volumen y los
     * fundidos ya aplicados. Devuelve {@code null} cuando la cancion termino.
     */
    static byte[] nextSector(int size) {
        synchronized (PCM_LOCK) { return nextSectorLocked(size, pcmGeneration); }
    }

    private static byte[] nextSector(int size, long generation) {
        synchronized (PCM_LOCK) { return nextSectorLocked(size, generation); }
    }

    private static byte[] nextSectorLocked(int size, long generation) {
        if (generation != pcmGeneration || activeSource == null || !activeSource.pcmStreamable()) return null;
        // Minecraft asks for one second per buffer and initially queues four.
        // Supply short complete frames instead, limiting queued latency and
        // preventing several seconds from being mixed at the initial fade gain.
        int limit = SiegePcmMixer.SAMPLE_RATE * SiegePcmMixer.CHANNELS * 2 * SECTOR_MS / 1000;
        int requested = Math.min(size, limit);
        byte[] sector = new byte[Math.max(4, requested - (requested % 4))];
        int target = pcmFixedGain;
        int written = fillPcmLocked(sector, pcmDeliveredGain < 0 ? target : pcmDeliveredGain, target);
        pcmDeliveredGain = target;
        if (written <= 0) return null;
        return written == sector.length ? sector : java.util.Arrays.copyOf(sector, written);
    }

    /** Fill a caller-provided buffer; sector decoding may allocate and perform file I/O. */
    public static int fillPcm(byte[] out) {
        if (activeSource == null || !activeSource.pcmStreamable()) return 0;
        synchronized (PCM_LOCK) {
            // This public synchronous path may be called immediately after a
            // setting change, before the next client tick publishes audio gain.
            int gain = fixedGain();
            return fillPcmLocked(out, gain, gain);
        }
    }

    /** La ganancia avanza de {@code fromGain} a {@code toGain} a lo largo del tramo. */
    private static int fillPcmLocked(byte[] out, int fromGain, int toGain) {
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
                int gain = fromGain == toGain ? toGain
                        : fromGain + (int) ((long) (toGain - fromGain) * ((written + i) / 4 * 4) / out.length);
                sample = (sample * gain) >> 12;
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
        float gain = SiegeConfig.clampVolume(SiegeConfig.musicVolume) / 100.0F
                * Math.max(0.0F, Math.min(1.0F, fadeGain)) * duckLevel * PCM_GAIN;
        return Float.isFinite(gain) ? Math.max(0, Math.min(4096, Math.round(gain * 4096.0F))) : 0;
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

    /** Baja la musica mientras el jugador lee una pregunta del juego y la devuelve al cerrarla. */
    public static void duck(boolean lowered) {
        duckTarget = lowered ? DUCK_GAIN : 1.0F;
    }


    /**
     * Qué suena después, en orden de salida.
     *
     * La cola se barajaba sola y no había manera de verla: si al jugador no le
     * gustaba la que venía, no tenía forma de saberlo hasta que sonaba. Ahora la
     * sala muestra las próximas y basta elegir otra de la lista para que suene ya.
     */
    public static synchronized List<String> upcomingKeys(int count) {
        List<String> out = new ArrayList<>();
        for (String key : queue) {
            if (key == null || key.equals(activeEntryKey) || out.contains(key)) continue;
            out.add(key);
            if (out.size() >= Math.max(0, count)) break;
        }
        return List.copyOf(out);
    }

    /** Las próximas pistas con su nombre visible. */
    public static synchronized List<String> upcomingNames(int count) {
        List<Entry> audible = audibleEntries();
        List<String> out = new ArrayList<>();
        for (String key : upcomingKeys(count)) {
            int slot = uniqueIndex(audible, key);
            if (slot >= 0) out.add(audible.get(slot).title());
        }
        return List.copyOf(out);
    }

    public static boolean ducked() { return duckTarget < 1.0F; }
    /**
     * Nivel para la barra de la sala, de 0 a 1.
     *
     * Si hay señal propia medida se usa esa, con caída suave para que no parpadee.
     * Cuando suena una pista del archivo el mod no puede leer sus muestras, así que
     * la barra muestra la ganancia de salida, que es lo que efectivamente aplica.
     */
    public static float meterLevel() {
        float signal = meterPeak;
        if (signal > 0.004F) {
            long age = Math.max(0L, nowMs() - meterPeakAtMs);
            return Math.max(0.0F, Math.min(1.0F, signal * (float) Math.exp(-age / 420.0)));
        }
        // Si todavía no se aplicó ganancia (primera apertura de la sala), la barra
        // muestra el volumen configurado en vez de quedarse vacía sin motivo.
        float gain = outputGain > 0.001F ? outputGain
                : SiegeConfig.clampVolume(SiegeConfig.musicVolume) / 100.0F;
        return Math.max(0.0F, Math.min(1.0F, gain));
    }


    /** Rampa de la atenuacion: unos 300 ms, sin tocar la configuracion de volumen. */
    private static void easeDuck() {
        if (Math.abs(duckLevel - duckTarget) < 0.004F) {
            if (duckLevel == duckTarget) return;
            duckLevel = duckTarget;
            applyLiveVolume();
            return;
        }
        duckLevel += (duckTarget - duckLevel) * 0.3F;
        applyLiveVolume();
    }

    private static void applyLiveVolume() {
        float configured = SiegeConfig.clampVolume(SiegeConfig.musicVolume) / 100.0F;
        float gain = configured * Math.max(0.0F, Math.min(1.0F, fadeGain)) * duckLevel;
        outputGain = gain;
        if (activeInstance instanceof SiegeTrackSound sound) sound.setGain(gain);
        float mixed = gain * PCM_GAIN;
        pcmFixedGain = Float.isFinite(mixed) ? Math.max(0, Math.min(4096, Math.round(mixed * 4096.0F))) : 0;
        // The PCM path applies gain inside fillPcm() so volume changes and fades
        // take effect on newly mixed sectors (already queued buffers are unchanged).
    }

    private static void refillQueue(List<Entry> audible) {
        queue.clear();
        for (Entry entry : audible)
            if (uniqueIndex(audible, entry.key()) >= 0) queue.add(entry.key());
        Collections.shuffle(queue);
        if (queue.size() > 1 && queue.get(0).equals(previousKey)) Collections.swap(queue, 0, 1);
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
        if (activeSource.pcmStreamable()) return sinkActive && SiegePcmSink.playing();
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
