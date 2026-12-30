package com.ayragram;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ReplacementSpan;
import android.util.SparseArray;
import android.view.MotionEvent;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.SharedConfig;
import org.telegram.tgnet.TLRPC;

import java.lang.ref.WeakReference;
import java.util.ArrayList;

/** The crystal cat to the left of the name of the owner of AyraGram. */
public final class AyraOwner {

    private static final long OWNER = 6287051660L;
    private static final long LOOP = 3000, FRAME = 33;
    /** In lists and chats the cat moves in one loop out of this many, in the profile always. */
    private static final int REST = 5;

    // The drawing is made in a space of 84 x 98.
    private static final float WIDTH = 84, HEIGHT = 98, CRYSTAL = 1.42f;
    private static final float[][] POINTS = {{-27, -4}, {-22, -31}, {-9, -20}, {9, -20}, {22, -31}, {27, -4}, {19, 17}, {0, 27}, {-19, 17}};
    private static final int[] COLORS = {0xffd9c8ff, 0xffa37bff, 0xfff0e8ff, 0xffb893ff, 0xff7a48ee, 0xff5a2cd6, 0xff7f4ff3, 0xff6233dc, 0xff9f77ff};

    private static final SparseArray<Bitmap> crystals = new SparseArray<>();
    private static final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final Path path = new Path();
    private static final RectF rect = new RectF();
    private static Path outline;

    private AyraOwner() {}

    public static boolean is(long userId) {
        return userId == OWNER;
    }

    /** @param view redrawn while the cat moves */
    public static CharSequence mark(CharSequence name, TLRPC.User user, View view) {
        return user == null ? name : mark(name, user.id, view);
    }

    public static CharSequence mark(CharSequence name, long userId, View view) {
        return name == null || !is(userId) ? name : insert(new SpannableStringBuilder(name), 0, userId, view, false);
    }

    /** The cat of the profile page, which never rests. */
    public static CharSequence profile(CharSequence name, long userId, View view) {
        return name == null || !is(userId) ? name : insert(new SpannableStringBuilder(name), 0, userId, view, true);
    }

    public static SpannableStringBuilder insert(SpannableStringBuilder text, int at, long userId, View view, boolean always) {
        if (is(userId) && at <= text.length()) {
            text.insert(at, " ");
            text.setSpan(new Mark(view, always), at, at + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return text;
    }

    /** How much wider the text is than Paint.measureText says, which skips the cat. */
    public static float extra(CharSequence text, Paint paint) {
        if (!(text instanceof Spanned) || ((Spanned) text).getSpans(0, text.length(), Mark.class).length == 0) return 0;
        return width(height(paint)) + dp(4) - paint.measureText(" ");
    }

    /** A tap on the cat, which is at the start of the text, shows what it means. */
    public static void tappable(View name, Runnable tap) {
        final boolean[] down = new boolean[1];
        name.setOnTouchListener((v, e) -> {
            final int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) down[0] = e.getX() < v.getHeight();
            if (!down[0]) return false;
            if (action == MotionEvent.ACTION_UP) tap.run();
            return true;
        });
    }

    private static int height(Paint paint) {
        final Paint.FontMetricsInt fm = paint.getFontMetricsInt();
        return fm.descent - fm.ascent;
    }

    private static int width(int height) {
        return (int) Math.ceil(height * WIDTH / HEIGHT);
    }

    private static final class Mark extends ReplacementSpan {
        private final WeakReference<View> view;
        private final boolean always;

        Mark(View view, boolean always) {
            this.view = new WeakReference<>(view);
            this.always = always;
        }

        @Override
        public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
            if (fm != null) paint.getFontMetricsInt(fm);
            return width(height(paint)) + dp(4);
        }

        @Override
        public void draw(Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, Paint paint) {
            final long now = SystemClock.uptimeMillis();
            float progress = 0;
            final View v = view.get();
            if (v != null && SharedConfig.animationsEnabled() && LiteMode.isEnabled(LiteMode.FLAG_ANIMATED_EMOJI_CHAT)) {
                final long rest = always ? 0 : (REST - now / LOOP % REST) % REST;
                if (rest == 0) progress = now % LOOP / (float) LOOP;
                redraw(v, rest == 0 ? FRAME : rest * LOOP - now % LOOP);
            }
            paint(canvas, x, y + paint.getFontMetricsInt().ascent, height(paint), progress, paint.getAlpha() / 255f);
        }
    }

    // ---- One timer for all the cats on the screen

    private static final ArrayList<WeakReference<View>> waiting = new ArrayList<>();
    private static long due;
    private static final Runnable tick = () -> {
        final ArrayList<WeakReference<View>> views = new ArrayList<>(waiting);
        waiting.clear();
        due = 0;
        for (WeakReference<View> r : views) {
            final View v = r.get();
            if (v != null && v.isAttachedToWindow()) v.invalidate();
        }
    };

    private static void redraw(View view, long delay) {
        boolean known = false;
        for (WeakReference<View> r : waiting) known |= r.get() == view;
        if (!known) waiting.add(new WeakReference<>(view));
        final long at = SystemClock.uptimeMillis() + delay;
        if (due != 0 && due <= at) return;
        AndroidUtilities.cancelRunOnUIThread(tick);
        AndroidUtilities.runOnUIThread(tick, delay);
        due = at;
    }

    // ---- The drawing

    private static void toCrystal(Canvas canvas, float height) {
        canvas.scale(height / HEIGHT, height / HEIGHT);
        canvas.translate(WIDTH / 2, 59);
        canvas.scale(CRYSTAL, CRYSTAL);
    }

