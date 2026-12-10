package io.tvosiptv;

import android.content.Context;

/** Sizes are written for a 1920-wide screen (1080p, as tvOS's) and scaled to the real one. */
final class Ui {
    static float k = 1f;

    private Ui() {}

    static void init(Context c) {
        int w = c.getResources().getDisplayMetrics().widthPixels;
        int h = c.getResources().getDisplayMetrics().heightPixels;
        k = Math.max(w, h) / 1920f;
    }

    static int px(float v) {
        return Math.round(v * k);
    }

    static float pf(float v) {
        return v * k;
    }
}
