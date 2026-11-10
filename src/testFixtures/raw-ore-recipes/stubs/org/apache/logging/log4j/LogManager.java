package org.apache.logging.log4j;

public class LogManager {
    public static Logger getLogger(String name) { return new Logger(); }
    public static class Logger {
        public void error(String message, Throwable error) {
            throw new AssertionError(message, error);
        }
    }
}
