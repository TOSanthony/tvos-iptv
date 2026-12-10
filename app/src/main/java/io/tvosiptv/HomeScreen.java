package io.tvosiptv;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The home screen: the logo, the tab capsule at the top, and the tab's pane below. */
final class HomeScreen extends FrameLayout implements MainActivity.Back {
    private static final String[] NAMES = {"TV", "Films", "Séries", "Réglages"};

    private final MainActivity act;
    private final LinearLayout bar;
    private final PillView[] tabs = new PillView[NAMES.length];
    private final Pane[] panes = new Pane[NAMES.length];
    private final FrameLayout content;
    private int tab = -1;

    HomeScreen(MainActivity a, int start) {
        super(a);
        act = a;
        setClipChildren(false);

        TextView logo = new TextView(a);
        logo.setText("IPTV");
        logo.setTextColor(Look.text());
        logo.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.pf(48));
        logo.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.LEFT);
        lp.leftMargin = Ui.px(90);
        lp.topMargin = Ui.px(38);
        addView(logo, lp);

        bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setClipChildren(false);
        GradientDrawable cap = new GradientDrawable();
        cap.setCornerRadius(Ui.pf(40));
        cap.setColor(Look.capsule());
        bar.setBackground(cap);
        int pad = Ui.px(6);
        bar.setPadding(pad, pad, pad, pad);
        for (int i = 0; i < NAMES.length; i++) {
            final int idx = i;
            PillView p = new PillView(a, NAMES[i], 29);
            p.setId(View.generateViewId());
            p.focusListener = new PillView.FocusListener() {
                @Override public void focused(PillView v) {
                    show(idx);
                }
            };
            p.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    show(idx);
                }
            });
            tabs[i] = p;
            bar.addView(p, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.px(64)));
        }
        LayoutParams bp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        bp.topMargin = Ui.px(32);
        addView(bar, bp);

        content = new FrameLayout(a);
        content.setClipChildren(false);
        LayoutParams cp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        cp.topMargin = Ui.px(140);
        addView(content, cp);

        show(start);
        final int first = start;
        post(new Runnable() {
            @Override public void run() {
                tabs[first].requestFocus();
            }
        });
    }

    private Pane pane(int i) {
        if (panes[i] == null) {
            if (i == 0) panes[i] = new LiveScreen(act);
            else if (i == 1) panes[i] = new NoticePane(act, "Films", "Les films et les séries arrivent à la prochaine étape.");
            else if (i == 2) panes[i] = new NoticePane(act, "Séries", "Les films et les séries arrivent à la prochaine étape.");
            else panes[i] = new SettingsScreen(act);
        }
        return panes[i];
    }

    private void show(int i) {
        if (i == tab) return;
        tab = i;
        for (int j = 0; j < tabs.length; j++) tabs[j].setOn(j == i);
        content.removeAllViews();
        Pane p = pane(i);
        content.addView(p, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        p.onShow();
    }

    /** Up from the content goes back to the tab that's showing, not the nearest one. */
    @Override public View focusSearch(View focused, int direction) {
        View next = super.focusSearch(focused, direction);
        if (direction == View.FOCUS_UP && next != null && next.getParent() == bar && focused != null
                && focused.getParent() != bar) {
            return tabs[tab];
        }
        return next;
    }

    @Override public boolean onBack() {
        Pane p = panes[tab];
        if (p != null && p.onBack()) return true;
        View f = findFocus();
        if (f != null && f.getParent() != bar) {
            tabs[tab].requestFocus();
            return true;
        }
        return false;
    }
}
