package net.minecraft.client.sounds;

import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.audio.Library;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** Deterministic test double, not an OpenAL implementation. */
public class ChannelAccess {
    private final Library library;
    private final Executor executor;
    private final List<ChannelHandle> channels = new ArrayList<>();
    public ChannelAccess(Library library, Executor executor) { this.library = library; this.executor = executor; }
    public CompletableFuture<ChannelHandle> createHandle(Library.Pool pool) {
        CompletableFuture<ChannelHandle> future = new CompletableFuture<>();
        executor.execute(() -> {
            Channel channel = library.acquireChannel(pool);
            ChannelHandle handle = channel == null ? null : new ChannelHandle(channel);
            if (handle != null) channels.add(handle);
            future.complete(handle);
        });
        return future;
    }
    public void scheduleTick() {
        executor.execute(() -> {
            for (var iterator = channels.iterator(); iterator.hasNext();) {
                ChannelHandle handle = iterator.next();
                handle.channel.updateStream();
                if (handle.channel.stopped()) { handle.release(); iterator.remove(); }
            }
        });
    }
    public void clear() {
        for (ChannelHandle handle : channels) handle.release();
        channels.clear();
    }
    public final class ChannelHandle {
        private Channel channel;
        private boolean stopped;
        private ChannelHandle(Channel channel) { this.channel = channel; }
        public boolean isStopped() { return stopped; }
        public void execute(Consumer<Channel> operation) {
            executor.execute(() -> { if (channel != null) operation.accept(channel); });
        }
        private void release() {
            stopped = true;
            library.releaseChannel(channel);
            channel = null;
        }
    }
}
