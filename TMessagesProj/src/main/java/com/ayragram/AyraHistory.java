package com.ayragram;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.text.TextUtils;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Messages that others deleted and earlier versions of edited ones. Off by default, kept on this phone. */
public final class AyraHistory {

    private static Db db;
    private static final Set<String> deleted = Collections.newSetFromMap(new ConcurrentHashMap<>());

    private AyraHistory() {
    }

    private static final class Db extends SQLiteOpenHelper {
        Db() {
            super(ApplicationLoader.applicationContext, "ayra_history.db", null, 1);
        }

        @Override
        public void onCreate(SQLiteDatabase d) {
            d.execSQL("CREATE TABLE deleted(self INTEGER, dialog INTEGER, mid INTEGER, date INTEGER, PRIMARY KEY(self, dialog, mid))");
            d.execSQL("CREATE TABLE edits(self INTEGER, dialog INTEGER, mid INTEGER, date INTEGER, text TEXT, PRIMARY KEY(self, dialog, mid, date))");
        }

        @Override
        public void onUpgrade(SQLiteDatabase d, int from, int to) {
        }
    }

    private static synchronized SQLiteDatabase db() {
        if (db == null) db = new Db();
        return db.getWritableDatabase();
    }

    private static long self(int account) {
        return UserConfig.getInstance(account).getClientUserId();
    }

    private static String key(long self, long dialogId, int id) {
        return self + ":" + dialogId + ":" + id;
    }

