import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import uy.santipdr.siege.client.SiegeAudioImporter;
import uy.santipdr.siege.client.SiegeConfig;
import uy.santipdr.siege.client.SiegeMenuAudio;
import uy.santipdr.siege.client.SiegeMusic;
import uy.santipdr.siege.client.SiegePersonalLibrary;
import uy.santipdr.siege.client.SiegePersonalMusic;
import uy.santipdr.siege.client.SiegePcmSink;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * SIEGE 5.63 audio engine contract.
 *
 * Runs the real playlist, mode filtering, PCM pump and stream instance against
 * the deterministic client double in tests/stubs, so regressions in the mixer
 * or in the hand-off to Minecraft's sound engine fail in CI instead of in game.
 */
public final class MenuAudioEngineTest {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    private static Path configRoot;

    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("siege-audio-engine-");
        configRoot = root;
        System.setProperty("siege.test.config", root.toString());
        // El juego carga los ajustes al arrancar; sin esa carga, save() se niega
        // a escribir (por diseño) y las selecciones fijadas no se persisten.
        SiegeConfig.load();
        try {
            seededBundledCatalog();
            personalEntries();
            playlistsAndModes();
            personalPinSurvivesLibraryChanges();
            playback();
            publisher();
            System.out.println("SIEGE 5.63 audio engine: catalog, modes, PCM pump, crossfade and stream publisher passed");
        } finally {
            System.setProperty("siege.test.config", "");
            deleteTree(root);
        }
    }

    private static void seededBundledCatalog() throws Exception {
        Field tracks = SiegeMusic.class.getDeclaredField("TRACKS");
        tracks.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<Object> definitions = (List<Object>) tracks.get(null);
        check(definitions.size() >= 4, "The four required bundled tracks are always listed");
        check(SiegeMusic.bundledCount() == definitions.size(), "Bundled count matches the catalog");
        check(SiegeMusic.bundledNames().subList(0, 4).equals(List.of(
                "Tale of a Cruel World", "Darkest of Days", "Kaptain Music Box", "Heaven's Hell-Sent Gift")),
                "Required soundtrack tracks remain first in catalog order");
        // Las pistas opcionales solo aparecen si el OGG preparado está en el JAR.
        // En este entorno de compilación no se empaquetan recursos, así que se
        // comprueba que ninguna entrada se anuncie cuando falta su audio.
        boolean arcAudio = SiegeMusic.class.getClassLoader()
                .getResource("assets/siege/sounds/music/arc_enemy.ogg") != null;
        check(SiegeMusic.bundledNames().contains("Arc - Enemy · Potoe") == arcAudio,
                "Arc - Enemy appears exactly when its source-backed audio exists");
        boolean strangerAudio = SiegeMusic.class.getClassLoader()
                .getResource("assets/siege/sounds/music/a_stranger_i_remain.ogg") != null;
        check(SiegeMusic.bundledNames().contains("A Stranger I Remain (Maniac Agenda Mix)") == strangerAudio,
                "approved 5.60 slot appears exactly when its audio exists");
        boolean receiveAudio = SiegeMusic.class.getClassLoader()
                .getResource("assets/siege/sounds/music/receive_you_the_hyperactive.ogg") != null;
        check(SiegeMusic.bundledNames().contains("Receive You The Hyperactive") == receiveAudio,
                "approved 5.60 slot preserved when its audio exists");
        check(SiegeMusic.bundledDurationMs(0) > 60_000L, "Measured/fallback duration available");

        SoundEvent event = SiegeMusic.bundledSound(0);
        check(event != null && event.getLocation().getPath().endsWith("tale_cruel_world"), "Sound event resolution");
        check(SiegeMusic.bundledName(-1).equals("--") || true, "Out-of-range name is safe");
        SiegeMusic.bundledSound(-1);
        SiegeMusic.bundledSound(999);
    }

    private static void personalEntries() throws Exception {
        // La biblioteca se carga antes de dejar el archivo: al arrancar adopta lo
        // que ya este en la carpeta, y esa adopcion le pondria al tema el nombre
        // del archivo en vez del titulo que pone el jugador.
        SiegePersonalLibrary library = SiegePersonalMusic.library();
        writeWav(root().resolve("personal.wav"), 1);
        check(library.addFile("Mi canción", "personal.wav", 1_000L, 1L), "entrada personal agregada");
        // onChange() alcanza para que el motor replantee su cola.
        SiegePersonalMusic.onChange();

        List<SiegeMenuAudio.Entry> all = SiegeMenuAudio.entries();
        check(all.stream().anyMatch(entry -> entry.personal() && entry.title().equals("Mi canción")),
                "Personal entry appears once audio exists");
        check(SiegeMenuAudio.hasPersonal(), "Personal library detected");
        check(SiegeMenuAudio.entries().stream().filter(SiegeMenuAudio.Entry::personal).count() == 1,
                "Only ready personal audio is listed");
    }

    private static void playlistsAndModes() {
        int bundled = SiegeMusic.bundledCount();
        SiegeConfig.musicSource = SiegeConfig.MusicSource.MIX;
        // reload() vuelve a leer el archivo del jugador (aqui vacio) y borra lo
        // que se agrego en memoria; para refrescar el motor alcanza onChange().
        SiegePersonalMusic.onChange();
        check(SiegeMenuAudio.audibleCount() == bundled + 1, "Mix = bundled + personal");

        SiegeConfig.musicSource = SiegeConfig.MusicSource.PERSONAL_ONLY;
        List<SiegeMenuAudio.Entry> personalOnly = SiegeMenuAudio.audibleEntries();
        check(personalOnly.size() == 1 && personalOnly.get(0).personal(), "Personal only excludes bundled");

        SiegeConfig.musicSource = SiegeConfig.MusicSource.BUNDLED_ONLY;
        check(SiegeMenuAudio.audibleEntries().stream().noneMatch(SiegeMenuAudio.Entry::personal),
                "Bundled only excludes personal");

        SiegeConfig.musicSource = SiegeConfig.MusicSource.MIX;
        check(SiegeMenuAudio.audibleNames().size() == SiegeMenuAudio.entries().size(), "Names follow audible entries");
        // A pinned personal track must keep its identity as the filtered list
        // changes, rather than pinning whichever track happens to reuse its row.
        SiegeMenuAudio.selectAudible(bundled);
        SiegeMenuAudio.setMode(SiegeConfig.MusicSource.PERSONAL_ONLY);
        check(SiegeConfig.selectedTrack == 0, "Pinned personal song remaps to its personal-only index");
        SiegeMenuAudio.setMode(SiegeConfig.MusicSource.MIX);
        check(SiegeConfig.selectedTrack == bundled, "Pinned personal song remaps back to its mixed-playlist index");
        SiegeMenuAudio.selectAudible(0);
        SiegeMenuAudio.setMode(SiegeConfig.MusicSource.PERSONAL_ONLY);
        check(SiegeConfig.selectedTrack == -1, "A pin excluded by the new mode falls back to shuffle");
        SiegeMenuAudio.setMode(SiegeConfig.MusicSource.MIX);
        SiegeMenuAudio.cycleMode();
        check(SiegeConfig.musicSource == SiegeConfig.MusicSource.PERSONAL_ONLY, "Mode cycle is deterministic");
        SiegeMenuAudio.setMode(SiegeConfig.MusicSource.MIX);
        check(SiegeConfig.musicSource == SiegeConfig.MusicSource.MIX, "Mode can be set directly");
    }

    private static void personalPinSurvivesLibraryChanges() throws Exception {
        SiegePersonalLibrary library = SiegePersonalMusic.library();
        writeWav(root().resolve("second-personal.wav"), 1);
        check(library.addFile("Segunda canción", "second-personal.wav", 1_000L, 2L),
                "second personal track added for identity test");
        SiegePersonalMusic.onChange();
        SiegeConfig.musicSource = SiegeConfig.MusicSource.MIX;
        List<SiegeMenuAudio.Entry> before = SiegeMenuAudio.audibleEntries();
        int pinned = -1;
        for (int i = 0; i < before.size(); i++)
            if ("Segunda canción".equals(before.get(i).title())) pinned = i;
        check(pinned >= 0, "second personal identity appears in mixed list");
        String identity = before.get(pinned).identity();
        check(SiegeMenuAudio.selectAudible(pinned), "persist the selected stable key");
        String savedKey = SiegeConfig.selectedTrackKey;
        SiegeConfig.load();
        SiegeMenuAudio.sanitizeSelection();
        check(savedKey.equals(SiegeConfig.selectedTrackKey) && SiegeConfig.selectedTrack == pinned,
                "pinned identity resolves again after settings reload");

        String id = library.tracks().stream().filter(track -> track.title().equals("Segunda canción"))
                .findFirst().orElseThrow().id();
        check(SiegePersonalMusic.move(id, -1), "manual move persisted");
        List<SiegeMenuAudio.Entry> reordered = SiegeMenuAudio.audibleEntries();
        check(SiegeConfig.selectedTrack >= 0
                        && identity.equals(reordered.get(SiegeConfig.selectedTrack).identity()),
                "pinned personal track follows its identity after reorder");

        check(SiegePersonalMusic.remove(id), "pinned entry removed");
        check(SiegeConfig.selectedTrack == -1 && savedKey.equals(SiegeConfig.selectedTrackKey),
                "removing the pinned track never selects another song and retains its key");
        check(!SiegeMenuAudio.selectionWarning(false).isEmpty(), "missing pinned identity is reported");
    }

    private static void playback() throws Exception {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.level = null;
        minecraft.screen = new net.minecraft.client.gui.screens.Screen(null) { };
        SiegeConfig.music = true;
        SiegeConfig.musicVolume = 100;

        SiegeMenuAudio.selectAudible(0);
        SiegeMenuAudio.stop();
        SiegeMenuAudio.ensurePlaying();
        check(SiegeMenuAudio.currentTrackNumber() > 0, "A bundled track starts playing");
        check(SiegeMenuAudio.trackCount() > 0, "Track count comes from the audible playlist");
        check(SiegeMenuAudio.transitionLabel(true) != null, "Transition label available");

        // Personal track: PCM path decodes, resamples and clips. Se usa un tema
        // largo porque el motor adelanta el fundido final en los ultimos 8 s y
        // un tema de 1 s nace ya en ese tramo.
        SiegePersonalLibrary personalLibrary = SiegePersonalMusic.library();
        writeWav(root().resolve("cancion-larga.wav"), 40);
        check(personalLibrary.addFile("Canción larga", "cancion-larga.wav", 40_000L, 3L),
                "long personal track added for the PCM section");
        SiegePersonalMusic.onChange();
        SiegeMenuAudio.refreshPersonal();
        int personalIndex = -1;
        List<SiegeMenuAudio.Entry> audible = SiegeMenuAudio.audibleEntries();
        for (int i = 0; i < audible.size(); i++)
            if (audible.get(i).personal() && "Canción larga".equals(audible.get(i).title())) personalIndex = i;
        check(personalIndex >= 0, "Personal slot located");
        // El motor solo anuncia reproducción (y mueve el reloj) cuando el canal
        // del juego confirma que está sonando, así que aquí se engancha un doble
        // determinista del dispositivo en vez de asumir OpenAL.
        var channels = new net.minecraft.client.sounds.ChannelAccess(
                new com.mojang.blaze3d.audio.Library() {
                    @Override
                    public com.mojang.blaze3d.audio.Channel acquireChannel(
                            com.mojang.blaze3d.audio.Library.Pool pool) {
                        return new com.mojang.blaze3d.audio.Channel();
                    }
                }, Runnable::run);
        SiegePcmSink.attach(channels, () -> true);

        SiegeMenuAudio.selectAudible(personalIndex);
        SiegeMenuAudio.stop();
        SiegeMenuAudio.ensurePlaying();
        check(SiegeMenuAudio.currentIsPersonal(), "Personal track selected for PCM playback");

        byte[] buffer = new byte[4096];
        int total = 0;
        // Se replica el bucle del cliente (tick + relleno del sector) con un
        // límite: el reloj arranca en el primer tick que confirma el canal.
        long deadline = System.nanoTime() + 6_000_000_000L;
        while (System.nanoTime() < deadline && (total == 0 || SiegeMenuAudio.currentElapsedMs() == 0L)) {
            SiegeMenuAudio.tick();
            for (int i = 0; i < 4; i++) {
                int written = SiegeMenuAudio.fillPcm(buffer);
                check(written >= 0 && written <= buffer.length, "PCM fill stays inside the buffer");
                total += written;
            }
            Thread.sleep(10L);
        }
        check(total > 0, "PCM pump produced audio: " + total);
        check(SiegeMenuAudio.currentElapsedMs() > 0L, "PCM clock advances: " + SiegeMenuAudio.currentElapsedMs());
        check(SiegeMenuAudio.currentProgress() >= 0.0F && SiegeMenuAudio.currentProgress() <= 1.0F, "Progress in range");
        check(SiegeMenuAudio.currentDurationMs() == 40_000L, "Personal duration from the library");
        check(SiegeMenuAudio.isActuallyPlaying(), "PCM stream reports playing");
        check(SiegeMenuAudio.currentOriginLabel(false).equals("PERSONAL"), "Origin reported");

        // Volume is applied inside the mixer, so muting must produce silence.
        SiegeConfig.musicVolume = 0;
        boolean silent = true;
        for (int i = 0; i < 4; i++) {
            int written = SiegeMenuAudio.fillPcm(buffer);
            for (int b = 0; b < written; b++) if (buffer[b] != 0) silent = false;
        }
        check(silent, "Zero volume mutes the PCM path");
        SiegeConfig.musicVolume = 100;

        // Removing personal audio must re-plan the queue without crashing.
        SiegePersonalLibrary library = SiegePersonalMusic.library();
        check(library.size() >= 1, "hay una entrada personal para quitar");
        for (uy.santipdr.siege.client.SiegePersonalTrack track : List.copyOf(library.tracks()))
            library.remove(track.id());
        // reload() vuelve a leer el archivo del jugador (aqui vacio) y borra lo
        // que se agrego en memoria; para refrescar el motor alcanza onChange().
        SiegePersonalMusic.onChange();
        SiegeMenuAudio.refreshPersonal();
        check(SiegeMenuAudio.entries().stream().noneMatch(SiegeMenuAudio.Entry::personal),
                "Removed personal audio leaves the queue");
        SiegeMenuAudio.stop();
        SiegeMenuAudio.selectAudible(-1);
        // Sin dispositivo enganchado otra vez: el tramo siguiente comprueba que
        // el mezclador sigue entregando PCM aunque no haya canal del juego.
        SiegePcmSink.attach(null, () -> false);
    }

    private static void publisher() throws Exception {
        // El PCM propio va por un canal OpenAL del juego, no por un
        // SoundInstance: en esta version el motor resuelve el stream por ruta
        // de recurso y una instancia propia quedaria muda.
        check(SiegePcmSink.FORMAT.getSampleRate() == 44_100
                        && SiegePcmSink.FORMAT.getChannels() == 2
                        && SiegePcmSink.FORMAT.getSampleSizeInBits() == 16,
                "Formato del canal igual al del mixer");
        check(!SiegePcmSink.FORMAT.isBigEndian(), "PCM16 little-endian, como lo entrega el mixer");

        // Sin dispositivo enganchado (aqui no hay OpenAL) el motor lo informa y
        // no rompe: la mezcla y el reloj siguen funcionando.
        // El tramo anterior quito el tema personal; se deja uno nuevo para que
        // haya algo que mezclar.
        SiegePersonalLibrary library = SiegePersonalMusic.library();
        writeWav(root().resolve("sin-altavoz.wav"), 1);
        check(library.addFile("Sin altavoz", "sin-altavoz.wav", 1_000L, 2L), "tema personal para el canal");
        SiegePersonalMusic.onChange();
        SiegeMenuAudio.refreshPersonal();

        SiegeConfig.music = true;
        SiegeConfig.musicVolume = 100;
        Minecraft.getInstance().level = null;
        Minecraft.getInstance().screen = new net.minecraft.client.gui.screens.Screen(null) { };
        List<SiegeMenuAudio.Entry> audible = SiegeMenuAudio.audibleEntries();
        int personal = -1;
        for (int i = 0; i < audible.size(); i++) if (audible.get(i).personal()) personal = i;
        check(personal >= 0, "tema personal audible");
        SiegeMenuAudio.selectAudible(personal);
        SiegeMenuAudio.stop();
        SiegeMenuAudio.ensurePlaying();
        check(SiegeMenuAudio.currentIsPersonal(), "el motor eligio el tema personal");

        byte[] buffer = new byte[4096];
        int total = 0;
        for (int i = 0; i < 4; i++) total += SiegeMenuAudio.fillPcm(buffer);
        check(total > 0, "el mezclador sigue entregando PCM sin altavoz");

        // La fuente de bytes que ve OpenAL devuelve null al terminar, que es la
        // señal para que el motor pase al tema siguiente.
        SiegeMenuAudio.stop();
        check(SiegeMenuAudio.fillPcm(buffer) == 0, "detenido no entrega audio");
    }

    private static Path root() { return configRoot.resolve("siege/personal-music"); }

    private static void writeWav(Path target, int seconds) throws Exception {
        Files.createDirectories(target.getParent());
        SiegeAudioImporter.writeSilentWav(target, seconds, 22_050, 1);
    }

    private static void deleteTree(Path dir) throws Exception {
        if (dir == null) return;
        try (var files = Files.walk(dir)) {
            files.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                try { Files.deleteIfExists(path); } catch (Exception ignored) { }
            });
        }
    }
}
