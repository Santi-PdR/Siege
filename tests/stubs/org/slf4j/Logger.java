package org.slf4j;

/** Doble de compilación del logger que trae Forge. */
public interface Logger {
    void info(String message);
    void warn(String message);
    void debug(String message);
    void error(String message);
}
