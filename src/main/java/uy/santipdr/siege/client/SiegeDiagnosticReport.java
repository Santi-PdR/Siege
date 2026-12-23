package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Live, side-effect-free diagnostic model. Repairs only run after explicit input. */
public final class SiegeDiagnosticReport {
    private static final Locale LANG = Locale.ROOT;

    /**
     * Version del informe.
     *
     * Cambia cuando algo que el informe mira cambia (un volumen, un ajuste, un
     * fallo nuevo). Con eso la pantalla sabe si puede reusar lo que ya armo en
     * vez de recorrer las veinte comprobaciones en cada cuadro.
     */
    private static final java.util.concurrent.atomic.AtomicLong REVISION =
            new java.util.concurrent.atomic.AtomicLong();

    public static long revision() { return REVISION.get(); }

    /** Vuelve a pedir el informe en la proxima lectura. */
    public static void invalidate() { REVISION.incrementAndGet(); }
    public enum Severity { OK, NOTICE, WARNING, ERROR }
    public enum Recovery {
        NONE,
        RESTORE_MUSIC_VOLUME,
        RESTORE_UI_VOLUME,
        DISABLE_INTERFERENCE,
        PERFORMANCE_SAFE,
        ENABLE_AUTO_CONTRAST,
        INSTALL_MUSIC_TOOLS,
        RETRY_MUSIC_IMPORTS
    }

    public record Entry(String code, String title, String detail, String impact,
                        String recommendation, Severity severity, Recovery recovery) { }

    private SiegeDiagnosticReport() { }

    /**
     * Ultimo informe armado y la clave con la que se armo.
     *
     * El centro de comando y el diagnostico piden el informe muchas veces por
     * cuadro (recuentos, tarjetas, resumen, lista). Armarlo recorre veinte
     * comprobaciones y algunas tocan disco, asi que se guarda mientras la
     * version y el idioma no cambien.
     */
    private static volatile String cacheKey;
    private static volatile List<Entry> cache = List.of();

    public static List<Entry> entries(boolean spanish) {
        String key = spanish + "/" + REVISION.get() + "/" + configFingerprint();
        List<Entry> cached = cache;
        if (key.equals(cacheKey) && cached != null) return cached;
        List<Entry> built = build(spanish);
        cache = built;
        cacheKey = key;
        return built;
    }

    /**
     * Huella barata de lo que el informe mira en la configuracion.
     *
     * Si el jugador cambia contraste, musica o volumen, el informe tiene que
     * reflejarlo en el mismo cuadro; guardar la version sola no alcanzaria
     * porque esas rutas no pasan por aqui.
     */
    private static String configFingerprint() {
        SiegeAudioImporter.Tools tools = SiegePersonalMusic.tools();
        String toolState = SiegePersonalMusic.toolsChecking() ? "checking"
                : tools.canImportLinks() + "/" + tools.canConvertFiles();
        return (SiegeConfig.lastSaveSucceeded ? '1' : '0')
                + (SiegeConfig.highContrast ? '1' : '0')
                + (SiegeConfig.autoContrast ? '1' : '0')
                + (SiegeConfig.reduceFlashes ? '1' : '0')
                + (SiegeConfig.music ? '1' : '0')
                + (SiegeConfig.uiSounds ? '1' : '0')
                + SiegeConfig.musicVolume + "," + SiegeConfig.uiVolume + "/" + toolState;
    }