    /** Everything that never moves, painted once for each size. */
    private static Bitmap crystal(int height) {
        Bitmap b = crystals.get(height);
        if (b != null) return b;
        // Sharp also in the profile, where the name is drawn larger.
        final int h = Math.round(height * 1.4f);
        b = Bitmap.createBitmap(width(h), h, Bitmap.Config.ARGB_8888);
        final Canvas canvas = new Canvas(b);
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeCap(Paint.Cap.ROUND);
        canvas.save();
        toCrystal(canvas, h);
        final Path side = new Path();
        for (int k = 0; k < POINTS.length; k++) {
            final float[] from = POINTS[k], to = POINTS[(k + 1) % POINTS.length];
            side.rewind();
            side.moveTo(0, -2);
            side.lineTo(from[0], from[1]);
            side.lineTo(to[0], to[1]);
            side.close();
            p.setColor(COLORS[k]);
            // Thin edges of the same color, or the seams shine through.
            p.setStyle(Paint.Style.FILL_AND_STROKE);
            p.setStrokeWidth(.6f);
            canvas.drawPath(side, p);
        }
        if (h >= 40) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(.7f);
            p.setColor(0x73ffffff);
            for (float[] point : POINTS) canvas.drawLine(0, -2, point[0], point[1], p);
        }
        canvas.restore();

        canvas.scale(h / HEIGHT, h / HEIGHT);
        canvas.translate(WIDTH / 2, 16);
        canvas.scale(.86f, .86f);
        final Path crown = new Path();
        crown.moveTo(-20, 10);
        crown.lineTo(-25, -11);
        crown.lineTo(-12, -2);
        crown.lineTo(0, -17);
        crown.lineTo(12, -2);
        crown.lineTo(25, -11);
        crown.lineTo(20, 10);
        crown.quadTo(0, 15, -20, 10);
        crown.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xffffffff);
        p.setShader(new LinearGradient(0, -17, 0, 13, new int[]{0xfffff0b0, 0xffffc23d, 0xffe98a12}, new float[]{0, .55f, 1}, Shader.TileMode.CLAMP));
        canvas.drawPath(crown, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f);
        p.setColor(0x5a5b2a00);
        canvas.drawPath(crown, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xff8b3dff);
        canvas.drawCircle(0, 3, 4.2f, p);
        p.setColor(0xffff7ad9);
        canvas.drawCircle(-12, 4.5f, 2.6f, p);
        canvas.drawCircle(12, 4.5f, 2.6f, p);
        if (crystals.size() > 12) crystals.clear();
        crystals.put(height, b);
        return b;
    }

    /** The progress goes from 0 to 1, both look the same as the resting cat. */
    private static void paint(Canvas canvas, float x, float y, int height, float progress, float alpha) {
        final boolean moving = progress > 0 && progress < 1;
        canvas.save();
        canvas.translate(x, y);
        fill.setColor(0xffffffff);
        fill.setAlpha((int) (255 * alpha));
        rect.set(0, 0, width(height), height);
        canvas.drawBitmap(crystal(height), null, rect, fill);

        canvas.save();
        toCrystal(canvas, height);
        if (moving && progress < .6f) {
            // A band of light runs over the crystal in the first part.
            final float at = -52 + 104 * progress / .6f;
            if (outline == null) {
                outline = new Path();
                for (int i = 0; i < POINTS.length; i++) {
                    if (i == 0) outline.moveTo(POINTS[i][0], POINTS[i][1]);
                    else outline.lineTo(POINTS[i][0], POINTS[i][1]);
                }
                outline.close();
            }
            path.rewind();
            path.moveTo(at + 14, -40);
            path.lineTo(at + 24, -40);
            path.lineTo(at - 4, 40);
            path.lineTo(at - 14, 40);
            path.close();
            if (path.op(outline, Path.Op.INTERSECT)) {
                fill.setAlpha((int) (175 * alpha));
                canvas.drawPath(path, fill);
            }
        }
        final float blink = moving && progress > .7f && progress < .82f ? Math.max(Math.abs(progress - .76f) / .06f, .15f) : 1;
        fill.setColor(0xff1c0d42);
        fill.setAlpha((int) (255 * alpha));
        rect.set(-15, -8 * blink, -7, 8 * blink);
        canvas.drawRoundRect(rect, 4, 4 * blink, fill);
        rect.set(7, -8 * blink, 15, 8 * blink);
        canvas.drawRoundRect(rect, 4, 4 * blink, fill);
        canvas.restore();

        if (moving) {
            canvas.scale(height / HEIGHT, height / HEIGHT);
            final float wave = (float) Math.sin(progress * 2 * Math.PI);
            sparkle(canvas, 74, 26, 10, wave * alpha);
            sparkle(canvas, 8, 38, 7, -wave * alpha);
        }
        canvas.restore();
    }

    private static void sparkle(Canvas canvas, float x, float y, float radius, float shown) {
        if (shown <= 0) return;
        final float r = radius * (.6f + .4f * shown);
        path.rewind();
        path.moveTo(x, y - r);
        path.quadTo(x, y, x + r, y);
        path.quadTo(x, y, x, y + r);
        path.quadTo(x, y, x - r, y);
        path.quadTo(x, y, x, y - r);
        fill.setColor(0xffffffff);
        fill.setAlpha((int) (255 * shown));
        canvas.drawPath(path, fill);
    }
}
