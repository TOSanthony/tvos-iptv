package io.tvosiptv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** Over the video: the channel's banner at the bottom, and a message in the middle (loading, error). */
final class ZapOverlay extends View {
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tx = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private String name = "";
    private String sub = "";
    private String count = "";
    private String center;
    private boolean banner;

    ZapOverlay(Context c) {
        super(c);
        setFocusable(false);
        tx.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    void set(String name, String sub, String count) {
        this.name = name;
        this.sub = sub;
        this.count = count;
        invalidate();
    }

    void showBanner(boolean on) {
        banner = on;
        invalidate();
    }

    boolean bannerOn() {
        return banner;
    }

    void setCenter(String s) {
        center = s;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (banner) {
            r.set(Ui.pf(90), h - Ui.pf(260), w - Ui.pf(90), h - Ui.pf(90));
            bg.setColor(0xDD1C1C1E);
            c.drawRoundRect(r, Ui.pf(44), Ui.pf(44), bg);
            tx.setTextAlign(Paint.Align.LEFT);
            tx.setColor(0xFFFFFFFF);
            tx.setTextSize(Ui.pf(50));
            c.drawText(name, r.left + Ui.pf(44), r.top + Ui.pf(84), tx);
            tx.setColor(0xFF98989D);
            tx.setTextSize(Ui.pf(30));
            c.drawText(sub, r.left + Ui.pf(44), r.top + Ui.pf(132), tx);
            tx.setTextAlign(Paint.Align.RIGHT);
            c.drawText(count, r.right - Ui.pf(44), r.top + Ui.pf(84), tx);
        }
        if (center != null) {
            tx.setTextAlign(Paint.Align.CENTER);
            tx.setTextSize(Ui.pf(40));
            float tw = tx.measureText(center);
            r.set((w - tw) / 2f - Ui.pf(48), h / 2f - Ui.pf(60), (w + tw) / 2f + Ui.pf(48), h / 2f + Ui.pf(60));
            bg.setColor(0xDD1C1C1E);
            c.drawRoundRect(r, Ui.pf(60), Ui.pf(60), bg);
            tx.setColor(0xFFFFFFFF);
            c.drawText(center, w / 2f, h / 2f - (tx.descent() + tx.ascent()) / 2f, tx);
        }
    }
}
