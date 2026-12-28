package com.ayragram;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.tgnet.TLObject;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

/** A row with a photo or an icon, two lines of text and a small note on the right. */
public final class AyraCell extends FrameLayout {

    private final BackupImageView image;
    private final TextView title, text, note;
    private final AvatarDrawable avatar = new AvatarDrawable();
    private final Theme.ResourcesProvider colors;

    private AyraCell(Context context, Theme.ResourcesProvider colors) {
        super(context);
        this.colors = colors;
        image = new BackupImageView(context);
        addView(image, LayoutHelper.createFrame(44, 44, Gravity.CENTER_VERTICAL | Gravity.LEFT, 16, 0, 0, 0));
        title = line(context, 16);
        title.setTypeface(AndroidUtilities.bold());
        addView(title, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 74, 10, 84, 0));
        text = line(context, 14);
        addView(text, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 74, 33, 18, 0));
        note = line(context, 13);
        addView(note, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.RIGHT, 0, 12, 18, 0));
    }

    private static TextView line(Context context, int size) {
        final TextView t = new TextView(context);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, size);
        t.setSingleLine();
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(dp(62), MeasureSpec.EXACTLY));
    }

    private void bind(UItem item, int account) {
        title.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, colors));
        text.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, colors));
        note.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, colors));
        title.setText(item.text);
        text.setText(item.subtext);
        text.setVisibility(TextUtils.isEmpty(item.subtext) ? GONE : VISIBLE);
        title.setTranslationY(TextUtils.isEmpty(item.subtext) ? dp(10) : 0);
        note.setText(item.textValue);
        image.setRoundRadius(AyraLook.radius(dp(44)));
        if (item.iconResId != 0) {
            final int accent = Theme.getColor(Theme.key_featuredStickers_addButton, colors);
            final Drawable icon = getResources().getDrawable(item.iconResId).mutate();
            icon.setColorFilter(new PorterDuffColorFilter(accent, PorterDuff.Mode.SRC_IN));
            image.setForUserOrChat(null, null);
            image.setImageDrawable(new org.telegram.ui.Components.CombinedDrawable(Theme.createRoundRectDrawable(AyraLook.radius(dp(44)), Theme.multAlpha(accent, .12f)), icon));
        } else {
            final TLObject peer = MessagesController.getInstance(account).getUserOrChat(item.dialogId);
            avatar.setInfo(account, peer);
            image.setForUserOrChat(peer, avatar);
        }
    }

    public static UItem chat(int account, long dialogId, CharSequence text, CharSequence note) {
        final UItem item = Factory.make();
        item.id = Long.hashCode(dialogId);
        item.dialogId = dialogId;
        if (AyraLock.hidden(account, dialogId)) {
            item.iconResId = org.telegram.messenger.R.drawable.msg_permissions;
            item.text = AyraLock.NAME;
            item.subtext = AyraLock.TEXT;
        } else {
            item.text = name(account, dialogId);
            item.subtext = text;
        }
        item.textValue = note;
        return item;
    }

    public static UItem action(int id, int icon, CharSequence title, CharSequence text) {
        final UItem item = Factory.make();
        item.id = id;
        item.iconResId = icon;
        item.text = title;
        item.subtext = text;
        return item;
    }

    public static String name(int account, long dialogId) {
        if (dialogId == org.telegram.messenger.UserConfig.getInstance(account).getClientUserId()) return "Saved Messages";
        final String name = MessagesController.getInstance(account).getPeerName(dialogId);
        return TextUtils.isEmpty(name) ? "Chat " + dialogId : name;
    }

    public static final class Factory extends UItem.UItemFactory<AyraCell> {
        static {
            setup(new Factory());
        }

        // inside this class, so that the line above has run before
        static UItem make() {
            return UItem.ofFactory(Factory.class);
        }

        @Override
        public AyraCell createView(Context context, RecyclerListView listView, int currentAccount, int classGuid, Theme.ResourcesProvider resourcesProvider) {
            return new AyraCell(context, resourcesProvider);
        }

        @Override
        public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter, UniversalRecyclerView listView) {
            ((AyraCell) view).bind(item, adapter.currentAccount);
        }

        @Override
        public boolean isClickable() {
            return true;
        }
    }
}
