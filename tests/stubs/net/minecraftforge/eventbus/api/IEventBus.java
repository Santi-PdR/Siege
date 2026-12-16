package net.minecraftforge.eventbus.api;
public interface IEventBus {
    default <T> void register(T target) { }
    default <T> void addListener(java.util.function.Consumer<T> listener) { }
}
