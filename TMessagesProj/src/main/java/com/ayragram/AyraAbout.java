package com.ayragram;

import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** ID, data center and age of an account or chat. */
final class AyraAbout {

    // Accounts get growing numbers, so a few known points are enough for a rough guess. {id, year * 12 + month}
    private static final long[][] POINTS = {
        {1_000_000L, m(2013, 8)}, {23_600_000L, m(2014, 2)}, {63_300_000L, m(2014, 10)}, {101_300_000L, m(2015, 3)}, {152_000_000L, m(2016, 1)},
        {222_000_000L, m(2016, 6)}, {295_000_000L, m(2016, 11)}, {400_000_000L, m(2017, 7)}, {805_000_000L, m(2019, 7)}, {1_970_000_000L, m(2021, 10)},
        {5_000_000_000L, m(2021, 12)}, {5_300_000_000L, m(2022, 5)}, {6_000_000_000L, m(2023, 3)}, {7_000_000_000L, m(2024, 3)}, {8_000_000_000L, m(2025, 2)}
    };

    private AyraAbout() {
    }

    private static long m(int year, int month) {
        return year * 12L + month - 1;
    }

    static String age(long id) {
        if (id < POINTS[0][0]) return "2013 or earlier";
        for (int i = 1; i < POINTS.length; i++) {
            final long[] a = POINTS[i - 1], b = POINTS[i];
            if (id > b[0]) continue;
            // no numbers between the last old-style and the first new-style ones
            if (a[0] == 1_970_000_000L && id > 2_147_483_647L) return "late 2021";
            return "about " + month(a[1] + (long) ((b[1] - a[1]) * ((id - a[0]) / (double) (b[0] - a[0]))));
        }
        return "2025 or later";
    }

    private static String month(long m) {
        final java.util.Calendar c = java.util.Calendar.getInstance();
        c.clear();
        c.set((int) (m / 12), (int) (m % 12), 1);
        return new SimpleDateFormat("LLLL yyyy", Locale.getDefault()).format(new Date(c.getTimeInMillis()));
    }

    static void show(BaseFragment f, long dialogId) {
        if (f.getParentActivity() == null) return;
        final MessagesController mc = MessagesController.getInstance(f.getCurrentAccount());
        final StringBuilder b = new StringBuilder("ID: ").append(dialogId);
        int dc = 0;
        if (dialogId > 0) {
            final TLRPC.User user = mc.getUser(dialogId);
            if (user != null && user.photo != null) dc = user.photo.dc_id;
            final TLRPC.UserFull full = mc.getUserFull(dialogId);
            final String real = full != null && full.settings != null ? full.settings.registration_month : null;
            if (!TextUtils.isEmpty(real)) b.append("\nAccount made: ").append(real);
            else if (user == null || !user.bot) b.append("\nAccount made: ").append(age(dialogId)).append(" (a guess)");
        } else {
            final TLRPC.Chat chat = mc.getChat(-dialogId);
            if (chat != null && chat.photo != null) dc = chat.photo.dc_id;
            b.append("\nID for bots: ").append(org.telegram.messenger.ChatObject.isChannel(chat) ? "-100" + -dialogId : String.valueOf(dialogId));
        }
        if (dc != 0) b.append("\nData center: ").append(dc);
        f.showDialog(new AlertDialog.Builder(f.getParentActivity()).setTitle("ID and age").setMessage(b)
            .setPositiveButton(LocaleController.getString(R.string.OK), null)
            .setNegativeButton("Copy ID", (d, w) -> {
                AndroidUtilities.addToClipboard(String.valueOf(dialogId));
                AyraMenu.toast(f, "ID copied");
            }).create());
    }
}
