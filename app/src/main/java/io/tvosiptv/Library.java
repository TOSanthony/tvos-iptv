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
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The channels, kept on the TV so the app opens at once, and read again when the person asks. */
final class Library {
    interface Done {
        /** error is null when it worked. */
        void done(String error);
    }

    /** Live channels by group, in the order the playlist lists them. */
    static volatile Map<String, List<Channel>> live = new LinkedHashMap<String, List<Channel>>();
    static volatile int total = 0;
    /** The saved playlist was read (or there is none): the screens can be built. */
    static volatile boolean ready = false;
    /** Movies and series by category, as the playlist lists them. */
    static volatile Map<String, List<Channel>> movies = new LinkedHashMap<String, List<Channel>>();
    static volatile Map<String, List<Channel>> shows = new LinkedHashMap<String, List<Channel>>();
    /** The episodes of a series made from an M3U list, by the series' key ("mseries:" address). */
    static volatile Map<String, List<Episode>> episodes = new HashMap<String, List<Episode>>();

    /** Every group name of TV, Films, Séries, hidden or not: the lists in Réglages show them all. */
    private static volatile List<String> names0 = new ArrayList<String>();
    private static volatile List<String> names1 = new ArrayList<String>();
    private static volatile List<String> names2 = new ArrayList<String>();
    /** Called on the UI thread when the lists were rebuilt (a group hidden or shown). */
    static volatile Runnable changed;

    /** The movie or series whose page is open. */
    static Channel detail;

    /** What the player zaps through: the list the person opened a channel from. */
    static List<Channel> zapList = new ArrayList<Channel>();
    static int zapPos = 0;

    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final ExecutorService FETCH = Executors.newFixedThreadPool(2);
    /** "Show name S01E02 Title" in an M3U list. */
    private static final Pattern SXE = Pattern.compile("^(.*?)[\\s._-]*[Ss](\\d{1,3})\\s*[Ee](\\d{1,4})\\b[\\s._:-]*(.*)$");
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Library() {}

    private static File file(Context c) {
        return new File(c.getFilesDir(), "channels.tsv");
    }

    static void load(Context c) {
        File f = file(c);
        if (!f.exists()) {
            ready = true;
            return;
        }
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
            ready = true;
        } catch (IOException e) {
            // A damaged cache is just read again from the server.
        } catch (NumberFormatException e) {
            // Same.
        }
        ready = true;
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

    private static void add(Map<String, List<Channel>> m, Channel ch) {
        List<Channel> l = m.get(ch.group);
        if (l == null) {
            l = new ArrayList<Channel>();
            m.put(ch.group, l);
        }
        l.add(ch);
    }

    private static void set(List<Channel> all) {
        LinkedHashMap<String, List<Channel>> g = new LinkedHashMap<String, List<Channel>>();
        LinkedHashMap<String, List<Channel>> mv = new LinkedHashMap<String, List<Channel>>();
        LinkedHashMap<String, List<Channel>> sh = new LinkedHashMap<String, List<Channel>>();
        HashMap<String, List<Episode>> eps = new HashMap<String, List<Episode>>();
        // A group the person hides is ignored here: its channels are not kept, so its pictures are never asked for.
        Set<String> h0 = Prefs.hidden(0);
        Set<String> h1 = Prefs.hidden(1);
        Set<String> h2 = Prefs.hidden(2);
        java.util.LinkedHashSet<String> n0 = new java.util.LinkedHashSet<String>();
        java.util.LinkedHashSet<String> n1 = new java.util.LinkedHashSet<String>();
        java.util.LinkedHashSet<String> n2 = new java.util.LinkedHashSet<String>();
        int n = 0;
        for (Channel ch : all) {
            if (ch.kind == 0) {
                n0.add(ch.group);
                if (h0.contains(ch.group)) continue;
                add(g, ch);
                n++;
            } else if (ch.kind == 1) {
                n1.add(ch.group);
                if (h1.contains(ch.group)) continue;
                add(mv, ch);
            } else {
                n2.add(ch.group);
                if (h2.contains(ch.group)) continue;
                if (ch.url.startsWith("series:")) {
                    add(sh, ch);
                    continue;
                }
                // An M3U list gives every episode as its own entry: gather them by series.
                String series = ch.name == null ? "" : ch.name.trim();
                int season = 1;
                int num = 1;
                String title = "";
                Matcher m = SXE.matcher(series);
                if (m.matches() && !m.group(1).trim().isEmpty()) {
                    series = m.group(1).trim();
                    season = Integer.parseInt(m.group(2));
                    num = Integer.parseInt(m.group(3));
                    title = m.group(4).trim();
                }
                String key = "mseries:" + ch.group + "\u0001" + series;
                List<Episode> l = eps.get(key);
                if (l == null) {
                    l = new ArrayList<Episode>();
                    eps.put(key, l);
                    add(sh, new Channel(series, ch.group, ch.logo, key, "", 2));
                }
                l.add(new Episode(season, num, title, ch.url, ""));
            }
        }
        names0 = new ArrayList<String>(n0);
        names1 = new ArrayList<String>(n1);
        names2 = new ArrayList<String>(n2);
        for (List<Episode> l : eps.values()) {
            Collections.sort(l, new Comparator<Episode>() {
                @Override public int compare(Episode a, Episode b) {
                    return a.season != b.season ? (a.season < b.season ? -1 : 1) : (a.number < b.number ? -1 : a.number > b.number ? 1 : 0);
                }
            });
        }
        total = n;
        live = g;
        movies = mv;
        shows = sh;
        episodes = eps;
    }

    /** Builds the lists again from the saved playlist (after a group was hidden or shown), off the UI thread. */
    static void reapply(Context ctx) {
        final Context app = ctx.getApplicationContext();
        IO.execute(new Runnable() {
            @Override public void run() {
                load(app);
                MAIN.post(new Runnable() {
                    @Override public void run() {
                        Runnable r = changed;
                        if (r != null) r.run();
                    }
                });
            }
        });
    }

    /** Work that must not wait behind a playlist download: a page's details. */
    static void background(Runnable r) {
        FETCH.execute(r);
    }

    static void ui(Runnable r) {
        MAIN.post(r);
    }

    /** The groups of TV (0), Films (1) or Séries (2), hidden or not. */
    static List<String> groupNames(int kind) {
        return new ArrayList<String>(kind == 0 ? names0 : kind == 1 ? names1 : names2);
    }

    /** All live groups, hidden or not. */
    static List<String> groupNames() {
        return new ArrayList<String>(live.keySet());
    }

    /** The groups the person left on. */
    static List<String> visibleGroups() {
        Set<String> hidden = Prefs.hidden(0);
        List<String> out = new ArrayList<String>();
        for (String g : live.keySet()) if (!hidden.contains(g)) out.add(g);
        return out;
    }

    /** Every live channel of the visible groups, in order. */
    static List<Channel> visibleAll() {
        Set<String> hidden = Prefs.hidden(0);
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
                        // A subscription without films or series, or a server that fails there, still gives its channels.
                        try {
                            list.addAll(Xtream.movies(s));
                        } catch (Exception e) {
                            // Skipped.
                        }
                        try {
                            list.addAll(Xtream.shows(s));
                        } catch (Exception e) {
                            // Skipped.
                        }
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
