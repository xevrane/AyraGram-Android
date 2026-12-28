package com.ayragram;

import android.view.View;

import org.json.JSONObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.Collections;

/** Lists of chats: waiting, snoozed, read secretly, with their own ghost rule, and locked. */
public final class AyraListActivity extends UniversalFragment implements NotificationCenter.NotificationCenterDelegate {

    public static final int WAITING = 0, SNOOZED = 1, UNTOLD = 2, RULES = 3, LOCKED = 4, BANNED = 5;
    private static final int DAYS = 30;
    private static final int ALL = 1;

    private final int type;

    public AyraListActivity(int type) {
        this.type = type;
    }

    @Override
    public boolean onFragmentCreate() {
        getNotificationCenter().addObserver(this, NotificationCenter.dialogsNeedReload);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        getNotificationCenter().removeObserver(this, NotificationCenter.dialogsNeedReload);
        super.onFragmentDestroy();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        update();
    }

    @Override
    public void onResume() {
        super.onResume();
        update();
    }

    private void update() {
        if (listView != null) listView.adapter.update(true);
    }

    @Override
    protected CharSequence getTitle() {
        switch (type) {
            case WAITING: return "Waiting for you";
            case SNOOZED: return "Snoozed";
            case UNTOLD: return "Read but not told";
            case RULES: return "Chats with their own rule";
            case LOCKED: return "Locked chats";
            default: return "Shadow banned";
        }
    }

    /** People who wrote last in the past 30 days and got no answer. */
    static ArrayList<Long> waiting(int account) {
        final ArrayList<Long> ids = new ArrayList<>();
        final MessagesController mc = MessagesController.getInstance(account);
        final long self = UserConfig.getInstance(account).getClientUserId();
        final long limit = System.currentTimeMillis() / 1000 - DAYS * 86400L;
        final JSONObject done = done(self);
        for (TLRPC.Dialog d : new ArrayList<>(mc.getAllDialogs())) {
            if (d.id <= 0 || d.id == self || d.last_message_date < limit || AyraSnooze.snoozed(account, d.id)) continue;
            if (!org.telegram.messenger.DialogObject.isUserDialog(d.id)) continue;
            final TLRPC.User user = mc.getUser(d.id);
            if (user == null || user.bot || user.support || d.id == 777000 || UserObject.isDeleted(user) || UserObject.isReplyUser(user)) continue;
            final MessageObject m = last(mc, d.id);
            if (m == null || m.isOut() || m.messageOwner.action != null && !(m.messageOwner.action instanceof TLRPC.TL_messageActionEmpty)) continue;
            if (done.optInt(String.valueOf(d.id)) >= m.getId()) continue;
            ids.add(d.id);
        }
        return ids;
    }

    private static MessageObject last(MessagesController mc, long dialogId) {
        final ArrayList<MessageObject> list = mc.dialogMessage.get(dialogId);
        return list == null || list.isEmpty() ? null : list.get(0);
    }

