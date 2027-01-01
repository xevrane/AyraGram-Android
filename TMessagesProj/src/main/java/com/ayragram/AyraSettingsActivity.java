package com.ayragram;

import android.app.Activity;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;

import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BetaUpdate;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.browser.Browser;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.NotificationsCheckCell;
import org.telegram.ui.Components.IconBackgroundColors;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.SettingsActivity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** AyraGram Preferences and the pages inside it. */
public final class AyraSettingsActivity extends UniversalFragment {

    public static final int MAIN = 0, GHOST = 1, FEATURES = 2, FILTERS = 3, CHATS = 4, LOOK = 5, PREMIUM = 6, MENU = 7;

    private final int page;
    private final HashMap<Integer, Runnable> taps = new HashMap<>();
    private final HashMap<Integer, Runnable> holds = new HashMap<>();
    private ArrayList<UItem> items;
    private int nextId;
    private AyraCat cat;

    public AyraSettingsActivity(int page) {
        this.page = page;
    }

    @Override
    protected CharSequence getTitle() {
        switch (page) {
            case GHOST: return "Ghost mode";
            case FEATURES: return "Features";
            case FILTERS: return "Message filters";
            case CHATS: return "Chats";
            case LOOK: return "Look and motion";
            case PREMIUM: return "Local Premium";
            case MENU: return "Message menu";
            default: return "AyraGram Preferences";
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        update();
    }

    @Override
    public View createView(Context context) {
        final View view = super.createView(context);
        if (page == MAIN) {
            NotificationCenter.getGlobalInstance().listen(view, NotificationCenter.appUpdateLoading, args -> update());
            NotificationCenter.getGlobalInstance().listen(view, NotificationCenter.appUpdateAvailable, args -> update());
        }
        return view;
    }

    void update() {
        if (listView != null) listView.adapter.update(true);
    }

    // ---- Rows

    private UItem tap(UItem item, Runnable run) {
        item.id = ++nextId;
        taps.put(item.id, run);
        items.add(item);
        return item;
    }

    private void header(String text) {
        items.add(UItem.asHeader(text));
    }

    private void note(String text) {
        items.add(UItem.asShadow(text));
    }

    private void button(int icon, String text, CharSequence value, Runnable run) {
        tap(value == null ? UItem.asButton(0, icon, text) : UItem.asButton(0, icon, text, value), run);
    }

    private void check(String title, String text, AyraConfig.Flag flag) {
        check(title, text, flag, null);
    }

    private void check(String title, String text, AyraConfig.Flag flag, Runnable after) {
        tap((text == null ? UItem.asCheck(0, title) : UItem.asButtonCheck(0, title, text)).setChecked(flag.get()), () -> {
            flag.toggle();
            if (after != null) after.run();
        });
    }

    private void link(IconBackgroundColors color, int icon, String title, String text, int page) {
        tap(SettingsActivity.SettingCell.Factory.of(0, color.top, color.bottom, icon, title, text), () -> presentFragment(new AyraSettingsActivity(page)));
    }

    private void minutes(String title, AyraConfig.Num value) {
        tap(UItem.asButton(0, title, AyraConfig.minutes(value.get())), () -> {
            if (getParentActivity() == null) return;
            new TimePickerDialog(getParentActivity(), (v, h, m) -> {
                value.set(h * 60 + m);
                update();
            }, value.get() / 60, value.get() % 60, LocaleController.is24HourFormat).show();
        });
    }

    @Override
    protected void fillItems(ArrayList<UItem> list, UniversalAdapter adapter) {
        items = list;
        nextId = 0;
        taps.clear();
        holds.clear();
        switch (page) {
            case GHOST: ghost(); break;
            case FEATURES: features(); break;
            case FILTERS: filters(); break;
            case CHATS: chats(); break;
            case LOOK: look(); break;
            case PREMIUM: premium(); break;
            case MENU: menu(); break;
            default: main();
        }
        button(R.drawable.msg_copy, "Copy link to this page", null, () -> {
            AndroidUtilities.addToClipboard("tg://settings/ayragram/" + page);
            AyraMenu.toast(this, "Settings link copied");
        });
    }

    // ---- Pages

    private void main() {
        if (cat == null) cat = new AyraCat(getContext());
        items.add(UItem.asCustom(9003, cat, 140));
        link(IconBackgroundColors.PURPLE, R.drawable.ghost, "Ghost mode", "Now: " + AyraGhost.modeName(currentAccount), GHOST);
        link(IconBackgroundColors.BLUE_DEEP, R.drawable.settings_premium, "Local Premium", AyraConfig.localPremium.get() ? "On" : "Off", PREMIUM);
        link(IconBackgroundColors.BLUE, R.drawable.settings_features, "Features", "Quick jump, Catch me up, Snooze, history", FEATURES);
        link(IconBackgroundColors.RED, R.drawable.msg_block, "Message filters", "Hide words, shadow ban", FILTERS);
        link(IconBackgroundColors.ORANGE, R.drawable.settings_chat, "Chats", "Ads, stories, reactions, confirmations", CHATS);
        link(IconBackgroundColors.CYAN, R.drawable.settings_power, "Look and motion", "Photo corners, folders, bubbles, motion", LOOK);
        note(null);
        header("Private");
        button(R.drawable.msg_permissions, "Locked chats", String.valueOf(AyraLock.count(currentAccount)), () -> presentFragment(new AyraListActivity(AyraListActivity.LOCKED)));
        if (AyraLock.hasPin()) {
            button(R.drawable.msg_edit, "Change PIN", null, () -> AyraPin.ask(getParentActivity(), "Change PIN", "Enter your PIN now", () ->
                AndroidUtilities.runOnUIThread(() -> AyraPin.create(getParentActivity(), () -> AyraMenu.toast(this, "Your PIN is changed")), 350)));
        }
        check("Hide the app from recordings", "Also blocks screenshots", AyraConfig.streamer, () -> applyStreamer(getParentActivity()));
        note("Chat Lock hides chats in the app. It is not encryption. If you forget the PIN, log out of this account and log in again: that removes its locks.");
        header("Quiet hours");
        check("Quiet hours", "No sounds and pop-ups. Calls still ring", AyraConfig.quietHours);
        if (AyraConfig.quietHours.get()) {
            minutes("From", AyraConfig.quietFrom);
            minutes("Until", AyraConfig.quietTill);
        }
        note(null);
        header("Backup");
        button(R.drawable.msg_copy, "Copy my settings", null, this::copyBackup);
        button(R.drawable.msg_download, "Load settings", null, () -> AyraMenu.input(this, "Load settings", "Paste the text you copied before:", "", this::loadBackup));
        note("The text has your AyraGram settings and filters, your Local Premium folders, pins and tags, and the IDs of chats with their own ghost rule. It has no messages, logins or PIN.");
        header("Updates");
        final BetaUpdate update = AyraUpdater.get();
        button(R.drawable.msg_retry, AyraUpdater.isDownloading() ? "Stop the download" : "Check for updates", update == null ? null : AyraUpdater.isDownloading() ? (int) (AyraUpdater.progress() * 100) + "%" : AyraUpdater.file() != null ? "Ready to install" : "Version " + update.version + " (" + update.versionCode + ")", () -> {
            if (AyraUpdater.isDownloading()) AyraUpdater.cancel();
            else AyraUpdater.check(getParentActivity(), true, null);
        });
        check("Check for updates automatically", "About every hour while the app is closed", AyraConfig.autoUpdate, () -> AyraUpdateJob.schedule(getContext()));
        note("Updates come from the AyraGram page on GitHub. GitHub sees your IP address, but not your Telegram account. Nothing is installed without your OK.");
        header("About");
        button(R.drawable.msg_link2, "Source code", null, () -> Browser.openUrl(getParentActivity(), "https://github.com/xevrane/AyraGram-Android"));
        note("AyraGram for Android, based on Telegram " + BuildVars.BUILD_VERSION_STRING + ".\nAn independent app that is not made or supported by Telegram.");
    }

    private void ghost() {
        final int a = currentAccount, base = AyraGhost.baseMask(a), mix = AyraGhost.mix(a);
        header("Mode");
        mode("Off", "Nothing is hidden", base == 0, 0);
        mode("Quiet", "Hides that you read and type", base == AyraGhost.QUIET, AyraGhost.QUIET);
        mode("Full ghost", "Hides reading, typing, stories and online", base == AyraGhost.FULL, AyraGhost.FULL);
        if (mix != 0 && mix != AyraGhost.QUIET && mix != AyraGhost.FULL) mode("My own mix", "The switches as you set them", base == mix, mix);
        final long timer = AyraGhost.timer(a);
        note(timer != 0 ? "Full ghost is on until " + AyraMenu.when(timer / 1000) + ". Then your choice comes back." : null);
        header("What to hide");
        hide("That I read messages", AyraGhost.READ);
        hide("That I am typing", AyraGhost.TYPING);
        hide("That I watched stories", AyraGhost.STORIES);
        hide("That I am online", AyraGhost.ONLINE);
        note("Hold a switch to lock it, so that modes and timers leave it alone.");
        header("Timer");
        if (timer != 0) {
            button(R.drawable.msg_delete, "Stop the timer", null, () -> {
                AyraGhost.setTimer(a, 0);
                update();
            });
        } else {
            button(R.drawable.msg_calendar2, "Full ghost for a while", null, () -> {
                final long now = System.currentTimeMillis();
                new AyraMenu.Choice()
                    .add(R.drawable.msg_calendar2, "For 1 hour", () -> timer(now + 3600_000L))
                    .add(R.drawable.msg_calendar2, "For 4 hours", () -> timer(now + 4 * 3600_000L))
                    .add(R.drawable.msg_calendar2, "Until tomorrow, " + AyraMenu.time(AyraSnooze.tomorrow()), () -> timer(AyraSnooze.tomorrow() * 1000))
                    .add(R.drawable.msg_calendar, "Pick a time", () -> AyraMenu.pickTime(this, "Full ghost until", till -> timer(till * 1000)))
                    .show(this, "Full ghost");
            });
        }
        check("Every day at set hours", "Full ghost by itself, for example at work", AyraConfig.ghostDaily);
        if (AyraConfig.ghostDaily.get()) {
            minutes("From", AyraConfig.ghostFrom);
            minutes("Until", AyraConfig.ghostTill);
        }
        note(null);
        header("Chats");
        final int untold = AyraGhost.untold(a).size();
        button(R.drawable.msg_seen, "Read but not told", String.valueOf(untold), () -> presentFragment(new AyraListActivity(AyraListActivity.UNTOLD)));
        button(R.drawable.msg_customize, "Chats with their own rule", String.valueOf(AyraGhost.rules(a).size()), () -> presentFragment(new AyraListActivity(AyraListActivity.RULES)));
        note(null);
        header("When you send");
        check("Send the read tick when I reply", "Only for the chat you answer", AyraConfig.ghostReadOnReply);
        check("Warn me first", "Before a reply shows that you read or are online", AyraConfig.ghostWarning);
        check("Send about 12 seconds later", "While your online status is hidden, so that sending doesn't show it", AyraConfig.ghostDelay);
        check("Send without sound", "While ghost mode is on", AyraConfig.ghostSilent);
        check("Remind me before a story", "When others can see that you watched it", AyraConfig.ghostStoryAsk);
        note(null);
        check("Same settings for all accounts", "Turn off to choose for each account", AyraConfig.ghostShared);
        note("Reading a chat on another device still sends the read tick. Being online can't be hidden from only one person.");
    }

    private void timer(long till) {
        AyraGhost.setTimer(currentAccount, till);
        update();
    }

    private void mode(String title, String text, boolean on, int mask) {
        tap(UItem.asRadio2(0, title, text).setChecked(on), () -> {
            AyraGhost.setMode(currentAccount, mask);
            update();
        });
    }

    private void hide(String title, int what) {
        final boolean locked = (AyraGhost.locked(currentAccount) & what) != 0;
        final UItem item = tap((locked ? UItem.asButtonCheck(0, title, "Locked") : UItem.asCheck(0, title)).setChecked((AyraGhost.baseMask(currentAccount) & what) != 0),
            () -> AyraGhost.toggleSwitch(currentAccount, what));
        holds.put(item.id, () -> AyraGhost.toggleLock(currentAccount, what));
    }

    private void premium() {
        check("Local Premium", "Premium features that your phone can do by itself", AyraConfig.localPremium, () -> {
            AyraPremium.switched();
            update();
        });
        note(getUserConfig().isPremium() ? "This account already has Telegram Premium, so nothing changes for it." : "This is not Telegram Premium. Telegram still sees a normal account, and other people don't see a star.");
        header("Others see it too");
        about("Premium emoji", "People with AyraGram see the emoji. Others see a normal emoji with a link");
        about("Text formatting", "Headings, lists and tables arrive as neat normal text");
        note(null);
        header("Only on this phone");
        about("More pinned chats", "Past Telegram's limit, as many as you like");
        about("More folders", "Up to 20, with up to 200 chats in each new one");
        about("Folder tags", "Coloured labels in the chat list");
        about("Tags in Saved Messages", "Tag messages and find them again");
        about("Stickers", "Up to 200 more favourite and recent ones");
        about("Your name and profile", "Colours, a star or an emoji next to your name. Only you see them");
        about("App icons and 5 accounts", null);
        note("Log out or delete the app and these are gone. \"Copy my settings\" keeps all but the stickers.");
        header("With a service");
        about("Translate whole chats", "The text is sent to Google");
        note("Not possible without real Premium, because Telegram's servers decide: bigger files, faster downloads, longer messages, more reactions, Premium stickers and turning voice into text on the server.");
    }

    private void about(String title, String text) {
        items.add(text == null ? UItem.asButton(0, title) : SettingsActivity.SettingCell.Factory.of(0, 0, 0, 0, title, text));
    }

    private void features() {
        header("Keep up");
        check("Quick jump", "Find chats, settings and actions in one box", AyraConfig.quickJump);
        check("Catch me up", "The important parts of a busy chat", AyraConfig.catchUp);
        check("Waiting for you", "People who wrote last and got no answer", AyraConfig.waiting);
        check("Snooze", "Chats leave the list and come back by themselves", AyraConfig.snooze, () -> NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.dialogsNeedReload));
        note("Quick jump and Waiting for you are in the menu at the top of the chat list. Snooze is there when you hold the photo of a chat.");
        header("Message history");
        check("Keep deleted messages", "When someone else deletes them", AyraConfig.saveDeleted);
        check("Keep earlier versions", "Hold an edited message and choose Edit history", AyraConfig.saveEdits);
        button(R.drawable.msg_delete, "Clear saved history", null, () -> AyraMenu.confirm(this, "Clear saved history", "This deletes the kept messages and earlier versions from this phone. It can't be undone.", "Clear", () -> {
            AyraHistory.clear();
            AyraMenu.toast(this, "Saved history is cleared");
        }));
        note("Kept on this phone and not encrypted. Works for messages that arrive after you turn it on. Disappearing messages are never kept.");
    }

