package io.tvosiptv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** The round "sort" button above a grid (tvOS's, three lines of different lengths), with the order it gives written to its left. */
final class SortButton extends View {
    static final int SIZE = 66;

    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tx = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private String label = "";

    SortButton(Context c) {
        super(c);
        setFocusable(true);
        setClickable(true);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeWidth(Ui.pf(4));
        tx.setTextSize(Ui.pf(28));
        tx.setTextAlign(Paint.Align.RIGHT);
        tx.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    void setLabel(String s) {
        label = s;
        invalidate();
    }

    @Override protected void onFocusChanged(boolean gained, int direction, Rect previous) {
        super.onFocusChanged(gained, direction, previous);
        animate().scaleX(gained ? 1.1f : 1f).scaleY(gained ? 1.1f : 1f).setDuration(120).start();
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float d = Ui.pf(SIZE);
        float cx = getWidth() - d / 2f;
        float cy = getHeight() / 2f;
        boolean f = isFocused();
        tx.setColor(Look.sub());
        c.drawText(label, cx - d / 2f - Ui.pf(24), cy - (tx.descent() + tx.ascent()) / 2f, tx);
        bg.setColor(f ? Look.focusFill() : Look.pill());
        c.drawCircle(cx, cy, d / 2f, bg);
        line.setColor(f ? Look.focusText() : Look.pillText());
        float[] half = {Ui.pf(15), Ui.pf(10), Ui.pf(5)};
        for (int i = 0; i < 3; i++) {
            float y = cy + (i - 1) * Ui.pf(10);
            c.drawLine(cx - half[i], y, cx + half[i], y, line);
        }
    }
}
