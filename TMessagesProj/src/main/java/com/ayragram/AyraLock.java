package com.ayragram;

import android.content.Context;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Base64;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.Components.MediaActivity;
import org.telegram.ui.ProfileActivity;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** A PIN on single chats. It hides them in the app; the files on the phone are not encrypted. */
public final class AyraLock {

    public static final String NAME = "Locked chat";
    public static final String TEXT = "Enter your PIN to open it";
    private static final long AWAY_MS = 5 * 60_000L;

    private static final ConcurrentHashMap<Long, Set<Long>> locks = new ConcurrentHashMap<>();
    private static final Set<String> open = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static long awaySince;

    private AyraLock() {
    }

    private static long self(int account) {
        return UserConfig.getInstance(account).getClientUserId();
    }

    private static Set<Long> of(int account) {
        final long key = self(account);
        Set<Long> set = locks.get(key);
        if (set == null) {
            synchronized (locks) {
                set = locks.get(key);
                if (set == null) {
                    set = Collections.newSetFromMap(new ConcurrentHashMap<>());
                    for (String id : AyraConfig.prefs().getStringSet("lock_" + key, Collections.emptySet())) set.add(Long.parseLong(id));
                    locks.put(key, set);
                }
            }
        }
        return set;
    }

    public static boolean locked(int account, long dialogId) {
        final Set<Long> set = of(account);
        return !set.isEmpty() && set.contains(dialogId);
    }

    /** Locked, and the PIN was not entered yet. */
    public static boolean hidden(int account, long dialogId) {
        return locked(account, dialogId) && !open.contains(account + ":" + dialogId);
    }

    public static int count(int account) {
        return of(account).size();
    }

    public static Set<Long> list(int account) {
        return of(account);
    }

    public static void setLocked(int account, long dialogId, boolean value) {
        final Set<Long> set = of(account);
        if (value) set.add(dialogId);
        else set.remove(dialogId);
        open.remove(account + ":" + dialogId);
        final HashSet<String> ids = new HashSet<>();
        for (long id : set) ids.add(String.valueOf(id));
        AyraConfig.prefs().edit().putStringSet("lock_" + self(account), ids).apply();
        if (value) {
            // Android remembers names of chats for its share menu
            try {
                androidx.core.content.pm.ShortcutManagerCompat.removeLongLivedShortcuts(org.telegram.messenger.ApplicationLoader.applicationContext, java.util.Arrays.asList("ndid_" + dialogId, "did3_" + dialogId));
            } catch (Exception e) {
                org.telegram.messenger.FileLog.e(e);
            }
            org.telegram.messenger.MediaDataController.getInstance(account).buildShortcuts();
        }
        refresh(account);
    }

