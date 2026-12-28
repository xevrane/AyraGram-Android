package com.ayragram;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.tgnet.tl.TL_stories;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Ghost mode: decides what the other side may find out. Safe to call from any thread. */
public final class AyraGhost {

    public static final int READ = 1, TYPING = 2, STORIES = 4, ONLINE = 8;
    public static final int QUIET = READ | TYPING, FULL = 15;
    public static final int SAME = 0, ALWAYS = 1, NEVER = 2;

    private static final int KEEP_CHATS = 200;
    private static final long KEEP_MS = 30L * 86400_000L;

    private static final class State {
        volatile int mask;   // what is hidden
        volatile int mix;    // the user's own mix
        volatile int locked; // switches that modes and timers leave alone
        volatile long till;  // full ghost until then
        final ConcurrentHashMap<Long, Integer> rules = new ConcurrentHashMap<>();
        final ConcurrentHashMap<Long, long[]> untold = new ConcurrentHashMap<>(); // {message, date, when}
    }

    private static final ConcurrentHashMap<Long, State> states = new ConcurrentHashMap<>();

    private AyraGhost() {
    }

    private static long self(int account) {
        return UserConfig.getInstance(account).getClientUserId();
    }

    private static State modes(int account) {
        return state(AyraConfig.ghostShared.get() ? 0 : self(account));
    }

    private static State chats(int account) {
        return state(self(account));
    }

