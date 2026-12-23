package org.slf4j;

/** Doble de compilación del logger que trae Forge. */
public interface Logger {
    void info(String message);
    void warn(String message);
    default void warn(String message, Throwable error) { warn(message + ": " + error); }
    default void warn(String message, Object value) { warn(message.replace("{}", String.valueOf(value))); }
    void debug(String message);
    void error(String message);
}
