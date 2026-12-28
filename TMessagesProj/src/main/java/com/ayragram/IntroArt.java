package com.ayragram;

import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

import org.telegram.messenger.R;

/** The pictures of the start pages: a lilac circle with one cat drawing for each page. */
public class IntroArt extends View {

    private static final int LILAC = 0xFFB49EFF;
    private static final int INK = 0xFF060608;
    private static final int PAGES = 6;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final Drawable cat;
    private final Drawable[][] icons;
    private float page;

    public IntroArt(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setColor(INK);
        cat = context.getDrawable(R.drawable.intro_tg_plane);
        icons = new Drawable[][]{
            {context.getDrawable(R.drawable.icon_6_background_sa), context.getDrawable(R.mipmap.icon_6_foreground_sa)},
            {context.getDrawable(R.drawable.icon_3_background_sa), context.getDrawable(R.mipmap.icon_3_foreground_sa)},
            {context.getDrawable(R.drawable.icon_4_background_sa), context.getDrawable(R.mipmap.icon_4_foreground_sa)}
        };
    }

    /** @param page the page number, with a fraction while the user swipes */
    public void setPage(float page) {
        if (this.page != page) {
            this.page = page;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.translate(getWidth() / 2f, getHeight() / 2f);
        float r = dpf2(73);
        fill.setColor(LILAC);
        canvas.drawCircle(0, 0, r, fill);
        path.rewind();
        path.addCircle(0, 0, r, Path.Direction.CW);
        canvas.clipPath(path);
        for (int i = 0; i < PAGES; i++) {
            float offset = i - page;
            if (Math.abs(offset) >= 1) {
                continue;
            }
            canvas.save();
            canvas.translate(offset * 2 * r, 0);
            drawPage(canvas, i);
            canvas.restore();
        }
    }

    private void drawPage(Canvas canvas, int index) {
        switch (index) {
            case 0:
                cat(canvas, 0, 0, 82);
                break;
            case 1:
                icon(canvas, icons[0], -34, 5, 44, -10);
                icon(canvas, icons[2], 34, 5, 44, 10);
                icon(canvas, icons[1], 0, -2, 56, 0);
                break;
            case 2:
                bubble(canvas, -14, -17, 66, 36, INK, true);
                bubble(canvas, 14, 23, 66, 36, 0xFFFFFFFF, false);
                fill.setColor(LILAC);
                for (int i = -1; i <= 1; i++) {
                    canvas.drawCircle(dpf2(-14 + i * 14), dpf2(-17), dpf2(4), fill);
                }
                cat(canvas, 14, 23, 28);
                break;
            case 3:
                line.setStrokeWidth(dpf2(8));
                for (int side = -1; side <= 1; side += 2) {
                    path.rewind();
                    path.moveTo(dpf2(side * 38), dpf2(-20));
                    path.lineTo(dpf2(side * 57), 0);
                    path.lineTo(dpf2(side * 38), dpf2(20));
                    canvas.drawPath(path, line);
                }
                cat(canvas, 0, 0, 52);
                break;
            case 4:
                line.setStrokeWidth(dpf2(9));
                rect.set(dpf2(-21), dpf2(-46), dpf2(21), dpf2(-4));
                canvas.drawArc(rect, 180, 180, false, line);
                canvas.drawLine(dpf2(-21), dpf2(-25), dpf2(-21), 0, line);
                canvas.drawLine(dpf2(21), dpf2(-25), dpf2(21), 0, line);
                fill.setColor(INK);
                rect.set(dpf2(-37), dpf2(-10), dpf2(37), dpf2(46));
                canvas.drawRoundRect(rect, dpf2(13), dpf2(13), fill);
                fill.setColor(LILAC);
                canvas.drawCircle(0, dpf2(13), dpf2(7), fill);
                rect.set(dpf2(-3), dpf2(14), dpf2(3), dpf2(31));
                canvas.drawRoundRect(rect, dpf2(3), dpf2(3), fill);
                break;
            case 5:
                fill.setColor(INK);
                rect.set(dpf2(-52), dpf2(-36), dpf2(32), dpf2(20));
                canvas.drawRoundRect(rect, dpf2(8), dpf2(8), fill);
                canvas.drawRect(dpf2(-17), dpf2(20), dpf2(-3), dpf2(31), fill);
                rect.set(dpf2(-29), dpf2(29), dpf2(9), dpf2(36));
                canvas.drawRoundRect(rect, dpf2(3), dpf2(3), fill);
                fill.setColor(0xFFFFFFFF);
                rect.set(dpf2(-46), dpf2(-30), dpf2(26), dpf2(14));
                canvas.drawRoundRect(rect, dpf2(4), dpf2(4), fill);
                cat(canvas, -15, -8, 34);
                fill.setColor(LILAC);
                rect.set(dpf2(12), dpf2(-16), dpf2(54), dpf2(46));
                canvas.drawRoundRect(rect, dpf2(11), dpf2(11), fill);
                fill.setColor(INK);
                rect.set(dpf2(16), dpf2(-12), dpf2(50), dpf2(42));
                canvas.drawRoundRect(rect, dpf2(8), dpf2(8), fill);
                fill.setColor(0xFFFFFFFF);
                rect.set(dpf2(20), dpf2(-7), dpf2(46), dpf2(37));
                canvas.drawRoundRect(rect, dpf2(4), dpf2(4), fill);
                cat(canvas, 33, 15, 21);
                break;
        }
    }

    /** All sizes below are in dp from the middle of the circle. */
    private void cat(Canvas canvas, float x, float y, float size) {
        cat.setBounds((int) dpf2(x - size / 2), (int) dpf2(y - size / 2), (int) dpf2(x + size / 2), (int) dpf2(y + size / 2));
        cat.draw(canvas);
    }

    private void icon(Canvas canvas, Drawable[] layers, float x, float y, float size, float angle) {
        canvas.save();
        canvas.translate(dpf2(x), dpf2(y));
        canvas.rotate(angle);
        float half = dpf2(size / 2);
        path.rewind();
        rect.set(-half, -half, half, half);
        path.addRoundRect(rect, half * .5f, half * .5f, Path.Direction.CW);
        canvas.clipPath(path);
        int b = (int) half, f = (int) (half * 1.35f);
        layers[0].setBounds(-b, -b, b, b);
        layers[0].draw(canvas);
        layers[1].setBounds(-f, -f, f, f);
        layers[1].draw(canvas);
        canvas.restore();
    }

    private void bubble(Canvas canvas, float x, float y, float w, float h, int color, boolean left) {
        fill.setColor(color);
        rect.set(dpf2(x - w / 2), dpf2(y - h / 2), dpf2(x + w / 2), dpf2(y + h / 2));
        canvas.drawRoundRect(rect, dpf2(15), dpf2(15), fill);
        float side = left ? -1 : 1, edge = x + side * w / 2, bottom = y + h / 2;
        path.rewind();
        path.moveTo(dpf2(edge), dpf2(bottom - 16));
        path.quadTo(dpf2(edge), dpf2(bottom - 3), dpf2(edge + side * 6), dpf2(bottom));
        path.quadTo(dpf2(edge - side * 5), dpf2(bottom + 1), dpf2(edge - side * 14), dpf2(bottom - 3));
        path.close();
        canvas.drawPath(path, fill);
    }
}
