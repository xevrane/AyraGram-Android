package com.ayragram;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.tgnet.tl.TL_iv;
import org.telegram.tgnet.tl.TL_update;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.ui.iv.RichMessageConvert;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Local Premium: the Premium features that this phone can do by itself, for people without Telegram Premium.
 * What the server would refuse is kept here, per account, and mixed into the server's answers.
 * Safe to call from any thread.
 */
public final class AyraPremium {

    /** Folders from this number on live on this phone only; the server's own go up to 255. */
    public static final int LOCAL_FOLDER = 100_000;
    private static final int KEEP_STICKERS = 200;
    private static final String EMOJI_LINK = "tg://emoji?id=";

    private static final class Tagged {
        long topic;
        final ArrayList<String> tags = new ArrayList<>();
    }

    private static final class State {
        final long self;
        final CopyOnWriteArrayList<Long> pins = new CopyOnWriteArrayList<>();
        // guarded by the state itself
        final TreeMap<Integer, Tagged> tagged = new TreeMap<>();
        final LinkedHashMap<String, String> tagNames = new LinkedHashMap<>();
        final LinkedHashMap<Integer, TLRPC.DialogFilter> folders = new LinkedHashMap<>();
        final LinkedHashMap<Integer, Integer> folderColors = new LinkedHashMap<>();
        final ArrayList<Integer> folderOrder = new ArrayList<>();
        final LinkedHashMap<Integer, ArrayList<TLRPC.Document>> stickers = new LinkedHashMap<>();
        TLRPC.PeerColor color, profileColor;
        TLRPC.EmojiStatus status;

        State(long self) {
            this.self = self;
        }
    }

    private static final ConcurrentHashMap<Long, State> states = new ConcurrentHashMap<>();
    private static volatile SharedPreferences prefs;

    private AyraPremium() {
    }

    // ---- Is it on

    /** Local Premium is on and this account has no real Premium. */
    public static boolean on(int account) {
        return AyraConfig.localPremium.get() && !UserConfig.getInstance(account).isPremium();
    }

    /** Real or local: for everything that the phone does alone. */
    public static boolean unlocked(int account) {
        return AyraConfig.localPremium.get() || UserConfig.getInstance(account).isPremium();
    }

