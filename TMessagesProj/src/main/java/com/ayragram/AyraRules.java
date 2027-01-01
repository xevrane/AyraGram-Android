package com.ayragram;

/** Pure policy shared by Android and the local smoke tests. */
public final class AyraRules {
    // These are local queue sizes. Account state and server waits are unchanged.
    public static final int LARGE_WINDOW = 16 * 1024 * 1024;

    public static int downloadWindow(boolean wide, int normal) {
        return wide ? Math.max(normal, LARGE_WINDOW) : normal;
    }

    public static int uploadWindowKB(boolean wide, int normalKB) {
        return wide ? Math.max(normalKB, LARGE_WINDOW / 1024) : normalKB;
    }

    public static int connections(boolean wide, int normal, int available) {
        return wide ? available : normal;
    }

    private AyraRules() {}

    static boolean inScope(long self, long sender, long dialog, long peer, int topic, long actualTopic, int id) {
        return self > 0 && self == sender && dialog < 0 && peer == dialog && id > 0
                && (topic == 0 || (topic > 0 && actualTopic == topic));
    }

    static boolean shouldNotify(int build, int installed, int announced, int shown) {
        return installed > 0 && build > installed && build > announced && build > shown;
    }
}
