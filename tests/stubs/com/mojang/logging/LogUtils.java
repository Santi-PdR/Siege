package com.mojang.logging;
/** Logging adapter for the Minecraft-free tests: forwards to the console. */
public final class LogUtils {
    private static final TestLogger LOGGER = new TestLogger();
    public static TestLogger getLogger() { return LOGGER; }
    public static final class TestLogger {
        /** Accepts a full message, so tests do not need to format it first. */
        public void warn(String message) { System.err.println(message); }
        public void warn(String message, Throwable error) { System.err.println(message); }
        public void info(String message) { System.out.println(message); }
        public void debug(String message, Throwable error) { System.err.println(message); }
    }
}
