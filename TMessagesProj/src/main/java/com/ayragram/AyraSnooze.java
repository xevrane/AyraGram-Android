package com.ayragram;

import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Chats that leave the list and come back to the top by themselves. Kept on this phone only. */
public final class AyraSnooze {

    private static final class State {
        final ConcurrentHashMap<Long, Long> till = new ConcurrentHashMap<>(); // seconds
        final ConcurrentHashMap<Long, Long> back = new ConcurrentHashMap<>(); // when it came back, seconds
    }

    private static final ConcurrentHashMap<Long, State> states = new ConcurrentHashMap<>();
    private static final Runnable checker = AyraSnooze::check;

    private AyraSnooze() {
    }

    // sorting the chat list asks for every pair of chats, so the way to the answer has to be short
    private static final State[] fast = new State[UserConfig.MAX_ACCOUNT_COUNT];

    private static State state(int account) {
        final State known = fast[account];
        return known != null ? known : find(account);
    }

    private static State find(int account) {
        final long key = UserConfig.getInstance(account).getClientUserId();
        State s = states.get(key);
        if (s == null) {
            synchronized (states) {
                s = states.get(key);
                if (s == null) {
                    s = new State();
                    load("snooze_" + key, s.till);
                    load("snoozeBack_" + key, s.back);
                    states.put(key, s);
                }
            }
        }
        if (key != 0) fast[account] = s;
        return s;
    }

    private static void load(String key, Map<Long, Long> to) {
        try {
            final JSONObject o = new JSONObject(AyraConfig.prefs().getString(key, "{}"));
            for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) {
                final String id = it.next();
                to.put(Long.parseLong(id), o.getLong(id));
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private static void save(int account, State s) {
        final long key = UserConfig.getInstance(account).getClientUserId();
        try {
            final JSONObject till = new JSONObject(), back = new JSONObject();
            for (Map.Entry<Long, Long> e : s.till.entrySet()) till.put(String.valueOf(e.getKey()), (long) e.getValue());
            for (Map.Entry<Long, Long> e : s.back.entrySet()) back.put(String.valueOf(e.getKey()), (long) e.getValue());
            AyraConfig.prefs().edit().putString("snooze_" + key, till.toString()).putString("snoozeBack_" + key, back.toString()).apply();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private static long now() {
        return System.currentTimeMillis() / 1000;
    }

    public static boolean snoozed(int account, long dialogId) {
        final State s = state(account);
        if (s.till.isEmpty() || !AyraConfig.snooze.get()) return false;
        final Long till = s.till.get(dialogId);
        return till != null && till > now();
    }

    /** The date for sorting: a chat that came back counts as new. */
    public static long date(int account, long dialogId, long date) {
        final State s = state(account);
        if (s.back.isEmpty()) return date;
        final Long back = s.back.get(dialogId);
        return back != null && back > date ? back : date;
    }

    public static long till(int account, long dialogId) {
        final Long till = state(account).till.get(dialogId);
        return till == null ? 0 : till;
    }

    public static ArrayList<Long> list(int account) {
        final Map<Long, Long> map = state(account).till;
        final ArrayList<Long> ids = new ArrayList<>(map.keySet());
        Collections.sort(ids, (a, b) -> Long.compare(till(account, a), till(account, b)));
        return ids;
    }

    public static void snooze(int account, long dialogId, long tillSeconds) {
        final State s = state(account);
        s.till.put(dialogId, tillSeconds);
        s.back.remove(dialogId);
        save(account, s);
        refresh(account);
        plan();
    }

    public static void bringBack(int account, long dialogId) {
        final State s = state(account);
        if (s.till.remove(dialogId) == null) return;
        s.back.put(dialogId, now());
        save(account, s);
        refresh(account);
    }

    private static void refresh(int account) {
        MessagesController.getInstance(account).sortDialogs(null);
        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.dialogsNeedReload);
    }

    /** Brings back every chat whose time has come. UI thread. */
    public static void check() {
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (!UserConfig.getInstance(a).isClientActivated()) continue;
            final State s = state(a);
            if (s.till.isEmpty()) continue;
            boolean changed = false;
            for (Map.Entry<Long, Long> e : s.till.entrySet()) {
                if (e.getValue() <= now()) {
                    s.till.remove(e.getKey());
                    s.back.put(e.getKey(), e.getValue());
                    changed = true;
                }
            }
            if (changed) {
                save(a, s);
                refresh(a);
            }
        }
        plan();
    }

    private static void plan() {
        AndroidUtilities.cancelRunOnUIThread(checker);
        long next = Long.MAX_VALUE;
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (!UserConfig.getInstance(a).isClientActivated()) continue;
            for (long till : state(a).till.values()) next = Math.min(next, till);
        }
        if (next != Long.MAX_VALUE) {
            AndroidUtilities.runOnUIThread(checker, Math.max(1000, Math.min(3600_000L, (next - now()) * 1000 + 500)));
        }
    }

    public static long tonight() {
        return at(0, 20);
    }

    public static long tomorrow() {
        return at(1, 9);
    }

    public static long monday() {
        final int day = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);
        return at((Calendar.MONDAY - day + 6) % 7 + 1, 9);
    }

    private static long at(int days, int hour) {
        final Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, days);
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        return c.getTimeInMillis() / 1000;
    }

    static void loggedOut(long userId) {
        states.remove(userId);
        java.util.Arrays.fill(fast, null);
        AyraConfig.prefs().edit().remove("snooze_" + userId).remove("snoozeBack_" + userId).apply();
    }
}
