package io.tvosiptv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** A key of the on-screen keyboard: a letter in the open, or a small grey key (123, ESPACE, delete). White when focused. */
final class KeyView extends View {
    static final int LETTER = 0;
    static final int WORD = 1;
    static final int DELETE = 2;

    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tx = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    String label;
    final int type;

    KeyView(Context c, String label, int type) {
        super(c);
        this.label = label;
        this.type = type;
        setFocusable(true);
        setClickable(true);
        tx.setTextAlign(Paint.Align.CENTER);
        tx.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tx.setTextSize(Ui.pf(type == LETTER ? 46 : 22));
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeWidth(Ui.pf(5));
    }

    void setLabel(String s) {
        if (s.equals(label)) return;
        label = s;
        requestLayout();
        invalidate();
    }

    /** Sizes taken from tvOS's keyboard at 1920×1080: letters 51.5 wide, the small keys 36 to 40 high. */
    @Override protected void onMeasure(int w, int h) {
        float width = type == LETTER ? 51.5f : type == DELETE ? 48 : label.length() > 3 ? 92 : 65;
        setMeasuredDimension(Ui.px(width), Ui.px(66));
    }

    @Override protected void onFocusChanged(boolean gained, int direction, Rect previous) {
        super.onFocusChanged(gained, direction, previous);
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        boolean f = isFocused();
        float w = getWidth();
        float h = getHeight();
        float rad = Ui.pf(type == LETTER ? 22 : 8);
        int ink = f ? Look.focusText() : Look.text();
        // The small keys are a grey plate; focused, any key becomes a white pill.
        float plate = Ui.pf(type == DELETE ? 40 : 36);
        if (f) {
            bg.setColor(Look.focusFill());
            r.set(0, type == LETTER ? 0 : (h - Ui.pf(50)) / 2f, w, type == LETTER ? h : (h + Ui.pf(50)) / 2f);
            c.drawRoundRect(r, rad, rad, bg);
        } else if (type != LETTER) {
            bg.setColor(Look.pill());
            r.set(0, (h - plate) / 2f, w, (h + plate) / 2f);
            c.drawRoundRect(r, rad, rad, bg);
        }
        if (type == DELETE) {
            line.setColor(f ? ink : Look.pillText());
            float cx = w / 2f;
            float cy = h / 2f;
            float d = Ui.pf(8);
            c.drawLine(cx - d, cy - d, cx + d, cy + d, line);
            c.drawLine(cx - d, cy + d, cx + d, cy - d, line);
            return;
        }
        tx.setColor(f ? ink : type == LETTER ? Look.sub() : Look.pillText());
        c.drawText(label, w / 2f, h / 2f - (tx.descent() + tx.ascent()) / 2f, tx);
    }
}
