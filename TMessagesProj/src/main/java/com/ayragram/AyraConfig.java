package com.ayragram;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;
import org.telegram.messenger.ApplicationLoader;

import java.util.ArrayList;
import java.util.Calendar;

/** The switches of AyraGram's own features. Values are kept in memory, so reading one is free. */
public final class AyraConfig {

    private static final ArrayList<Flag> flags = new ArrayList<>();
    private static final ArrayList<Num> nums = new ArrayList<>();
    private static volatile SharedPreferences prefs;

    public static final Flag hideGreeting = flag("hideGreeting", false);
    public static final Flag widePosts = flag("widePosts", false);
    public static final Flag fastTransfers = flag("fastTransfers", true);
    public static final Flag fastMobile = flag("fastMobile", false);
    public static final Flag quickMedia = flag("quickMedia", true);
    public static final Flag dragSelection = flag("dragSelection", true);
    public static final Num roundShape = num("roundShape", 0);
    public static final Num stickerTime = num("stickerTime", 0);

    // Features
    public static final Flag quickJump = flag("quickJump", true);
    public static final Flag catchUp = flag("catchUp", true);
    public static final Flag waiting = flag("waiting", true);
    public static final Flag snooze = flag("snooze", true);

    // Premium features that the phone does alone
    public static final Flag localPremium = flag("localPremium", false);

    // Ghost mode
    public static final Flag ghostShared = flag("ghostShared", true);
    public static final Flag ghostReadOnReply = flag("ghostReadOnReply", true);
    public static final Flag ghostWarning = flag("ghostWarning", true);
    public static final Flag ghostDelay = flag("ghostDelay", false);
    public static final Flag ghostSilent = flag("ghostSilent", false);
    public static final Flag ghostStoryAsk = flag("ghostStoryAsk", true);
    public static final Flag ghostDaily = flag("ghostDaily", false);
    public static final Num ghostFrom = num("ghostFrom", 9 * 60);
    public static final Num ghostTill = num("ghostTill", 18 * 60);

    // History and filters
    public static final Flag saveDeleted = flag("saveDeleted", false);
    public static final Flag saveEdits = flag("saveEdits", false);
    public static final Flag filters = flag("filters", false);
    public static final Flag hideBlocked = flag("hideBlocked", false);

    // Chats
    public static final Flag hideAds = flag("hideAds", true);
    public static final Flag hideStories = flag("hideStories", false);
    public static final Flag askSticker = flag("askSticker", false);
    public static final Flag askGif = flag("askGif", false);
    public static final Flag askVoice = flag("askVoice", false);
    public static final Flag askRound = flag("askRound", false);
    public static final Flag googleTranslate = flag("googleTranslate", false);
    public static final Flag betterLinks = flag("betterLinks", false);
    public static final Flag showIds = flag("showIds", true);
    public static final Flag seconds = flag("seconds", false);
    public static final Flag hideChannelReactions = flag("hideChannelReactions", false);
    public static final Flag hideGroupReactions = flag("hideGroupReactions", false);
    public static final Flag hidePrivateReactions = flag("hidePrivateReactions", false);

    public static final Flag yandexTranslate = flag("yandexTranslate", false);
    public static final Flag onlyAdded = flag("onlyAdded", false);
    public static final Flag noCovers = flag("noCovers", false);

    // Look and motion
    public static final Flag hideAllChats = flag("hideAllChats", false);
    public static final Flag hideTabCounters = flag("hideTabCounters", false);
    public static final Flag noTail = flag("noTail", false);
    public static final Flag iconMarks = flag("iconMarks", false);
    public static final Num codeFont = num("codeFont", 0);
    public static final Num avatarCorners = num("avatarCorners", 100); // percent, 100 is a circle
    public static final Num motion = num("motion", 2); // from slow to fast, 2 is normal
    public static final Flag softPress = flag("softPress", true);

    // Updates
    public static final Flag autoUpdate = flag("autoUpdate", true);

    // Quiet and private
    public static final Flag quietHours = flag("quietHours", false);
    public static final Num quietFrom = num("quietFrom", 22 * 60);
    public static final Num quietTill = num("quietTill", 7 * 60);
    public static final Flag streamer = flag("streamer", false);

    private AyraConfig() {
    }

    public static SharedPreferences prefs() {
        SharedPreferences p = prefs;
        if (p == null) {
            p = prefs = ApplicationLoader.applicationContext.getSharedPreferences("ayragram", Context.MODE_PRIVATE);
        }
        return p;
    }

    public static boolean between(int from, int till) {
        final Calendar c = Calendar.getInstance();
        final int now = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        return from == till || (from < till ? now >= from && now < till : now >= from || now < till);
    }

    public static boolean quietNow() {
        return quietHours.get() && between(quietFrom.get(), quietTill.get());
    }

    public static String minutes(int m) {
        final Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, m / 60);
        c.set(Calendar.MINUTE, m % 60);
        return org.telegram.messenger.LocaleController.getInstance().getFormatterDay().format(c.getTimeInMillis());
    }

    /** How long an animation lasts, compared with normal. */
    public static float motionScale() {
        switch (motion.get()) {
            case 0: return 1.6f;
            case 1: return 1.25f;
            case 3: return 0.8f;
            case 4: return 0.6f;
        }
        return 1f;
    }

    /** Removes what was kept for this account. */
    public static void loggedOut(long userId) {
        if (userId == 0) return;
        AyraGhost.loggedOut(userId);
        AyraSnooze.loggedOut(userId);
        AyraLock.loggedOut(userId);
        AyraHistory.loggedOut(userId);
        AyraPremium.loggedOut(userId);
    }

    static JSONObject toJson() throws Exception {
        final JSONObject o = new JSONObject();
        for (Flag f : flags) o.put(f.key, f.get());
        for (Num n : nums) o.put(n.key, n.get());
        return o;
    }

    static void fromJson(JSONObject o) {
        for (Flag f : flags) if (o.has(f.key)) f.set(o.optBoolean(f.key, f.def));
        for (Num n : nums) if (o.has(n.key)) n.set(o.optInt(n.key, n.def));
    }

    private static Flag flag(String key, boolean def) {
        final Flag f = new Flag(key, def);
        flags.add(f);
        return f;
    }

    private static Num num(String key, int def) {
        final Num n = new Num(key, def);
        nums.add(n);
        return n;
    }

    public static final class Flag {
        final String key;
        final boolean def;
        private volatile Boolean value;

        private Flag(String key, boolean def) {
            this.key = key;
            this.def = def;
        }

        public boolean get() {
            Boolean v = value;
            if (v == null) {
                v = value = prefs().getBoolean(key, def);
            }
            return v;
        }

        public void set(boolean v) {
            value = v;
            prefs().edit().putBoolean(key, v).apply();
        }

        public boolean toggle() {
            set(!get());
            return get();
        }
    }

    public static final class Num {
        final String key;
        final int def;
        private volatile Integer value;

        private Num(String key, int def) {
            this.key = key;
            this.def = def;
        }

        public int get() {
            Integer v = value;
            if (v == null) {
                v = value = prefs().getInt(key, def);
            }
            return v;
        }

        public void set(int v) {
            value = v;
            prefs().edit().putInt(key, v).apply();
        }
    }
}