    /** After the switch was moved: brings in what this phone keeps, or takes it out again. */
    public static void switched() {
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            final int account = a;
            if (!UserConfig.getInstance(account).isClientActivated()) continue;
            final MessagesController controller = MessagesController.getInstance(account);
            final TLRPC.User me = UserConfig.getInstance(account).getCurrentUser();
            if (me != null) {
                if (on(account)) {
                    decorate(account, me);
                } else {
                    final State s = state(account);
                    synchronized (s) {
                        if (s.color != null) me.color = null;
                        if (s.profileColor != null) me.profile_color = null;
                        if (s.status != null) me.emoji_status = null;
                    }
                }
                UserConfig.getInstance(account).saveConfig(true);
                controller.reloadUser(me.id);
                NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.userEmojiStatusUpdated, me);
            }
            controller.updatePremium(unlocked(account));
            controller.loadRemoteFilters(true);
            controller.sortDialogs(null);
            controller.getSavedReactionTags(0, true);
            MediaDataController.getInstance(account).loadRecents(MediaDataController.TYPE_IMAGE, false, false, true);
            MediaDataController.getInstance(account).loadRecents(MediaDataController.TYPE_FAVE, false, false, true);
            NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.currentUserPremiumStatusChanged);
            NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.dialogsNeedReload);
            NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_EMOJI_STATUS | MessagesController.UPDATE_MASK_NAME);
        }
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.premiumStatusChangedGlobal);
    }

    // ---- Requests

    /** An answer that this phone gives itself, or null to ask the server. */
    public static TLObject answer(int account, TLObject request) {
        if (!AyraConfig.localPremium.get() || !on(account)) return null;
        try {
            if (request instanceof TLRPC.TL_messages_sendReaction) {
                final TLRPC.TL_messages_sendReaction req = (TLRPC.TL_messages_sendReaction) request;
                return isSelf(account, req.peer) ? tag(account, req.msg_id, req.reaction) : null;
            } else if (request instanceof TLRPC.TL_messages_updateSavedReactionTag) {
                final TLRPC.TL_messages_updateSavedReactionTag req = (TLRPC.TL_messages_updateSavedReactionTag) request;
                final State s = state(account);
                synchronized (s) {
                    if (TextUtils.isEmpty(req.title)) s.tagNames.remove(key(req.reaction));
                    else s.tagNames.put(key(req.reaction), req.title);
                    saveTags(s);
                }
                return new TLRPC.TL_boolTrue();
            } else if (request instanceof TLRPC.TL_messages_search && isTagSearch(account, (TLRPC.TL_messages_search) request)) {
                return find(account, (TLRPC.TL_messages_search) request, new int[1]).isEmpty() ? new TLRPC.TL_messages_messages() : null;
            } else if (request instanceof TLRPC.TL_messages_updateDialogFilter) {
                return saveFolder(account, (TLRPC.TL_messages_updateDialogFilter) request) ? new TLRPC.TL_boolTrue() : null;
            } else if (request instanceof TLRPC.TL_messages_toggleDialogFilterTags) {
                prefs().edit().putBoolean(state(account).self + "_folderTags", ((TLRPC.TL_messages_toggleDialogFilterTags) request).enabled).apply();
                return new TLRPC.TL_boolTrue();
            } else if (request instanceof TL_account.updateColor) {
                return saveColor(account, (TL_account.updateColor) request) ? new TLRPC.TL_boolTrue() : null;
            } else if (request instanceof TL_account.updateEmojiStatus) {
                return saveStatus(account, ((TL_account.updateEmojiStatus) request).emoji_status) ? new TLRPC.TL_boolTrue() : null;
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return null;
    }

    /** What is really sent for a request; often the request itself. */
    public static TLObject outgoing(int account, TLObject request) {
        if (!AyraConfig.localPremium.get() || !on(account)) return request;
        try {
            if (request instanceof TLRPC.TL_messages_sendMessage) {
                final TLRPC.TL_messages_sendMessage req = (TLRPC.TL_messages_sendMessage) request;
                req.entities = emojiToLinks(account, req.peer, req.entities);
            } else if (request instanceof TLRPC.TL_messages_sendMedia) {
                final TLRPC.TL_messages_sendMedia req = (TLRPC.TL_messages_sendMedia) request;
                req.entities = emojiToLinks(account, req.peer, req.entities);
            } else if (request instanceof TLRPC.TL_messages_sendMultiMedia) {
                final TLRPC.TL_messages_sendMultiMedia req = (TLRPC.TL_messages_sendMultiMedia) request;
                for (TLRPC.TL_inputSingleMedia m : req.multi_media) m.entities = emojiToLinks(account, req.peer, m.entities);
            } else if (request instanceof TLRPC.TL_messages_editMessage) {
                final TLRPC.TL_messages_editMessage req = (TLRPC.TL_messages_editMessage) request;
                req.entities = emojiToLinks(account, req.peer, req.entities);
            } else if (request instanceof TLRPC.TL_messages_saveDraft) {
                final TLRPC.TL_messages_saveDraft req = (TLRPC.TL_messages_saveDraft) request;
                req.entities = emojiToLinks(account, req.peer, req.entities);
            } else if (request instanceof TLRPC.TL_photos_uploadProfilePhoto) {
                // the picture or video is there as well, only the recipe with the Premium emoji stays behind
                final TLRPC.TL_photos_uploadProfilePhoto req = (TLRPC.TL_photos_uploadProfilePhoto) request;
                if (req.video_emoji_markup != null && (req.video != null || req.file != null)) {
                    req.video_emoji_markup = null;
                    req.flags &= ~16;
                }
            } else if (request instanceof TLRPC.TL_messages_getSavedReactionTags) {
                ((TLRPC.TL_messages_getSavedReactionTags) request).hash = 0;
            } else if (request instanceof TLRPC.TL_messages_getRecentStickers) {
                ((TLRPC.TL_messages_getRecentStickers) request).hash = 0;
            } else if (request instanceof TLRPC.TL_messages_getFavedStickers) {
                ((TLRPC.TL_messages_getFavedStickers) request).hash = 0;
            } else if (request instanceof TLRPC.TL_messages_clearRecentStickers) {
                final State s = state(account);
                synchronized (s) {
                    final int type = ((TLRPC.TL_messages_clearRecentStickers) request).attached ? MediaDataController.TYPE_MASK : MediaDataController.TYPE_IMAGE;
                    if (s.stickers.remove(type) != null) saveStickers(s, type);
                }
            } else if (request instanceof TLRPC.TL_messages_updateDialogFiltersOrder) {
                final TLRPC.TL_messages_updateDialogFiltersOrder req = (TLRPC.TL_messages_updateDialogFiltersOrder) request;
                final State s = state(account);
                final ArrayList<Integer> order = new ArrayList<>();
                synchronized (s) {
                    s.folderOrder.clear();
                    s.folderOrder.addAll(req.order);
                    saveFolders(s);
                }
                for (int id : req.order) if (id < LOCAL_FOLDER) order.add(id);
                req.order = order;
            } else if (request instanceof TLRPC.TL_messages_search && isTagSearch(account, (TLRPC.TL_messages_search) request)) {
                final TLRPC.TL_messages_getMessages req = new TLRPC.TL_messages_getMessages();
                req.id = find(account, (TLRPC.TL_messages_search) request, new int[1]);
                return req;
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return request;
    }

    /** Mixes what this phone keeps into the server's answer. */
    public static TLObject incoming(int account, TLObject request, TLObject response) {
        if (!AyraConfig.localPremium.get() || !on(account)) return response;
        try {
            if (request instanceof TLRPC.TL_messages_getDialogFilters && response instanceof TLRPC.TL_messages_dialogFilters) {
                addFolders(account, (TLRPC.TL_messages_dialogFilters) response);
            } else if (request instanceof TLRPC.TL_messages_getSavedReactionTags) {
                final TLRPC.InputPeer peer = ((TLRPC.TL_messages_getSavedReactionTags) request).peer;
                return countTags(account, peer == null ? 0 : dialogId(account, peer), response);
            } else if (request instanceof TLRPC.TL_messages_search && response instanceof TLRPC.messages_Messages && isTagSearch(account, (TLRPC.TL_messages_search) request)) {
                return found(account, (TLRPC.TL_messages_search) request, (TLRPC.messages_Messages) response);
            } else if (request instanceof TLRPC.TL_messages_getRecentStickers) {
                final int type = ((TLRPC.TL_messages_getRecentStickers) request).attached ? MediaDataController.TYPE_MASK : MediaDataController.TYPE_IMAGE;
                if (response instanceof TLRPC.TL_messages_recentStickers) addStickers(account, type, ((TLRPC.TL_messages_recentStickers) response).stickers);
            } else if (request instanceof TLRPC.TL_messages_getFavedStickers) {
                if (response instanceof TLRPC.TL_messages_favedStickers) addStickers(account, MediaDataController.TYPE_FAVE, ((TLRPC.TL_messages_favedStickers) response).stickers);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return response;
    }

    // ---- Premium emoji: sent as a link over a normal emoji, shown as the emoji again in AyraGram

    private static ArrayList<TLRPC.MessageEntity> emojiToLinks(int account, TLRPC.InputPeer peer, ArrayList<TLRPC.MessageEntity> entities) {
        if (entities == null || entities.isEmpty() || isSelf(account, peer)) return entities;
        ArrayList<TLRPC.MessageEntity> result = null;
        for (int i = 0; i < entities.size(); i++) {
            final TLRPC.MessageEntity e = entities.get(i);
            if (!(e instanceof TLRPC.TL_messageEntityCustomEmoji)) continue;
            final TLRPC.TL_messageEntityCustomEmoji emoji = (TLRPC.TL_messageEntityCustomEmoji) e;
            final TLRPC.Document document = emoji.document != null ? emoji.document : AnimatedEmojiDrawable.findDocument(account, emoji.document_id);
            if (MessageObject.isFreeEmoji(document)) continue;
            if (result == null) result = new ArrayList<>(entities);
            final TLRPC.TL_messageEntityTextUrl link = new TLRPC.TL_messageEntityTextUrl();
            link.offset = e.offset;
            link.length = e.length;
            link.url = EMOJI_LINK + emoji.document_id;
            result.set(i, link);
        }
        return result != null ? result : entities;
    }

    /** Called for every entity that is read. Works without the switch, so that others' emoji are seen too. */
    public static TLRPC.MessageEntity linkToEmoji(TLRPC.MessageEntity e) {
        if (!(e instanceof TLRPC.TL_messageEntityTextUrl) || e.url == null || e.length > 16 || !e.url.startsWith(EMOJI_LINK)) return e;
        try {
            final TLRPC.TL_messageEntityCustomEmoji emoji = new TLRPC.TL_messageEntityCustomEmoji();
            emoji.document_id = Long.parseLong(e.url.substring(EMOJI_LINK.length()));
            emoji.offset = e.offset;
            emoji.length = e.length;
            return emoji;
        } catch (NumberFormatException ignore) {
            return e;
        }
    }

    // ---- Formatted messages: sent as normal text with normal formatting

    /** The server takes formatted messages only from Premium. */
    public static boolean sendsPlain(int account) {
        return on(account) && "premium".equals(MessagesController.getInstance(account).config.richMessagePosting.get());
    }

    /** The message as text, cut where a line or word ends when it is too long for one message. */
    public static ArrayList<CharSequence> plainParts(int account, TL_iv.RichMessage rich) {
        final int max = MessagesController.getInstance(account).getMaxMessageLength();
        final ArrayList<CharSequence> parts = new ArrayList<>();
        CharSequence text = RichMessageConvert.toCharSequence(rich);
        while (text.length() > max) {
            int cut = TextUtils.lastIndexOf(text, '\n', max);
            if (cut < max / 2) cut = TextUtils.lastIndexOf(text, ' ', max);
            if (cut < max / 2) cut = Character.isLowSurrogate(text.charAt(max)) ? max - 1 : max;
            parts.add(text.subSequence(0, cut));
            text = text.subSequence(cut, text.length());
        }
        if (text.length() > 0) parts.add(text);
        return parts;
    }

    // ---- Tags in Saved Messages

    /** The chat inside Saved Messages that a message belongs to, noted just before it is tagged. */
    public static void noteTopic(int account, TLRPC.Message message) {
        if (message == null || !on(account)) return;
        final State s = state(account);
        if (MessageObject.getDialogId(message) != s.self) return;
        synchronized (s) {
            Tagged t = s.tagged.get(message.id);
            if (t == null) s.tagged.put(message.id, t = new Tagged());
            t.topic = MessageObject.getSavedDialogId(s.self, message);
        }
    }

    private static TLObject tag(int account, int messageId, ArrayList<TLRPC.Reaction> reactions) {
        final State s = state(account);
        final TL_update.TL_updateMessageReactions update = new TL_update.TL_updateMessageReactions();
        final long topic;
        synchronized (s) {
            Tagged t = s.tagged.get(messageId);
            if (t == null) t = new Tagged();
            t.tags.clear();
            for (TLRPC.Reaction r : reactions) t.tags.add(key(r));
            topic = t.topic;
            update.reactions = reactions(t);
            if (t.tags.isEmpty()) s.tagged.remove(messageId);
            else s.tagged.put(messageId, t);
            saveTags(s);
        }
        update.peer = MessagesController.getInstance(account).getPeer(s.self);
        update.msg_id = messageId;
        final TLRPC.TL_updates updates = new TLRPC.TL_updates();
        updates.date = ConnectionsManager.getInstance(account).getCurrentTime();
        updates.updates.add(update);
        recount(account, topic);
        return updates;
    }

    private static void recount(int account, long topic) {
        AndroidUtilities.runOnUIThread(() -> {
            MessagesController.getInstance(account).getSavedReactionTags(0, true);
            if (topic != 0) MessagesController.getInstance(account).getSavedReactionTags(topic, true);
        }, 200);
    }

    public static void forget(int account, int messageId) {
        if (!AyraConfig.localPremium.get()) return;
        final State s = state(account);
        final Tagged t;
        synchronized (s) {
            t = s.tagged.remove(messageId);
            if (t != null) saveTags(s);
        }
        if (t != null) recount(account, t.topic);
    }

    /** Puts this phone's tags on a message of Saved Messages. */
    public static void showTags(int account, TLRPC.Message message) {
        if (!AyraConfig.localPremium.get() || message == null || message.id <= 0 || !on(account)) return;
        final State s = state(account);
        if (MessageObject.getDialogId(message) != s.self) return;
        synchronized (s) {
            final Tagged t = s.tagged.get(message.id);
            if (t == null || t.tags.isEmpty()) return;
            message.reactions = reactions(t);
            message.flags |= 1048576;
        }
    }

    private static TLRPC.TL_messageReactions reactions(Tagged t) {
        final TLRPC.TL_messageReactions r = new TLRPC.TL_messageReactions();
        r.reactions_as_tags = true;
        int order = 0;
        for (String key : t.tags) {
            final TLRPC.TL_reactionCount c = new TLRPC.TL_reactionCount();
            c.reaction = reaction(key);
            c.count = 1;
            c.flags |= 1;
            c.chosen = true;
            c.chosen_order = ++order;
            r.results.add(c);
        }
        return r;
    }

    private static TLRPC.TL_messages_savedReactionsTags countTags(int account, long topic, TLObject server) {
        final TLRPC.TL_messages_savedReactionsTags result = server instanceof TLRPC.TL_messages_savedReactionsTags
            ? (TLRPC.TL_messages_savedReactionsTags) server : new TLRPC.TL_messages_savedReactionsTags();
        final State s = state(account);
        synchronized (s) {
            final LinkedHashMap<String, Integer> counts = new LinkedHashMap<>();
            for (Tagged t : s.tagged.values()) {
                if (topic != 0 && t.topic != topic) continue;
                for (String key : t.tags) {
                    final Integer c = counts.get(key);
                    counts.put(key, c == null ? 1 : c + 1);
                }
            }
            for (Map.Entry<String, Integer> e : counts.entrySet()) {
                TLRPC.TL_savedReactionTag tag = null;
                for (TLRPC.TL_savedReactionTag have : result.tags) if (e.getKey().equals(key(have.reaction))) tag = have;
                if (tag == null) {
                    tag = new TLRPC.TL_savedReactionTag();
                    tag.reaction = reaction(e.getKey());
                    result.tags.add(tag);
                }
                tag.count += e.getValue();
                final String name = s.tagNames.get(e.getKey());
                if (topic == 0 && name != null) {
                    tag.title = name;
                    tag.flags |= 1;
                }
            }
        }
        Collections.sort(result.tags, (a, b) -> b.count - a.count);
        return result;
    }

    private static boolean isTagSearch(int account, TLRPC.TL_messages_search req) {
        return req.saved_reaction != null && !req.saved_reaction.isEmpty() && isSelf(account, req.peer);
    }

    private static ArrayList<Integer> find(int account, TLRPC.TL_messages_search req, int[] total) {
        final State s = state(account);
        final long topic = req.saved_peer_id == null ? 0 : dialogId(account, req.saved_peer_id);
        final ArrayList<Integer> all = new ArrayList<>();
        synchronized (s) {
            for (Map.Entry<Integer, Tagged> e : s.tagged.descendingMap().entrySet()) {
                if (topic != 0 && e.getValue().topic != topic) continue;
                boolean has = !e.getValue().tags.isEmpty();
                for (TLRPC.Reaction r : req.saved_reaction) has &= e.getValue().tags.contains(key(r));
                if (has) all.add(e.getKey());
            }
        }
        total[0] = all.size();
        int from = 0;
        while (req.offset_id != 0 && from < all.size() && all.get(from) >= req.offset_id) from++;
        from = Math.min(all.size(), Math.max(0, from + req.add_offset));
        final int limit = isPlain(req) ? Math.max(1, Math.min(100, req.limit)) : 100;
        return new ArrayList<>(all.subList(from, Math.min(all.size(), from + limit)));
    }

    private static boolean isPlain(TLRPC.TL_messages_search req) {
        return TextUtils.isEmpty(req.q) && (req.filter == null || req.filter instanceof TLRPC.TL_inputMessagesFilterEmpty);
    }

    private static TLObject found(int account, TLRPC.TL_messages_search req, TLRPC.messages_Messages response) {
        final TLRPC.TL_messages_messagesSlice result = new TLRPC.TL_messages_messagesSlice();
        result.users = response.users;
        result.chats = response.chats;
        final String query = req.q == null ? "" : req.q.trim().toLowerCase();
        for (TLRPC.Message m : response.messages) {
            if (m instanceof TLRPC.TL_messageEmpty) {
                forget(account, m.id);
                continue;
            }
            if (!query.isEmpty() && (m.message == null || !m.message.toLowerCase().contains(query))) continue;
            if (!fits(req.filter, m)) continue;
            result.messages.add(m);
        }
        Collections.sort(result.messages, (a, b) -> b.id - a.id);
        final int[] total = new int[1];
        find(account, req, total);
        result.count = isPlain(req) ? total[0] : result.messages.size();
        return result;
    }

    private static boolean fits(TLRPC.MessagesFilter filter, TLRPC.Message m) {
        if (filter == null || filter instanceof TLRPC.TL_inputMessagesFilterEmpty) return true;
        final int type = MediaDataController.getMediaType(m);
        if (filter instanceof TLRPC.TL_inputMessagesFilterPhotos) return m.media instanceof TLRPC.TL_messageMediaPhoto;
        if (filter instanceof TLRPC.TL_inputMessagesFilterVideo) return type == MediaDataController.MEDIA_PHOTOVIDEO && !(m.media instanceof TLRPC.TL_messageMediaPhoto);
        if (filter instanceof TLRPC.TL_inputMessagesFilterPhotoVideo) return type == MediaDataController.MEDIA_PHOTOVIDEO;
        if (filter instanceof TLRPC.TL_inputMessagesFilterDocument) return type == MediaDataController.MEDIA_FILE;
        if (filter instanceof TLRPC.TL_inputMessagesFilterRoundVoice) return type == MediaDataController.MEDIA_AUDIO;
        if (filter instanceof TLRPC.TL_inputMessagesFilterUrl) return type == MediaDataController.MEDIA_URL;
        if (filter instanceof TLRPC.TL_inputMessagesFilterMusic) return type == MediaDataController.MEDIA_MUSIC;
        if (filter instanceof TLRPC.TL_inputMessagesFilterGif) return type == MediaDataController.MEDIA_GIF;
        return true;
    }

    private static String key(TLRPC.Reaction r) {
        return r instanceof TLRPC.TL_reactionCustomEmoji ? "c" + ((TLRPC.TL_reactionCustomEmoji) r).document_id
            : r instanceof TLRPC.TL_reactionEmoji ? "e" + ((TLRPC.TL_reactionEmoji) r).emoticon : "";
    }

    private static TLRPC.Reaction reaction(String key) {
        if (key.startsWith("c")) {
            final TLRPC.TL_reactionCustomEmoji r = new TLRPC.TL_reactionCustomEmoji();
            r.document_id = Long.parseLong(key.substring(1));
            return r;
        }
        final TLRPC.TL_reactionEmoji r = new TLRPC.TL_reactionEmoji();
        r.emoticon = key.isEmpty() ? "" : key.substring(1);
        return r;
    }

    // ---- Folders

    /** The number for a new folder: past the server's limit it stays on this phone. */
    public static int newFolderId(int account, MessagesController controller) {
        int server = 0, id = 2;
        for (MessagesController.DialogFilter f : controller.getDialogFilters()) {
            if (!f.isDefault() && f.id < LOCAL_FOLDER) server++;
        }
        if (on(account) && server >= controller.config.dialogFiltersLimitDefault.get()) id = LOCAL_FOLDER;
        while (controller.dialogFiltersById.get(id) != null) id++;
        return id;
    }

    /** How many chats fit in this folder. */
    public static int folderChats(int account, int folderId) {
        final MessagesController c = MessagesController.getInstance(account);
        return UserConfig.getInstance(account).isPremium() || folderId >= LOCAL_FOLDER
            ? c.config.dialogFiltersChatsLimitPremium.get() : c.config.dialogFiltersChatsLimitDefault.get();
    }

    private static boolean saveFolder(int account, TLRPC.TL_messages_updateDialogFilter req) {
        final State s = state(account);
        synchronized (s) {
            if (req.filter == null) {
                s.folderColors.remove(req.id);
                s.folders.remove(req.id);
            } else {
                s.folderColors.put(req.id, (req.filter.flags & 134217728) != 0 ? req.filter.color : -1);
                if (req.id >= LOCAL_FOLDER) s.folders.put(req.id, req.filter);
            }
            saveFolders(s);
        }
        return req.id >= LOCAL_FOLDER;
    }

    private static void addFolders(int account, TLRPC.TL_messages_dialogFilters res) {
        final State s = state(account);
        synchronized (s) {
            res.tags_enabled = prefs().getBoolean(s.self + "_folderTags", res.tags_enabled);
            for (TLRPC.DialogFilter f : s.folders.values()) {
                int at = res.filters.size();
                for (int i = s.folderOrder.indexOf(f.id) - 1; i >= -1; i--) {
                    if (s.folderOrder.indexOf(f.id) < 0) break;
                    if (i == -1) {
                        at = 0;
                        break;
                    }
                    int place = -1;
                    for (int j = 0; j < res.filters.size(); j++) {
                        final TLRPC.DialogFilter have = res.filters.get(j);
                        if ((have instanceof TLRPC.TL_dialogFilterDefault ? 0 : have.id) == s.folderOrder.get(i)) place = j;
                    }
                    if (place >= 0) {
                        at = place + 1;
                        break;
                    }
                }
                res.filters.add(at, f);
            }
            for (TLRPC.DialogFilter f : res.filters) {
                final Integer color = s.folderColors.get(f.id);
                if (color == null || f instanceof TLRPC.TL_dialogFilterDefault) continue;
                if (color < 0) {
                    f.flags &= ~134217728;
                } else {
                    f.flags |= 134217728;
                    f.color = color;
                }
            }
        }
    }

    // ---- The own name: colour and emoji

    /** Puts this phone's own colours and status on the account's user. */
    public static void decorate(int account, TLRPC.User user) {
        if (user == null || user.min || !AyraConfig.localPremium.get() || user.premium) return;
        final State s = state(account);
        if (user.id != s.self || s.self == 0) return;
        synchronized (s) {
            if (s.color != null) {
                user.color = s.color;
                user.flags2 |= 256;
            }
            if (s.profileColor != null) {
                user.profile_color = s.profileColor;
                user.flags2 |= 512;
            }
            if (s.status != null) {
                user.emoji_status = s.status;
                user.flags |= 1 << 30;
            }
        }
    }

    private static boolean saveColor(int account, TL_account.updateColor req) {
        if (req.color != null && !(req.color instanceof TLRPC.TL_peerColor)) return false;
        final State s = state(account);
        final TLRPC.TL_peerColor color = new TLRPC.TL_peerColor();
        if (req.color != null) {
            color.flags = req.color.flags;
            color.color = req.color.color;
            color.background_emoji_id = req.color.background_emoji_id;
        }
        synchronized (s) {
            if (req.for_profile) s.profileColor = color;
            else s.color = color;
            prefs().edit().putString(s.self + (req.for_profile ? "_profileColor" : "_color"), pack(color)).apply();
        }
        showSelf(account);
        return true;
    }

    private static boolean saveStatus(int account, TLRPC.EmojiStatus status) {
        final State s = state(account);
        final boolean own = status instanceof TLRPC.TL_emojiStatus;
        synchronized (s) {
            s.status = own ? status : null;
            prefs().edit().putString(s.self + "_status", own ? pack(status) : null).apply();
        }
        if (own) showSelf(account);
        return own;
    }

    private static void showSelf(int account) {
        AndroidUtilities.runOnUIThread(() -> {
            final TLRPC.User me = UserConfig.getInstance(account).getCurrentUser();
            decorate(account, me);
            UserConfig.getInstance(account).saveConfig(true);
            NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_EMOJI_STATUS | MessagesController.UPDATE_MASK_NAME);
        });
    }

    // ---- Pinned chats

    public static boolean pinned(int account, long dialogId) {
        return AyraConfig.localPremium.get() && on(account) && state(account).pins.contains(dialogId);
    }

    /** Whether this pin is kept on the phone: one that is there already, or a new one past the server's limit. */
    public static boolean pinsHere(int account, long dialogId, boolean pin) {
        if (!on(account)) return false;
        if (!pin) return pinned(account, dialogId);
        if (DialogObject.isEncryptedDialog(dialogId)) return false;
        final MessagesController c = MessagesController.getInstance(account);
        final TLRPC.Dialog dialog = c.dialogs_dict.get(dialogId);
        final int folder = dialog == null ? 0 : dialog.folder_id;
        int count = 0;
        for (TLRPC.Dialog d : c.getDialogs(folder)) {
            if (d.pinned && !(d instanceof TLRPC.TL_dialogFolder) && !DialogObject.isEncryptedDialog(d.id)) count++;
        }
        return count >= (folder != 0 ? c.maxFolderPinnedDialogsCountDefault : c.config.dialogFiltersPinnedLimitDefault.get());
    }

    public static void pin(int account, long dialogId, boolean pin) {
        final State s = state(account);
        s.pins.remove((Long) dialogId);
        if (pin) s.pins.add(0, dialogId);
        prefs().edit().putString(s.self + "_pins", TextUtils.join(",", s.pins)).apply();
        final MessagesController c = MessagesController.getInstance(account);
        c.sortDialogs(null);
        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.dialogsNeedReload);
    }

    /** Order between two chats that are not pinned on the server; 0 when the date decides. */
    public static int comparePins(int account, long id1, long id2) {
        if (!AyraConfig.localPremium.get() || !on(account)) return 0;
        final List<Long> pins = state(account).pins;
        if (pins.isEmpty()) return 0;
        final int a = pins.indexOf(id1), b = pins.indexOf(id2);
        if (a == b) return 0;
        return a < 0 ? 1 : b < 0 ? -1 : Integer.compare(a, b);
    }

    /** For the chat list's database order. */
    public static String pinsSql(int account) {
        if (!AyraConfig.localPremium.get() || !on(account)) return "";
        final List<Long> pins = state(account).pins;
        return pins.isEmpty() ? "" : "(d.did IN (" + TextUtils.join(",", pins) + ")) DESC, ";
    }

    // ---- Favourite and recent stickers

    public static int stickerLimit(int account, int type, int server) {
        return on(account) && keeps(type) ? Math.max(server, server + KEEP_STICKERS) : server;
    }

    private static boolean keeps(int type) {
        return type == MediaDataController.TYPE_FAVE || type == MediaDataController.TYPE_IMAGE || type == MediaDataController.TYPE_MASK;
    }

    /** Notes a sticker that was used, liked or taken away, together with the ones that are there now. */
    public static void keepSticker(int account, int type, TLRPC.Document document, boolean remove, List<TLRPC.Document> now) {
        if (!keeps(type) || document == null || !on(account)) return;
        final State s = state(account);
        synchronized (s) {
            ArrayList<TLRPC.Document> list = s.stickers.get(type);
            if (list == null) s.stickers.put(type, list = new ArrayList<>());
            for (TLRPC.Document d : now) if (!has(list, d.id)) list.add(d);
            for (Iterator<TLRPC.Document> it = list.iterator(); it.hasNext(); ) if (it.next().id == document.id) it.remove();
            if (!remove) list.add(0, document);
            while (list.size() > KEEP_STICKERS) list.remove(list.size() - 1);
            saveStickers(s, type);
        }
    }

    private static void addStickers(int account, int type, ArrayList<TLRPC.Document> to) {
        final State s = state(account);
        synchronized (s) {
            final ArrayList<TLRPC.Document> list = s.stickers.get(type);
            if (list == null) return;
            for (TLRPC.Document d : list) if (!has(to, d.id)) to.add(d);
        }
    }

    private static boolean has(List<TLRPC.Document> list, long id) {
        for (TLRPC.Document d : list) if (d.id == id) return true;
        return false;
    }

    /** Where a fresh link to a sticker's file comes from: the lists on the server may not have it, its set does. */
    public static Object stickerSource(int account, Object source, TLRPC.Document document) {
        if (!(source instanceof String) || document == null || !on(account)) return source;
        final TLRPC.InputStickerSet set = MessageObject.getInputStickerSet(document);
        return set == null || set instanceof TLRPC.TL_inputStickerSetEmpty ? source : set;
    }

    // ---- Keeping it

    private static boolean isSelf(int account, TLRPC.InputPeer peer) {
        return peer instanceof TLRPC.TL_inputPeerSelf || peer != null && peer.user_id != 0 && peer.user_id == UserConfig.getInstance(account).getClientUserId();
    }

    private static long dialogId(int account, TLRPC.InputPeer peer) {
        return isSelf(account, peer) ? UserConfig.getInstance(account).getClientUserId() : DialogObject.getPeerDialogId(peer);
    }

    private static SharedPreferences prefs() {
        SharedPreferences p = prefs;
        if (p == null) p = prefs = ApplicationLoader.applicationContext.getSharedPreferences("ayra_premium", Context.MODE_PRIVATE);
        return p;
    }

    private static String pack(TLObject o) {
        final SerializedData data = new SerializedData(o.getObjectSize());
        o.serializeToStream(data);
        final String s = Base64.encodeToString(data.toByteArray(), Base64.NO_WRAP);
        data.cleanup();
        return s;
    }

    private static SerializedData unpack(String s) {
        return new SerializedData(Base64.decode(s, Base64.NO_WRAP));
    }

    private static State state(int account) {
        final long self = UserConfig.getInstance(account).getClientUserId();
        final State have = states.get(self);
        if (have != null) return have;
        synchronized (states) {
            State s = states.get(self);
            if (s == null) states.put(self, s = load(self));
            return s;
        }
    }

    private static State load(long self) {
        final State s = new State(self);
        if (self == 0) return s;
        final SharedPreferences p = prefs();
        try {
            for (String id : p.getString(self + "_pins", "").split(",")) if (!id.isEmpty()) s.pins.add(Long.parseLong(id));
            final JSONObject tags = new JSONObject(p.getString(self + "_tags", "{}"));
            for (Iterator<String> it = tags.keys(); it.hasNext(); ) {
                final String id = it.next();
                final JSONArray a = tags.getJSONArray(id);
                final Tagged t = new Tagged();
                t.topic = a.getLong(0);
                for (int i = 1; i < a.length(); i++) t.tags.add(a.getString(i));
                s.tagged.put(Integer.parseInt(id), t);
            }
            final JSONObject names = new JSONObject(p.getString(self + "_tagNames", "{}"));
            for (Iterator<String> it = names.keys(); it.hasNext(); ) {
                final String key = it.next();
                s.tagNames.put(key, names.getString(key));
            }
            final JSONArray folders = new JSONArray(p.getString(self + "_folders", "[]"));
            for (int i = 0; i < folders.length(); i++) {
                final SerializedData data = unpack(folders.getString(i));
                final TLRPC.DialogFilter f = TLRPC.DialogFilter.TLdeserialize(data, data.readInt32(true), true);
                data.cleanup();
                s.folders.put(f.id, f);
            }
            final JSONObject colors = new JSONObject(p.getString(self + "_folderColors", "{}"));
            for (Iterator<String> it = colors.keys(); it.hasNext(); ) {
                final String id = it.next();
                s.folderColors.put(Integer.parseInt(id), colors.getInt(id));
            }
            for (String id : p.getString(self + "_folderOrder", "").split(",")) if (!id.isEmpty()) s.folderOrder.add(Integer.parseInt(id));
            for (int type : new int[]{MediaDataController.TYPE_IMAGE, MediaDataController.TYPE_MASK, MediaDataController.TYPE_FAVE}) {
                final String packed = p.getString(self + "_stickers" + type, null);
                if (packed == null) continue;
                final ArrayList<TLRPC.Document> list = new ArrayList<>();
                final JSONArray a = new JSONArray(packed);
                for (int i = 0; i < a.length(); i++) {
                    final SerializedData data = unpack(a.getString(i));
                    list.add(TLRPC.Document.TLdeserialize(data, data.readInt32(true), true));
                    data.cleanup();
                }
                s.stickers.put(type, list);
            }
            s.color = peerColor(p.getString(self + "_color", null));
            s.profileColor = peerColor(p.getString(self + "_profileColor", null));
            final String status = p.getString(self + "_status", null);
            if (status != null) {
                final SerializedData data = unpack(status);
                s.status = TLRPC.EmojiStatus.TLdeserialize(data, data.readInt32(true), true);
                data.cleanup();
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return s;
    }

    private static TLRPC.PeerColor peerColor(String packed) {
        if (packed == null) return null;
        final SerializedData data = unpack(packed);
        final TLRPC.PeerColor c = TLRPC.PeerColor.TLdeserialize(data, data.readInt32(true), true);
        data.cleanup();
        return c;
    }

    private static void saveTags(State s) {
        try {
            final JSONObject tags = new JSONObject();
            for (Map.Entry<Integer, Tagged> e : s.tagged.entrySet()) {
                if (e.getValue().tags.isEmpty()) continue;
                final JSONArray a = new JSONArray().put(e.getValue().topic);
                for (String key : e.getValue().tags) a.put(key);
                tags.put(String.valueOf(e.getKey()), a);
            }
            prefs().edit().putString(s.self + "_tags", tags.toString()).putString(s.self + "_tagNames", new JSONObject(s.tagNames).toString()).apply();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private static void saveFolders(State s) {
        try {
            final JSONArray folders = new JSONArray();
            for (TLRPC.DialogFilter f : s.folders.values()) folders.put(pack(f));
            final JSONObject colors = new JSONObject();
            for (Map.Entry<Integer, Integer> e : s.folderColors.entrySet()) colors.put(String.valueOf(e.getKey()), (int) e.getValue());
            prefs().edit().putString(s.self + "_folders", folders.toString()).putString(s.self + "_folderColors", colors.toString())
                .putString(s.self + "_folderOrder", TextUtils.join(",", s.folderOrder)).apply();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private static void saveStickers(State s, int type) {
        final ArrayList<TLRPC.Document> list = s.stickers.get(type);
        final JSONArray a = new JSONArray();
        if (list != null) for (TLRPC.Document d : list) a.put(pack(d));
        prefs().edit().putString(s.self + "_stickers" + type, list == null ? null : a.toString()).apply();
    }

    private static final String[] KEYS = {"_pins", "_tags", "_tagNames", "_folders", "_folderColors", "_folderOrder", "_folderTags", "_color", "_profileColor", "_status", "_stickers0", "_stickers1", "_stickers2"};

    static void loggedOut(long userId) {
        states.remove(userId);
        final SharedPreferences.Editor e = prefs().edit();
        for (String key : KEYS) e.remove(userId + key);
        e.apply();
    }

    static JSONObject toJson(int account) throws Exception {
        final long self = UserConfig.getInstance(account).getClientUserId();
        final JSONObject o = new JSONObject().put("user", self);
        final Map<String, ?> all = prefs().getAll();
        for (String key : KEYS) if (all.get(self + key) != null && !key.startsWith("_stickers")) o.put(key, all.get(self + key));
        return o;
    }

    /** Only for the account that it came from: the numbers of messages mean nothing elsewhere. */
    static void fromJson(int account, JSONObject o) {
        final long self = UserConfig.getInstance(account).getClientUserId();
        if (o.optLong("user") != self) return;
        final SharedPreferences.Editor e = prefs().edit();
        for (String key : KEYS) {
            final Object v = o.opt(key);
            if (v instanceof Boolean) e.putBoolean(self + key, (Boolean) v);
            else if (v instanceof String) e.putString(self + key, (String) v);
        }
        e.apply();
        states.remove(self);
    }
}
