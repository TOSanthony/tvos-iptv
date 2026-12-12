package io.tvosiptv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** The big buttons of a film's page, as tvOS's info panel: 360 x 66 at rest, soft white and a little bigger with the focus. */
final class PanelButton extends View {
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tx = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private String label;

    PanelButton(Context c, String label) {
        super(c);
        this.label = label;
        tx.setTextSize(Ui.pf(38));
        tx.setTextAlign(Paint.Align.CENTER);
        tx.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        setFocusable(true);
        setClickable(true);
        setSoundEffectsEnabled(false);
    }

    void setLabel(String s) {
        label = s;
        invalidate();
    }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(Ui.px(360), Ui.px(66));
    }

    @Override protected void onFocusChanged(boolean gained, int direction, Rect previous) {
        super.onFocusChanged(gained, direction, previous);
        // 390 x 71 against 360 x 66.
        animate().scaleX(gained ? 1.083f : 1f).scaleY(gained ? 1.077f : 1f).setDuration(120).start();
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        r.set(0, 0, getWidth(), getHeight());
        bg.setColor(isFocused() ? 0xFFECECEC : 0xB3858588);
        c.drawRoundRect(r, Ui.pf(14), Ui.pf(14), bg);
        tx.setColor(0xFF1C1C1E);
        c.drawText(label, getWidth() / 2f, getHeight() / 2f - (tx.descent() + tx.ascent()) / 2f, tx);
    }
}
