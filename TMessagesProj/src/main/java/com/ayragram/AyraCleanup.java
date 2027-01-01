package com.ayragram;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ChatActivity;

/** Search first. Never pass a user-wide or chat-wide deletion request to Telegram. */
final class AyraCleanup {
    private final ChatActivity chat;
    private final int account, topic;
    private final long dialog, self;
    private final LinkedHashSet<Integer> ids = new LinkedHashSet<>();
    private final String scope;

    static boolean available(BaseFragment f, long did) {
        if (!(f instanceof ChatActivity) || did >= 0) return false;
        ChatActivity c = (ChatActivity) f;
        TLRPC.Chat group = c.getCurrentChat();
        return group != null && group.id == -did && c.getDialogId() == did
                && !ChatObject.isChannelAndNotMegaGroup(group) && !ChatObject.isMonoForum(group)
                && c.getChatMode() == ChatActivity.MODE_DEFAULT
                && (!c.isThreadChat() || c.isTopic) && (!c.isTopic || c.getTopicId() > 0)
                && c.getTopicId() <= Integer.MAX_VALUE;
    }

    static void start(ChatActivity chat) {
        if (!available(chat, chat.getDialogId())) return;
        new AyraCleanup(chat).search(0);
    }

    private AyraCleanup(ChatActivity c) {
        chat = c;
        account = c.getCurrentAccount();
        self = UserConfig.getInstance(account).getClientUserId();
        dialog = c.getDialogId();
        topic = (int)c.getTopicId();
        scope = (topic == 0 ? "the entire group " : "the current topic in ") + c.getCurrentChat().title;
    }

    private boolean valid() {
        return chat.getParentActivity() != null && chat.getCurrentAccount() == account
                && UserConfig.getInstance(account).getClientUserId() == self
                && available(chat, dialog) && topic == chat.getTopicId();
    }

    private void search(int offset) {
        if (!valid()) return;
        if (offset == 0) AyraMenu.toast(chat, "Counting your messages…");
        TLRPC.TL_messages_search req = new TLRPC.TL_messages_search();
        req.peer = chat.getMessagesController().getInputPeer(dialog);
        req.from_id = new TLRPC.TL_inputPeerSelf();
        req.q = "";
        req.filter = new TLRPC.TL_inputMessagesFilterEmpty();
        req.saved_reaction = null;
        req.offset_id = offset;
        req.limit = 100;
        if (topic > 0) {
            req.flags |= 2;
            req.top_msg_id = topic;
        }
        int request = chat.getConnectionsManager().sendRequest(req, (response, error) ->
            AndroidUtilities.runOnUIThread(() -> {
                if (!valid()) return;
                if (error != null || !(response instanceof TLRPC.messages_Messages)) {
                    AyraMenu.toast(chat, "Search failed. Nothing was deleted.");
                    return;
                }
                TLRPC.messages_Messages page = (TLRPC.messages_Messages) response;
                int next = Integer.MAX_VALUE;
                for (TLRPC.Message msg : page.messages) {
                    if (msg.id > 0) next = Math.min(next, msg.id);
                    if (!(msg instanceof TLRPC.TL_message) || msg.from_id == null || msg.peer_id == null || msg.post) continue;
                    if (AyraRules.inScope(self, msg.from_id.user_id, dialog, DialogObject.getPeerDialogId(msg.peer_id),
                            topic, topic == 0 ? 0 : MessageObject.getTopicId(account, msg, true), msg.id)
                            && MessageObject.canDeleteMessage(account, false, msg, chat.getCurrentChat())) ids.add(msg.id);
                }
                if (!page.messages.isEmpty() && next > 1 && next < Integer.MAX_VALUE && (offset == 0 || next < offset)) {
                    final int cursor = next;
                    AndroidUtilities.runOnUIThread(() -> search(cursor), 350);
                } else if (ids.isEmpty()) {
                    AyraMenu.toast(chat, "No deletable messages found.");
                } else {
                    AyraMenu.confirm(chat, "Delete " + ids.size() + " messages?",
                        "Ask Telegram to delete your messages in " + scope + " for everyone. This cannot be undone. Telegram may keep messages you cannot revoke.",
                        "Delete", () -> submit(new ArrayList<>(ids), 0));
                }
            }));
        chat.getConnectionsManager().bindRequestToGuid(request, chat.getClassGuid());
    }

    private void submit(ArrayList<Integer> snapshot, int offset) {
        if (!valid()) return;
        int end = Math.min(snapshot.size(), offset + 100);
        chat.getMessagesController().deleteMessages(new ArrayList<>(snapshot.subList(offset, end)),
                null, null, dialog, topic, true, ChatActivity.MODE_DEFAULT);
        if (end < snapshot.size()) {
            AndroidUtilities.runOnUIThread(() -> submit(snapshot, end), 750);
        } else {
            AyraMenu.toast(chat, "Deletion requested for " + end + " messages.");
        }
    }
}
