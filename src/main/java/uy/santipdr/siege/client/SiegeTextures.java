package uy.santipdr.siege.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import uy.santipdr.siege.SiegeMod;

/**
 * Nombres de textura, en un solo lugar.
 *
 * Minecraft guarda los PNG en {@code assets/<mod>/textures/...}, pero la
 * ResourceLocation que usa el dibujo NO lleva ni el prefijo {@code textures/} ni
 * la extensión {@code .png}: el motor las agrega él mismo. El comprobador de
 * existencia ({@code ResourceManager}), en cambio, sí pide la ruta completa con
 * la extensión.
 *
 * Esa diferencia estaba repartida por seis clases: unas construían la ruta con
 * {@code .png} y la usaban para dibujar (el motor buscaba {@code x.png.png} y no
 * encontraba nada, así que la imagen salía vacía o con el damero de textura
 * faltante) y otras la comprobaban con la ruta corta, que nunca existe. De ahí
 * que una misma imagen apareciera en un visor y no en su vista previa.
 *
 * Aquí todo se normaliza: se acepta cualquier forma razonable de escribir la
 * ruta y se devuelve siempre la ResourceLocation canónica para dibujar.
 */
final class SiegeTextures {
    private SiegeTextures() { }

    /**
     * ResourceLocation de una textura del mod.
     *
     * Acepta {@code guide/x.png}, {@code textures/gui/guide/x.png},
     * {@code siege:textures/gui/guide/x.png} o {@code gui/guide/x}; todas
     * terminan en {@code siege:textures/gui/guide/x}.
     */
    static ResourceLocation texture(String raw) {
        String path = normalize(raw);
        return new ResourceLocation(SiegeMod.MOD_ID, path);
    }

    /** Ruta canónica relativa a {@code assets/<mod>/}, sin extensión. */
    static String normalize(String raw) {
        String path = raw == null ? "" : raw.trim().replace('\\', '/');
        // Quita un namespace explícito y el prefijo de assets.
        int colon = path.indexOf(':');
        if (colon >= 0) path = path.substring(colon + 1);
        if (path.startsWith("assets/")) {
            int slash = path.indexOf('/', "assets/".length());
            path = slash >= 0 ? path.substring(slash + 1) : path;
        }
        // Quita la extensión si viene: el motor la agrega.
        for (String extension : new String[] {".png", ".PNG"}) {
            if (path.endsWith(extension)) path = path.substring(0, path.length() - extension.length());
        }
        if (!path.startsWith("textures/")) path = "textures/" + path;
        return path;
    }

    /** El PNG existe de verdad en los recursos cargados (y ya con la extensión). */
    static boolean exists(ResourceLocation texture) {
        if (texture == null) return false;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) return false;
        try {
            ResourceLocation file = new ResourceLocation(texture.getNamespace(), texture.getPath() + ".png");
            return minecraft.getResourceManager().getResource(file).isPresent();
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    /** True cuando la ruta pedida corresponde a un PNG presente en el paquete. */
    static boolean exists(String raw) {
        return exists(texture(raw));
    }
}
