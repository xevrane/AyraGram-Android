package com.ayragram;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBarMenuSubItem;
import org.telegram.ui.ActionBar.ActionBarPopupWindow;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.LaunchActivity;

import java.util.ArrayList;

/** Everything that AyraGram adds to menus, and the small dialogs behind it. */
public final class AyraMenu {

    public static final int HEADER_ITEM = 9100, HEADER_GHOST = 9110;
    public static final int OPTION_READ_TO = 9101, OPTION_VERSIONS = 9102, OPTION_DETAILS = 9103, OPTION_HIDE_LIKE = 9104, OPTION_SHADOW = 9105, OPTION_SHOT = 9106, OPTION_REPEAT = 9107, OPTION_FROM = 9108, OPTION_TRANSCRIPT = 9109;

    /** What can be taken out of the menu of a message. Delete, Edit and Select stay. */
    static final Object[][] MESSAGE_ITEMS = {
        {ChatActivity.OPTION_REPLY, "Reply"}, {ChatActivity.OPTION_COPY, "Copy"}, {ChatActivity.OPTION_COPY_LINK, "Copy link"},
        {ChatActivity.OPTION_FORWARD, "Forward"}, {ChatActivity.OPTION_PIN, "Pin"}, {ChatActivity.OPTION_TRANSLATE, "Translate"},
        {ChatActivity.OPTION_SAVE_TO_GALLERY, "Save to gallery"}, {ChatActivity.OPTION_SHARE, "Share"}, {ChatActivity.OPTION_REPORT_CHAT, "Report"},
        {OPTION_REPEAT, "Repeat"}, {OPTION_FROM, "Messages from this person"}, {OPTION_READ_TO, "Read up to here"}, {OPTION_VERSIONS, "Edit history"},
        {OPTION_SHADOW, "Shadow ban"}, {OPTION_HIDE_LIKE, "Hide messages like this"}, {OPTION_TRANSCRIPT, "Quote transcript"}, {OPTION_SHOT, "Message Shot"}, {OPTION_DETAILS, "Details"}
    };
    private static java.util.Set<String> hiddenItems;

    private static java.util.Set<String> hiddenItems() {
        if (hiddenItems == null) hiddenItems = new java.util.HashSet<>(AyraConfig.prefs().getStringSet("menuHidden", java.util.Collections.emptySet()));
        return hiddenItems;
    }

    static boolean shows(int option) {
        return !hiddenItems().contains(String.valueOf(option));
    }

    static void setShown(int option, boolean shown) {
        if (shown) hiddenItems().remove(String.valueOf(option));
        else hiddenItems().add(String.valueOf(option));
        AyraConfig.prefs().edit().putStringSet("menuHidden", new java.util.HashSet<>(hiddenItems())).apply();
    }

    static org.json.JSONArray hiddenToJson() {
        return new org.json.JSONArray(hiddenItems());
    }

    static void hiddenFromJson(org.json.JSONArray list) {
        hiddenItems().clear();
        for (int i = 0; i < list.length(); i++) hiddenItems().add(list.optString(i));
        AyraConfig.prefs().edit().putStringSet("menuHidden", new java.util.HashSet<>(hiddenItems())).apply();
    }

    private static boolean canRepeat(ChatActivity f, MessageObject m) {
        final long did = m.getDialogId();
        final TLRPC.Chat chat = did < 0 ? f.getMessagesController().getChat(-did) : null;
        return m.messageOwner.action == null && m.messageOwner.ttl == 0 && !m.messageOwner.noforwards && !m.isSending() && !m.isSendError()
            && !f.getMessagesController().isPeerNoForwards(did) && f.getMessagesController().getSendPaidMessagesStars(did) <= 0
            && (did > 0 ? f.getMessagesController().blockePeers.indexOfKey(did) < 0 : org.telegram.messenger.ChatObject.canSendMessages(chat));
    }

    private AyraMenu() {
    }

    // ---- Small dialogs

    static final class Choice {
        final ArrayList<CharSequence> names = new ArrayList<>();
        final ArrayList<Integer> icons = new ArrayList<>();
        final ArrayList<Runnable> actions = new ArrayList<>();

