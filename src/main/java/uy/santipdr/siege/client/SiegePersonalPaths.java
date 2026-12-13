package uy.santipdr.siege.client;

import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Path;

/**
 * Single source of truth for the player-owned music folder.
 * Everything lives inside the client config directory so uninstalling the mod
 * leaves the player's files untouched and easy to find.
 */
public final class SiegePersonalPaths {
    private static final String FOLDER = "siege";
    private static final String MUSIC = "personal-music";
    private static final String LIBRARY = "siege-personal-music.txt";

    private SiegePersonalPaths() { }

    public static Path root() {
        return FMLPaths.CONFIGDIR.get().resolve(FOLDER);
    }

    public static Path musicDir() {
        return root().resolve(MUSIC);
    }

    public static Path libraryFile() {
        return root().resolve(LIBRARY);
    }
}