    private static List<Entry> build(boolean spanish) {
        List<Entry> out = new ArrayList<>();

        if (!SiegeConfig.lastSaveSucceeded) out.add(e("CFG", spanish,
                "CONFIGURACIÓN", "CONFIGURATION",
                "El último guardado no pudo completarse.", "The latest save could not complete.",
                "Los cambios de presentación pueden perderse al cerrar.", "Presentation changes may be lost on exit.",
                "Requiere permisos y espacio disponible; un archivo corrupto no se sobrescribe automáticamente.",
                "Check permissions and free space; a corrupt file is never overwritten automatically.",
                Severity.ERROR, Recovery.NONE));
        else out.add(e("CFG", spanish, "CONFIGURACIÓN", "CONFIGURATION",
                "Lectura y guardado disponibles.", "Read and save paths are available.",
                "Las preferencias pueden persistir normalmente.", "Preferences can persist normally.",
                "Sin acción necesaria.", "No action required.", Severity.OK, Recovery.NONE));

        if (SiegeConfig.music && SiegeConfig.musicVolume == 0) out.add(e("MUS", spanish,
                "MÚSICA", "MUSIC", "La música está habilitada con volumen 0%.", "Music is enabled at 0% volume.",
                "Si hay reproducción, el volumen configurado la deja muda.", "If audio is playing, the configured volume makes it inaudible.",
                "Restaurá un nivel audible o desactivá el canal.", "Restore an audible level or disable the channel.",
                Severity.WARNING, Recovery.RESTORE_MUSIC_VOLUME));
        else out.add(e("MUS", spanish, "MÚSICA", "MUSIC",
                SiegeRuntimeStatus.audioLabel(spanish), SiegeRuntimeStatus.audioLabel(false),
                "El estado refleja ajustes y reproducción observada; no verifica la salida audible.",
                "The status reflects settings and observed playback; it does not verify audible output.",
                "Si no escuchás música, revisá el dispositivo de sonido.",
                "If you hear no music, check the audio device.", Severity.OK, Recovery.NONE));

        if (SiegeConfig.uiSounds && SiegeConfig.uiVolume == 0) out.add(e("SFX", spanish,
                "EFECTOS UI", "UI EFFECTS", "Los efectos están habilitados con volumen 0%.", "UI effects are enabled at 0% volume.",
                "Confirmaciones, avisos y navegación quedan mudos.", "Confirmations, warnings and navigation are silent.",
                "Restaurá un nivel audible o desactivá los efectos.", "Restore an audible level or disable effects.",
                Severity.NOTICE, Recovery.RESTORE_UI_VOLUME));
        else out.add(e("SFX", spanish, "EFECTOS UI", "UI EFFECTS",
                SiegeConfig.uiSounds ? "CANAL ACTIVO" : "CANAL DESACTIVADO",
                SiegeConfig.uiSounds ? "CHANNEL ACTIVE" : "CHANNEL OFF",
                "El estado coincide con la preferencia actual.", "State matches the current preference.",
                "Sin acción necesaria.", "No action required.", Severity.OK, Recovery.NONE));

        // Reduce Flashes is an override, not a conflict: the renderer deliberately
        // suppresses title interference while the safeguard is active. Reporting that
        // state as a warning made diagnostics contradict the actual runtime behavior.
        boolean interferenceConfigured = SiegeConfig.titleInterference && SiegeConfig.interferenceIntensity > 0;
        if (SiegeConfig.reduceFlashes && interferenceConfigured) out.add(e("VIS", spanish,
                "EFECTOS VISUALES", "VISUAL EFFECTS",
                "INTERFERENCIA SUPRIMIDA POR ACCESIBILIDAD", "INTERFERENCE SUPPRESSED BY ACCESSIBILITY",
                "Reducir destellos tiene prioridad y evita que la interferencia del título se dibuje.",
                "Reduce Flashes has priority and prevents title interference from being rendered.",
                "Sin acción necesaria; Reducir destellos se desactiva sólo para recuperar el efecto.",
                "No action required; Reduce Flashes is disabled only to restore the effect.",
                Severity.OK, Recovery.NONE));
        else if (SiegeConfig.titleInterference && SiegeConfig.interferenceIntensity == 0) out.add(e("VIS", spanish,
                "EFECTOS VISUALES", "VISUAL EFFECTS",
                "INTERFERENCIA ACTIVA CON INTENSIDAD 0%", "INTERFERENCE ENABLED AT 0% INTENSITY",
                "El interruptor está activo, pero el renderer no dibuja el efecto a intensidad cero.",
                "The toggle is enabled, but the renderer draws no effect at zero intensity.",
                "Subí la intensidad o desactivá el interruptor para que la configuración sea más clara.",
                "Raise the intensity or disable the toggle to make the configuration clearer.",
                Severity.NOTICE, Recovery.NONE));
        else out.add(e("VIS", spanish, "EFECTOS VISUALES", "VISUAL EFFECTS",
                "EFECTOS COHERENTES", "EFFECTS COHERENT",
                "No hay conflicto entre movimiento, destellos e interferencia.", "Motion, flash and interference settings do not conflict.",
                "Sin acción necesaria.", "No action required.", Severity.OK, Recovery.NONE));

        boolean heavyPerformance = !SiegeConfig.reducedMotion && !SiegeConfig.reduceFlashes
                && (SiegeConfig.animatedBackgrounds || SiegeConfig.animatedIntel || SiegeConfig.menuEffects
                || SiegeConfig.scanlines || SiegeConfig.titleInterference);
        if (heavyPerformance) out.add(e("GPU", spanish, "RENDER", "RENDER",
                "Los efectos ambientales están activos; pueden aumentar el trabajo visual por cuadro.",
                "Ambient effects are active and may increase per-frame visual work.",
                "El renderer mantiene escenas, Intel o interferencia animadas.",
                "The renderer is animating scenes, Intel or interference.",
                "Podés aplicar una reducción segura de movimiento y efectos desde este diagnóstico.",
                "You can safely reduce motion and effects from this diagnostic.",
                Severity.NOTICE, Recovery.PERFORMANCE_SAFE));
        else out.add(e("GPU", spanish, "RENDER", "RENDER",
                SiegeRuntimeStatus.renderBackend(), SiegeRuntimeStatus.renderBackend(),
                "Backend detectado: " + SiegeRuntimeStatus.renderBackend(),
                "Detected backend: " + SiegeRuntimeStatus.renderBackend(),
                "Sin acción necesaria.", "No action required.", Severity.OK, Recovery.NONE));

        if (!SiegeConfig.autoContrast && !SiegeConfig.highContrast) out.add(e("CON", spanish,
                "CONTRASTE", "CONTRAST", "Contraste automático desactivado.", "Automatic contrast is disabled.",
                "Fondos muy claros pueden reducir legibilidad según la escena.", "Bright backgrounds may reduce readability depending on the scene.",
                "Activá contraste automático para imponer mínimos de lectura sin cambiar el fondo.",
                "Enable automatic contrast to enforce readability minimums without changing the background.",
                Severity.NOTICE, Recovery.ENABLE_AUTO_CONTRAST));
        else out.add(e("CON", spanish, "CONTRASTE", "CONTRAST",
                SiegeConfig.highContrast ? "ALTO CONTRASTE" : "CONTRASTE AUTOMÁTICO",
                SiegeConfig.highContrast ? "HIGH CONTRAST" : "AUTO CONTRAST",
                "La capa de lectura mantiene mínimos de contraste.", "The reading layer maintains contrast minimums.",
                "Sin acción necesaria.", "No action required.", Severity.OK, Recovery.NONE));

        // Musica personal: es la unica parte del cliente que depende de la red y
        // de binarios externos, asi que es donde el jugador se queda trabado sin
        // entender por que. Cada estado tiene una reparacion concreta.
        // e() recibe exactamente: codigo, idioma, titulo (es/en), detalle (es/en),
        // impacto (es/en), recomendacion (es/en), gravedad y reparacion.
        SiegeAudioToolchain.Status install = SiegeAudioToolchain.status();
        SiegePersonalMusic.tools(); // Starts a cached background probe; diagnostics must not probe on the render thread.
        if (install.busy()) {
            out.add(e("MUS", spanish, "MÚSICA PERSONAL", "PERSONAL MUSIC",
                    SiegeAudioToolchain.describe(true), SiegeAudioToolchain.describe(false),
                    "La instalación corre en segundo plano; el menú sigue usable.",
                    "The installation runs in the background; the menu stays usable.",
                    "Sin acción necesaria; esperá a que termine.",
                    "No action required; wait for it to finish.",
                    Severity.OK, Recovery.NONE));
        } else if (install.state() == SiegeAudioToolchain.State.FAILED) {
            out.add(e("MUS", spanish, "MÚSICA PERSONAL", "PERSONAL MUSIC",
                    SiegeAudioToolchain.describe(true), SiegeAudioToolchain.describe(false),
                    "Sin yt-dlp/ffmpeg no se pueden bajar links; los WAV compatibles no necesitan esas herramientas.",
                    "Without yt-dlp/ffmpeg links cannot be fetched; compatible WAV files do not need those tools.",
                    "La instalación se reintenta cuando la conexión se restablece.",
                    "Check the connection and try the installation again.",
                    Severity.WARNING, Recovery.INSTALL_MUSIC_TOOLS));
        } else if (SiegePersonalMusic.toolsChecking()) {
            out.add(e("MUS", spanish, "MÚSICA PERSONAL", "PERSONAL MUSIC",
                    "VERIFICANDO HERRAMIENTAS", "CHECKING TOOLS",
                    "La comprobación de yt-dlp y ffmpeg continúa en segundo plano; no comprueba la salida de audio.",
                    "The yt-dlp and ffmpeg check continues in the background; it does not check audio output.",
                    "Esperá a que finalice y volvé a abrir el diagnóstico si hace falta.",
                    "Wait for it to finish and reopen diagnostics if needed.",
                    Severity.OK, Recovery.NONE));
        } else if (!SiegePersonalMusic.tools().canImportLinks()) {
            boolean anyLinks = false;
            for (SiegePersonalTrack track : SiegePersonalMusic.library().tracks()) {
                if (track.hasLink()) { anyLinks = true; break; }
            }
            out.add(e("MUS", spanish, "MÚSICA PERSONAL", "PERSONAL MUSIC",
                    anyLinks ? "Hay pistas con enlace que no pueden descargarse todavía."
                            : "No hay herramientas para bajar links de YouTube o SoundCloud.",
                    anyLinks ? "Some tracks have a link that cannot be fetched yet."
                            : "There are no tools to fetch YouTube or SoundCloud links.",
                    "Los WAV compatibles no necesitan herramientas de descarga; otros formatos requieren conversión.",
                    "Compatible WAV files do not need download tools; other formats require conversion.",
                    "Instalá las herramientas desde esta misma pantalla; ocupan ~110 MB en config/siege/tools.",
                    "Install the tools from this screen; they take ~110 MB in config/siege/tools.",
                    anyLinks ? Severity.WARNING : Severity.NOTICE, Recovery.INSTALL_MUSIC_TOOLS));
        } else if (SiegePersonalMusic.queue().failed() > 0) {
            int failed = SiegePersonalMusic.queue().failed();
            out.add(e("MUS", spanish, "MÚSICA PERSONAL", "PERSONAL MUSIC",
                    "DESCARGAS FALLIDAS · " + failed, "FAILED DOWNLOADS · " + failed,
                    "La lista no muestra audio que no exista en disco, así que esas entradas quedan sin sonar.",
                    "The list never shows audio that is not on disk, so those entries stay silent.",
                    "Reintentá: la cola vuelve a encolarlos y avisa el resultado.",
                    "Retry: the queue enqueues them again and reports the result.",
                    Severity.WARNING, Recovery.RETRY_MUSIC_IMPORTS));
        } else if (SiegePersonalMusic.queue().pending() > 0) {
            out.add(e("MUS", spanish, "MÚSICA PERSONAL", "PERSONAL MUSIC",
                    "DESCARGAS EN COLA · " + SiegePersonalMusic.queue().pending(),
                    "QUEUED DOWNLOADS · " + SiegePersonalMusic.queue().pending(),
                    "Cerrar el juego interrumpe la descarga en curso.",
                    "Closing the game interrupts the current download.",
                    "Sin acción necesaria; esperá a que termine la cola.",
                    "No action required; wait for the queue to drain.",
                    Severity.OK, Recovery.NONE));
        } else {
            out.add(e("MUS", spanish, "MÚSICA PERSONAL", "PERSONAL MUSIC",
                    SiegePersonalMusic.readyCount() + (spanish ? " PISTAS LISTAS" : " READY TRACKS"),
                    SiegePersonalMusic.readyCount() + (spanish ? " PISTAS LISTAS" : " READY TRACKS"),
                    "El audio local se reproduce aunque no haya herramientas de descarga.",
                    "Local audio plays even without the download tools.",
                    "Sin acción necesaria.", "No action required.",
                    Severity.OK, Recovery.NONE));
        }

        out.add(e("INT", spanish, "INTEL", "INTEL", SiegeRuntimeStatus.intelLabel(true), SiegeRuntimeStatus.intelLabel(false),
                "El catálogo y sus categorías están disponibles para consulta.", "The catalog and its categories are available for review.",
                "Sin acción necesaria.", "No action required.", Severity.OK, Recovery.NONE));

        int sceneIndex = SiegeBackgrounds.currentIndex(System.currentTimeMillis());
        boolean comfortPinnedAnomaly = SiegeConfig.selectedScene >= 0 && SiegeBackgrounds.isAnomaly(sceneIndex)
                && (SiegeConfig.reducedMotion || SiegeConfig.reduceFlashes);
        if (comfortPinnedAnomaly) out.add(e("BG", spanish, "FONDOS", "BACKGROUNDS",
                SiegeRuntimeStatus.backgroundLabel(true), SiegeRuntimeStatus.backgroundLabel(false),
                "La anomalía está fijada manualmente; los modos de confort solo la excluyen de la rotación automática.",
                "The anomaly is manually pinned; comfort modes only exclude it from automatic rotation.",
                "Seleccione otra escena o reanude la rotación para que el ajustes de confort la excluyan.",
                "Select another scene or resume rotation so the comfort settings exclude it.",
                Severity.NOTICE, Recovery.NONE));
        else out.add(e("BG", spanish, "FONDOS", "BACKGROUNDS", SiegeRuntimeStatus.backgroundLabel(true), SiegeRuntimeStatus.backgroundLabel(false),
                "Oscuridad efectiva: " + SiegeBackgrounds.effectiveBackgroundDarkness(sceneIndex) + "% · panel " + SiegeBackgrounds.effectivePanelDarkness() + "%",
                "Effective darkness: " + SiegeBackgrounds.effectiveBackgroundDarkness(sceneIndex) + "% · panel " + SiegeBackgrounds.effectivePanelDarkness() + "%",
                "Sin acción necesaria.", "No action required.", Severity.OK, Recovery.NONE));

        out.add(e("ACC", spanish, "ACCESIBILIDAD", "ACCESSIBILITY", SiegeRuntimeStatus.accessibilityLabel(true), SiegeRuntimeStatus.accessibilityLabel(false),
                "Las garantías de destellos tienen prioridad sobre efectos decorativos.", "Flash safeguards take priority over decorative effects.",
                "Sin acción necesaria.", "No action required.", Severity.OK, Recovery.NONE));

        // Fallos que el cliente se trago para no cortar el juego. No son un
        // error fatal: son la unica pista cuando "no suena" o "no guardo" y el
        // resto del informe dice que todo esta bien.
        List<SiegeFaults.Fault> faults = SiegeFaults.recent();
        if (faults.isEmpty()) {
            out.add(e("LOG", spanish, "FALLOS INTERNOS", "INTERNAL FAULTS",
                    "Ningún fallo interno registrado.", "No internal faults recorded.",
                    "Los canales de audio, la configuración y la cola no dejaron errores.",
                    "Audio channels, configuration and the queue left no errors.",
                    "Sin acción necesaria.", "No action required.",
                    Severity.OK, Recovery.NONE));
        } else {
            String places = String.join(", ", SiegeFaults.places());
            String last = faults.get(0).toString();
            out.add(e("LOG", spanish, "FALLOS INTERNOS", "INTERNAL FAULTS",
                    String.format(LANG, "%d fallo(s) en %s", SiegeFaults.total(), places),
                    String.format(LANG, "%d fault(s) in %s", SiegeFaults.total(), places),
                    "El último: " + last,
                    "The last one: " + last,
                    "Si algo falla, reiniciar el juego y reintentar; el fallo no se repite solo.",
                    "If something does not work, restart the game and try again; the fault does not repeat on its own.",
                    Severity.NOTICE, Recovery.NONE));
        }
        return List.copyOf(out);
    }