    private static void refresh(int account) {
        AndroidUtilities.runOnUIThread(() -> {
            NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.dialogsNeedReload);
            NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_ALL);
        });
    }

    // ---- Opening

    public static long dialogOf(BaseFragment fragment) {
        final Bundle args = fragment.getArguments();
        if (args == null) return 0;
        if (fragment instanceof ChatActivity || fragment instanceof ProfileActivity) {
            final int enc = args.getInt("enc_id", 0);
            if (enc != 0) return DialogObject.makeEncryptedDialogId(enc);
            final long user = args.getLong("user_id", 0), chat = args.getLong("chat_id", 0);
            return user != 0 ? user : chat != 0 ? -chat : args.getLong("dialog_id", 0);
        } else if (fragment instanceof MediaActivity) {
            return args.getLong("dialog_id", 0);
        }
        return 0;
    }

    /** True if the PIN has to be entered before this screen may open. */
    public static boolean guards(BaseFragment fragment) {
        final int account = fragment.getCurrentAccount();
        if (of(account).isEmpty()) return false;
        final long dialogId = dialogOf(fragment);
        return dialogId != 0 && hidden(account, dialogId);
    }

    public static void unlock(Context context, int account, long dialogId, Runnable done) {
        AyraPin.ask(context, "Locked chat", "Enter your PIN", () -> {
            open.add(account + ":" + dialogId);
            refresh(account);
            done.run();
        });
    }

    /** A screen was closed. The chat hides again if no other screen shows it. */
    public static void closed(BaseFragment fragment) {
        if (open.isEmpty()) return;
        final int account = fragment.getCurrentAccount();
        final long dialogId = dialogOf(fragment);
        if (dialogId == 0 || !open.contains(account + ":" + dialogId)) return;
        AndroidUtilities.runOnUIThread(() -> {
            for (BaseFragment f : screens(LaunchActivity.instance)) {
                if (f != fragment && f.getCurrentAccount() == account && dialogOf(f) == dialogId) return;
            }
            if (open.remove(account + ":" + dialogId)) refresh(account);
        });
    }

    private static ArrayList<BaseFragment> screens(LaunchActivity activity) {
        final ArrayList<BaseFragment> list = new ArrayList<>();
        if (activity == null) return list;
        for (INavigationLayout l : new INavigationLayout[]{activity.actionBarLayout, activity.getLayersActionBarLayout(), activity.getRightActionBarLayout()}) {
            if (l != null) list.addAll(l.getFragmentStack());
        }
        return list;
    }

    public static void appPaused() {
        awaySince = SystemClock.elapsedRealtime();
    }

    /** Closes open locked chats if the user was away for long. */
    public static void appResumed(LaunchActivity activity) {
        final boolean expired = awaySince != 0 && SystemClock.elapsedRealtime() - awaySince >= AWAY_MS && !open.isEmpty();
        awaySince = 0;
        if (!expired) return;
        open.clear();
        for (BaseFragment f : screens(activity)) {
            if (guards(f) && f.getParentLayout() != null) f.getParentLayout().removeFragmentFromStack(f);
        }
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (UserConfig.getInstance(a).isClientActivated() && count(a) > 0) refresh(a);
        }
    }

    // ---- PIN

    public static boolean hasPin() {
        return AyraConfig.prefs().contains("pinHash");
    }

    public static void setPin(String pin) {
        final byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        AyraConfig.prefs().edit().putString("pinSalt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("pinHash", hash(pin, salt)).putInt("pinFails", 0).putLong("pinWait", 0).apply();
    }

    /** Seconds until the next try is allowed. */
    public static int waitSeconds() {
        final long left = AyraConfig.prefs().getLong("pinWait", 0) - System.currentTimeMillis();
        // a clock that was moved back must not lock the user out for longer than an hour
        return left <= 0 ? 0 : (int) Math.min(3600, (left + 999) / 1000);
    }

    /** Slow on purpose, so it answers later on the UI thread. */
    public static void check(String pin, Utilities.Callback<Boolean> done) {
        Utilities.globalQueue.postRunnable(() -> {
            final byte[] salt = Base64.decode(AyraConfig.prefs().getString("pinSalt", ""), Base64.NO_WRAP);
            final String real = AyraConfig.prefs().getString("pinHash", "");
            final String got = hash(pin, salt);
            final boolean ok = waitSeconds() == 0 && real.length() > 0 && MessageDigest.isEqual(real.getBytes(), got.getBytes());
            if (ok) {
                AyraConfig.prefs().edit().putInt("pinFails", 0).putLong("pinWait", 0).apply();
            } else if (waitSeconds() == 0) {
                final int fails = AyraConfig.prefs().getInt("pinFails", 0) + 1;
                // 5 tries, then 30 seconds, doubling up to one hour
                final long wait = fails < 5 ? 0 : Math.min(3600_000L, 30_000L << Math.min(7, fails - 5));
                AyraConfig.prefs().edit().putInt("pinFails", fails).putLong("pinWait", wait == 0 ? 0 : System.currentTimeMillis() + wait).commit();
            }
            AndroidUtilities.runOnUIThread(() -> done.run(ok));
        });
    }

    private static String hash(String pin, byte[] salt) {
        try {
            final PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, 60_000, 256);
            return Base64.encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).getEncoded(), Base64.NO_WRAP);
        } catch (Exception e) {
            FileLog.e(e);
            return "";
        }
    }

    static void loggedOut(long userId) {
        locks.remove(userId);
        AyraConfig.prefs().edit().remove("lock_" + userId).apply();
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (UserConfig.getInstance(a).isClientActivated() && self(a) != userId && count(a) > 0) return;
        }
        AyraConfig.prefs().edit().remove("pinHash").remove("pinSalt").remove("pinFails").remove("pinWait").apply();
    }
}