    public static void load() {
        Utilities.globalQueue.postRunnable(() -> {
            if (!ApplicationLoader.applicationContext.getDatabasePath("ayra_history.db").exists()) return;
            try (Cursor c = db().rawQuery("SELECT self, dialog, mid FROM deleted", null)) {
                while (c.moveToNext()) deleted.add(key(c.getLong(0), c.getLong(1), c.getInt(2)));
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
    }

    public static boolean isDeleted(int account, MessageObject message) {
        return !deleted.isEmpty() && message.getId() > 0 && deleted.contains(key(self(account), message.getDialogId(), message.getId()));
    }

    /**
     * Telegram says that these messages are gone. Keeps the ones from other people and deletes the rest.
     * dialogId is 0 for chats that are not channels or big groups.
     */
    public static void onDeleted(int account, long dialogId, ArrayList<Integer> ids) {
        final MessagesStorage storage = MessagesStorage.getInstance(account);
        storage.getStorageQueue().postRunnable(() -> {
            final long self = self(account);
            final ArrayList<Integer> gone = new ArrayList<>(ids), kept = new ArrayList<>();
            final Set<Long> dialogs = new java.util.HashSet<>();
            SQLiteCursor cursor = null;
            try {
                cursor = storage.getDatabase().queryFinalized(String.format(Locale.US,
                    "SELECT uid, data, mid FROM messages_v2 WHERE mid IN(%s) AND %s", TextUtils.join(",", ids), dialogId == 0 ? "is_channel = 0" : "uid = " + dialogId));
                while (cursor.next()) {
                    final long uid = cursor.longValue(0);
                    final int mid = cursor.intValue(2);
                    final NativeByteBuffer data = cursor.byteBufferValue(1);
                    if (data == null) continue;
                    final TLRPC.Message m = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
                    data.reuse();
                    if (m == null || !worthKeeping(account, uid, m)) continue;
                    final ContentValues v = new ContentValues();
                    v.put("self", self);
                    v.put("dialog", uid);
                    v.put("mid", mid);
                    v.put("date", System.currentTimeMillis() / 1000);
                    db().insertWithOnConflict("deleted", null, v, SQLiteDatabase.CONFLICT_REPLACE);
                    deleted.add(key(self, uid, mid));
                    gone.remove((Integer) mid);
                    kept.add(mid);
                    dialogs.add(uid);
                }
            } catch (Exception e) {
                FileLog.e(e);
            } finally {
                if (cursor != null) cursor.dispose();
            }
            if (!gone.isEmpty()) {
                final ArrayList<Long> more = storage.markMessagesAsDeleted(dialogId, gone, false, true, 0, 0);
                storage.updateDialogsWithDeletedMessages(dialogId, -dialogId, gone, more);
                AndroidUtilities.runOnUIThread(() -> {
                    NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.messagesDeleted, gone, -dialogId, false);
                    final androidx.collection.LongSparseArray<ArrayList<Integer>> map = new androidx.collection.LongSparseArray<>();
                    map.put(dialogId, gone);
                    org.telegram.messenger.NotificationsController.getInstance(account).removeDeletedMessagesFromNotifications(map, false);
                });
            }
            if (!kept.isEmpty()) {
                AndroidUtilities.runOnUIThread(() -> {
                    final org.telegram.ui.ActionBar.BaseFragment last = org.telegram.ui.LaunchActivity.getLastFragment();
                    if (last instanceof org.telegram.ui.ChatActivity && dialogs.contains(((org.telegram.ui.ChatActivity) last).getDialogId())) {
                        ((org.telegram.ui.ChatActivity) last).ayraRedraw(kept);
                    }
                });
            }
        });
    }

    /** Messages that were meant to disappear are never kept. */
    private static boolean worthKeeping(int account, long dialogId, TLRPC.Message m) {
        if (m.out || m.ttl != 0 || m.ttl_period != 0 || m.media != null && m.media.ttl_seconds != 0) return false;
        if (m instanceof TLRPC.TL_messageService || m.action != null && !(m.action instanceof TLRPC.TL_messageActionEmpty)) return false;
        return !DialogObject.isEncryptedDialog(dialogId) && !(dialogId > 0 && UserObject.isBot(MessagesController.getInstance(account).getUser(dialogId)));
    }

    /** Remembers the text as it was before an edit. Must run before the new text is saved. */
    public static void onEdited(int account, TLRPC.Message now) {
        if (now.edit_hide || now.ttl_period != 0) return;
        final long dialogId = MessageObject.getDialogId(now);
        final MessagesStorage storage = MessagesStorage.getInstance(account);
        storage.getStorageQueue().postRunnable(() -> {
            try {
                TLRPC.Message old = null;
                final SQLiteCursor cursor = storage.getDatabase().queryFinalized("SELECT data FROM messages_v2 WHERE uid = " + dialogId + " AND mid = " + now.id + " LIMIT 1");
                if (cursor.next()) {
                    final NativeByteBuffer data = cursor.byteBufferValue(0);
                    if (data != null) {
                        old = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
                        data.reuse();
                    }
                }
                cursor.dispose();
                if (old == null || TextUtils.isEmpty(old.message) || TextUtils.equals(old.message, now.message)) return;
                final ContentValues v = new ContentValues();
                v.put("self", self(account));
                v.put("dialog", dialogId);
                v.put("mid", now.id);
                v.put("date", old.edit_date != 0 ? old.edit_date : old.date);
                v.put("text", old.message);
                db().insertWithOnConflict("edits", null, v, SQLiteDatabase.CONFLICT_REPLACE);
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
    }

    public static final class Version {
        public final int date;
        public final String text;

        Version(int date, String text) {
            this.date = date;
            this.text = text;
        }
    }

    public static void versions(int account, long dialogId, int id, Utilities.Callback<ArrayList<Version>> done) {
        Utilities.globalQueue.postRunnable(() -> {
            final ArrayList<Version> list = new ArrayList<>();
            try (Cursor c = db().rawQuery("SELECT date, text FROM edits WHERE self = ? AND dialog = ? AND mid = ? ORDER BY date DESC",
                new String[]{String.valueOf(self(account)), String.valueOf(dialogId), String.valueOf(id)})) {
                while (c.moveToNext()) list.add(new Version(c.getInt(0), c.getString(1)));
            } catch (Exception e) {
                FileLog.e(e);
            }
            AndroidUtilities.runOnUIThread(() -> done.run(list));
        });
    }

    /** Forgets the history, and removes the kept messages from the chats. */
    public static void clear() {
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (UserConfig.getInstance(a).isClientActivated()) clear(a, self(a), true);
        }
    }

    private static void clear(int account, long self, boolean messagesToo) {
        final java.util.HashMap<Long, ArrayList<Integer>> byDialog = new java.util.HashMap<>();
        for (String k : new ArrayList<>(deleted)) {
            final String[] p = k.split(":");
            if (Long.parseLong(p[0]) != self) continue;
            deleted.remove(k);
            final long dialog = Long.parseLong(p[1]);
            ArrayList<Integer> ids = byDialog.get(dialog);
            if (ids == null) byDialog.put(dialog, ids = new ArrayList<>());
            ids.add(Integer.parseInt(p[2]));
        }
        if (messagesToo) {
            for (java.util.Map.Entry<Long, ArrayList<Integer>> e : byDialog.entrySet()) {
                final boolean channel = e.getKey() < 0 && org.telegram.messenger.ChatObject.isChannel(MessagesController.getInstance(account).getChat(-e.getKey()));
                final long key = channel ? e.getKey() : 0;
                MessagesStorage.getInstance(account).markMessagesAsDeleted(key, e.getValue(), true, true, 0, 0);
                MessagesStorage.getInstance(account).updateDialogsWithDeletedMessages(key, -key, e.getValue(), null);
                NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.messagesDeleted, e.getValue(), -key, false);
            }
        }
        Utilities.globalQueue.postRunnable(() -> {
            try {
                final String[] who = {String.valueOf(self)};
                db().delete("deleted", "self = ?", who);
                db().delete("edits", "self = ?", who);
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
    }

    static void loggedOut(long userId) {
        if (ApplicationLoader.applicationContext.getDatabasePath("ayra_history.db").exists()) clear(0, userId, false);
    }
}
