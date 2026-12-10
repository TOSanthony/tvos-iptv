package io.tvosiptv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** A line of a settings list: a title, and a value on the right. White when focused. */
final class RowView extends View {
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tx = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private String title = "";
    private String value = "";

    RowView(Context c) {
        super(c);
        setFocusable(true);
        setClickable(true);
        tx.setTextSize(Ui.pf(34));
        tx.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    void set(String title, String value) {
        this.title = title;
        this.value = value;
        invalidate();
    }

    @Override protected void onFocusChanged(boolean gained, int direction, Rect previous) {
        super.onFocusChanged(gained, direction, previous);
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float rad = Ui.pf(30);
        r.set(0, 0, getWidth(), getHeight());
        boolean f = isFocused();
        bg.setColor(f ? Look.focusFill() : Look.row());
        c.drawRoundRect(r, rad, rad, bg);
        float y = getHeight() / 2f - (tx.descent() + tx.ascent()) / 2f;
        float pad = Ui.pf(36);
        tx.setTextAlign(Paint.Align.LEFT);
        tx.setColor(f ? Look.focusText() : Look.text());
        c.drawText(title, pad, y, tx);
        tx.setTextAlign(Paint.Align.RIGHT);
        tx.setColor(f ? 0xFF6C6C70 : Look.sub());
        c.drawText(value, getWidth() - pad, y, tx);
    }
}
