package uy.santipdr.siege.client;

import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.audio.Library;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Salida de audio para la música del jugador.
 *
 * Por qué no un {@code SoundInstance}: en esta versión el motor de sonido de
 * Minecraft no le pide el stream a la instancia, lo resuelve **por la ruta del
 * recurso** ({@code sound.getPath()}) y entrega eso a OpenAL. Una instancia
 * propia nunca podría servir el PCM mezclado por SIEGE; el sonido saldría mudo.
 *
 * Por eso se usa el mismo dispositivo y el mismo contexto que ya abrió el juego,
 * pero con un canal propio ({@link Library#acquireChannel}). Ventajas:
 * el dispositivo elegido por el jugador sigue siendo el mismo, las librerías
 * nativas ya están cargadas, y el stream se llena a mano desde
 * {@link SiegeMenuAudio}. Se toma el candado del motor mientras se dispara sus
 * tareas pendientes, para no tocar OpenAL fuera de su hilo.
 */
public final class SiegePcmSink {
    private static final Logger LOGGER = LoggerFactory.getLogger("siege-audio");

    /** Formato fijo del mixer: PCM 16 bits, estéreo, 44.1 kHz, con signo. */
    public static final AudioFormat FORMAT =
            new AudioFormat(SiegePcmMixer.SAMPLE_RATE, 16, SiegePcmMixer.CHANNELS, true, false);

    private static Library library;
    private static Channel channel;
    private static long lastFillAt;

    private SiegePcmSink() { }

    /** Se llama al arrancar el cliente, una sola vez. */
    public static synchronized void attach(Library owner) {
        library = owner;
    }

    public static synchronized boolean available() {
        return library != null;
    }

    /**
     * Canal del juego, o {@code null} si el motor de sonido todavía no abrió el
     * dispositivo (menú de carga, cambio de dispositivo, OpenAL caído).
     */
    private static Channel channel() {
        if (library == null) return null;
        if (channel == null) {
            try {
                channel = library.acquireChannel(Library.Pool.STREAMING);
            } catch (RuntimeException error) {
                LOGGER.warn("SIEGE no pudo tomar un canal de audio: " + error);
                channel = null;
            }
        }
        return channel;
    }

    /**
     * Arranca (o reinicia) el stream. Devuelve {@code false} si no hay audio
     * disponible, para que el motor pueda informarlo en vez de fingir que suena.
     */
    public static synchronized boolean start(final AudioStreamSource source) {
        stop();
        final Channel target = channel();
        if (target == null) return false;
        runOnAudioThread(() -> {
            target.setLooping(false);
            target.setRelative(true);
            target.disableAttenuation();
            target.attachBufferStream(source);
            target.play();
        });
        lastFillAt = System.currentTimeMillis();
        return true;
    }

    /** Llena los buffers que OpenAL ya consumió. Se llama una vez por tick. */
    public static synchronized void pump() {
        Channel target = channel;
        if (target == null) return;
        long now = System.currentTimeMillis();
        if (now - lastFillAt < 20L) return;
        lastFillAt = now;
        runOnAudioThread(target::updateStream);
    }

    public static synchronized void stop() {
        Channel target = channel;
        channel = null;
        if (target == null) return;
        runOnAudioThread(() -> {
            target.stop();
            target.destroy();
        });
        Library owner = library;
        if (owner != null) {
            try { owner.releaseChannel(target); } catch (RuntimeException ignored) { SiegeFaults.record("PCM", ignored); }
        }
    }

    /** True cuando el canal sigue sonando (o al menos existe). */
    public static synchronized boolean playing() {
        Channel target = channel;
        if (target == null) return false;
        return !target.stopped();
    }

    /**
     * El motor de sonido guarda su tarea de audio en un solo hilo. Si se toca el
     * canal desde otro, OpenAL puede quedar en un estado inconsistente; entonces
     * se vacía primero lo que el juego tenga pendiente.
     */
    private static void runOnAudioThread(Runnable task) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null) {
            SoundManager manager = minecraft.getSoundManager();
            if (manager != null) {
                try { manager.tick(false); } catch (RuntimeException ignored) { SiegeFaults.record("PCM", ignored); }
            }
        }
        try {
            task.run();
        } catch (RuntimeException error) {
            LOGGER.warn("SIEGE audio: " + error);
        }
    }

    /**
     * Fuente de bytes para OpenAL. Es una interfaz chica a propósito: el motor
     * entrega sectores ya mezclados y esta clase no sabe nada de canciones.
     */
    public interface AudioStreamSource extends net.minecraft.client.sounds.AudioStream {
        @Override
        default AudioFormat getFormat() { return FORMAT; }

        @Override
        default ByteBuffer read(int size) throws IOException {
            int evenBytes = Math.max(2, size - (size % 4));
            byte[] buffer = readSector(evenBytes);
            if (buffer == null || buffer.length == 0) return null;
            ByteBuffer out = ByteBuffer.allocateDirect(buffer.length).order(ByteOrder.LITTLE_ENDIAN);
            out.put(buffer).flip();
            return out;
        }

        /**
         * Sector de PCM 16 bits intercalado. Devuelve {@code null} cuando ya no
         * queda audio: ahí OpenAL para solo y el motor pasa al tema siguiente.
         */
        byte[] readSector(int size) throws IOException;

        @Override
        default void close() { }
    }
}
