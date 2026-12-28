package com.ayragram;

import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/** Hides messages by rule, from shadow banned people and from people the user blocked. */
public final class AyraFilters {

    public static final class Rule {
        public String text;
        public long dialogId; // 0 for every chat
        public boolean on = true;
        Pattern pattern;

        public Rule(String text, long dialogId) {
            this.text = text;
            this.dialogId = dialogId;
            this.pattern = compile(text);
        }
    }

    /** Text for a rule is cut, so that a slow expression cannot freeze the chat. */
    private static final int MAX_TEXT = 2000;

    private static List<Rule> rules;
    private static Set<Long> banned;

    private AyraFilters() {
    }

    public static Pattern compile(String text) {
        try {
            return Pattern.compile(text, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        } catch (PatternSyntaxException e) {
            return null;
        }
    }

    public static synchronized List<Rule> rules() {
        if (rules == null) {
            rules = new CopyOnWriteArrayList<>(parse(AyraConfig.prefs().getString("filterRules", "[]")));
        }
        return rules;
    }

    private static synchronized Set<Long> banned() {
        if (banned == null) {
            final Set<Long> set = java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());
            for (String id : AyraConfig.prefs().getStringSet("shadowBans", new HashSet<>())) set.add(Long.parseLong(id));
            banned = set;
        }
        return banned;
    }

    public static Set<Long> shadowBans() {
        return banned();
    }

    public static boolean isBanned(long id) {
        return banned().contains(id);
    }

    public static void setBanned(long id, boolean value) {
        if (value) banned().add(id);
        else banned().remove(id);
        final HashSet<String> ids = new HashSet<>();
        for (long b : banned()) ids.add(String.valueOf(b));
        AyraConfig.prefs().edit().putStringSet("shadowBans", ids).apply();
    }

    private static ArrayList<Rule> parse(String json) {
        final ArrayList<Rule> list = new ArrayList<>();
        try {
            final JSONArray a = new JSONArray(json);
            for (int i = 0; i < a.length(); i++) {
                final JSONObject o = a.getJSONObject(i);
                final Rule r = new Rule(o.getString("text"), o.optLong("chat"));
                r.on = o.optBoolean("on", true);
                if (r.pattern != null && r.text.length() > 0) list.add(r);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return list;
    }

    public static String export() {
        final JSONArray a = new JSONArray();
        try {
            for (Rule r : rules()) a.put(new JSONObject().put("text", r.text).put("chat", r.dialogId).put("on", r.on));
        } catch (Exception e) {
            FileLog.e(e);
        }
        return a.toString();
    }

    /** Adds rules from text that was exported before. Returns how many are new. */
    public static int importFrom(String json) {
        int added = 0;
        for (Rule r : parse(json)) {
            boolean known = false;
            for (Rule have : rules()) known |= have.dialogId == r.dialogId && have.text.equals(r.text);
            if (!known) {
                rules().add(r);
                added++;
            }
        }
        if (added > 0) save();
        return added;
    }

    public static void save() {
        AyraConfig.prefs().edit().putString("filterRules", export()).apply();
    }

    /** True if this message should not be shown in its chat. */
    public static boolean hides(int account, MessageObject m) {
        if (m == null || m.messageOwner == null || m.isOutOwner() || m.isSponsored()) return false;
        final long from = m.getFromChatId();
        final long dialogId = m.getDialogId();
        if (from > 0 && from != dialogId) {
            if (isBanned(from)) return true;
            if (AyraConfig.hideBlocked.get() && MessagesController.getInstance(account).blockePeers.indexOfKey(from) >= 0) return true;
        }
        if (!AyraConfig.filters.get() || rules().isEmpty()) return false;
        CharSequence text = !TextUtils.isEmpty(m.messageOwner.message) ? m.messageOwner.message : m.caption;
        if (TextUtils.isEmpty(text)) return false;
        if (text.length() > MAX_TEXT) text = text.subSequence(0, MAX_TEXT);
        for (Rule r : rules()) {
            if (r.on && r.pattern != null && (r.dialogId == 0 || r.dialogId == dialogId) && r.pattern.matcher(text).find()) return true;
        }
        return false;
    }
}
