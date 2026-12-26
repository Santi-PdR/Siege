package uy.santipdr.siege.client;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * CopyPasteMod — los textos del jugador atados a teclas.
 *
 * Copia fiel del parte de CEDA que vive en GripeVerde (CopyL / Dispatch): cada
 * ranura guarda un nombre corto, un mensaje de una linea y una tecla. Apretar la
 * tecla en partida manda el mensaje al chat; si empieza con "/" sale como
 * comando. La ficha se abre desde el menú de SIEGE.
 *
 * Decisiones que vienen heredadas de aquel mod y se conservan a proposito:
 *
 *  - Una tecla pertenece a una sola ranura. Asignarla a otra la libera de la
 *    anterior en lugar de dejar dos mensajes peleando por el mismo golpe.
 *  - El mensaje se limpia a una linea y se corta en 256 caracteres: es lo que
 *    acepta el chat de Minecraft, y respetar el limite UTF-16 evita partir un
 *    par sustituto.
 *  - Las teclas pueden ser del teclado o botones laterales del raton, porque la
 *    mano ya esta ahi cuando se juega.
 *
 * Deliberadamente sin Minecraft: toda la logica -validacion, colisiones,
 * persistencia- se prueba sin abrir el juego. La parte que toca el teclado vive
 * en {@link SiegeCopyPasteHotkeys} y la ficha en {@link SiegeCopyPasteScreen}.
 */
public final class SiegeCopyPasteLibrary {
    /** Identificador del mod, para que las clases del modelo no dependan del entrypoint. */
    public static final String MOD_ID = "siege";
    /** Cuantas ranuras ofrece la ficha. Veinte llenan dos paginas de diez. */
    public static final int SLOT_COUNT = 20;
    /** Sin tecla asignada. */
    public static final int UNBOUND = -1;
    /** Primer codigo que representa un boton del raton en lugar de una tecla. */
    public static final int MOUSE_BASE = 1000;
    public static final int MAX_MESSAGE = 256;
    public static final int MAX_NAME = 24;
    public static final String HEADER = "siege-copypaste/1";

    // Codigos GLFW que se usan para validar sin arrastrar LWJGL al modelo.
    private static final int KEY_SPACE = 32;
    private static final int KEY_LAST = 348;
    private static final int MOUSE_FIRST = 0;
    private static final int MOUSE_LAST = 7;

    private static final String SEPARATOR = "|";

    private final String[] names = new String[SLOT_COUNT];
    private final String[] messages = new String[SLOT_COUNT];
    private final int[] keys = new int[SLOT_COUNT];
    private long revision;

    public SiegeCopyPasteLibrary() {
        for (int i = 0; i < SLOT_COUNT; i++) {
            names[i] = defaultName(i);
            messages[i] = "";
            keys[i] = UNBOUND;
        }
    }

    public long revision() { return revision; }

    private void bump() { revision++; }

    // ------------------------------------------------------------- consulta

    public static boolean valid(int slot) { return slot >= 0 && slot < SLOT_COUNT; }

    public String name(int slot) { return valid(slot) ? names[slot] : defaultName(slot); }

    public String message(int slot) { return valid(slot) ? messages[slot] : ""; }

    public int key(int slot) { return valid(slot) ? keys[slot] : UNBOUND; }


    public boolean isBound(int slot) { return key(slot) != UNBOUND; }

    /** Ranuras con texto utilizable, que son las unicas que se pueden enviar. */
    public int countWithText() {
        int count = 0;
        for (String message : messages) if (message != null && !message.isBlank()) count++;
        return count;
    }

    /** Primera ranura sin texto, o 0 cuando ya estan todas escritas. */
    public int firstEmpty() {
        for (int i = 0; i < SLOT_COUNT; i++) if (messages[i].isBlank()) return i;
        return 0;
    }