        Choice add(int icon, CharSequence name, Runnable action) {
            names.add(name);
            icons.add(icon);
            actions.add(action);
            return this;
        }

        Choice addIf(boolean condition, int icon, CharSequence name, Runnable action) {
            return condition ? add(icon, name, action) : this;
        }

        void show(BaseFragment f, CharSequence title) {
            if (f.getParentActivity() == null) return;
            final int[] ids = new int[icons.size()];
            for (int i = 0; i < ids.length; i++) ids[i] = icons.get(i);
            f.showDialog(new AlertDialog.Builder(f.getParentActivity(), f.getResourceProvider()).setTitle(title)
                .setItems(names.toArray(new CharSequence[0]), ids, (d, which) -> actions.get(which).run()).create());
        }
    }

    static void toast(BaseFragment f, CharSequence text) {
        BulletinFactory.of(f).createSimpleBulletin(R.raw.contact_check, text).show();
    }

    static void input(BaseFragment f, String title, String text, String value, Utilities.Callback<String> done) {
        final Context context = f.getParentActivity();
        if (context == null) return;
        final EditText edit = new EditText(context);
        edit.setTextSize(17);
        edit.setText(value);
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        edit.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        edit.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(12), Theme.multAlpha(Theme.getColor(Theme.key_featuredStickers_addButton), .10f)));
        edit.setPadding(AndroidUtilities.dp(14), AndroidUtilities.dp(12), AndroidUtilities.dp(14), AndroidUtilities.dp(12));
        final FrameLayout box = new FrameLayout(context);
        box.addView(edit, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 22, 6, 22, 0));
        f.showDialog(new AlertDialog.Builder(context).setTitle(title).setMessage(text).setView(box)
            .setPositiveButton(LocaleController.getString(R.string.OK), (d, w) -> done.run(edit.getText().toString()))
            .setNegativeButton(LocaleController.getString(R.string.Cancel), null).create());
        edit.requestFocus();
        AndroidUtilities.runOnUIThread(() -> AndroidUtilities.showKeyboard(edit), 200);
    }

    static void confirm(BaseFragment f, String title, String text, String yes, Runnable done) {
        if (f.getParentActivity() == null) return;
        f.showDialog(new AlertDialog.Builder(f.getParentActivity()).setTitle(title).setMessage(text)
            .setPositiveButton(yes, (d, w) -> done.run()).setNegativeButton(LocaleController.getString(R.string.Cancel), null).create());
    }

    /** Asks before something is sent. Sends at once if the question is turned off. */
    public static void confirmSend(boolean ask, String what, Runnable send) {
        final Activity activity = LaunchActivity.instance;
        if (!ask || activity == null || activity.isFinishing()) {
            send.run();
            return;
        }
        new AlertDialog.Builder(activity).setTitle("Send " + what + "?").setMessage("You asked AyraGram to check before sending.")
            .setPositiveButton(LocaleController.getString(R.string.Send), (d, w) -> send.run())
            .setNegativeButton(LocaleController.getString(R.string.Cancel), null).show();
    }

    /** Shows a warning and returns true, if this reply would give away what ghost mode hides. */
    public static boolean warnBeforeSend(Context context, int account, long dialogId, boolean scheduled, Runnable send) {
        final String why = AyraGhost.giveaway(account, dialogId, scheduled);
        if (why == null || context == null) return false;
        new AlertDialog.Builder(context).setTitle("You are in ghost mode").setMessage(why)
            .setPositiveButton("Send anyway", (d, w) -> send.run())
            .setNeutralButton("Never warn", (d, w) -> {
                AyraConfig.ghostWarning.set(false);
                send.run();
            })
            .setNegativeButton(LocaleController.getString(R.string.Cancel), null).show();
        return true;
    }

    private static boolean storyAsked;

    /** Only while something else is hidden, because then the user probably wants to stay unseen. */
    public static boolean warnBeforeStory(Context context, int account, long dialogId, Runnable open) {
        if (storyAsked || !AyraConfig.ghostStoryAsk.get() || AyraGhost.mask(account) == 0 || AyraGhost.hides(account, AyraGhost.STORIES)) return false;
        if (dialogId == 0 || dialogId == UserConfig.getInstance(account).getClientUserId()) return false;
        new AlertDialog.Builder(context).setTitle("Watch this story?").setMessage("Your ghost mode doesn't hide stories. The other side will see that you watched it.")
            .setPositiveButton("Watch", (d, w) -> {
                storyAsked = true;
                try {
                    open.run();
                } finally {
                    storyAsked = false;
                }
            })
            .setNegativeButton(LocaleController.getString(R.string.Cancel), null).show();
        return true;
    }

    // ---- One chat

    public static void ghost(BaseFragment f, long dialogId) {
        final int account = f.getCurrentAccount(), now = AyraGhost.rule(account, dialogId);
        final boolean same = AyraGhost.hides(account, AyraGhost.READ);
        new Choice()
            .add(now == AyraGhost.SAME ? R.drawable.msg_seen : 0, "Like other chats (" + (same ? "hidden" : "visible") + " now)", () -> rule(f, dialogId, AyraGhost.SAME))
            .add(now == AyraGhost.ALWAYS ? R.drawable.msg_seen : 0, "Always hide me here", () -> rule(f, dialogId, AyraGhost.ALWAYS))
            .add(now == AyraGhost.NEVER ? R.drawable.msg_seen : 0, "Never hide me here", () -> rule(f, dialogId, AyraGhost.NEVER))
            .addIf(AyraGhost.isUntold(account, dialogId), R.drawable.msg_markread, "Send the read tick now", () -> {
                AyraGhost.tell(account, dialogId);
                toast(f, "Read tick sent");
            })
            .show(f, "Ghost mode in this chat");
    }

    private static void rule(BaseFragment f, long dialogId, int rule) {
        AyraGhost.setRule(f.getCurrentAccount(), dialogId, rule);
        if (f instanceof ChatActivity) ((ChatActivity) f).ayraUpdateGhost();
        toast(f, AyraGhost.hidesIn(f.getCurrentAccount(), dialogId, AyraGhost.READ) ? "Reading and typing are hidden here" : "People here can see when you read and type");
    }

    public static void snooze(BaseFragment f, long dialogId) {
        final int account = f.getCurrentAccount();
        if (AyraSnooze.snoozed(account, dialogId)) {
            AyraSnooze.bringBack(account, dialogId);
            toast(f, "The chat is back");
            return;
        }
        final TLRPC.Dialog dialog = MessagesController.getInstance(account).dialogs_dict.get(dialogId);
        if (dialog != null && dialog.pinned) {
            toast(f, "Unpin this chat first");
            return;
        }
        final long now = System.currentTimeMillis() / 1000;
        new Choice()
            .add(R.drawable.msg_calendar2, "In 3 hours", () -> snooze(f, dialogId, now + 3 * 3600))
            .addIf(AyraSnooze.tonight() > now + 1800, R.drawable.msg_calendar2, "Tonight, " + time(AyraSnooze.tonight()), () -> snooze(f, dialogId, AyraSnooze.tonight()))
            .add(R.drawable.msg_calendar2, "Tomorrow, " + time(AyraSnooze.tomorrow()), () -> snooze(f, dialogId, AyraSnooze.tomorrow()))
            .add(R.drawable.msg_calendar2, "Monday, " + time(AyraSnooze.monday()), () -> snooze(f, dialogId, AyraSnooze.monday()))
            .add(R.drawable.msg_calendar, "Pick a time", () -> pickTime(f, "Bring the chat back", till -> snooze(f, dialogId, till)))
            .show(f, "Snooze until");
    }

    static void pickTime(BaseFragment f, String title, Utilities.Callback<Long> done) {
        if (f.getParentActivity() == null) return;
        AlertsCreator.createDatePickerDialog(f.getParentActivity(), title, "Done", System.currentTimeMillis() / 1000 + 3600, (notify, date, repeat) -> {
            if (date > System.currentTimeMillis() / 1000) done.run((long) date);
        }).show();
    }

    static String time(long seconds) {
        return LocaleController.getInstance().getFormatterDay().format(seconds * 1000);
    }

    static String when(long seconds) {
        return LocaleController.formatDateTime(seconds, true);
    }

    private static void snooze(BaseFragment f, long dialogId, long till) {
        AyraSnooze.snooze(f.getCurrentAccount(), dialogId, till);
        toast(f, "Snoozed until " + when(till));
    }

    public static void lock(BaseFragment f, long dialogId) {
        final int account = f.getCurrentAccount();
        final Context context = f.getParentActivity();
        if (context == null) return;
        if (AyraLock.locked(account, dialogId)) {
            AyraPin.ask(context, "Remove the lock", "Enter your PIN", () -> {
                AyraLock.setLocked(account, dialogId, false);
                toast(f, "The lock is removed");
            });
        } else if (AyraLock.hasPin()) {
            AyraLock.setLocked(account, dialogId, true);
            toast(f, "Locked with your PIN");
        } else {
            AyraPin.create(context, () -> {
                AyraLock.setLocked(account, dialogId, true);
                toast(f, "Locked. Don't forget your PIN");
            });
        }
    }

    /** The menu of one chat, opened from the top of the chat. */
    public static void chat(BaseFragment f, long dialogId) {
        final int account = f.getCurrentAccount();
        final boolean self = dialogId == UserConfig.getInstance(account).getClientUserId();
        final boolean secret = DialogObject.isEncryptedDialog(dialogId);
        new Choice()
            .addIf(!secret && !self && AyraConfig.catchUp.get(), R.drawable.msg_log, "Catch me up", () -> f.presentFragment(new AyraCatchUpActivity(dialogId)))
            .addIf(!self, R.drawable.ayra_ghost, "Ghost mode: " + (AyraGhost.hidesIn(account, dialogId, AyraGhost.READ) ? "hidden here" : "off here"), () -> ghost(f, dialogId))
            .add(R.drawable.msg_permissions, AyraLock.locked(account, dialogId) ? "Remove chat lock" : "Lock chat", () -> lock(f, dialogId))
            .addIf(!self && AyraConfig.snooze.get(), R.drawable.msg_calendar2, AyraSnooze.snoozed(account, dialogId) ? "Bring back from snooze" : "Snooze", () -> snooze(f, dialogId))
            .addIf(AyraCleanup.available(f, dialogId), R.drawable.msg_delete,
                f instanceof ChatActivity && ((ChatActivity) f).getTopicId() > 0 ? "Delete my messages in this topic" : "Delete my messages in this group",
                () -> AyraCleanup.start((ChatActivity) f))
            .addIf(!secret && !self, R.drawable.msg_block, "Hide messages by word", () -> addRule(f, dialogId, ""))
            .addIf(AyraConfig.showIds.get() && !secret, R.drawable.msg_info, "ID and age", () -> AyraAbout.show(f, dialogId))
            .show(f, "AyraGram");
    }

    /** Rows for the menu that opens when a chat in the list is held. */
    public static void fillPreview(ActionBarPopupWindow.ActionBarPopupWindowLayout menu, BaseFragment f, long dialogId, Runnable close) {
        final int account = f.getCurrentAccount();
        if (dialogId == UserConfig.getInstance(account).getClientUserId()) return;
        if (AyraConfig.snooze.get()) row(menu, f, R.drawable.msg_calendar2, AyraSnooze.snoozed(account, dialogId) ? "Bring Back" : "Snooze", close, () -> snooze(f, dialogId));
        row(menu, f, R.drawable.ayra_ghost, "Ghost Mode", close, () -> ghost(f, dialogId));
        row(menu, f, R.drawable.msg_permissions, AyraLock.locked(account, dialogId) ? "Remove Lock" : "Lock Chat", close, () -> lock(f, dialogId));
    }

    private static void row(ActionBarPopupWindow.ActionBarPopupWindowLayout menu, BaseFragment f, int icon, String text, Runnable close, Runnable action) {
        final ActionBarMenuSubItem item = new ActionBarMenuSubItem(f.getParentActivity(), false, false);
        item.setTextAndIcon(text, icon);
        item.setMinimumWidth(160);
        item.setOnClickListener(v -> {
            close.run();
            AndroidUtilities.runOnUIThread(action, 260);
        });
        menu.addView(item);
    }

    /** Rows for the menu at the top of the chat list. */
    public static void fillList(ItemOptions io, BaseFragment f) {
        final int account = f.getCurrentAccount();
        if (AyraConfig.quickJump.get()) io.add(R.drawable.msg_search, "Quick jump", () -> f.presentFragment(new AyraJumpActivity()));
        if (AyraConfig.waiting.get()) {
            final int waiting = AyraListActivity.waiting(account).size();
            io.add(R.drawable.msg_markunread, waiting > 0 ? "Waiting for you (" + waiting + ")" : "Waiting for you", () -> f.presentFragment(new AyraListActivity(AyraListActivity.WAITING)));
        }
        final int snoozed = AyraSnooze.list(account).size();
        if (snoozed > 0) io.add(R.drawable.msg_calendar2, "Snoozed (" + snoozed + ")", () -> f.presentFragment(new AyraListActivity(AyraListActivity.SNOOZED)));
        final boolean full = AyraGhost.mask(account) == AyraGhost.FULL;
        io.add(R.drawable.ayra_ghost, full ? "Turn ghost mode off" : "Full ghost mode", () -> {
            AyraGhost.setMode(account, full ? 0 : AyraGhost.FULL);
            toast(f, full ? "Ghost mode is off" : "Reading, typing, stories and online are hidden");
        });
        io.addGap();
    }

    // ---- Messages

    public static void fillMessage(ChatActivity f, MessageObject m, ArrayList<Integer> icons, ArrayList<CharSequence> items, ArrayList<Integer> options) {
        if (m != null && m.messageOwner != null && m.getId() > 0) addToMessage(f, m, icons, items, options);
        for (int i = options.size() - 1; i >= 0 && options.size() > 1; i--) {
            if (shows(options.get(i))) continue;
            icons.remove(i);
            items.remove(i);
            options.remove(i);
        }
    }

    private static void addToMessage(ChatActivity f, MessageObject m, ArrayList<Integer> icons, ArrayList<CharSequence> items, ArrayList<Integer> options) {
        if (m == null || m.messageOwner == null || m.getId() <= 0 || m.isSponsored() || f.getChatMode() != ChatActivity.MODE_DEFAULT || DialogObject.isEncryptedDialog(m.getDialogId())) return;
        int at = options.indexOf(ChatActivity.OPTION_DELETE);
        if (at < 0) at = options.size();
        final int account = f.getCurrentAccount();
        if (!m.isOutOwner() && AyraGhost.hidesIn(account, m.getDialogId(), AyraGhost.READ)) {
            put(icons, items, options, at++, R.drawable.msg_markread, "Read up to here", OPTION_READ_TO);
        }
        if (AyraConfig.saveEdits.get() && (m.messageOwner.flags & TLRPC.MESSAGE_FLAG_EDITED) != 0) {
            put(icons, items, options, at++, R.drawable.msg_log, "Edit history", OPTION_VERSIONS);
        }
        final long from = m.getFromChatId();
        if (canRepeat(f, m) && (m.isVoice() || m.isRoundVideo()) && !android.text.TextUtils.isEmpty(m.messageOwner.voiceTranscription))
            put(icons, items, options, at++, R.drawable.msg_copy, "Quote transcript", OPTION_TRANSCRIPT);
        if (canRepeat(f, m)) put(icons, items, options, at++, R.drawable.msg_retry, "Repeat", OPTION_REPEAT);
        if (m.getDialogId() < 0 && from != 0 && from != m.getDialogId() && !m.messageOwner.post) {
            put(icons, items, options, at++, R.drawable.msg_search, m.isOutOwner() ? "My messages here" : "Messages from this person", OPTION_FROM);
        }
        if (AyraConfig.filters.get() && !m.isOutOwner() && from > 0 && from != m.getDialogId()) {
            put(icons, items, options, at++, R.drawable.msg_spoiler, AyraFilters.isBanned(from) ? "Show this person again" : "Shadow ban", OPTION_SHADOW);
        }
        if (AyraConfig.filters.get() && !m.isOutOwner() && m.messageOwner.message != null && m.messageOwner.message.length() > 0) {
            put(icons, items, options, at++, R.drawable.msg_block, "Hide messages like this", OPTION_HIDE_LIKE);
        }
        if (!f.getMessagesController().isPeerNoForwards(m.getDialogId()) && !m.messageOwner.noforwards) {
            put(icons, items, options, at++, R.drawable.msg_photos, "Message Shot", OPTION_SHOT);
        }
        put(icons, items, options, at, R.drawable.msg_info, "Details", OPTION_DETAILS);
    }

    private static void put(ArrayList<Integer> icons, ArrayList<CharSequence> items, ArrayList<Integer> options, int at, int icon, String text, int option) {
        icons.add(at, icon);
        items.add(at, text);
        options.add(at, option);
    }

    /** Returns true if the option was one of ours. */
    public static boolean onMessage(ChatActivity f, MessageObject m, int option) {
        if (option < OPTION_READ_TO || option > OPTION_TRANSCRIPT || m == null) return false;
        final int account = f.getCurrentAccount();
        if (option == OPTION_READ_TO) {
            AyraGhost.readUpTo(account, m.getDialogId(), m.getId());
            toast(f, "Marked as read up to this message");
        } else if (option == OPTION_VERSIONS) {
            AyraHistory.versions(account, m.getDialogId(), m.getId(), list -> {
                if (f.getParentActivity() == null) return;
                final StringBuilder b = new StringBuilder();
                for (AyraHistory.Version v : list) {
                    if (b.length() > 0) b.append("\n\n");
                    b.append(when(v.date)).append('\n').append(v.text);
                }
                f.showDialog(new AlertDialog.Builder(f.getParentActivity()).setTitle("Edit history")
                    .setMessage(b.length() > 0 ? b : "No earlier version was saved. AyraGram can only save edits that arrive while this is turned on.")
                    .setPositiveButton(LocaleController.getString(R.string.OK), null).create());
            });
        } else if (option == OPTION_REPEAT) {
            final ArrayList<MessageObject> again = new ArrayList<>();
            again.add(m);
            f.getSendMessagesHelper().sendMessage(again, m.getDialogId(), true, false, true, 0, f.getThreadMessage(), -1, 0);
        } else if (option == OPTION_FROM) {
            f.ayraMessagesFrom(m.getFromChatId());
        } else if (option == OPTION_TRANSCRIPT) {
            final android.widget.TextView transcript = new android.widget.TextView(f.getParentActivity());
            transcript.setText(m.messageOwner.voiceTranscription);
            transcript.setTextIsSelectable(true);
            transcript.setTextSize(17);
            int inset = AndroidUtilities.dp(20);
            transcript.setPadding(inset, inset, inset, inset);
            android.widget.ScrollView scroll = new android.widget.ScrollView(f.getParentActivity());
            scroll.addView(transcript);
            f.showDialog(new android.app.AlertDialog.Builder(f.getParentActivity())
                .setTitle("Select a passage or quote everything").setView(scroll)
                .setNegativeButton("Cancel", null).setPositiveButton("Quote", (dialog, which) -> {
                    org.telegram.ui.Components.ChatActivityEnterView field = f.getChatActivityEnterView();
                    if (field == null || !canRepeat(f, m) || !f.canSendMessage()) return;
                    int a = transcript.getSelectionStart(), b = transcript.getSelectionEnd();
                    String passage = transcript.getText().toString();
                    if (a >= 0 && b >= 0 && a != b) passage = passage.substring(Math.min(a,b), Math.max(a,b));
                    CharSequence draft = field.getFieldText();
                    f.showFieldPanelForReply(m);
                    field.setFieldText(android.text.TextUtils.concat("“", passage, "”\n", draft == null ? "" : draft));
                }).create());
        } else if (option == OPTION_SHOT) {
            AyraShot.ask(f, m);
        } else if (option == OPTION_DETAILS) {
            details(f, m);
        } else if (option == OPTION_HIDE_LIKE) {
            final String text = m.messageOwner.message;
            addRule(f, m.getDialogId(), java.util.regex.Pattern.quote(text.length() > 40 ? text.substring(0, 40) : text).replace("\\Q", "").replace("\\E", ""));
        } else {
            final long from = m.getFromChatId();
            final boolean ban = !AyraFilters.isBanned(from);
            AyraFilters.setBanned(from, ban);
            toast(f, ban ? "You won't see this person's messages the next time you open a chat" : "You will see this person's messages again");
        }
        return true;
    }

    private static void details(ChatActivity f, MessageObject m) {
        if (f.getParentActivity() == null) return;
        final TLRPC.Message o = m.messageOwner;
        final StringBuilder b = new StringBuilder();
        final java.text.DateFormat date = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.MEDIUM);
        line(b, "Sent", date.format(o.date * 1000L));
        if (o.edit_date != 0 && !o.edit_hide) line(b, "Edited", date.format(o.edit_date * 1000L));
        if (o.fwd_from != null && o.fwd_from.date != 0) line(b, "First sent", date.format(o.fwd_from.date * 1000L));
        if (o.views > 0) line(b, "Views", String.valueOf(o.views));
        if (o.forwards > 0) line(b, "Forwards", String.valueOf(o.forwards));
        final TLRPC.Document doc = m.getDocument();
        if (doc != null) {
            final String name = org.telegram.messenger.FileLoader.getDocumentFileName(doc);
            if (name != null && name.length() > 0) line(b, "File", name);
            line(b, "Size", AndroidUtilities.formatFileSize(doc.size));
            if (doc.mime_type != null) line(b, "Type", doc.mime_type);
            for (TLRPC.DocumentAttribute a : doc.attributes) {
                if (a.w > 0 && a.h > 0) line(b, "Resolution", a.w + " × " + a.h);
                if (a.duration > 0) {
                    line(b, "Length", AndroidUtilities.formatShortDuration((int) a.duration));
                    line(b, "Bitrate", Math.round(doc.size * 8 / a.duration / 1000) + " kbit/s");
                }
            }
        } else if (o.media != null && o.media.photo != null && !o.media.photo.sizes.isEmpty()) {
            final TLRPC.PhotoSize size = org.telegram.messenger.FileLoader.getClosestPhotoSizeWithSize(o.media.photo.sizes, 10000);
            if (size != null) {
                line(b, "Resolution", size.w + " × " + size.h);
                if (size.size > 0) line(b, "Size", AndroidUtilities.formatFileSize(size.size));
            }
        }
        if (AyraConfig.showIds.get()) {
            line(b, "Message ID", String.valueOf(m.getId()));
            if (m.getFromChatId() != 0) line(b, "Sender ID", String.valueOf(m.getFromChatId()));
        }
        f.showDialog(new AlertDialog.Builder(f.getParentActivity()).setTitle("Message details").setMessage(b)
            .setPositiveButton(LocaleController.getString(R.string.OK), null)
            .setNegativeButton(LocaleController.getString(R.string.Copy), (d, w) -> {
                AndroidUtilities.addToClipboard(b);
                toast(f, "Details copied");
            }).create());
    }

    private static void line(StringBuilder b, String name, String value) {
        if (b.length() > 0) b.append('\n');
        b.append(name).append(": ").append(value);
    }

    static void addRule(BaseFragment f, long dialogId, String start) {
        input(f, "Hide messages", dialogId == 0 ? "Hide messages in every chat that contain this word or regular expression:" : "Hide messages in this chat that contain this word or regular expression:", start, text -> {
            if (text.trim().isEmpty()) return;
            if (AyraFilters.compile(text) == null) {
                toast(f, "This expression has a mistake");
                return;
            }
            AyraFilters.rules().add(new AyraFilters.Rule(text, dialogId));
            AyraFilters.save();
            AyraConfig.filters.set(true);
            toast(f, "Saved. It works the next time a chat opens");
            if (f instanceof AyraSettingsActivity) ((AyraSettingsActivity) f).update();
        });
    }

    static Bundle args(int account, long dialogId, int messageId) {
        final Bundle args = new Bundle();
        if (DialogObject.isEncryptedDialog(dialogId)) args.putInt("enc_id", DialogObject.getEncryptedChatId(dialogId));
        else if (dialogId > 0) args.putLong("user_id", dialogId);
        else args.putLong("chat_id", -dialogId);
        if (messageId != 0) args.putInt("message_id", messageId);
        return args;
    }

    static void open(BaseFragment f, long dialogId, int messageId) {
        final Bundle args = args(f.getCurrentAccount(), dialogId, messageId);
        if (MessagesController.getInstance(f.getCurrentAccount()).checkCanOpenChat(args, f)) f.presentFragment(new ChatActivity(args));
    }
}