    private void filters() {
        check("Use my rules", "Hide messages that match a rule below", AyraConfig.filters);
        check("Hide people I blocked", "Their messages in groups", AyraConfig.hideBlocked);
        button(R.drawable.msg_spoiler, "Shadow banned", String.valueOf(AyraFilters.shadowBans().size()), () -> presentFragment(new AyraListActivity(AyraListActivity.BANNED)));
        note("Shadow ban hides a person's messages without blocking them. Changes show the next time a chat opens.");
        header("Rules");
        final List<AyraFilters.Rule> rules = AyraFilters.rules();
        for (AyraFilters.Rule r : rules) {
            final String where = r.dialogId == 0 ? "Every chat" : "Only in " + (AyraLock.hidden(currentAccount, r.dialogId) ? AyraLock.NAME : AyraCell.name(currentAccount, r.dialogId));
            final UItem item = tap(UItem.asButtonCheck(0, r.text, where).setChecked(r.on), () -> {
                r.on = !r.on;
                AyraFilters.save();
            });
            holds.put(item.id, () -> AyraMenu.confirm(this, "Delete this rule?", r.text, "Delete", () -> {
                rules.remove(r);
                AyraFilters.save();
                update();
            }));
        }
        button(R.drawable.msg_add, "Add a rule", null, () -> AyraMenu.addRule(this, 0, ""));
        note(rules.isEmpty() ? "A rule is a word or a regular expression." : "Hold a rule to delete it.");
        button(R.drawable.msg_copy, "Copy my rules", null, () -> {
            AndroidUtilities.addToClipboard(AyraFilters.export());
            AyraMenu.toast(this, "Rules copied");
        });
        button(R.drawable.msg_download, "Add rules from text", null, () -> AyraMenu.input(this, "Add rules", "Paste the rules you copied:", "", text -> {
            final int added = AyraFilters.importFrom(text);
            AyraMenu.toast(this, added == 0 ? "No new rules in this text" : added + " added");
            update();
        }));
        note(null);
    }

