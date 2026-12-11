package io.tvosiptv;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Logos and posters: downloaded off the UI thread, kept in memory and on the TV (`DiskCache`), one try a day each. */
final class Images {
    interface Got {
        void got(String url, Bitmap b);
    }

    private static final LruCache<String, Bitmap> CACHE =
            new LruCache<String, Bitmap>((int) (Runtime.getRuntime().maxMemory() / 8)) {
                @Override protected int sizeOf(String key, Bitmap b) { return b.getByteCount(); }
            };
    private static final Set<String> BAD = Collections.synchronizedSet(new HashSet<String>());
    /**
     * Six downloads at once, and the newest request first: what was asked last is what's on screen, so a fast scroll
     * doesn't wait for the pictures it already left behind.
     */
    private static final ExecutorService POOL = new ThreadPoolExecutor(6, 6, 30, TimeUnit.SECONDS,
            new LinkedBlockingDeque<Runnable>() {
                @Override public boolean offer(Runnable r) {
                    return offerFirst(r);
                }
            });
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Images() {}

    static Bitmap peek(String url) {
        return CACHE.get(url);
    }

    static void load(String url, int maxW, int maxH, Got cb) {
        load(url, maxW, maxH, cb, null);
    }

    /** failed (may be null) runs on the UI thread when the picture can't be had, so a card can look elsewhere. */
    static void load(final String url, final int maxW, final int maxH, final Got cb, final Runnable failed) {
        if (BAD.contains(url) || DiskCache.isBad(url)) {
            if (failed != null) MAIN.post(failed);
            return;
        }
        POOL.execute(new Runnable() {
            @Override public void run() {
                Bitmap b = CACHE.get(url);
                if (b == null) {
                    try {
                        // On the TV first; the server is asked only for a picture never seen (or gone from the cache).
                        byte[] data = DiskCache.read(DiskCache.IMAGES, url);
                        boolean fromNet = false;
                        if (data == null) {
                            data = Http.bytes(url, 4 << 20);
                            fromNet = data != null;
                        }
                        if (data != null) {
                            BitmapFactory.Options o = new BitmapFactory.Options();
                            o.inJustDecodeBounds = true;
                            BitmapFactory.decodeByteArray(data, 0, data.length, o);
                            int s = 1;
                            while (o.outWidth / (s * 2) >= maxW && o.outHeight / (s * 2) >= maxH) s *= 2;
                            o = new BitmapFactory.Options();
                            o.inSampleSize = s;
                            b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
                            if (b != null && fromNet) DiskCache.write(DiskCache.IMAGES, url, data);
                        }
                    } catch (Exception e) {
                        b = null;
                    }
                    if (b != null) CACHE.put(url, b);
                    else {
                        BAD.add(url);
                        DiskCache.markBad(url);
                    }
                }
                if (b == null) {
                    if (failed != null) MAIN.post(failed);
                    return;
                }
                final Bitmap got = b;
                MAIN.post(new Runnable() {
                    @Override public void run() { cb.got(url, got); }
                });
            }
        });
    }
}
