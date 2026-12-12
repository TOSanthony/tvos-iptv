package io.tvosiptv;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

public class MainActivity extends Activity {
    /** A screen that uses the Back key itself. */
    interface Back {
        boolean onBack();
    }

    private FrameLayout root;
    private View screen;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Prefs.init(this);
        Ui.init(this);
        Look.apply(this);
        Library.init(this);
        ChannelCard.T = Epg.on() ? 78 : 46;
        Updates.init(this);
        root = new FrameLayout(this);
        root.setClipChildren(false);
        setContentView(root);
        getWindow().getDecorView().setSoundEffectsEnabled(false);   // no Android navigation sounds
        if (!Prefs.hasSource()) {
            showLogin();
        } else if (Library.ready) {
            showHome(0);
        } else {
            // The saved playlist can be long: it is read off the UI thread, and the home screen is built when it is in.
            android.widget.TextView wait = new android.widget.TextView(this);
            wait.setText("Chargement…");
            wait.setTextColor(Look.sub());
            wait.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.pf(32));
            wait.setGravity(android.view.Gravity.CENTER);
            root.setBackgroundColor(Look.bg());
            root.addView(wait, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            final MainActivity me = this;
            Library.background(new Runnable() {
                @Override public void run() {
                    Library.load(me);
                    Library.ui(new Runnable() {
                        @Override public void run() {
                            if (!isDestroyed() && screen == null) showHome(0);
                        }
                    });
                }
            });
        }
    }

    @Override protected void onStart() {
        super.onStart();
        Updates.autoCheck(this);
        Epg.start(this);
        Epg.freshen(this);
        if (screen instanceof HomeScreen) ((HomeScreen) screen).refreshHome();
    }

    void showHome(int tab) {
        Look.apply(this);
        setScreen(new HomeScreen(this, tab));
    }

    void showLogin() {
        Look.apply(this);
        setScreen(new LoginScreen(this));
    }

    private void setScreen(View v) {
        root.removeAllViews();
        root.setBackgroundColor(Look.bg());
        screen = v;
        root.addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    @Override public void onBackPressed() {
        if (screen instanceof Back && ((Back) screen).onBack()) return;
        super.onBackPressed();
    }

    @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) {
        return super.dispatchKeyEvent(e) || Quiet.nav(this, e);
    }
}
