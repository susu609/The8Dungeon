package net.susu609.the8dungeon.util;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

public final class LogUtil {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final StackWalker WALKER = StackWalker.getInstance();

    private LogUtil() {
    }

    private static String getCaller() {
        return WALKER.walk(frames -> frames.filter(frame -> !frame.getClassName().equals(LogUtil.class.getName())).findFirst().map(frame -> "\n\tat " + frame.toStackTraceElement()).orElse(""));
    }

    public static void info(String message) {
        LOGGER.info("{}{}", message, getCaller());
    }

    public static void warn(String message) {
        LOGGER.warn("{}{}", message, getCaller());
    }

    public static void error(String message) {
        LOGGER.error("{}{}", message, getCaller());
    }

    public static void debug(String message) {
        if (LOGGER.isDebugEnabled()) {
            LOGGER.debug("{}{}", message, getCaller());
        }
    }
}