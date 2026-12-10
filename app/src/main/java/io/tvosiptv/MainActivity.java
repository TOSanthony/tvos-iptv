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
        Library.load(this);
        Updates.init(this);
        root = new FrameLayout(this);
        root.setClipChildren(false);
        setContentView(root);
        if (Prefs.hasSource()) showHome(0);
        else showLogin();
    }

    @Override protected void onStart() {
        super.onStart();
        Updates.autoCheck(this);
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
}
