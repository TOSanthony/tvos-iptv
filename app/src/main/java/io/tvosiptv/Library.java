package io.tvosiptv;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The channels, kept on the TV so the app opens at once, and read again when the person asks. */
final class Library {
    interface Done {
        /** error is null when it worked. */
        void done(String error);
    }

    /** Live channels by group, in the order the playlist lists them. */
    static volatile Map<String, List<Channel>> live = new LinkedHashMap<String, List<Channel>>();
    static volatile int total = 0;

    /** What the player zaps through: the list the person opened a channel from. */
    static List<Channel> zapList = new ArrayList<Channel>();
    static int zapPos = 0;

    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Library() {}

    private static File file(Context c) {
        return new File(c.getFilesDir(), "channels.tsv");
    }

    static void load(Context c) {
        File f = file(c);
        if (!f.exists()) return;
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"), 1 << 16);
            List<Channel> list = new ArrayList<Channel>();
            String line;
            try {
                while ((line = r.readLine()) != null) {
                    String[] p = line.split("\t", -1);
                    if (p.length < 6) continue;
                    list.add(new Channel(p[0], p[1], p[2].isEmpty() ? null : p[2], p[3], p[4], Integer.parseInt(p[5])));
                }
            } finally {
                r.close();
            }
            set(list);
        } catch (IOException e) {
            // A damaged cache is just read again from the server.
        } catch (NumberFormatException e) {
            // Same.
        }
    }

    private static String clean(String s) {
        return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }

    private static void save(Context c, List<Channel> list) throws IOException {
        File tmp = new File(c.getFilesDir(), "channels.tsv.tmp");
        BufferedWriter w = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(tmp), "UTF-8"), 1 << 16);
        try {
            for (Channel ch : list) {
                w.write(clean(ch.name) + "\t" + clean(ch.group) + "\t" + clean(ch.logo) + "\t" + clean(ch.url) + "\t"
                        + clean(ch.epgId) + "\t" + ch.kind + "\n");
            }
        } finally {
            w.close();
        }
        if (!tmp.renameTo(file(c))) throw new IOException("Écriture impossible");
    }

    private static void set(List<Channel> all) {
        LinkedHashMap<String, List<Channel>> g = new LinkedHashMap<String, List<Channel>>();
        int n = 0;
        for (Channel ch : all) {
            if (ch.kind != 0) continue;
            List<Channel> l = g.get(ch.group);
            if (l == null) {
                l = new ArrayList<Channel>();
                g.put(ch.group, l);
            }
            l.add(ch);
            n++;
        }
        total = n;
        live = g;
    }

    /** All live groups, hidden or not. */
    static List<String> groupNames() {
        return new ArrayList<String>(live.keySet());
    }

    /** The groups the person left on. */
    static List<String> visibleGroups() {
        Set<String> hidden = Prefs.hidden();
        List<String> out = new ArrayList<String>();
        for (String g : live.keySet()) if (!hidden.contains(g)) out.add(g);
        return out;
    }

    /** Every live channel of the visible groups, in order. */
    static List<Channel> visibleAll() {
        Set<String> hidden = Prefs.hidden();
        List<Channel> out = new ArrayList<Channel>();
        for (Map.Entry<String, List<Channel>> e : live.entrySet()) if (!hidden.contains(e.getKey())) out.addAll(e.getValue());
        return out;
    }

    static String streamUrl(Channel c) {
        if (Source.XTREAM.equals(Prefs.get("type", "")) && "ts".equals(Prefs.get("ext", "m3u8"))
                && c.kind == 0 && c.url.endsWith(".m3u8")) {
            return c.url.substring(0, c.url.length() - 5) + ".ts";
        }
        return c.url;
    }

    static String why(Exception e) {
        if (e instanceof UnknownHostException) return "Serveur introuvable";
        if (e instanceof SocketTimeoutException) return "Le serveur ne répond pas";
        if (e instanceof IOException && e.getMessage() != null && !e.getMessage().contains("://")
                && !e.getMessage().startsWith("Failed")) {
            return e.getMessage();
        }
        return "Connexion impossible";
    }

    /** Reads the playlist from the source off the UI thread. A source that works is kept as the TV's. */
    static void refresh(final Context ctx, final Source s, final Done cb) {
        final Context app = ctx.getApplicationContext();
        IO.execute(new Runnable() {
            @Override public void run() {
                String error = null;
                try {
                    List<Channel> list;
                    if (Source.M3U.equals(s.type)) {
                        java.io.InputStream in = Http.open(s.url.trim());
                        try {
                            list = M3u.parse(in);
                        } finally {
                            in.close();
                        }
                    } else {
                        Xtream.check(s);
                        list = Xtream.live(s);
                    }
                    if (list.isEmpty()) throw new IOException("La liste est vide");
                    save(app, list);
                    set(list);
                    s.save();
                    Prefs.setUpdated(System.currentTimeMillis());
                } catch (Exception e) {
                    error = why(e);
                }
                final String result = error;
                MAIN.post(new Runnable() {
                    @Override public void run() { cb.done(result); }
                });
            }
        });
    }
}
