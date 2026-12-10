package io.tvosiptv;

import android.content.Context;
import android.widget.FrameLayout;

/** What a tab shows. */
abstract class Pane extends FrameLayout {
    Pane(Context c) {
        super(c);
        setClipChildren(false);
        setClipToPadding(false);
    }

    /** True when the pane used the Back key (it closed something). */
    boolean onBack() {
        return false;
    }

    /** Each time the tab comes up. */
    void onShow() {}
}
