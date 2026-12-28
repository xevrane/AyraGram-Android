package com.ayragram;

import android.text.TextUtils;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

/** The important parts of up to 500 new messages. It never marks anything as read. */
public final class AyraCatchUpActivity extends UniversalFragment {

    private static final int MAX = 500, PAGE = 100;

    private final long dialogId;
    private final ArrayList<TLRPC.Message> messages = new ArrayList<>();
    private boolean loading = true, failed;
    private int readTill, sinceDate;

    public AyraCatchUpActivity(long dialogId) {
        this(dialogId, 0);
    }

    /** @param readTill the last message that was read, or 0 to look it up */
    public AyraCatchUpActivity(long dialogId, int readTill) {
        this.dialogId = dialogId;
        this.readTill = readTill;
    }

    @Override
    protected CharSequence getTitle() {
        return "Catch me up";
    }

    @Override
    public boolean onFragmentCreate() {
        if (readTill == 0) {
            final Integer read = getMessagesController().dialogs_read_inbox_max.get(dialogId);
            final TLRPC.Dialog dialog = getMessagesController().dialogs_dict.get(dialogId);
            readTill = Math.max(read == null ? 0 : read, dialog == null ? 0 : dialog.read_inbox_max_id);
        }
        load(0);
        return super.onFragmentCreate();
    }

    private void load(int before) {
        final TLRPC.TL_messages_getHistory req = new TLRPC.TL_messages_getHistory();
        req.peer = getMessagesController().getInputPeer(dialogId);
        req.offset_id = before;
        req.limit = PAGE;
        req.min_id = readTill;
        final int id = getConnectionsManager().sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (!(response instanceof TLRPC.messages_Messages)) {
                failed = true;
                done();
                return;
            }
            final TLRPC.messages_Messages res = (TLRPC.messages_Messages) response;
            getMessagesController().putUsers(res.users, false);
            getMessagesController().putChats(res.chats, false);
            int min = Integer.MAX_VALUE;
            for (TLRPC.Message m : res.messages) {
                min = Math.min(min, m.id);
                if (m.id > readTill && !m.out && !(m instanceof TLRPC.TL_messageEmpty)) messages.add(m);
            }
            if (res.messages.size() >= PAGE && messages.size() < MAX && min > readTill + 1) load(min);
            else done();
        }));
        getConnectionsManager().bindRequestToGuid(id, classGuid);
    }

    private void done() {
        loading = false;
        if (listView != null) listView.adapter.update(true);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (loading) {
            for (int i = 0; i < 8; i++) items.add(UItem.asFlicker(i + 1, org.telegram.ui.Components.FlickerLoadingView.USERS_TYPE));
            return;
        }
        if (failed && messages.isEmpty()) {
            items.add(UItem.asCenterShadow("\n\nCouldn't load the new messages. Check your connection and try again."));
            return;
        }
        if (messages.isEmpty()) {
            items.add(UItem.asCenterShadow("\n\nYou have read everything here."));
            return;
        }
        final ArrayList<TLRPC.Message> replies = new ArrayList<>(), polls = new ArrayList<>(), liked = new ArrayList<>(), media = new ArrayList<>(), links = new ArrayList<>();
        final HashMap<Long, Integer> writers = new HashMap<>();
        final HashSet<Integer> shown = new HashSet<>();
        sinceDate = Integer.MAX_VALUE;
        for (TLRPC.Message m : messages) {
            sinceDate = Math.min(sinceDate, m.date);
            final long from = MessageObject.getFromChatId(m);
            if (from > 0) writers.put(from, writers.containsKey(from) ? writers.get(from) + 1 : 1);
            if (m.mentioned) replies.add(m);
            else if (m.media instanceof TLRPC.TL_messageMediaPoll) polls.add(m);
            else if (m.media instanceof TLRPC.TL_messageMediaPhoto || m.media instanceof TLRPC.TL_messageMediaDocument && !MessageObject.isStickerMessage(m) && !MessageObject.isAnimatedStickerMessage(m) && !MessageObject.isVoiceMessage(m)) media.add(m);
            else if (hasLink(m)) links.add(m);
            if (likes(m) >= 2) liked.add(m);
        }
        Collections.sort(liked, (a, b) -> Integer.compare(likes(b), likes(a)));
        items.add(UItem.asShadow(messages.size() + (messages.size() >= MAX ? "+" : "") + " new messages since " + AyraMenu.when(sinceDate) + ". Nothing is marked as read."));
        section(items, "Replies and mentions", replies, 10, shown);
        section(items, "Polls", polls, 5, shown);
        section(items, "Most liked", liked, 5, shown);
        section(items, "Photos, videos and files", media, 8, shown);
        section(items, "Links", links, 8, shown);
        if (dialogId < 0 && writers.size() > 1) {
            final ArrayList<Map.Entry<Long, Integer>> top = new ArrayList<>(writers.entrySet());
            Collections.sort(top, (a, b) -> b.getValue() - a.getValue());
            items.add(UItem.asHeader("Who wrote the most"));
            for (int i = 0; i < Math.min(3, top.size()); i++) {
                final UItem item = AyraCell.chat(currentAccount, top.get(i).getKey(), LocaleController.formatPluralString("messages", top.get(i).getValue()), null);
                item.id = 100000 + i;
                items.add(item);
            }
            items.add(UItem.asShadow(null));
        }
        if (shown.isEmpty()) items.add(UItem.asCenterShadow("\nNo replies, polls or media. Just normal messages."));
    }

    private void section(ArrayList<UItem> items, String title, ArrayList<TLRPC.Message> list, int max, HashSet<Integer> shown) {
        final ArrayList<UItem> rows = new ArrayList<>();
        for (TLRPC.Message m : list) {
            if (rows.size() >= max) break;
            if (!shown.add(m.id)) continue;
            final UItem item = AyraCell.chat(currentAccount, MessageObject.getFromChatId(m), text(m), LocaleController.stringForMessageListDate(m.date));
            item.id = m.id;
            item.intValue = m.id;
            rows.add(item);
        }
        if (rows.isEmpty()) return;
        items.add(UItem.asHeader(title));
        items.addAll(rows);
        items.add(UItem.asShadow(null));
    }

    private static int likes(TLRPC.Message m) {
        int n = 0;
        if (m.reactions != null) for (TLRPC.ReactionCount c : m.reactions.results) n += c.count;
        return n;
    }

    private static boolean hasLink(TLRPC.Message m) {
        if (m.media instanceof TLRPC.TL_messageMediaWebPage) return true;
        for (TLRPC.MessageEntity e : m.entities) if (e instanceof TLRPC.TL_messageEntityUrl || e instanceof TLRPC.TL_messageEntityTextUrl) return true;
        return false;
    }

    private String text(TLRPC.Message m) {
        final int likes = likes(m);
        String text = m.message;
        if (m.media instanceof TLRPC.TL_messageMediaPoll) {
            final TLRPC.TL_messageMediaPoll poll = (TLRPC.TL_messageMediaPoll) m.media;
            boolean voted = false;
            if (poll.results != null) for (TLRPC.PollAnswerVoters v : poll.results.results) voted |= v.chosen;
            text = (voted ? "You voted: " : "Not voted yet: ") + poll.poll.question.text;
        } else if (TextUtils.isEmpty(text)) {
            text = m.media instanceof TLRPC.TL_messageMediaPhoto ? "Photo" : MessageObject.isVideoMessage(m) ? "Video" : "File";
        }
        return likes > 1 ? "♥ " + likes + "  " + text : text;
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.intValue != 0 && item.dialogId != 0) AyraMenu.open(this, dialogId, item.intValue);
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