    public static boolean repair(Entry entry) {
        if (entry == null || entry.recovery() == Recovery.NONE) return false;
        // Reparar cambia el estado que el informe lee: la proxima lectura tiene
        // que ser nueva, no la cacheada.
        invalidate();
        switch (entry.recovery()) {
            case RESTORE_MUSIC_VOLUME -> SiegeConfig.musicVolume = 55;
            case RESTORE_UI_VOLUME -> SiegeConfig.uiVolume = 60;
            case DISABLE_INTERFERENCE -> {
                SiegeConfig.titleInterference = false;
                SiegeConfig.interferenceIntensity = 0;
            }
            case PERFORMANCE_SAFE -> {
                SiegeConfig.menuEffects = false;
                SiegeConfig.animatedBackgrounds = false;
                SiegeConfig.animatedIntel = false;
                SiegeConfig.scanlines = false;
                SiegeConfig.scanlineIntensity = 0;
                SiegeConfig.titleInterference = false;
                SiegeConfig.interferenceIntensity = 0;
                SiegeConfig.reducedMotion = true;
                SiegeConfig.reduceFlashes = true;
            }
            case ENABLE_AUTO_CONTRAST -> SiegeConfig.autoContrast = true;
            case INSTALL_MUSIC_TOOLS -> {
                // La instalacion pide confirmacion en la pantalla de musica; aca
                // se lanza solo si ya se sabe que faltan y el jugador aprieto
                // REPARAR a proposito.
                java.util.List<SiegeAudioToolchain.Download> plan = SiegeAudioToolchain.plan();
                if (plan.isEmpty()) return false;
                return SiegeAudioToolchain.install(plan, line -> { });
            }
            case RETRY_MUSIC_IMPORTS -> {
                if (SiegePersonalMusic.retryFailedImports() <= 0) return false;
            }
            case NONE -> { return false; }
        }
        SiegeConfig.save();
        invalidate();
        return true;
    }