    private static JSONObject done(long self) {
        try {
            return new JSONObject(AyraConfig.prefs().getString("noReply_" + self, "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private void noReply(long dialogId) {
        final MessageObject m = last(getMessagesController(), dialogId);
        if (m == null) return;
        final long self = getUserConfig().getClientUserId();
        final JSONObject done = done(self);
        try {
            done.put(String.valueOf(dialogId), m.getId());
        } catch (Exception ignore) {
        }
        AyraConfig.prefs().edit().putString("noReply_" + self, done.toString()).apply();
        update();
    }

    private ArrayList<Long> ids() {
        switch (type) {
            case WAITING: return waiting(currentAccount);
            case SNOOZED: return AyraSnooze.list(currentAccount);
            case UNTOLD: return AyraGhost.untold(currentAccount);
            case RULES: return new ArrayList<>(AyraGhost.rules(currentAccount).keySet());
            case LOCKED: return new ArrayList<>(AyraLock.list(currentAccount));
            default: return new ArrayList<>(AyraFilters.shadowBans());
        }
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        final ArrayList<Long> ids = ids();
        if (ids.isEmpty()) {
            items.add(UItem.asCenterShadow("\n\n" + empty()));
            return;
        }
        if (type == WAITING) items.add(UItem.asButton(ALL, R.drawable.msg_markread, "Mark all as read").accent());
        if (type == UNTOLD) items.add(UItem.asButton(ALL, R.drawable.msg_markread, "Send all read ticks").accent());
        if (type == WAITING || type == UNTOLD) items.add(UItem.asShadow(null));
        for (long id : ids) {
            CharSequence text = "", note = "";
            if (type == WAITING) {
                final MessageObject m = last(getMessagesController(), id);
                if (m != null) {
                    text = m.messageText;
                    note = LocaleController.stringForMessageListDate(m.messageOwner.date);
                }
            } else if (type == SNOOZED) {
                text = "Back " + AyraMenu.when(AyraSnooze.till(currentAccount, id));
            } else if (type == UNTOLD) {
                text = "Hold for more, tap to open";
            } else if (type == RULES) {
                text = AyraGhost.rule(currentAccount, id) == AyraGhost.ALWAYS ? "Always hidden" : "Never hidden";
            } else if (type == LOCKED) {
                text = "Needs your PIN";
            } else {
                text = "You don't see this person's messages";
            }
            items.add(AyraCell.chat(currentAccount, id, text, note));
        }
        items.add(UItem.asShadow(hint()));
    }

    private String empty() {
        switch (type) {
            case WAITING: return "Nobody is waiting for an answer.";
            case SNOOZED: return "No snoozed chats. Hold a chat in the list and choose Snooze.";
            case UNTOLD: return "No chats here. When you read a chat in ghost mode, it shows up in this list.";
            case RULES: return "All chats follow your ghost mode. Hold a chat in the list to give it its own rule.";
            case LOCKED: return "No locked chats. Hold a chat in the list and choose Lock Chat.";
            default: return "Nobody is shadow banned. Hold a message in a group and choose Shadow ban.";
        }
    }

    private String hint() {
        switch (type) {
            case WAITING: return "People who wrote last in the past 30 days and got no answer. Hold one for more.";
            case SNOOZED: return "Tap a chat to bring it back now.";
            case UNTOLD: return "You read these chats, but the other side was not told.";
            case RULES: return "Tap a chat to change its rule.";
            case LOCKED: return "Tap a chat to remove its lock.";
            default: return "Tap a person to see their messages again.";
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ALL && item.dialogId == 0) {
            if (type == UNTOLD) {
                AyraMenu.confirm(this, "Send all read ticks", "Everyone in this list will see that you read their messages.", "Send", () -> {
                    for (long id : ids()) AyraGhost.tell(currentAccount, id);
                    finishFragment();
                });
            } else {
                for (long id : ids()) read(id);
                update();
            }
            return;
        }
        if (item.dialogId == 0) return;
        if (type == SNOOZED) {
            AyraSnooze.bringBack(currentAccount, item.dialogId);
            update();
        } else if (type == RULES) {
            AyraMenu.ghost(this, item.dialogId);
        } else if (type == LOCKED) {
            AyraMenu.lock(this, item.dialogId);
        } else if (type == BANNED) {
            AyraFilters.setBanned(item.dialogId, false);
            update();
        } else {
            AyraMenu.open(this, item.dialogId, 0);
        }
    }

    private void read(long dialogId) {
        final TLRPC.Dialog d = getMessagesController().dialogs_dict.get(dialogId);
        if (d != null) getMessagesController().markDialogAsRead(dialogId, d.top_message, d.top_message, d.last_message_date, false, 0, 0, true, 0);
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        final long id = item.dialogId;
        if (id == 0 || type != WAITING && type != UNTOLD) return false;
        final AyraMenu.Choice choice = new AyraMenu.Choice();
        if (type == WAITING) {
            choice.add(R.drawable.msg_seen, "No reply needed", () -> noReply(id));
            choice.add(R.drawable.msg_markread, "Mark as read", () -> read(id));
            choice.addIf(AyraConfig.snooze.get(), R.drawable.msg_calendar2, "Snooze", () -> AyraMenu.snooze(this, id));
        } else {
            choice.add(R.drawable.msg_markread, "Send the read tick", () -> {
                AyraGhost.tell(currentAccount, id);
                org.telegram.messenger.AndroidUtilities.runOnUIThread(this::update, 800);
            });
            choice.add(R.drawable.msg_delete, "Remove from this list", () -> {
                AyraGhost.forget(currentAccount, id);
                update();
            });
        }
        choice.show(this, item.text);
        return true;
    }
}
