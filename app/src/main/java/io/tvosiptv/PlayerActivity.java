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

/**
 * Plays a live channel, a movie or an episode. Live: Up and Down go to the previous and next channel of the list it was
 * opened from. Movie or episode: Left and Right jump, OK pauses, it starts where the person stopped and goes on to the
 * next episode.
 */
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
    private boolean vod;
    private int ticks;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable hideBanner = new Runnable() {
        @Override public void run() {
            // Paused, the banner stays: it is what shows where you are.
            if (vod && player != null && !player.getPlayWhenReady()) return;
            overlay.showBanner(false);
        }
    };
    /** Every second while a movie plays: moves the progress bar, and every 15 s keeps the place. */
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (vod && player != null) {
                overlay.setProgress(player.getCurrentPosition(), player.getDuration());
                if (++ticks % 15 == 0) saveNow();
            }
            handler.postDelayed(this, 1000);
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
                if (state == Player.STATE_ENDED && vod) {
                    Resume.set(list.get(pos).url, -1L);
                    if (pos + 1 < list.size()) play(pos + 1);
                    else finish();
                }
            }

            @Override public void onPlayerError(PlaybackException e) {
                failed = true;
                overlay.setCenter(vod ? "Cette vidéo ne répond pas. OK pour réessayer." : "Cette chaîne ne répond pas. OK pour réessayer.");
            }
        });
        play(pos);
        handler.post(tick);
    }

    /** Keeps where the person is in a movie: back at the start under 10 s, seen after 95 %. */
    private void saveNow() {
        if (!vod || player == null || player.getMediaItemCount() == 0 || pos >= list.size()) return;
        long p = player.getCurrentPosition();
        long d = player.getDuration();
        String url = list.get(pos).url;
        if (d > 0 && p > d * 0.95) Resume.set(url, -1L);
        else Resume.set(url, p < 10000 ? 0L : p);
    }

    private void seek(long by) {
        if (player == null) return;
        long d = player.getDuration();
        long t = Math.max(0L, player.getCurrentPosition() + by);
        if (d > 0 && t > d - 1000) t = Math.max(0L, d - 1000);
        player.seekTo(t);
        overlay.setProgress(t, d);
        flashBanner();
    }

    @Override protected void onStop() {
        super.onStop();
        handler.removeCallbacks(hideBanner);
        handler.removeCallbacks(tick);
        saveNow();
        if (player != null) {
            player.release();
            player = null;
        }
    }

    private void play(int i) {
        failed = false;
        saveNow();
        pos = i;
        Library.zapPos = i;
        Channel c = list.get(i);
        vod = c.kind != 0;
        overlay.setVod(vod);
        overlay.set(c.name, c.group, vod && list.size() == 1 ? "" : (i + 1) + " / " + list.size());
        overlay.setCenter(null);
        flashBanner();
        if (player == null) return;
        long start = vod ? Math.max(0L, Resume.get(c.url)) : 0L;
        player.setMediaItem(MediaItem.fromUri(Library.streamUrl(c)), start);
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
                || code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || code == KeyEvent.KEYCODE_MEDIA_PLAY
                || code == KeyEvent.KEYCODE_MEDIA_PAUSE || code == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
                || code == KeyEvent.KEYCODE_MEDIA_REWIND;
        if (!ours) return super.dispatchKeyEvent(e);
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        if (vod) return vodKey(code, e.getRepeatCount() > 0);
        if (e.getRepeatCount() > 0) return true;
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

    /** Keys for a movie or an episode. */
    private boolean vodKey(int code, boolean repeat) {
        if (player == null) return true;
        boolean ok = code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER;
        if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_MEDIA_REWIND) {
            seek(repeat ? -30000L : -10000L);
        } else if (code == KeyEvent.KEYCODE_DPAD_RIGHT || code == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD) {
            seek(repeat ? 30000L : 10000L);
        } else if (repeat) {
            return true;
        } else if (failed && ok) {
            play(pos);
        } else if (ok || code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
            player.setPlayWhenReady(!player.getPlayWhenReady());
            flashBanner();
        } else if (code == KeyEvent.KEYCODE_MEDIA_PLAY) {
            player.setPlayWhenReady(true);
            flashBanner();
        } else if (code == KeyEvent.KEYCODE_MEDIA_PAUSE) {
            player.setPlayWhenReady(false);
            flashBanner();
        } else {
            flashBanner();
        }
        return true;
    }
}
