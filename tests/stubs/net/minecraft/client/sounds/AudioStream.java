package net.minecraft.client.sounds;
import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
public interface AudioStream extends AutoCloseable {
    AudioFormat getFormat();
    ByteBuffer read(int size);
    default void close() { }
}
