package org.slf4j;

/** Doble de compilación: devuelve un logger que imprime en consola. */
public final class LoggerFactory {
    private LoggerFactory() { }

    public static Logger getLogger(String name) {
        return new Logger() {
            @Override public void info(String message) { System.out.println("[" + name + "] " + message); }
            @Override public void warn(String message) { System.err.println("[" + name + "] " + message); }
            @Override public void debug(String message) { }
            @Override public void error(String message) { System.err.println("[" + name + "] " + message); }
        };
    }
}
