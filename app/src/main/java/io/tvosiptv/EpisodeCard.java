package io.tvosiptv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

/** An episode in the band at the foot of a series' page: its picture (16:9), and under it "E3 · Title". */
final class EpisodeCard extends View {
    static final int W = 330, PIC_H = 186, H = 236;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pic = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tx = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
    private final TextPaint chipTx = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final RectF chip = new RectF();
    private final Matrix m = new Matrix();
    private Bitmap bmp;
    private String title = "", badge = "";
    /** The address of the picture this card is waiting for (a recycled card ignores a late answer). */
    String wants = "";
    private CharSequence shown = "";
    private float wholeWidth;
    private long scrollFrom;

    EpisodeCard(Context c) {
        super(c);
        fill.setColor(0xFF48484A);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(Ui.pf(5));
        ring.setColor(0xFFFFFFFF);
        tx.setTextSize(Ui.pf(28));
        tx.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        chipTx.setTextSize(Ui.pf(22));
        chipTx.setColor(0xFFFFFFFF);
        chipTx.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        setFocusable(true);
        setClickable(true);
        setSoundEffectsEnabled(false);
    }

    void set(String title, String badge) {
        this.title = title;
        this.badge = badge;
        wholeWidth = tx.measureText(title);
        shown = TextUtils.ellipsize(title, tx, Ui.px(W), TextUtils.TruncateAt.END);
        scrollFrom = android.os.SystemClock.uptimeMillis();
        invalidate();
    }

    void setPicture(Bitmap b) {
        bmp = b;
        if (b == null) {
            pic.setShader(null);
        } else {
            BitmapShader sh = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            pic.setShader(sh);
            // Centre-crop into the 16:9 box.
            float bw = Ui.px(W), bh = Ui.px(PIC_H);
            float k = Math.max(bw / b.getWidth(), bh / b.getHeight());
            m.setScale(k, k);
            m.postTranslate((bw - b.getWidth() * k) / 2f, (bh - b.getHeight() * k) / 2f);
            sh.setLocalMatrix(m);
        }
        invalidate();
    }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(Ui.px(W), Ui.px(H));
    }

    @Override protected void onFocusChanged(boolean gained, int direction, Rect previous) {
        super.onFocusChanged(gained, direction, previous);
        animate().scaleX(gained ? 1.08f : 1f).scaleY(gained ? 1.08f : 1f).setDuration(120).start();
        if (gained) scrollFrom = android.os.SystemClock.uptimeMillis();
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float rad = Ui.pf(10);
        box.set(0, 0, Ui.px(W), Ui.px(PIC_H));
        c.drawRoundRect(box, rad, rad, bmp == null ? fill : pic);
        if (!badge.isEmpty()) {
            float pad = Ui.pf(12), w = chipTx.measureText(badge) + 2 * pad, h = Ui.pf(38);
            chip.set(Ui.pf(14), box.bottom - Ui.pf(14) - h, Ui.pf(14) + w, box.bottom - Ui.pf(14));
            fill.setColor(0xCC000000);
            c.drawRoundRect(chip, h / 2f, h / 2f, fill);
            fill.setColor(0xFF48484A);
            c.drawText(badge, chip.left + pad, chip.centerY() - (chipTx.descent() + chipTx.ascent()) / 2f, chipTx);
        }
        if (isFocused()) c.drawRoundRect(box, rad, rad, ring);
        tx.setColor(isFocused() ? 0xFFFFFFFF : 0xFFB8B8BC);
        float base = box.bottom + Ui.pf(38);
        if (isFocused() && wholeWidth > Ui.px(W) - Ui.pf(4)) {   // too long: slides left while focused, waits, starts again
            c.save();
            c.clipRect(0, box.bottom, Ui.px(W), getHeight());
            c.drawText(title, 0, title.length(), -slide(Ui.px(W)), base, tx);
            c.restore();
            postInvalidateOnAnimation();
        } else {
            c.drawText(shown, 0, shown.length(), 0, base, tx);
        }
    }

    private float slide(float room) {
        float travel = wholeWidth - room + Ui.pf(8);
        long dur = (long) (travel / Ui.pf(60) * 1000);
        long t = (android.os.SystemClock.uptimeMillis() - scrollFrom) % (700 + dur + 900);
        if (t < 700) return 0f;
        if (t < 700 + dur) return travel * (t - 700) / (float) Math.max(1, dur);
        return travel;
    }
}
