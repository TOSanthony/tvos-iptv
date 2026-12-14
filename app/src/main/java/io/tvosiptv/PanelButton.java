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
    private final int wDesign, hDesign;
    private final float radius;
    private final float zoomX, zoomY;
    private boolean on;
    /** Runs when the button gets the focus (a season button shows its season). */
    Runnable onFocus;

    PanelButton(Context c, String label) {
        this(c, label, 360, 66, 38, 14);
    }

    /** wDesign 0: as wide as the text needs. */
    PanelButton(Context c, String label, int wDesign, int hDesign, float textDesign, float radiusDesign) {
        super(c);
        this.label = label;
        this.wDesign = wDesign;
        this.hDesign = hDesign;
        this.radius = radiusDesign;
        this.zoomX = 1.083f;
        this.zoomY = 1.077f;
        tx.setTextSize(Ui.pf(textDesign));
        tx.setTextAlign(Paint.Align.CENTER);
        tx.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        setFocusable(true);
        setClickable(true);
        setSoundEffectsEnabled(false);
    }

    void setLabel(String s) {
        label = s;
        if (wDesign == 0) requestLayout();
        invalidate();
    }

    /** The chosen one (a season) among its neighbours: a little lighter at rest. */
    void setOn(boolean v) {
        if (on != v) {
            on = v;
            invalidate();
        }
    }

    @Override protected void onMeasure(int w, int h) {
        int width = wDesign > 0 ? Ui.px(wDesign) : (int) tx.measureText(label) + 2 * Ui.px(40);
        setMeasuredDimension(width, Ui.px(hDesign));
    }

    @Override protected void onFocusChanged(boolean gained, int direction, Rect previous) {
        super.onFocusChanged(gained, direction, previous);
        // 390 x 71 against 360 x 66.
        animate().scaleX(gained ? zoomX : 1f).scaleY(gained ? zoomY : 1f).setDuration(120).start();
        invalidate();
        if (gained && onFocus != null) onFocus.run();
    }

    @Override protected void onDraw(Canvas c) {
        r.set(0, 0, getWidth(), getHeight());
        bg.setColor(isFocused() ? 0xFFECECEC : on ? 0xF2D2D2D6 : 0xB3858588);   // the chosen season stays bright
        c.drawRoundRect(r, Ui.pf(radius), Ui.pf(radius), bg);
        if (on && !isFocused()) {
            bg.setStyle(Paint.Style.STROKE);
            bg.setStrokeWidth(Ui.pf(3));
            bg.setColor(0xFFFFFFFF);
            r.inset(Ui.pf(1.5f), Ui.pf(1.5f));
            c.drawRoundRect(r, Ui.pf(radius), Ui.pf(radius), bg);
            bg.setStyle(Paint.Style.FILL);
        }
        tx.setColor(0xFF1C1C1E);
        c.drawText(label, getWidth() / 2f, getHeight() / 2f - (tx.descent() + tx.ascent()) / 2f, tx);
    }
}
