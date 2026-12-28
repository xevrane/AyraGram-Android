package com.ayragram;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;

/** The cat on top of the preferences. It hops when you tap it. */
final class AyraCat extends FrameLayout {

    private AnimatorSet hop;

    AyraCat(Context context) {
        super(context);
        final IntroArt cat = new IntroArt(context);
        cat.setPivotX(dp(80));
        cat.setPivotY(dp(153));
        final View holder = cat;
        holder.setScaleX(.66f);
        holder.setScaleY(.66f);
        addView(cat, LayoutHelper.createFrame(160, 160, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, -50, 0, 0));
        final TextView name = new TextView(context);
        name.setText("AyraGram");
        name.setTextSize(20);
        name.setTypeface(AndroidUtilities.bold());
        name.setGravity(Gravity.CENTER);
        name.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        addView(name, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM, 0, 0, 0, 4));
        setClipChildren(false);
        setOnClickListener(v -> hop(cat));
    }

    private void hop(View cat) {
        if (hop != null && hop.isRunning()) return;
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
        final AnimatorSet crouch = set(90, cat, .70f, .58f, 0), up = set(170, cat, .63f, .70f, -dp(20)), down = set(150, cat, .66f, .66f, 0), land = set(80, cat, .71f, .60f, 0), rest = set(260, cat, .66f, .66f, 0);
        up.setInterpolator(new DecelerateInterpolator(1.6f));
        down.setInterpolator(new AccelerateInterpolator(1.6f));
        rest.setInterpolator(new OvershootInterpolator(2f));
        hop = new AnimatorSet();
        hop.playSequentially(crouch, up, down, land, rest);
        hop.start();
    }

    private static AnimatorSet set(int ms, View v, float x, float y, float move) {
        final AnimatorSet s = new AnimatorSet();
        s.playTogether(ObjectAnimator.ofFloat(v, SCALE_X, x), ObjectAnimator.ofFloat(v, SCALE_Y, y), ObjectAnimator.ofFloat(v, TRANSLATION_Y, move));
        s.setDuration(ms);
        return s;
    }
}
