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
import java.util.concurrent.Executors;

/** Channel logos: downloaded off the UI thread, kept in memory, one try each. */
final class Images {
    interface Got {
        void got(String url, Bitmap b);
    }

    private static final LruCache<String, Bitmap> CACHE =
            new LruCache<String, Bitmap>((int) (Runtime.getRuntime().maxMemory() / 8)) {
                @Override protected int sizeOf(String key, Bitmap b) { return b.getByteCount(); }
            };
    private static final Set<String> BAD = Collections.synchronizedSet(new HashSet<String>());
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Images() {}

    static Bitmap peek(String url) {
        return CACHE.get(url);
    }

    static void load(final String url, final int maxW, final int maxH, final Got cb) {
        if (BAD.contains(url)) return;
        POOL.execute(new Runnable() {
            @Override public void run() {
                Bitmap b = CACHE.get(url);
                if (b == null) {
                    try {
                        byte[] data = Http.bytes(url, 4 << 20);
                        if (data != null) {
                            BitmapFactory.Options o = new BitmapFactory.Options();
                            o.inJustDecodeBounds = true;
                            BitmapFactory.decodeByteArray(data, 0, data.length, o);
                            int s = 1;
                            while (o.outWidth / (s * 2) >= maxW && o.outHeight / (s * 2) >= maxH) s *= 2;
                            o = new BitmapFactory.Options();
                            o.inSampleSize = s;
                            b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
                        }
                    } catch (Exception e) {
                        b = null;
                    }
                    if (b != null) CACHE.put(url, b);
                    else BAD.add(url);
                }
                if (b == null) return;
                final Bitmap got = b;
                MAIN.post(new Runnable() {
                    @Override public void run() { cb.got(url, got); }
                });
            }
        });
    }
}
