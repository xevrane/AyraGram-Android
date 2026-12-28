package com.ayragram;

import android.view.MotionEvent;
import android.view.View;

import org.telegram.ui.Components.CubicBezierInterpolator;

/** Small motion helpers that only move the layer, so they never cause a new layout. */
public final class AyraMotion {

    private AyraMotion() {
    }

    /** The view gives in a little while it is pressed. */
    public static void press(View view) {
        view.setOnTouchListener((v, e) -> {
            if (!AyraConfig.softPress.get()) return false;
            final int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(.93f).scaleY(.93f).setDuration(90).setInterpolator(CubicBezierInterpolator.EASE_OUT).start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(CubicBezierInterpolator.EASE_OUT_BACK).start();
            }
            return false;
        });
    }

    /** The same for views that already handle touches. */
    public static void soft(View view) {
        soft(view, .14f);
    }

    public static void soft(View view, float by) {
        if (AyraConfig.softPress.get()) org.telegram.ui.Components.ScaleStateListAnimator.apply(view, by, 1.6f);
    }
}
