package io.tvosiptv;

import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A tab that has nothing to show yet. */
final class NoticePane extends Pane {
    NoticePane(Context c, String head, String text) {
        super(c);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView h = new TextView(c);
        h.setText(head);
        h.setTextColor(Look.text());
        h.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.pf(56));
        h.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        TextView t = new TextView(c);
        t.setText(text);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(Look.sub());
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.pf(32));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.px(1000), LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.px(16);
        col.addView(h);
        col.addView(t, lp);
        LayoutParams cp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        cp.bottomMargin = Ui.px(140);
        addView(col, cp);
    }
}
