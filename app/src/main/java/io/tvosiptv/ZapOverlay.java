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
    private final RectF bar = new RectF();
    private String name = "";
    private String sub = "";
    private String count = "";
    private String center;
    private boolean banner;
    private boolean vod;
    private long posMs;
    private long durMs;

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

    /** A movie or an episode: the banner is taller and shows the progress. */
    void setVod(boolean v) {
        vod = v;
        posMs = 0;
        durMs = 0;
        invalidate();
    }

    void setProgress(long pos, long dur) {
        posMs = pos;
        durMs = dur;
        if (banner) invalidate();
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
            r.set(Ui.pf(90), h - Ui.pf(vod ? 320 : 260), w - Ui.pf(90), h - Ui.pf(90));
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
            if (vod && durMs > 0) {
                String t = Resume.time(posMs) + " / " + Resume.time(durMs);
                c.drawText(t, r.right - Ui.pf(44), r.top + Ui.pf(132), tx);
                float x0 = r.left + Ui.pf(44);
                float x1 = r.right - Ui.pf(44);
                float y = r.bottom - Ui.pf(44);
                bar.set(x0, y, x1, y + Ui.pf(8));
                bg.setColor(0x55FFFFFF);
                c.drawRoundRect(bar, Ui.pf(4), Ui.pf(4), bg);
                float f = Math.max(0f, Math.min(1f, posMs / (float) durMs));
                bar.set(x0, y, x0 + (x1 - x0) * f, y + Ui.pf(8));
                bg.setColor(0xFFFFFFFF);
                c.drawRoundRect(bar, Ui.pf(4), Ui.pf(4), bg);
            }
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
