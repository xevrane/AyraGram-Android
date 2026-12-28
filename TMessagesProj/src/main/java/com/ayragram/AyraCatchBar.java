package com.ayragram;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.ScaleStateListAnimator;

/** The bar on top of a chat with many new messages. */
public final class AyraCatchBar extends FrameLayout {

    public static final int FROM = 20;

    public AyraCatchBar(Context context, int unread, Theme.ResourcesProvider colors, Runnable open, Runnable close) {
        super(context);
        final TextView text = new TextView(context);
        text.setText("Catch me up on " + LocaleController.formatPluralString("NewMessages", unread).toLowerCase());
        text.setTextSize(14);
        text.setSingleLine();
        text.setGravity(Gravity.CENTER);
        text.setTypeface(AndroidUtilities.bold());
        text.setTextColor(Theme.getColor(Theme.key_chat_topPanelTitle, colors));
        ScaleStateListAnimator.apply(text, .04f, 1.4f);
        text.setOnClickListener(v -> open.run());
        addView(text, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, 0, 40, 0, 40, 0));
        final ImageView x = new ImageView(context);
        x.setImageResource(R.drawable.miniplayer_close);
        x.setColorFilter(Theme.getColor(Theme.key_chat_topPanelClose, colors));
        x.setScaleType(ImageView.ScaleType.CENTER);
        x.setContentDescription(LocaleController.getString(R.string.Close));
        x.setOnClickListener(v -> close.run());
        addView(x, LayoutHelper.createFrame(36, 36, Gravity.RIGHT | Gravity.CENTER_VERTICAL, 0, 0, 4, 0));
        setMinimumHeight(dp(36));
    }
}