    private void menu() {
        header("Show when you hold a message");
        for (Object[] item : AyraMenu.MESSAGE_ITEMS) {
            final int option = (Integer) item[0];
            tap(UItem.asCheck(0, (String) item[1]).setChecked(AyraMenu.shows(option)), () -> AyraMenu.setShown(option, !AyraMenu.shows(option)));
        }
        note("Some items only appear where they make sense. Edit, Select and Delete always stay.");
    }

    private void cycle(String title, AyraConfig.Num setting, String... labels) {
        int index = Math.max(0, Math.min(labels.length - 1, setting.get()));
        button(R.drawable.msg_customize, title, labels[index], () -> {
            setting.set((index + 1) % labels.length);
            update();
        });
    }

    private void chats() {
        header("Chat and messaging");
        check("Quick media", "Hold the paperclip or the emoji button", AyraConfig.quickMedia);
        check("Drag to select", "Hold a chat or topic, then drag over more rows", AyraConfig.dragSelection);
        check("Hide greeting stickers", null, AyraConfig.hideGreeting);
        check("Wider channel posts", "Give channel text more room", AyraConfig.widePosts);
        cycle("Video message preview", AyraConfig.roundShape, "Circle", "Heart", "Hexagon", "Squircle");
        cycle("Sticker time", AyraConfig.stickerTime, "Normal", "Beside sticker", "Hidden");
        note("Video shapes change previews on this device. Reopen chats to refresh their layout.");
        check("Fast transfers", "For large files on Wi-Fi", AyraConfig.fastTransfers);
        check("Also on mobile data", "Uses more battery and data", AyraConfig.fastMobile);
        header("Less noise");
        check("Hide ads", "Sponsored messages in channels", AyraConfig.hideAds);
        check("Hide stories", "The row above the chat list", AyraConfig.hideStories, () -> NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.storiesUpdated));
        note(null);
        header("Hide reactions");
        check("In channels", null, AyraConfig.hideChannelReactions);
        check("In groups", null, AyraConfig.hideGroupReactions);
        check("In private chats", null, AyraConfig.hidePrivateReactions);
        note(null);
        header("Ask before sending");
        check("Stickers", null, AyraConfig.askSticker);
        check("GIFs", null, AyraConfig.askGif);
        check("Voice messages", null, AyraConfig.askVoice);
        check("Round videos", null, AyraConfig.askRound);
        note(null);
        header("Links and translation");
        check("Translate with Google", "Instead of Telegram. The text is sent to Google", AyraConfig.googleTranslate, () -> {
            if (AyraConfig.googleTranslate.get()) AyraConfig.yandexTranslate.set(false);
        });
        check("Translate with Yandex", "Instead of Telegram. The text is sent to Yandex", AyraConfig.yandexTranslate, () -> {
            if (AyraConfig.yandexTranslate.get()) AyraConfig.googleTranslate.set(false);
        });
        check("Better link previews", "For X, TikTok, Reddit and Instagram", AyraConfig.betterLinks);
        note(null);
        header("Stickers and music");
        check("Only what I added", "No suggestions of new sticker and emoji packs", AyraConfig.onlyAdded);
        check("Don't look up music covers", "The app asks Apple for covers that are missing", AyraConfig.noCovers);
        note(null);
        header("Details");
        button(R.drawable.msg_customize, "Message menu", null, () -> presentFragment(new AyraSettingsActivity(MENU)));
        check("Show IDs", "In the chat menu and in message details", AyraConfig.showIds);
        check("Seconds in message times", null, AyraConfig.seconds);
        check("Icons for edited and deleted", "Instead of the words, beside the time", AyraConfig.iconMarks);
        note(null);
    }

    private void look() {
        header("Photo corners");
        final UItem corners = UItem.asIntSlideView(0, 0, AyraConfig.avatarCorners.get(), 100, v -> v >= 100 ? "Circle" : v <= 0 ? "Square" : "Round " + v + "%", AyraConfig.avatarCorners::set);
        corners.id = 9001;
        items.add(corners);
        note("Changes the chat list and messages. Reopen a chat to see it there.");
        header("Folders");
        final Runnable tabs = () -> NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.dialogFiltersUpdated);
        check("Hide All Chats", "Search finds chats without a folder", AyraConfig.hideAllChats, tabs);
        check("Hide counters on folders", null, AyraConfig.hideTabCounters, tabs);
        note(null);
        header("Messages");
        check("No bubble tails", null, AyraConfig.noTail);
        note(null);
        header("Font of code");
        final UItem code = UItem.asSlideView(AyraLook.CODE_FONTS, AyraConfig.codeFont.get(), i -> {
            AyraConfig.codeFont.set(i);
            AyraLook.useCodeFont();
        });
        code.id = 9004;
        items.add(code);
        note("Reopen a chat to see it there.");
        header("Animation speed");
        final UItem motion = UItem.asSlideView(new String[]{"Slowest", "Slow", "Normal", "Fast", "Fastest"}, AyraConfig.motion.get(), AyraConfig.motion::set);
        motion.id = 9002;
        items.add(motion);
        note("For opening and closing pages.");
        check("Soft buttons", "They give in when you press them", AyraConfig.softPress);
        button(R.drawable.msg_customize, "App icon and themes", null, () -> presentFragment(new org.telegram.ui.ThemeActivity(org.telegram.ui.ThemeActivity.THEME_TYPE_BASIC)));
        button(R.drawable.msg2_battery, "Battery and effects", null, () -> presentFragment(new org.telegram.ui.LiteModeSettingsActivity()));
        note("Turn off heavy effects there if your phone is older.");
    }

    // ---- Actions

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        final Runnable run = taps.get(item.id);
        if (run == null) return;
        run.run();
        if (view instanceof NotificationsCheckCell) {
            ((NotificationsCheckCell) view).setChecked(!((NotificationsCheckCell) view).isChecked());
            AndroidUtilities.runOnUIThread(this::update, 180);
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        final Runnable run = holds.get(item.id);
        if (run == null) return false;
        run.run();
        update();
        return true;
    }

    private void copyBackup() {
        try {
            AndroidUtilities.addToClipboard(new JSONObject().put("app", "AyraGram").put("settings", AyraConfig.toJson())
                .put("ghost", AyraGhost.toJson(currentAccount)).put("filters", AyraFilters.export()).put("premium", AyraPremium.toJson(currentAccount)).put("menuHidden", AyraMenu.hiddenToJson()).toString());
            AyraMenu.toast(this, "Copied. Keep the text in a safe place");
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private void loadBackup(String text) {
        try {
            final JSONObject o = new JSONObject(text);
            if (!"AyraGram".equals(o.optString("app"))) throw new IllegalArgumentException("not a backup");
            AyraConfig.fromJson(o.getJSONObject("settings"));
            if (o.has("menuHidden")) AyraMenu.hiddenFromJson(o.getJSONArray("menuHidden"));
            if (o.has("premium")) AyraPremium.fromJson(currentAccount, o.getJSONObject("premium"));
            AyraPremium.switched();
            if (o.has("ghost")) AyraGhost.fromJson(currentAccount, o.getJSONObject("ghost"));
            AyraFilters.importFrom(o.optString("filters", "[]"));
            applyStreamer(getParentActivity());
            update();
            AyraMenu.toast(this, "Your settings are loaded");
        } catch (Exception e) {
            AyraMenu.toast(this, "This text is not an AyraGram backup");
        }
    }

    private static org.telegram.messenger.FlagSecureReason secure;

    /** Uses Telegram's own counter, so it doesn't fight with the passcode screen. */
    public static void applyStreamer(Activity activity) {
        if (activity == null) return;
        if (secure == null) {
            secure = new org.telegram.messenger.FlagSecureReason(activity.getWindow(), AyraConfig.streamer::get);
            secure.attach();
        } else {
            secure.invalidate();
        }
    }

    public static void activityDestroyed() {
        if (secure != null) secure.detach();
        secure = null;
    }

    static void toggleDark() {
        final SharedPreferences p = ApplicationLoader.applicationContext.getSharedPreferences("themeconfig", Activity.MODE_PRIVATE);
        String day = p.getString("lastDayTheme", "Blue"), night = p.getString("lastDarkTheme", "Dark Blue");
        if (Theme.getTheme(day) == null || Theme.getTheme(day).isDark()) day = "Blue";
        if (Theme.getTheme(night) == null || !Theme.getTheme(night).isDark()) night = "Dark Blue";
        final boolean dark = !Theme.isCurrentThemeDark();
        Theme.selectedAutoNightType = Theme.AUTO_NIGHT_TYPE_NONE;
        Theme.saveAutoNightThemeConfig();
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.needSetDayNightTheme, Theme.getTheme(dark ? night : day), false, null, -1);
    }
}