    /**
     * Ranura distinta que ya tiene ese mismo texto, o {@link #UNBOUND}.
     *
     * Copiar un mensaje de una ranura a otra es normal; tener el mismo texto en
     * dos teclas casi siempre es un error, y la ficha lo avisa con el numero en
     * vez de dejarlo pasar. No se impide: el jugador decide.
     */
    public int duplicateOf(int slot, String value) {
        if (!valid(slot) || value == null) return UNBOUND;
        String needle = clean(value).trim();
        if (needle.isEmpty()) return UNBOUND;
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (i == slot) continue;
            if (messages[i] != null && messages[i].trim().equals(needle)) return i;
        }
        return UNBOUND;
    }

    /** Ranura que tiene esa tecla, o {@link #UNBOUND} cuando esta libre. */
    public int slotForKey(int binding) {
        if (binding == UNBOUND) return UNBOUND;
        for (int i = 0; i < SLOT_COUNT; i++) if (keys[i] == binding) return i;
        return UNBOUND;
    }

    // ------------------------------------------------------------- escritura

    public boolean setName(int slot, String value) {
        if (!valid(slot)) return false;
        String next = truncate(clean(value).trim(), MAX_NAME);
        if (next.isEmpty()) next = defaultName(slot);
        if (next.equals(names[slot])) return false;
        names[slot] = next;
        bump();
        return true;
    }

    public boolean setMessage(int slot, String value) {
        if (!valid(slot)) return false;
        String next = truncate(clean(value), MAX_MESSAGE);
        if (next.equals(messages[slot])) return false;
        messages[slot] = next;
        bump();
        return true;
    }

    /**
     * Ata una tecla a una ranura. Devuelve la ranura que perdio la tecla (o
     * {@link #UNBOUND} cuando no hubo colision) para que la ficha pueda avisar
     * que se movio en lugar de duplicar en silencio.
     */
    public int setKey(int slot, int binding) {
        if (!valid(slot)) return UNBOUND;
        int next = sanitize(binding, UNBOUND);
        int previousOwner = UNBOUND;
        if (next != UNBOUND) {
            for (int i = 0; i < SLOT_COUNT; i++) {
                if (i != slot && keys[i] == next) {
                    keys[i] = UNBOUND;
                    previousOwner = i;
                }
            }
        }
        if (keys[slot] == next) return previousOwner;
        keys[slot] = next;
        bump();
        return previousOwner;
    }

    public void clear(int slot) {
        if (!valid(slot)) return;
        messages[slot] = "";
        keys[slot] = UNBOUND;
        names[slot] = defaultName(slot);
        bump();
    }

    public void clearAll() {
        for (int i = 0; i < SLOT_COUNT; i++) {
            names[i] = defaultName(i);
            messages[i] = "";
            keys[i] = UNBOUND;
        }
        bump();
    }

    /**
     * Resuelve las invariantes otra vez despues de cargar: un archivo editado a
     * mano o una version anterior puede traer teclas duplicadas.
     */
    public boolean normalize() {
        boolean changed = false;
        for (int i = 0; i < SLOT_COUNT; i++) {
            int binding = keys[i];
            if (binding == UNBOUND) continue;
            if (!isValidBinding(binding)) {
                keys[i] = UNBOUND;
                changed = true;
                continue;
            }
            for (int previous = 0; previous < i; previous++) {
                if (keys[previous] == binding) {
                    keys[i] = UNBOUND;
                    changed = true;
                    break;
                }
            }
        }
        return changed;
    }

    // ---------------------------------------------------------- persistencia

    /**
     * Formato de una linea por ranura, todo URL-encoded:
     * {@code siege-copypaste/1}, seguido de {@code slot|nombre|mensaje|tecla}.
     * Codificar el texto es lo que permite
     * guardar acentos y tuberias sin que el formato se rompa.
     */
    public String encode() {
        StringBuilder out = new StringBuilder(HEADER).append('\n');
        for (int i = 0; i < SLOT_COUNT; i++) {
            out.append(i).append(SEPARATOR)
                    .append(encodeText(names[i])).append(SEPARATOR)
                    .append(encodeText(messages[i])).append(SEPARATOR)
                    .append(keys[i]).append('\n');
        }
        return out.toString();
    }

    /** True only when loading and re-encoding cannot silently discard a row or field. */
    public static boolean safelyDecodable(String content) {
        if (content == null) return false;
        String[] lines = content.split("\n", -1);
        if (lines.length == 0 || !lines[0].trim().equals(HEADER)) return false;
        boolean[] seen = new boolean[SLOT_COUNT];
        java.util.Set<Integer> bindings = new java.util.HashSet<>();
        for (int line = 1; line < lines.length; line++) {
            String row = lines[line].trim();
            if (row.isEmpty()) continue;
            String[] parts = row.split("\\|", -1);
            if (parts.length != 4) return false;
            try {
                int slot = Integer.parseInt(parts[0].trim());
                int binding = Integer.parseInt(parts[3].trim());
                if (!valid(slot) || seen[slot] || (binding != UNBOUND && !isValidBinding(binding))) return false;
                if (binding != UNBOUND && !bindings.add(binding)) return false;
                String name = URLDecoder.decode(parts[1], StandardCharsets.UTF_8);
                String message = URLDecoder.decode(parts[2], StandardCharsets.UTF_8);
                if (name.isBlank() || name.length() > MAX_NAME || message.length() > MAX_MESSAGE
                        || !clean(name).equals(name) || !clean(message).equals(message)
                        || name.indexOf('\uFFFD') >= 0 || message.indexOf('\uFFFD') >= 0) return false;
                seen[slot] = true;
            } catch (IllegalArgumentException malformed) {
                return false;
            }
        }
        return true;
    }

    public void decode(String content) {
        if (content == null) return;
        String[] lines = content.split("\n");
        if (lines.length == 0 || !lines[0].trim().equals(HEADER)) return;
        for (int line = 1; line < lines.length; line++) {
            String row = lines[line].trim();
            if (row.isEmpty()) continue;
            String[] parts = row.split("\\" + SEPARATOR, 4);
            if (parts.length != 4) continue;
            int slot = parseInt(parts[0], UNBOUND);
            if (!valid(slot)) continue;
            String decodedName = decodeText(parts[1]);
            names[slot] = decodedName.isBlank() ? defaultName(slot) : truncate(decodedName, MAX_NAME);
            messages[slot] = truncate(decodeText(parts[2]), MAX_MESSAGE);
            keys[slot] = sanitize(parseInt(parts[3], UNBOUND), UNBOUND);
        }
        normalize();
        bump();
    }

    /** Compatibilidad con copyl-messages.json: nombres, mensajes y teclas en paralelo. */
    public boolean importParallel(List<String> rawNames, List<String> rawMessages, List<Integer> rawKeys) {
        boolean changed = false;
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (rawNames != null && i < rawNames.size()) {
                String name = truncate(clean(rawNames.get(i)).trim(), MAX_NAME);
                if (!name.isEmpty() && !name.equals(names[i])) {
                    names[i] = name;
                    changed = true;
                }
            }
            if (rawMessages != null && i < rawMessages.size()) {
                String message = truncate(clean(rawMessages.get(i)), MAX_MESSAGE);
                if (!message.equals(messages[i])) {
                    messages[i] = message;
                    changed = true;
                }
            }
            if (rawKeys != null && i < rawKeys.size() && rawKeys.get(i) != null) {
                int binding = sanitize(rawKeys.get(i), UNBOUND);
                if (binding != keys[i]) {
                    keys[i] = binding;
                    changed = true;
                }
            }
        }
        if (changed) {
            normalize();
            bump();
        }
        return changed;
    }

    // ----------------------------------------------------------------- ayudas

    /** Codigos que SIEGE acepta: teclas reales o botones del raton codificados. */
    public static boolean isValidBinding(int binding) {
        if (binding == UNBOUND) return false;
        if (binding >= KEY_SPACE && binding <= KEY_LAST) return true;
        return isMouse(binding);
    }

    public static boolean isKeyboard(int binding) {
        return binding >= KEY_SPACE && binding <= KEY_LAST;
    }

    public static boolean isMouse(int binding) {
        int button = binding - MOUSE_BASE;
        return button >= MOUSE_FIRST && button <= MOUSE_LAST;
    }

    public static int encodeMouse(int button) {
        return button < MOUSE_FIRST || button > MOUSE_LAST ? UNBOUND : MOUSE_BASE + button;
    }

    public static int mouseButton(int binding) { return isMouse(binding) ? binding - MOUSE_BASE : -1; }

    public static int sanitize(int binding, int fallback) {
        if (binding == UNBOUND) return UNBOUND;
        return isValidBinding(binding) ? binding : fallback;
    }

    /**
     * Los modificadores sueltos no sirven como tecla de ranura: deben formar
     * parte de una asignacion completa.
     */
    public static boolean isModifierKey(int keyCode) {
        return keyCode == 340 || keyCode == 344   // shift izq/der
                || keyCode == 341 || keyCode == 345 // control izq/der
                || keyCode == 342 || keyCode == 346 // alt izq/der
                || keyCode == 343 || keyCode == 347 // super izq/der
                || keyCode == 280;
    }

    /**
     * Aviso cuando la tecla elegida ya hace algo en el juego.
     *
     * No se impide: hay jugadores que rebolean gustosos. Pero mandar un mensaje
     * cada vez que se abre el inventario es un error dificil de adivinar, asi
     * que la ficha lo dice en el momento de atar la tecla. Devuelve null cuando
     * la tecla esta libre de significado.
     */
    public static String reservedWarning(int binding, boolean spanish) {
        if (!isKeyboard(binding)) return null;
        String use = switch (binding) {
            case 340, 344 -> spanish ? "agacharse" : "sneaking";
            case 341, 345 -> spanish ? "correr" : "sprinting";
            case 258 -> spanish ? "abrir el chat o el inventario" : "opening chat or inventory";
            case 256 -> spanish ? "cerrar pantallas" : "closing screens";
            case 259 -> spanish ? "borrar texto" : "deleting text";
            case 69 -> spanish ? "abrir el inventario" : "opening the inventory";
            case 81 -> spanish ? "tirar el objeto en mano" : "dropping the held item";
            case 84 -> spanish ? "abrir el chat" : "opening chat";
            case 87, 65, 83, 68 -> spanish ? "caminar" : "walking";
            case 32 -> spanish ? "saltar" : "jumping";
            case 290 -> spanish ? "ayuda del juego" : "in-game help";
            case 294 -> spanish ? "recargar chunks" : "reloading chunks";
            case 300 -> spanish ? "pantalla completa" : "fullscreen";
            default -> null;
        };
        if (use == null) return null;
        String key = keyLabel(binding, spanish);
        return spanish
                ? key + " ya sirve para " + use + " · el mensaje se manda igual"
                : key + " already " + use + " · the message still fires";
    }

    public static String defaultName(int index) { return "Mensaje " + (index + 1); }

    /** Una sola linea, sin controles: lo mismo que exige el chat. */
    public static String clean(String value) {
        if (value == null || value.isEmpty()) return "";
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\r' || c == '\n' || Character.isISOControl(c)) {
                out.append(' ');
                continue;
            }
            if (Character.isHighSurrogate(c)) {
                if (i + 1 < value.length() && Character.isLowSurrogate(value.charAt(i + 1))) {
                    out.append(c).append(value.charAt(++i));
                } else {
                    out.append('?');
                }
                continue;
            }
            if (Character.isLowSurrogate(c)) {
                out.append('?');
                continue;
            }
            out.append(c);
        }
        return out.toString();
    }

    /** Corta respetando el limite UTF-16 sin partir un par sustituto. */
    public static String truncate(String cleaned, int limit) {
        if (cleaned == null) return "";
        if (cleaned.length() <= limit) return cleaned;
        int end = limit;
        if (end > 0 && Character.isHighSurrogate(cleaned.charAt(end - 1))) end--;
        return cleaned.substring(0, end);
    }

    public static String encodeText(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    public static String decodeText(String value) {
        if (value == null || value.isEmpty()) return "";
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException malformed) {
            return "";
        }
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException invalid) {
            return fallback;
        }
    }

    /** Etiqueta corta de una tecla, sin depender del juego. */
    public static String keyLabel(int binding, boolean spanish) {
        if (binding == UNBOUND) return spanish ? "sin tecla" : "no key";
        if (isMouse(binding)) {
            int button = mouseButton(binding);
            if (button >= 3) return (spanish ? "Lateral " : "Side ") + (button + 1);
            return (spanish ? "Ratón " : "Mouse ") + (button + 1);
        }
        if (binding >= 320 && binding <= 329) return "NUM " + (binding - 320);
        String named = namedKey(binding, spanish);
        if (named != null) return named;
        return "Tecla " + binding;
    }

    private static String namedKey(int binding, boolean spanish) {
        return switch (binding) {
            case 32 -> "ESPACIO";
            case 39 -> "'";
            case 44 -> ",";
            case 45 -> "-";
            case 46 -> ".";
            case 47 -> "/";
            case 59 -> ";";
            case 61 -> "=";
            case 91 -> "[";
            case 92 -> "\\";
            case 93 -> "]";
            case 96 -> "`";
            case 256 -> "ESC";
            case 257 -> "ENTER";
            case 258 -> "TAB";
            case 259 -> "RETROCESO";
            case 261 -> "SUPR";
            case 262 -> "DER";
            case 263 -> "IZQ";
            case 264 -> "ABAJO";
            case 265 -> "ARRIBA";
            case 266 -> "REPÁG";
            case 267 -> "AVPÁG";
            case 268 -> "INICIO";
            case 269 -> "FIN";
            case 280 -> "BLOQ MAYÚS";
            case 290 -> "F1";
            case 291 -> "F2";
            case 292 -> "F3";
            case 293 -> "F4";
            case 294 -> "F5";
            case 295 -> "F6";
            case 296 -> "F7";
            case 297 -> "F8";
            case 298 -> "F9";
            case 299 -> "F10";
            case 300 -> "F11";
            case 301 -> "F12";
            case 340 -> "SHIFT";
            case 341 -> "CTRL";
            case 342 -> "ALT";
            case 343 -> "SUPER";
            case 344 -> "SHIFT DER";
            case 345 -> "CTRL DER";
            case 346 -> "ALT GR";
            case 347 -> "SUPER DER";
            case 348 -> "MENÚ";
            default -> null;
        };
    }

    public static String describeCount(int withText, boolean spanish) {
        return spanish
                ? withText + " de " + SLOT_COUNT + " ranuras con texto"
                : withText + " of " + SLOT_COUNT + " slots with text";
    }

    public static String describeMessage(String message) {
        return message == null ? "" : message.strip();
    }

    /** Ruta del archivo propio dentro de la carpeta de configuracion. */
    public static Path fileFor(Path configDir) {
        return configDir.resolve("siege-copypaste.txt");
    }

    /** Archivos de CopyL que se leen una sola vez para traer lo que ya existia. */
    public static List<String> legacyFiles() {
        return List.of("copyl-messages.json", "copyl.json", "lclient.json");
    }

    /** Solo para pruebas y para el detalle de diagnostico. */
    public String debugLine() {
        return String.format(Locale.ROOT, "bound=%d text=%d", boundCount(), countWithText());
    }

    public int boundCount() {
        int bound = 0;
        for (int key : keys) if (key != UNBOUND) bound++;
        return bound;
    }
}
