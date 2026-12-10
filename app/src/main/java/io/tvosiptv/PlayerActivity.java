package io.tvosiptv;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;

import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.VideoSize;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;

import java.util.ArrayList;
import java.util.List;

/** Plays a live channel. Up and Down go to the previous and next channel of the list it was opened from. */
public class PlayerActivity extends Activity {
    private FrameLayout root;
    private SurfaceView surface;
    private ZapOverlay overlay;
    private ExoPlayer player;
    private List<Channel> list = new ArrayList<Channel>();
    private int pos;
    private int videoW, videoH;
    private float pixelRatio = 1f;
    private boolean failed;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable hideBanner = new Runnable() {
        @Override public void run() {
            overlay.showBanner(false);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Prefs.init(this);
        Ui.init(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        list = Library.zapList;
        pos = Library.zapPos;
        if (list == null || list.isEmpty() || pos < 0 || pos >= list.size()) {
            finish();
            return;
        }
        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        surface = new SurfaceView(this);
        root.addView(surface, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        overlay = new ZapOverlay(this);
        root.addView(overlay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        root.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int l, int t, int r, int bt, int ol, int ot, int or, int ob) {
                fit();
            }
        });
        setContentView(root);
    }

    @Override protected void onStart() {
        super.onStart();
        if (root == null) return;
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setUserAgent(Http.UA)
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(30000);
        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(this).setDataSourceFactory(http))
                .build();
        player.setVideoSurfaceView(surface);
        player.addListener(new Player.Listener() {
            @Override public void onVideoSizeChanged(VideoSize v) {
                if (v.width > 0 && v.height > 0) {
                    videoW = v.width;
                    videoH = v.height;
                    pixelRatio = v.pixelWidthHeightRatio > 0 ? v.pixelWidthHeightRatio : 1f;
                    fit();
                }
            }

            @Override public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_BUFFERING) overlay.setCenter("Chargement…");
                else if (!failed) overlay.setCenter(null);
            }

            @Override public void onPlayerError(PlaybackException e) {
                failed = true;
                overlay.setCenter("Cette chaîne ne répond pas. OK pour réessayer.");
            }
        });
        play(pos);
    }

    @Override protected void onStop() {
        super.onStop();
        handler.removeCallbacks(hideBanner);
        if (player != null) {
            player.release();
            player = null;
        }
    }

    private void play(int i) {
        pos = i;
        Library.zapPos = i;
        failed = false;
        Channel c = list.get(i);
        overlay.set(c.name, c.group, (i + 1) + " / " + list.size());
        overlay.setCenter(null);
        flashBanner();
        if (player == null) return;
        player.setMediaItem(MediaItem.fromUri(Library.streamUrl(c)));
        player.prepare();
        player.setPlayWhenReady(true);
    }

    private void flashBanner() {
        overlay.showBanner(true);
        handler.removeCallbacks(hideBanner);
        handler.postDelayed(hideBanner, 4000);
    }

    private void zap(int d) {
        int n = list.size();
        play(((pos + d) % n + n) % n);
    }

    /** The surface takes the video's shape: SurfaceView doesn't keep the picture's proportions by itself. */
    private void fit() {
        int cw = root.getWidth();
        int ch = root.getHeight();
        if (cw == 0 || ch == 0 || videoW == 0 || videoH == 0) return;
        float ar = videoW * pixelRatio / videoH;
        int w;
        int h;
        if (cw / (float) ch > ar) {
            h = ch;
            w = Math.round(ch * ar);
        } else {
            w = cw;
            h = Math.round(cw / ar);
        }
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) surface.getLayoutParams();
        if (lp.width != w || lp.height != h) {
            lp.width = w;
            lp.height = h;
            surface.setLayoutParams(lp);
        }
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (root == null) return super.dispatchKeyEvent(e);
        int code = e.getKeyCode();
        boolean ours = code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN
                || code == KeyEvent.KEYCODE_CHANNEL_UP || code == KeyEvent.KEYCODE_CHANNEL_DOWN
                || code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT
                || code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
        if (!ours) return super.dispatchKeyEvent(e);
        if (e.getAction() != KeyEvent.ACTION_DOWN || e.getRepeatCount() > 0) return true;
        if (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_CHANNEL_DOWN) {
            zap(-1);
        } else if (code == KeyEvent.KEYCODE_DPAD_DOWN || code == KeyEvent.KEYCODE_CHANNEL_UP) {
            zap(1);
        } else if (code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
            if (player != null) player.setPlayWhenReady(!player.getPlayWhenReady());
        } else if (failed && (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER)) {
            play(pos);
        } else if (overlay.bannerOn() && (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER)) {
            handler.removeCallbacks(hideBanner);
            overlay.showBanner(false);
        } else {
            flashBanner();
        }
        return true;
    }
}
