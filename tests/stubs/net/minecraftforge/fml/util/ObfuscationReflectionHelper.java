package net.minecraftforge.fml.util;

/** Doble de compilación: acceso por reflexión a campos privados de Minecraft. */
public final class ObfuscationReflectionHelper {
    private ObfuscationReflectionHelper() { }

    public static <T, E> T getPrivateValue(Class<? super E> owner, E instance, String name) {
        return null;
    }
}
