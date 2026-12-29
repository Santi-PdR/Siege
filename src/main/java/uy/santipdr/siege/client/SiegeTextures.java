package uy.santipdr.siege.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import uy.santipdr.siege.SiegeMod;

/**
 * Nombres de textura, en un solo lugar.
 *
 * Minecraft guarda los PNG en {@code assets/<mod>/textures/...} y la
 * ResourceLocation con la que se dibuja lleva la ruta completa, prefijo
 * {@code textures/} y extensión {@code .png} incluidos: el motor no agrega nada,
 * pide exactamente esa ruta al {@code ResourceManager}. Una ruta sin extensión no
 * existe, y el dibujo pinta el damero de textura faltante.
 *
 * Esa era la causa de que la portada, los retratos y las láminas salieran en rosa
 * en la partida: aquí se construían las ResourceLocation sin {@code .png},
 * mientras {@link #exists} comprobaba la ruta con extensión y contestaba que sí.
 * Con las dos mitades de acuerdo -comprobar y dibujar piden lo mismo- la imagen
 * aparece.
 *
 * Aquí todo se normaliza: se acepta cualquier forma razonable de escribir la
 * ruta y se devuelve siempre la ResourceLocation canónica para dibujar.
 */
final class SiegeTextures {
    private SiegeTextures() { }

    /**
     * ResourceLocation de una textura del mod, tal como el motor la busca.
     *
     * Acepta {@code guide/x.png}, {@code textures/gui/guide/x.png},
     * {@code siege:textures/gui/guide/x.png} o {@code gui/guide/x}; todas
     * terminan en {@code siege:textures/gui/guide/x.png}.
     */
    static ResourceLocation texture(String raw) {
        return new ResourceLocation(SiegeMod.MOD_ID, file(raw));
    }

    /** La ruta del PNG dentro de {@code assets/<mod>/}, con su extensión. */
    static String file(String raw) {
        String path = normalize(raw);
        return path.endsWith(".png") || path.endsWith(".PNG") ? path : path + ".png";
    }

    /** La misma ruta, con {@code .png}; tolera una ResourceLocation vieja sin extensión. */
    private static ResourceLocation withPng(ResourceLocation texture) {
        String path = texture.getPath();
        if (path.endsWith(".png") || path.endsWith(".PNG")) return texture;
        return new ResourceLocation(texture.getNamespace(), path + ".png");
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
            return minecraft.getResourceManager().getResource(withPng(texture)).isPresent();
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    /** True cuando la ruta pedida corresponde a un PNG presente en el paquete. */
    static boolean exists(String raw) {
        return exists(texture(raw));
    }

    /** Cómo está una textura propia: presente y legible, ausente o ilegible. */
    enum State { PRESENT, ABSENT, BROKEN }

    /** Resultado ya averiguado, con el momento para poder repetirlo tras una recarga. */
    private record Cached(State state, long atMs) { }

    private static final java.util.Map<ResourceLocation, Cached> STATES = new java.util.concurrent.ConcurrentHashMap<>();
    private static final long RETRY_MS = 5_000L;

    /**
     * Comprueba que la textura no solo esté en el paquete, sino que Minecraft
     * pueda decodificarla.
     *
     * {@link #exists} pregunta por el archivo y alcanza para elegir un respaldo,
     * pero no dice si el motor pudo abrirlo: un PNG ilegible se dibuja como la
     * textura rosa de "falta". Aquí se decodifica una vez por textura y se
     * recuerda el resultado, con una ventana corta para volver a preguntar tras
     * recargar recursos.
     */
    static State state(ResourceLocation texture) {
        if (texture == null) return State.ABSENT;
        Cached cached = STATES.get(texture);
        long now = System.currentTimeMillis();
        if (cached != null && now - cached.atMs() < RETRY_MS) return cached.state();
        State state = probe(texture);
        STATES.put(texture, new Cached(state, now));
        return state;
    }

    /** Texturas ya avisadas: el informe nombra cada una una sola vez. */
    private static final java.util.Set<ResourceLocation> REPORTED =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * ¿Se puede dibujar esta textura?
     *
     * Si el PNG no está o el motor no pudo abrirlo, Minecraft pinta su textura
     * rosa de "falta" y la pantalla entera se vuelve ilegible. Quien dibuja puede
     * preguntar antes y dejar su fondo, que es lo que el jugador espera; aquí
     * queda además el motivo anotado para que el informe lo nombre.
     */
    static boolean drawable(ResourceLocation texture) {
        if (texture == null) return false;
        State state = state(texture);
        if (state == State.PRESENT) return true;
        if (REPORTED.add(texture)) {
            SiegeFaults.record("RES", (state == State.ABSENT
                    ? "falta la textura " : "no se pudo abrir la textura ") + texture);
        }
        return false;
    }

    private static State probe(ResourceLocation texture) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) return State.ABSENT;
        try {
            var resource = minecraft.getResourceManager().getResource(withPng(texture));
            if (resource.isEmpty()) return State.ABSENT;
            try (var stream = resource.get().open()) {
                com.mojang.blaze3d.platform.NativeImage image =
                        com.mojang.blaze3d.platform.NativeImage.read(stream);
                if (image == null) return State.BROKEN;
                int width = image.getWidth();
                int height = image.getHeight();
                image.close();
                return width > 0 && height > 0 ? State.PRESENT : State.BROKEN;
            }
        } catch (java.io.IOException | RuntimeException unreadable) {
            return State.BROKEN;
        }
    }
}
