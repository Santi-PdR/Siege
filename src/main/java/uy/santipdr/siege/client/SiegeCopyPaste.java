package uy.santipdr.siege.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * CopyPasteMod — estado en memoria del sistema, dueno del archivo propio.
 *
 * Vive en {@code config/siege-copypaste.txt} y nunca escribe en la carpeta de
 * CopyL: lo que habia ahi se lee una sola vez y se copia. Desde ese momento
 * SIEGE no necesita a CopyL instalado, ni lo pisa si el jugador lo tiene.
 *
 * La pantalla y los atajos hablan con esta clase; ninguno de los dos toca el
 * disco directamente, asi una pulsacion de tecla nunca bloquea un cuadro.
 */
public final class SiegeCopyPaste {
    /** Lo que acepta el chat de Minecraft en un solo mensaje. */
    private static final int MAX_OUTGOING = 256;

    private static SiegeCopyPasteLibrary LIBRARY = new SiegeCopyPasteLibrary();
    private static final List<Runnable> LISTENERS = new ArrayList<>();
    private static boolean loaded;
    private static boolean loadFailed;
    private static boolean dirty;
    private static boolean lastSaveSucceeded = true;
    private static String persistedContent = "";
    private static boolean persistedFileExists;
    private static String importedFrom = "";

    private SiegeCopyPaste() { }

    public static Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    public static Path file() {
        return SiegeCopyPasteLibrary.fileFor(configDir());
    }

    public static synchronized SiegeCopyPasteLibrary library() {
        ensureLoaded();
        return LIBRARY;
    }

