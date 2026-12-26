package uy.santipdr.siege.client;

import net.minecraft.resources.ResourceLocation;

/** Resource-manager lookup honors pack reloads; no stale availability cache or disk reads. */
public final class SiegePortraits {
    private static final ResourceLocation CLASSIFIED = SiegeTextures.texture("gui/intel/placeholder/classified");
    private SiegePortraits() { }
    /** True cuando la imagen pedida no existe y se devuelve la placa vacia. */
    public static boolean isPlaceholder(ResourceLocation resolved) {
        // Comparar tambien por texto: hay entornos (y dobles de prueba) donde dos
        // ResourceLocation con el mismo contenido no son iguales como objeto.
        return resolved == null || CLASSIFIED == resolved || CLASSIFIED.equals(resolved)
                || CLASSIFIED.toString().equals(resolved.toString());
    }

    public static ResourceLocation resolve(String image) {
        if (image == null || image.isBlank()) return CLASSIFIED;
        ResourceLocation candidate = SiegeTextures.texture("gui/intel/" + image);
        return SiegeTextures.exists(candidate) ? candidate : CLASSIFIED;
    }
}