    private static State state(long key) {
        State s = states.get(key);
        if (s != null) return s;
        synchronized (states) {
            s = states.get(key);
            if (s != null) return s;
            s = new State();
            final SharedPreferences p = AyraConfig.prefs();
            s.mask = p.getInt("ghost_" + key, 0);
            s.mix = p.getInt("ghostMix_" + key, 0);
            s.locked = p.getInt("ghostLock_" + key, 0);
            s.till = p.getLong("ghostTill_" + key, 0);
            try {
                final JSONObject rules = new JSONObject(p.getString("ghostRules_" + key, "{}"));
                for (java.util.Iterator<String> it = rules.keys(); it.hasNext(); ) {
                    final String id = it.next();
                    s.rules.put(Long.parseLong(id), rules.getInt(id));
                }
                final JSONObject untold = new JSONObject(p.getString("ghostUntold_" + key, "{}"));
                for (java.util.Iterator<String> it = untold.keys(); it.hasNext(); ) {
                    final String id = it.next();
                    final JSONArray a = untold.getJSONArray(id);
                    s.untold.put(Long.parseLong(id), new long[]{a.getLong(0), a.getLong(1), a.getLong(2)});
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
            states.put(key, s);
            return s;
        }
    }

    private static void save(long key, State s) {
        AyraConfig.prefs().edit()
            .putInt("ghost_" + key, s.mask).putInt("ghostMix_" + key, s.mix)
            .putInt("ghostLock_" + key, s.locked).putLong("ghostTill_" + key, s.till).apply();
    }

    private static void saveModes(int account, State s) {
        save(AyraConfig.ghostShared.get() ? 0 : self(account), s);
    }

    private static void saveChats(int account, State s) {
        try {
            final JSONObject rules = new JSONObject(), untold = new JSONObject();
            for (Map.Entry<Long, Integer> e : s.rules.entrySet()) rules.put(String.valueOf(e.getKey()), (int) e.getValue());
            for (Map.Entry<Long, long[]> e : s.untold.entrySet()) {
                untold.put(String.valueOf(e.getKey()), new JSONArray().put(e.getValue()[0]).put(e.getValue()[1]).put(e.getValue()[2]));
            }
            final long key = self(account);
            AyraConfig.prefs().edit().putString("ghostRules_" + key, rules.toString()).putString("ghostUntold_" + key, untold.toString()).apply();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    // ---- What is hidden now

    public static int mask(int account) {
        final State s = modes(account);
        if (s.till > System.currentTimeMillis() || AyraConfig.ghostDaily.get() && AyraConfig.between(AyraConfig.ghostFrom.get(), AyraConfig.ghostTill.get())) {
            return s.mask & s.locked | FULL & ~s.locked;
        }
        return s.mask;
    }

    public static boolean hides(int account, int what) {
        return (mask(account) & what) != 0;
    }

    /** Reading or typing in one chat. */
    public static boolean hidesIn(int account, long dialogId, int what) {
        if (dialogId == 0 || dialogId == self(account)) return false;
        final int rule = rule(account, dialogId);
        return rule == SAME ? hides(account, what) : rule == ALWAYS;
    }

    // ---- Modes

    public static int baseMask(int account) {
        return modes(account).mask;
    }

    public static int mix(int account) {
        return modes(account).mix;
    }

    public static int locked(int account) {
        return modes(account).locked;
    }

    public static void setMode(int account, int mask) {
        final State s = modes(account);
        s.mask = s.mask & s.locked | mask & ~s.locked;
        s.till = 0;
        saveModes(account, s);
    }

    public static void toggleSwitch(int account, int what) {
        final State s = modes(account);
        s.mask ^= what;
        s.mix = s.mask;
        saveModes(account, s);
    }

    public static void toggleLock(int account, int what) {
        final State s = modes(account);
        s.locked ^= what;
        saveModes(account, s);
    }

    public static long timer(int account) {
        final long till = modes(account).till;
        return till > System.currentTimeMillis() ? till : 0;
    }

    public static void setTimer(int account, long till) {
        final State s = modes(account);
        s.till = till;
        saveModes(account, s);
    }

    public static String modeName(int account) {
        final int m = mask(account);
        return m == 0 ? "Off" : m == QUIET ? "Quiet" : m == FULL ? "Full ghost" : "My own mix";
    }

    // ---- Single chats

    public static int rule(int account, long dialogId) {
        final Integer r = chats(account).rules.get(dialogId);
        return r == null ? SAME : r;
    }

    public static void setRule(int account, long dialogId, int rule) {
        final State s = chats(account);
        if (rule == SAME) s.rules.remove(dialogId);
        else s.rules.put(dialogId, rule);
        saveChats(account, s);
    }

    public static Map<Long, Integer> rules(int account) {
        return chats(account).rules;
    }

    // ---- Read here, but the other side was not told

    public static void noteUntold(int account, long dialogId, int maxId, int maxDate) {
        if (DialogObject.isEncryptedDialog(dialogId) || maxId <= 0 || maxId == Integer.MAX_VALUE) return;
        final MessagesController mc = MessagesController.getInstance(account);
        if (dialogId > 0) {
            if (UserObject.isBot(mc.getUser(dialogId))) return;
        } else {
            final TLRPC.Chat chat = mc.getChat(-dialogId);
            if (chat == null || ChatObject.isChannelAndNotMegaGroup(chat) || chat.participants_count > 100) return;
        }
        final State s = chats(account);
        final long[] old = s.untold.get(dialogId);
        if (old != null && old[0] >= maxId) return;
        s.untold.put(dialogId, new long[]{maxId, maxDate, System.currentTimeMillis()});
        while (s.untold.size() > KEEP_CHATS) {
            long oldest = 0, when = Long.MAX_VALUE;
            for (Map.Entry<Long, long[]> e : s.untold.entrySet()) {
                if (e.getValue()[2] < when) {
                    when = e.getValue()[2];
                    oldest = e.getKey();
                }
            }
            s.untold.remove(oldest);
        }
        saveChats(account, s);
    }

    public static ArrayList<Long> untold(int account) {
        final State s = chats(account);
        final long limit = System.currentTimeMillis() - KEEP_MS;
        final ArrayList<Long> ids = new ArrayList<>();
        for (Map.Entry<Long, long[]> e : s.untold.entrySet()) {
            if (e.getValue()[2] < limit) s.untold.remove(e.getKey());
            else ids.add(e.getKey());
        }
        final Map<Long, long[]> map = s.untold;
        Collections.sort(ids, (a, b) -> {
            final long[] x = map.get(a), y = map.get(b);
            return Long.compare(y == null ? 0 : y[2], x == null ? 0 : x[2]);
        });
        return ids;
    }

    public static boolean isUntold(int account, long dialogId) {
        return chats(account).untold.containsKey(dialogId);
    }

    public static void forget(int account, long dialogId) {
        final State s = chats(account);
        if (s.untold.remove(dialogId) != null) saveChats(account, s);
    }

    /** Sends the read tick for everything that was read secretly in this chat. */
    public static void tell(int account, long dialogId) {
        final long[] what = chats(account).untold.get(dialogId);
        if (what != null) readUpTo(account, dialogId, (int) what[0]);
    }

    /** Sends the read tick up to one message, also in ghost mode. */
    public static void readUpTo(int account, long dialogId, int maxId) {
        final MessagesController mc = MessagesController.getInstance(account);
        final TLRPC.InputPeer peer = mc.getInputPeer(dialogId);
        final TLObject req;
        if (peer instanceof TLRPC.TL_inputPeerChannel) {
            final TLRPC.TL_channels_readHistory r = new TLRPC.TL_channels_readHistory();
            r.channel = mc.getInputChannel(-dialogId);
            r.max_id = maxId;
            req = r;
        } else {
            final TLRPC.TL_messages_readHistory r = new TLRPC.TL_messages_readHistory();
            r.peer = peer;
            r.max_id = maxId;
            req = r;
        }
        ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> {
            if (error != null) return;
            if (response instanceof TLRPC.TL_messages_affectedMessages) {
                final TLRPC.TL_messages_affectedMessages res = (TLRPC.TL_messages_affectedMessages) response;
                mc.processNewDifferenceParams(-1, res.pts, -1, res.pts_count);
            }
            final long[] known = chats(account).untold.get(dialogId);
            if (known != null && known[0] <= maxId) forget(account, dialogId);
        });
    }

    // ---- Network, called for every request

    /** True if this request would tell something that should stay hidden. */
    public static boolean blocks(int account, TLObject r) {
        if (r instanceof TLRPC.TL_messages_setTyping) {
            final TLRPC.TL_messages_setTyping t = (TLRPC.TL_messages_setTyping) r;
            return !(t.action instanceof TLRPC.TL_speakingInGroupCallAction) && !(t.action instanceof TLRPC.TL_sendMessageCancelAction)
                && t.peer != null && hidesIn(account, dialogOf(account, t.peer), TYPING);
        } else if (r instanceof TLRPC.TL_messages_setEncryptedTyping) {
            final TLRPC.TL_messages_setEncryptedTyping t = (TLRPC.TL_messages_setEncryptedTyping) r;
            return t.typing && hidesIn(account, DialogObject.makeEncryptedDialogId(t.peer.chat_id), TYPING);
        } else if (r instanceof TL_account.updateStatus) {
            return !((TL_account.updateStatus) r).offline && hides(account, ONLINE);
        } else if (r instanceof TL_stories.TL_stories_readStories || r instanceof TL_stories.TL_stories_incrementStoryViews) {
            return hides(account, STORIES);
        }
        return false;
    }

    private static long dialogOf(int account, TLRPC.InputPeer peer) {
        return peer instanceof TLRPC.TL_inputPeerSelf ? self(account) : DialogObject.getPeerDialogId(peer);
    }

    /** After a request that makes Telegram show the user online, or that answers a chat. */
    public static void afterSent(int account, TLObject r) {
        TLRPC.InputPeer peer = null;
        if (r instanceof TLRPC.TL_messages_sendMessage) peer = ((TLRPC.TL_messages_sendMessage) r).peer;
        else if (r instanceof TLRPC.TL_messages_sendMedia) peer = ((TLRPC.TL_messages_sendMedia) r).peer;
        else if (r instanceof TLRPC.TL_messages_sendMultiMedia) peer = ((TLRPC.TL_messages_sendMultiMedia) r).peer;
        else if (r instanceof TLRPC.TL_messages_sendReaction) peer = ((TLRPC.TL_messages_sendReaction) r).peer;
        else if (r instanceof TLRPC.TL_messages_forwardMessages) peer = ((TLRPC.TL_messages_forwardMessages) r).to_peer;
        else if (r instanceof TLRPC.TL_messages_sendInlineBotResult) peer = ((TLRPC.TL_messages_sendInlineBotResult) r).peer;
        else return;
        if (hides(account, ONLINE)) {
            MessagesController.getInstance(account).ayraGoOffline();
        }
        if (peer == null) return;
        final long dialogId = dialogOf(account, peer);
        if (AyraConfig.ghostReadOnReply.get() && isUntold(account, dialogId)) {
            AndroidUtilities.runOnUIThread(() -> tell(account, dialogId));
        }
    }

    /** Why a reply would give the user away, or null. */
    public static String giveaway(int account, long dialogId, boolean scheduled) {
        if (scheduled || !AyraConfig.ghostWarning.get() || dialogId == self(account)) return null;
        final boolean read = AyraConfig.ghostReadOnReply.get() && isUntold(account, dialogId);
        final boolean online = hides(account, ONLINE) && !AyraConfig.ghostDelay.get();
        if (read && online) return "Your reply will show that you read this chat, and that you are online for a moment.";
        if (read) return "Your reply will also send the read tick for this chat.";
        if (online) return "Sending a message shows you as online for a moment.";
        return null;
    }

    static JSONObject toJson(int account) throws Exception {
        final State m = modes(account), c = chats(account);
        final JSONObject o = new JSONObject(), rules = new JSONObject();
        for (Map.Entry<Long, Integer> e : c.rules.entrySet()) rules.put(String.valueOf(e.getKey()), (int) e.getValue());
        return o.put("mask", m.mask).put("mix", m.mix).put("locked", m.locked).put("rules", rules);
    }

    static void fromJson(int account, JSONObject o) {
        final State m = modes(account), c = chats(account);
        m.mask = o.optInt("mask") & FULL;
        m.mix = o.optInt("mix") & FULL;
        m.locked = o.optInt("locked") & FULL;
        final JSONObject rules = o.optJSONObject("rules");
        if (rules != null) {
            for (java.util.Iterator<String> it = rules.keys(); it.hasNext(); ) {
                final String id = it.next();
                final int rule = rules.optInt(id);
                try {
                    if (rule == ALWAYS || rule == NEVER) c.rules.put(Long.parseLong(id), rule);
                } catch (NumberFormatException ignore) {
                }
            }
        }
        saveModes(account, m);
        saveChats(account, c);
    }

    static void loggedOut(long userId) {
        states.remove(userId);
        AyraConfig.prefs().edit().remove("ghost_" + userId).remove("ghostMix_" + userId).remove("ghostLock_" + userId)
            .remove("ghostTill_" + userId).remove("ghostRules_" + userId).remove("ghostUntold_" + userId).apply();
    }
}