    public static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        Path own = file();
        loadFailed = false;
        try {
            if (Files.isRegularFile(own)) {
                String content = Files.readString(own, StandardCharsets.UTF_8);
                if (!SiegeCopyPasteLibrary.safelyDecodable(content))
                    throw new java.io.IOException("CopyPaste file has ambiguous or malformed entries");
                LIBRARY.decode(content);
                persistedContent = content;
                persistedFileExists = true;
                lastSaveSucceeded = true;
                return;
            }
            if (!Files.notExists(own)) throw new java.io.IOException("CopyPaste file is inaccessible");
        } catch (Exception unreadable) {
            // El archivo está, pero no se puede leer (formato viejo, texto cortado).
            // Antes la pantalla se quedaba en "ERROR DE ARCHIVO" para siempre y no
            // dejaba guardar nada. Se aparta con otro nombre —nunca se borra— y la
            // libreta arranca vacía, que es lo único que deja al jugador trabajar.
            SiegeFaults.record("CPS", unreadable);
            setAside(own);
            loadFailed = false;
            lastSaveSucceeded = true;
            persistedContent = "";
            persistedFileExists = false;
            importLegacy();
            return;
        }
        persistedContent = "";
        persistedFileExists = false;
        lastSaveSucceeded = true;
        importLegacy();
    }

    /**
     * Aparta un archivo ilegible sin destruirlo: se renombra al lado del original.
     *
     * El jugador puede recuperarlo a mano, y su libreta vuelve a funcionar en vez
     * de quedar bloqueada por un archivo que ya no se puede decodificar.
     */
    private static void setAside(Path own) {
        try {
            Path target = own.resolveSibling(own.getFileName() + ".ilegible-" + System.currentTimeMillis() + ".bak");
            Files.move(own, target);
            SiegeFaults.record("CPS", "archivo ilegible apartado como " + target.getFileName());
        } catch (Exception ignored) {
            SiegeFaults.record("CPS", ignored);
        }
    }

    /**
     * Importa lo que haya dejado CopyL, una sola vez y sin modificarlo. Si no
     * hay nada, las ranuras quedan vacias: nunca se inventan mensajes.
     */
    private static void importLegacy() {
        Path config = configDir();
        Path messages = config.resolve("copyl-messages.json");
        boolean imported = false;
        if (Files.isRegularFile(messages)) {
            try {
                String json = Files.readString(messages, StandardCharsets.UTF_8);
                List<String> names = stringArray(json, "names");
                List<String> texts = stringArray(json, "messages");
                List<Integer> keys = intArray(json, "keyCodes");
                if (LIBRARY.importParallel(names, texts, keys)) imported = true;
                importedFrom = "copyl-messages.json";
            } catch (Exception ignored) { SiegeFaults.record("CPS", ignored); }
        }
        if (imported) save();
    }

    private static final Pattern STRING_ARRAY = Pattern.compile(
            "\"(names|messages)\"\\s*:\\s*\\[(.*?)\\]", Pattern.DOTALL);
    private static final Pattern INT_ARRAY = Pattern.compile(
            "\"(keyCodes|keys)\"\\s*:\\s*\\[([^\\]]*)\\]", Pattern.DOTALL);
    private static final Pattern STRING_ITEM = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");

    private static List<String> stringArray(String json, String field) {
        Matcher array = STRING_ARRAY.matcher(json);
        while (array.find()) {
            if (!array.group(1).equals(field)) continue;
            List<String> out = new ArrayList<>();
            Matcher item = STRING_ITEM.matcher(array.group(2));
            while (item.find()) out.add(unescape(item.group(1)));
            return out;
        }
        return List.of();
    }

    private static List<Integer> intArray(String json, String field) {
        Matcher array = INT_ARRAY.matcher(json);
        while (array.find()) {
            if (!array.group(1).equals(field)) continue;
            List<Integer> out = new ArrayList<>();
            for (String part : array.group(2).split(",")) {
                String value = part.trim();
                if (value.isEmpty()) continue;
                try {
                    out.add(Integer.parseInt(value));
                } catch (NumberFormatException invalid) {
                    out.add(SiegeCopyPasteLibrary.UNBOUND);
                }
            }
            return out;
        }
        return List.of();
    }

    private static String unescape(String value) {
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c != '\\' || i + 1 >= value.length()) {
                out.append(c);
                continue;
            }
            char next = value.charAt(++i);
            switch (next) {
                case 'n' -> out.append(' ');
                case 't' -> out.append(' ');
                case 'r' -> out.append(' ');
                case '"' -> out.append('"');
                case '\\' -> out.append('\\');
                case 'u' -> {
                    if (i + 4 < value.length()) {
                        try {
                            out.append((char) Integer.parseInt(value.substring(i + 1, i + 5), 16));
                            i += 4;
                        } catch (NumberFormatException invalid) {
                            out.append('?');
                        }
                    }
                }
                default -> out.append(next);
            }
        }
        return out.toString();
    }

    // ------------------------------------------------------------- escritura

    public static synchronized boolean save() {
        ensureLoaded();
        if (loadFailed) { lastSaveSucceeded = false; return false; }
        Path target = file();
        Path temporary = null;
        try {
            Files.createDirectories(target.getParent());
            if (Files.isRegularFile(target)) {
                String current = Files.readString(target, StandardCharsets.UTF_8);
                if (!persistedFileExists || !current.equals(persistedContent)) {
                    loadFailed = true;
                    throw new java.io.IOException("CopyPaste file changed externally; reload required");
                }
            } else if (!Files.notExists(target)) {
                throw new java.io.IOException("CopyPaste file is inaccessible");
            } else if (persistedFileExists) {
                loadFailed = true;
                throw new java.io.IOException("CopyPaste file disappeared externally; reload required");
            }
            String content = LIBRARY.encode();
            temporary = Files.createTempFile(target.getParent(), "siege-copypaste", ".tmp");
            Files.writeString(temporary, content, StandardCharsets.UTF_8);
            try (var channel = java.nio.channels.FileChannel.open(temporary, java.nio.file.StandardOpenOption.WRITE)) {
                channel.force(true);
            }
            // Recheck after preparing the temporary file; other processes can
            // still race between this comparison and the atomic move.
            if (Files.isRegularFile(target)) {
                if (!persistedFileExists || !Files.readString(target, StandardCharsets.UTF_8).equals(persistedContent)) {
                    loadFailed = true;
                    throw new java.io.IOException("CopyPaste file changed externally; reload required");
                }
            } else if (!Files.notExists(target) || persistedFileExists) {
                loadFailed = true;
                throw new java.io.IOException("CopyPaste file disappeared externally; reload required");
            }
            if (!persistedFileExists) {
                try { Files.createLink(target, temporary); }
                catch (UnsupportedOperationException | java.io.IOException unsupported) {
                    Files.move(temporary, target); // never replace a concurrent creator
                }
            } else {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            }
            persistedContent = content;
            persistedFileExists = true;
            dirty = false;
            lastSaveSucceeded = true;
            return true;
        } catch (Exception failure) {
            lastSaveSucceeded = false;
            SiegeFaults.record("CPS", failure);
            return false;
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (Exception ignored) { SiegeFaults.record("CPS", ignored); }
            }
        }
    }

    /**
     * Copia legible de la libreta, con la fecha en el nombre.
     *
     * El archivo propio es un formato con codificacion URL para no romperse con
     * acentos ni tuberias; util para el programa, ilegible para quien quiere
     * revisar o mover sus mensajes a mano. Esta copia es texto plano con una
     * linea por ranura, y se escribe antes de cualquier cambio grande para que
     * haya algo que recuperar.
     */
    public static synchronized Path exportBackup() {
        ensureLoaded();
        Path target = configDir().resolve("siege-copypaste-backup-" + System.currentTimeMillis()
                + "-" + java.util.UUID.randomUUID() + ".txt");
        try {
            Files.createDirectories(target.getParent());
            // This is an explicit export. Never truncate a previous export,
            // even when requests share a timestamp or the destination exists.
            Files.writeString(target, describeBackup(), StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE_NEW, java.nio.file.StandardOpenOption.WRITE);
            lastBackup = target.getFileName().toString();
            return target;
        } catch (Exception failure) {
            lastBackup = "";
            SiegeFaults.record("CPS", failure);
            return null;
        }
    }

    private static String lastBackup = "";

    /** Nombre de la ultima copia, o cadena vacia si nunca se hizo. */
    public static synchronized String lastBackup() { return lastBackup; }

    /** La libreta en texto plano: numero, tecla y mensaje por linea. */
    public static synchronized String describeBackup() {
        ensureLoaded();
        StringBuilder out = new StringBuilder();
        out.append("SIEGE CopyPasteMod — copia legible\n");
        out.append("\n");
        for (int slot = 0; slot < SiegeCopyPasteLibrary.SLOT_COUNT; slot++) {
            String message = LIBRARY.message(slot);
            if (message == null || message.isBlank()) continue;
            out.append(String.format(java.util.Locale.ROOT, "%02d", slot + 1))
                    .append("  [").append(SiegeCopyPasteLibrary.keyLabel(LIBRARY.key(slot), true)).append("]  ")
                    .append(LIBRARY.name(slot)).append(": ")
                    .append(SiegeCopyPasteLibrary.clean(message))
                    .append('\n');
        }
        out.append("\n").append(LIBRARY.debugLine()).append('\n');
        return out.toString();
    }

    /** Marca cambios sin escribir: el cuadro agrupa las pulsaciones. */
    public static synchronized void markDirty() {
        dirty = true;
    }

    public static synchronized boolean hasPendingSave() {
        return dirty;
    }

    public static synchronized boolean lastSaveSucceeded() {
        return lastSaveSucceeded;
    }

    public static synchronized String importedFrom() {
        ensureLoaded();
        return importedFrom;
    }

    // --------------------------------------------------------------- cambios

    public static synchronized void onChange() {
        dirty = true;
        for (Runnable listener : List.copyOf(LISTENERS)) {
            try {
                listener.run();
            } catch (RuntimeException ignored) { SiegeFaults.record("CPS", ignored); }
        }
    }

    public static synchronized void addListener(Runnable listener) {
        if (listener != null && !LISTENERS.contains(listener)) LISTENERS.add(listener);
    }

    public static synchronized void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }

    // ---------------------------------------------------------------- envío

    /** Envia una ranura: "/comando" sale como comando y el resto como chat. */
    public static boolean send(int slot) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.player == null) return false;
        return send(minecraft, slot);
    }

    /**
     * La conexion se pide por el jugador, no por el campo `connection`, para no
     * depender de un detalle interno y poder probar el envio con el doble del
     * cliente. Devuelve true solo cuando el mensaje salio de verdad.
     */
    public static boolean send(Minecraft minecraft, int slot) {
        if (minecraft == null || minecraft.player == null) return false;
        String message = SiegeCopyPasteLibrary.describeMessage(library().message(slot));
        if (message.isEmpty()) return false;
        if (message.length() > MAX_OUTGOING) message = message.substring(0, MAX_OUTGOING);
        ClientPacketListener connection = minecraft.player.connection;
        if (connection == null) return false;
        if (message.startsWith("/") && message.length() > 1) {
            connection.sendCommand(message.substring(1));
        } else if (message.startsWith("/")) {
            return false;
        } else {
            connection.sendChat(message);
        }
        return true;
    }

    /** Texto listo para el HUD de confirmacion. */
    public static Component sentLabel(int slot, boolean spanish) {
        String name = library().name(slot);
        return Component.literal((spanish ? "ENVIADO · " : "SENT · ") + name);
    }

    /**
     * Vuelve a leer el archivo del disco cuando lo solicita el llamador.
     *
     * Se parte de una biblioteca vacia a proposito: decodificar sobre la que ya
     * estaba dejaria vivos los mensajes que el jugador acaba de borrar desde
     * otro editor.
     */
    public static synchronized void reload() {
        SiegeCopyPasteLibrary previous = LIBRARY;
        boolean previousDirty = dirty;
        String previousImport = importedFrom;
        LIBRARY = new SiegeCopyPasteLibrary();
        loaded = false;
        importedFrom = "";
        dirty = false;
        ensureLoaded();
        if (loadFailed) {
            LIBRARY = previous;
            dirty = previousDirty;
            importedFrom = previousImport;
            return;
        }
        onChange();
    }

    /** Solo pruebas: borra el archivo propio del cliente y arranca de cero. */
    public static synchronized void clearForTests(Path configDir) {
        try {
            Files.deleteIfExists(SiegeCopyPasteLibrary.fileFor(configDir));
        } catch (java.io.IOException ignored) { SiegeFaults.record("CPS", ignored); }
        reload();
    }
}
