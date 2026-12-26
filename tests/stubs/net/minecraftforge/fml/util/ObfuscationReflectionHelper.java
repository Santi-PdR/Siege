package net.minecraftforge.fml.util;

/** Doble de compilación: acceso por reflexión a campos privados de Minecraft. */
public final class ObfuscationReflectionHelper {
    private ObfuscationReflectionHelper() { }

    public static java.lang.reflect.Field findField(Class<?> owner, String name) {
        try {
            java.lang.reflect.Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(error);
        }
    }

    public static <T, E> T getPrivateValue(Class<? super E> owner, E instance, String name) {
        return null;
    }
}
