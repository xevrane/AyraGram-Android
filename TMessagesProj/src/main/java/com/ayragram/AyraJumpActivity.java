package com.ayragram;

import android.content.Context;
import android.view.View;
import android.widget.EditText;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;

/** One box that finds chats, settings and actions. */
public final class AyraJumpActivity extends UniversalFragment {

    private static final class Action {
        final int icon;
        final String name, words;
        final Runnable run;

        Action(int icon, String name, String words, Runnable run) {
            this.icon = icon;
            this.name = name;
            this.words = words;
            this.run = run;
        }
    }

    private final ArrayList<Action> actions = new ArrayList<>();
    private String query = "";

    @Override
    protected CharSequence getTitle() {
        return "Quick jump";
    }

    @Override
    public View createView(Context context) {
        fillActions();
        final View view = super.createView(context);
        final ActionBarMenuItem search = actionBar.createMenu().addItem(0, R.drawable.outline_header_search).setIsSearchField(true).setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
            @Override
            public void onSearchCollapse() {
                AndroidUtilities.runOnUIThread(AyraJumpActivity.this::finishFragment);
            }

            @Override
            public void onTextChanged(EditText editText) {
                query = editText.getText().toString().trim().toLowerCase(Locale.getDefault());
                listView.adapter.update(false);
                listView.layoutManager.scrollToPositionWithOffset(0, 0);
            }
        });
        search.setSearchFieldHint("Chats, settings and actions");
        AndroidUtilities.runOnUIThread(() -> {
            if (!isFinishing()) search.openSearch(true);
        }, 120);
        return view;
    }

    private void go(int icon, String name, String words, org.telegram.messenger.Utilities.Callback0Return<BaseFragment> screen) {
        actions.add(new Action(icon, name, words, () -> presentFragment(screen.run(), true)));
    }

    private void fillActions() {
        actions.clear();
        final int account = currentAccount;
        actions.add(new Action(R.drawable.msg_theme, Theme.isCurrentThemeDark() ? "Switch to light mode" : "Switch to dark mode", "night day theme", () -> {
            AyraSettingsActivity.toggleDark();
            finishFragment();
        }));
        final boolean full = AyraGhost.mask(account) == AyraGhost.FULL;
        actions.add(new Action(R.drawable.ayra_ghost, full ? "Turn ghost mode off" : "Full ghost mode", "hide online read typing", () -> {
            AyraGhost.setMode(account, full ? 0 : AyraGhost.FULL);
            finishFragment();
        }));
        go(R.drawable.msg_markunread, "Waiting for you", "answer reply people", () -> new AyraListActivity(AyraListActivity.WAITING));
        go(R.drawable.msg_calendar2, "Snoozed chats", "later", () -> new AyraListActivity(AyraListActivity.SNOOZED));
        go(R.drawable.msg_groups, "New group", "create make chat", () -> new org.telegram.ui.GroupCreateActivity(new android.os.Bundle()));
        go(R.drawable.msg_contacts, "Contacts", "people", () -> new org.telegram.ui.ContactsActivity(null));
        go(R.drawable.msg_customize, "AyraGram Preferences", "settings features", () -> new AyraSettingsActivity(AyraSettingsActivity.MAIN));
        go(R.drawable.ayra_ghost, "Ghost mode settings", "timer online", () -> new AyraSettingsActivity(AyraSettingsActivity.GHOST));
        go(R.drawable.msg_block, "Message filters", "hide words shadow ban", () -> new AyraSettingsActivity(AyraSettingsActivity.FILTERS));
        go(R.drawable.msg_settings_old, "Settings", "options", () -> new org.telegram.ui.SettingsActivity());
        go(R.drawable.msg_theme, "Chat settings", "theme wallpaper text size icon", () -> new org.telegram.ui.ThemeActivity(org.telegram.ui.ThemeActivity.THEME_TYPE_BASIC));
        go(R.drawable.msg_permissions, "Privacy and security", "passcode blocked last seen", () -> new org.telegram.ui.PrivacySettingsActivity());
        go(R.drawable.msg_notifications, "Notifications", "sound vibrate", () -> new org.telegram.ui.NotificationsSettingsActivity());
        go(R.drawable.msg_download, "Data and storage", "network cache download proxy", () -> new org.telegram.ui.DataSettingsActivity());
        go(R.drawable.msg_folders, "Chat folders", "tabs", () -> new org.telegram.ui.FiltersSetupActivity());
        go(R.drawable.msg_online, "Devices", "sessions computer log out", () -> new org.telegram.ui.SessionsActivity(0));
        go(R.drawable.msg_translate, "Language", "translate", () -> new org.telegram.ui.LanguageSelectActivity());
    }

    private static boolean fits(String text, String q) {
        if (text == null) return false;
        final String t = text.toLowerCase(Locale.getDefault());
        return t.startsWith(q) || t.contains(" " + q) || q.length() > 2 && t.contains(q);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        final ArrayList<TLRPC.Dialog> dialogs = new ArrayList<>(getMessagesController().getAllDialogs());
        final HashSet<Long> added = new HashSet<>();
        final ArrayList<UItem> chats = new ArrayList<>();
        for (TLRPC.Dialog d : dialogs) {
            if (chats.size() >= (query.isEmpty() ? 6 : 20)) break;
            if (!(d instanceof TLRPC.TL_dialog)) continue;
            final boolean hidden = AyraLock.hidden(currentAccount, d.id);
            if (query.isEmpty() ? hidden || AyraSnooze.snoozed(currentAccount, d.id) : hidden || !matches(d.id)) continue;
            added.add(d.id);
            chats.add(AyraCell.chat(currentAccount, d.id, about(d.id), null));
        }
        if (!query.isEmpty()) {
            for (TLRPC.TL_contact c : new ArrayList<>(getContactsController().contacts)) {
                if (chats.size() >= 30) break;
                if (added.contains(c.user_id) || AyraLock.hidden(currentAccount, c.user_id) || !matches(c.user_id)) continue;
                chats.add(AyraCell.chat(currentAccount, c.user_id, about(c.user_id), null));
            }
        }
        if (!chats.isEmpty()) {
            items.add(UItem.asHeader(query.isEmpty() ? "Recent chats" : "Chats"));
            items.addAll(chats);
            items.add(UItem.asShadow(null));
        }
        final ArrayList<UItem> found = new ArrayList<>();
        for (int i = 0; i < actions.size(); i++) {
            final Action a = actions.get(i);
            if (query.isEmpty() ? i < 6 : fits(a.name, query) || fits(a.words, query)) found.add(AyraCell.action(i + 1, a.icon, a.name, null));
        }
        if (!found.isEmpty()) {
            items.add(UItem.asHeader("Actions and settings"));
            items.addAll(found);
            items.add(UItem.asShadow(null));
        }
        if (items.isEmpty()) items.add(UItem.asCenterShadow("\n\nNothing found."));
    }

    private boolean matches(long dialogId) {
        if (fits(AyraCell.name(currentAccount, dialogId), query)) return true;
        final String username = org.telegram.messenger.DialogObject.getPublicUsername(getMessagesController().getUserOrChat(dialogId));
        return fits(username, query.startsWith("@") ? query.substring(1) : query);
    }

    private String about(long dialogId) {
        if (dialogId < 0) {
            final TLRPC.Chat chat = getMessagesController().getChat(-dialogId);
            return org.telegram.messenger.ChatObject.isChannelAndNotMegaGroup(chat) ? "Channel" : "Group";
        }
        final TLRPC.User user = getMessagesController().getUser(dialogId);
        final String username = UserObject.getPublicUsername(user);
        return username != null ? "@" + username : UserObject.isBot(user) ? "Bot" : "Person";
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.dialogId != 0) {
            AndroidUtilities.hideKeyboard(fragmentView);
            final android.os.Bundle args = AyraMenu.args(currentAccount, item.dialogId, 0);
            if (getMessagesController().checkCanOpenChat(args, this)) presentFragment(new org.telegram.ui.ChatActivity(args), true);
        } else if (item.id > 0 && item.id <= actions.size()) {
            AndroidUtilities.hideKeyboard(fragmentView);
            actions.get(item.id - 1).run.run();
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
