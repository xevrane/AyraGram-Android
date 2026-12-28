package com.ayragram;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;

/** The sheet with four dots and number keys. */
public final class AyraPin {

    private static BottomSheet shown;

    private AyraPin() {
    }

    public static void ask(Context context, String title, String text, Runnable done) {
        if (!AyraLock.hasPin()) {
            done.run();
            return;
        }
        show(context, title, text, (pin, sheet) -> AyraLock.check(pin, ok -> {
            if (ok) {
                sheet.dismiss();
                done.run();
            } else {
                sheet.wrong();
            }
        }), true);
    }

    public static void create(Context context, Runnable done) {
        show(context, "Choose a PIN", "One PIN opens all your locked chats", (first, sheet) -> {
            sheet.again("Enter it again", "To make sure there is no typo", (second, s) -> {
                if (!first.equals(second)) {
                    s.wrong();
                    return;
                }
                AyraLock.setPin(first);
                s.dismiss();
                done.run();
            });
        }, false);
    }

    private interface Entered {
        void run(String pin, Pad pad);
    }

    private static void show(Context context, String title, String text, Entered entered, boolean checksWait) {
        if (shown != null && shown.isShowing()) return;
        final Pad pad = new Pad(context, title, text, entered, checksWait);
        final BottomSheet sheet = new BottomSheet(context, false);
        sheet.setApplyBottomPadding(true);
        sheet.setCustomView(pad);
        sheet.fixNavigationBar();
        sheet.setOnDismissListener(d -> shown = null);
        pad.sheet = sheet;
        shown = sheet;
        sheet.show();
    }

    private static final class Pad extends LinearLayout {
        private final StringBuilder pin = new StringBuilder();
        private final TextView title, text;
        private final Dots dots;
        private final boolean checksWait;
        private Entered entered;
        private boolean busy;
        private String normalText;
        BottomSheet sheet;

        Pad(Context context, String t, String s, Entered entered, boolean checksWait) {
            super(context);
            this.entered = entered;
            this.checksWait = checksWait;
            normalText = s;
            setOrientation(VERTICAL);
            setPadding(dp(24), dp(20), dp(24), dp(16));
            title = new TextView(context);
            title.setText(t);
            title.setTextSize(20);
            title.setTypeface(AndroidUtilities.bold());
            title.setGravity(Gravity.CENTER);
            title.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
            addView(title, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
            text = new TextView(context);
            text.setText(s);
            text.setTextSize(14);
            text.setGravity(Gravity.CENTER);
            text.setTextColor(Theme.getColor(Theme.key_dialogTextGray2));
            addView(text, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 6, 0, 0));
            dots = new Dots(context);
            addView(dots, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 56));
            final String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫"};
            for (int r = 0; r < 4; r++) {
                final LinearLayout row = new LinearLayout(context);
                row.setGravity(Gravity.CENTER);
                for (int c = 0; c < 3; c++) {
                    final String key = keys[r * 3 + c];
                    final TextView b = new TextView(context);
                    b.setText(key);
                    b.setTextSize(24);
                    b.setGravity(Gravity.CENTER);
                    b.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
                    if (key.length() > 0) {
                        final int accent = Theme.getColor(Theme.key_featuredStickers_addButton);
                        b.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(28), Theme.multAlpha(accent, .10f), Theme.multAlpha(accent, .28f)));
                        if (key.equals("⌫")) b.setContentDescription("Delete");
                        b.setOnClickListener(v -> press(v, key));
                        AyraMotion.press(b);
                    }
                    row.addView(b, LayoutHelper.createLinear(84, 56, 6, 5, 6, 5));
                }
                addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
            }
            tick();
        }

        private final Runnable ticker = this::tick;

        private void tick() {
            AndroidUtilities.cancelRunOnUIThread(ticker);
            final int wait = checksWait ? AyraLock.waitSeconds() : 0;
            if (wait > 0) {
                text.setText("Too many tries. Wait " + (wait >= 60 ? (wait + 59) / 60 + " min" : wait + " s"));
                AndroidUtilities.runOnUIThread(ticker, 1000);
            } else {
                text.setText(normalText);
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            AndroidUtilities.cancelRunOnUIThread(ticker);
        }

        private void press(View v, String key) {
            if (busy || checksWait && AyraLock.waitSeconds() > 0) return;
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
            if (key.equals("⌫")) {
                if (pin.length() > 0) pin.setLength(pin.length() - 1);
            } else if (pin.length() < 4) {
                pin.append(key);
            }
            dots.set(pin.length());
            if (pin.length() == 4) {
                busy = true;
                final String all = pin.toString();
                AndroidUtilities.runOnUIThread(() -> entered.run(all, this), 120);
            }
        }

        void again(String t, String s, Entered next) {
            title.setText(t);
            text.setText(normalText = s);
            entered = next;
            clear();
        }

        private void clear() {
            pin.setLength(0);
            dots.set(0);
            busy = false;
        }

        void wrong() {
            AndroidUtilities.shakeViewSpring(dots, 6);
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
            AndroidUtilities.runOnUIThread(() -> {
                clear();
                tick();
            }, 220);
        }

        void dismiss() {
            if (sheet != null) sheet.dismiss();
        }
    }

    private static final class Dots extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int accent = Theme.getColor(Theme.key_featuredStickers_addButton);
        private float shown;
        private ValueAnimator animator;

        Dots(Context context) {
            super(context);
        }

        void set(int count) {
            if (animator != null) animator.cancel();
            animator = ValueAnimator.ofFloat(shown, count);
            animator.addUpdateListener(a -> {
                shown = (float) a.getAnimatedValue();
                invalidate();
            });
            animator.setDuration(160);
            animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            animator.start();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            final float y = getHeight() / 2f, gap = dp(30), x0 = getWidth() / 2f - gap * 1.5f;
            for (int i = 0; i < 4; i++) {
                final float t = Math.max(0, Math.min(1, shown - i));
                paint.setColor(Theme.multAlpha(accent, .22f));
                canvas.drawCircle(x0 + gap * i, y, dp(7), paint);
                if (t > 0) {
                    paint.setColor(accent);
                    canvas.drawCircle(x0 + gap * i, y, dp(8) * t, paint);
                }
            }
        }
    }
}
