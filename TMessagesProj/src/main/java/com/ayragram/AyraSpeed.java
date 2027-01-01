package com.ayragram;

import android.app.ActivityManager;
import android.content.Context;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.SharedConfig;

/** How much of the phone the app may use to load pictures sooner. Weak phones keep Telegram's own values. */
public final class AyraSpeed {

    /** Small files, such as profile photos and gifts, that load from one server at the same time. */
    public static final int SMALL_FILES = 10;
    /** How long new downloads are collected before they start, in milliseconds. */
    public static final int QUEUE_DELAY = 5;

    public static boolean fastNetwork() {
        return AyraConfig.fastTransfers.get()
            && (ApplicationLoader.isConnectedToWiFi() || AyraConfig.fastMobile.get())
            && !ApplicationLoader.isConnectionSlow()
            && SharedConfig.getDevicePerformanceClass() != SharedConfig.PERFORMANCE_CLASS_LOW;
    }

    private AyraSpeed() {
    }

    /** Threads that turn picture files into bitmaps. */
    public static int decodeThreads() {
        final int cores = Runtime.getRuntime().availableProcessors();
        if (cores < 4 || SharedConfig.getDevicePerformanceClass() == SharedConfig.PERFORMANCE_CLASS_LOW) return 1;
        return cores >= 8 ? 3 : 2;
    }

    /** Megabytes of decoded pictures to keep, so that scrolling back shows them at once. */
    public static int pictureMemory(int normal) {
        try {
            final ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
            ((ActivityManager) ApplicationLoader.applicationContext.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(info);
            final long gb = 1024L * 1024 * 1024;
            if (info.totalMem > 7 * gb) return Math.max(normal, 90);
            if (info.totalMem > 5 * gb) return Math.max(normal, 64);
            if (info.totalMem > 3 * gb) return Math.max(normal, 45);
        } catch (Exception ignore) {
        }
        return normal;
    }
}