    public static int errors(boolean spanish) { return count(entries(spanish), Severity.ERROR); }
    public static int warnings(boolean spanish) { return count(entries(spanish), Severity.WARNING); }
    public static int notices(boolean spanish) { return count(entries(spanish), Severity.NOTICE); }
    public static int operational(boolean spanish) { return count(entries(spanish), Severity.OK); }

    public static int accent(Severity severity) {
        return switch (severity) {
            case OK -> SiegeTheme.GREEN;
            case NOTICE -> SiegeTheme.CYAN;
            case WARNING -> SiegeTheme.GOLD;
            case ERROR -> SiegeTheme.RED;
        };
    }

    public static String priorityLabel(Severity severity, boolean spanish) {
        return switch (severity) {
            case ERROR -> spanish ? "CRÍTICO" : "CRITICAL";
            case WARNING, NOTICE -> spanish ? "ATENCIÓN" : "ATTENTION";
            case OK -> spanish ? "OPERATIVO" : "OPERATIONAL";
        };
    }

    private static int count(List<Entry> entries, Severity severity) {
        return (int)entries.stream().filter(entry -> entry.severity() == severity).count();
    }

    private static Entry e(String code, boolean spanish, String titleEs, String titleEn,
                           String detailEs, String detailEn, String impactEs, String impactEn,
                           String recommendationEs, String recommendationEn,
                           Severity severity, Recovery recovery) {
        return new Entry(code, spanish ? titleEs : titleEn, spanish ? detailEs : detailEn,
                spanish ? impactEs : impactEn, spanish ? recommendationEs : recommendationEn, severity, recovery);
    }
}
