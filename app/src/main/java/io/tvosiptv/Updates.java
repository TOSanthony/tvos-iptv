package io.tvosiptv;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Updates from this repository's GitHub releases. When the app opens (at most every 6 hours) and from Réglages, the
 * latest release is looked up; a newer one's TvosIPTV.apk is downloaded and checked (GitHub's size and SHA-256, a newer
 * version, the project's key), then handed on OK to Android's installer, which asks before installing.
 *
 * Only the APK the CI signs with the project's key takes releases (RELEASE_CERT is written into this file by the CI):
 * a build made on a computer, with another key, is only told that a newer version is out.
 */
final class Updates {
    interface Listener {
        /** The state changed (main thread). */
        void updateChanged();
    }

    static final String ACTION = "io.tvosiptv.UPDATE_STATUS";

    static final String IDLE = "idle", CHECKING = "checking", DOWNLOADING = "downloading", READY = "ready",
            CURRENT = "current", BUILD = "build", FAILED = "failed";

    private static final String LATEST = "https://api.github.com/repos/TOSanthony/tvos-iptv/releases/latest";
    // The only place the APK may come from: this repository's releases (github.com redirects to its download host).
    private static final String RELEASES = "https://github.com/TOSanthony/tvos-iptv/releases/download/";
    // The release key's certificate (SHA-256), put here by the CI: only APKs signed with it come in. Empty: none.
    private static final String RELEASE_CERT = "";
    private static final String ASSET = "TvosIPTV.apk";
    private static final long MAX_SIZE = 80L << 20;
    private static final long EVERY = 6 * 3600_000L;

    static volatile String state = IDLE;
    static volatile String version = "";
    static volatile boolean offline;
    static volatile Listener listener;

    private static String installed = "";
    private static Boolean releaseKey;
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Updates() {}

    // MARK: - State

    /** At start: what version this is, and whether an earlier download still waits to be installed. */
    static void init(Context c) {
        installed = installedVersion(c);
        if (haveDownload(c)) {
            state = READY;
            version = Prefs.get("upd_ver", "");
        } else {
            state = IDLE;
            version = "";
            deleteDownloads(c, null);
        }
    }

    /** A download that still waits to be installed: newer than this app, and the file is there. */
    private static boolean haveDownload(Context c) {
        String v = Prefs.get("upd_ver", "");
        String f = Prefs.get("upd_file", "");
        return !v.isEmpty() && compare(v, installed) > 0 && !f.isEmpty() && new File(dir(c), f).isFile();
    }

    private static void set(String st, String ver, boolean off) {
        state = st;
        if (ver != null) version = ver;
        offline = off;
        MAIN.post(new Runnable() {
            @Override public void run() {
                Listener l = listener;
                if (l != null) l.updateChanged();
            }
        });
    }

    /** What Réglages shows on the line. */
    static String summary() {
        if (CHECKING.equals(state)) return "Vérification…";
        if (DOWNLOADING.equals(state)) return "Téléchargement…";
        if (READY.equals(state)) return "Installer " + version;
        if (BUILD.equals(state)) return version + " disponible";
        if (FAILED.equals(state)) return offline ? "Pas de connexion" : "Échec, réessayer";
        if (CURRENT.equals(state)) return "À jour (" + installed + ")";
        return "Vérifier maintenant";
    }

    static boolean busy() {
        return CHECKING.equals(state) || DOWNLOADING.equals(state);
    }

    /** OK on the line: install what's ready, or look again. */
    static void onOk(Context c) {
        if (READY.equals(state)) install(c);
        else check(c);
    }

    /** The APK from the releases: signed with the project's key, so it can take the next one. */
    static boolean takesReleases(Context c) {
        if (RELEASE_CERT.isEmpty()) return false;
        if (releaseKey == null) {
            boolean is;
            try {
                is = RELEASE_CERT.equals(cert(c.getPackageManager().getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNATURES)));
            } catch (PackageManager.NameNotFoundException e) {
                is = false;
            }
            releaseKey = is;
        }
        return releaseKey;
    }

    /** When the app opens: looks at most every 6 hours, and only on the APK from the releases. */
    static void autoCheck(Context c) {
        if (!takesReleases(c) || busy() || READY.equals(state)) return;
        long last;
        try {
            last = Long.parseLong(Prefs.get("upd_at", "0"));
        } catch (NumberFormatException e) {
            last = 0;
        }
        if (System.currentTimeMillis() - last < EVERY) return;
        check(c);
    }

    // MARK: - Files

    /** Where downloads wait: not the cache, which Android empties first when storage runs low. */
    private static File dir(Context c) {
        return new File(c.getNoBackupFilesDir(), "update");
    }

    private static void deleteDownloads(Context c, File keep) {
        File[] files = dir(c).listFiles();
        for (int i = 0; files != null && i < files.length; i++) {
            //noinspection ResultOfMethodCallIgnored
            if (!files[i].equals(keep)) files[i].delete();
        }
    }

    static String installedVersion(Context c) {
        try {
            String v = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
            return v == null ? "" : v;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    // MARK: - Check and download

    static void check(final Context ctx) {
        if (busy()) return;
        final Context c = ctx.getApplicationContext();
        set(CHECKING, null, false);
        EXEC.execute(new Runnable() {
            @Override public void run() {
                doCheck(c);
            }
        });
    }

    private static void doCheck(Context c) {
        String v = "";
        try {
            JSONObject release = new JSONObject(get(LATEST));
            v = release.optString("tag_name").replaceFirst("^[vV]", "");
            if (v.isEmpty()) throw new IOException("la dernière release n'a pas de numéro");
            Prefs.put("upd_at", String.valueOf(System.currentTimeMillis()));
            if (compare(v, installed) <= 0) {
                set(CURRENT, installed, false);
                return;
            }
            if (!takesReleases(c)) {   // a build made on a computer: its own key
                set(BUILD, v, false);
                return;
            }
            JSONObject asset = null;
            JSONArray assets = release.optJSONArray("assets");
            for (int i = 0; assets != null && i < assets.length(); i++) {
                if (ASSET.equals(assets.getJSONObject(i).optString("name"))) asset = assets.getJSONObject(i);
            }
            if (asset == null) throw new IOException(ASSET + " n'est pas dans la release " + v);
            String url = asset.optString("browser_download_url");
            String digest = asset.optString("digest");
            long size = asset.optLong("size");
            if (!url.startsWith(RELEASES) || size <= 0 || size > MAX_SIZE) throw new IOException("fichier inattendu");
            // One name per upload: an asset replaced under the same tag is fetched again.
            String name = "TvosIPTV-" + v + "-" + Integer.toHexString((digest + size).hashCode()) + ".apk";
            File apk = new File(dir(c), name);
            if (!apk.exists()) {
                set(DOWNLOADING, v, false);
                download(url, digest, size, apk);
            }
            String wrong = misfit(c, apk);
            if (wrong != null) {
                //noinspection ResultOfMethodCallIgnored
                apk.delete();
                throw new IOException("la mise à jour " + wrong);
            }
            deleteDownloads(c, apk);
            Prefs.put("upd_ver", v);
            Prefs.put("upd_file", name);
            set(READY, v, false);
            tell(c, v);
        } catch (Exception e) {
            if (haveDownload(c)) {
                set(READY, Prefs.get("upd_ver", ""), false);   // the one downloaded before can still be installed
            } else {
                set(FAILED, v.isEmpty() ? null : v, offlineError(e));
            }
        }
    }

    private static boolean offlineError(Exception e) {
        return e instanceof java.net.UnknownHostException || e instanceof java.net.SocketException
                || e instanceof java.net.SocketTimeoutException || e instanceof javax.net.ssl.SSLException;
    }

    /** Once per version: a message on screen that one is ready. */
    private static void tell(final Context c, final String v) {
        if (v.equals(Prefs.get("upd_told", ""))) return;
        Prefs.put("upd_told", v);
        MAIN.post(new Runnable() {
            @Override public void run() {
                Toast.makeText(c, "Version " + v + " prête : Réglages > Mise à jour de l'application.", Toast.LENGTH_LONG).show();
            }
        });
    }

    /** "1.10.0" against "1.9": numbers compared one by one, missing ones as 0. */
    static int compare(String a, String b) {
        String[] x = a.split("[.\\-]");
        String[] y = b.split("[.\\-]");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? number(x[i]) : 0;
            int q = i < y.length ? number(y[i]) : 0;
            if (p != q) return p < q ? -1 : 1;
        }
        return 0;
    }

    private static int number(String s) {
        try {
            return Integer.parseInt(s.replaceAll("\\D.*", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** The APK into `to`, only if its size and SHA-256 are GitHub's ("sha256:…"). */
    private static void download(String url, String digest, long size, File to) throws Exception {
        //noinspection ResultOfMethodCallIgnored
        to.getParentFile().mkdirs();
        File part = new File(to.getPath() + ".part");
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        long total = 0;
        HttpURLConnection h = open(url);
        try {
            if (h.getResponseCode() != 200) throw new IOException("GitHub a répondu " + h.getResponseCode());
            InputStream in = h.getInputStream();
            OutputStream out = new FileOutputStream(part);
            try {
                byte[] buffer = new byte[16384];
                int n;
                while ((n = in.read(buffer)) > 0) {
                    total += n;
                    if (total > size) throw new IOException("le fichier est plus gros que prévu");
                    sha.update(buffer, 0, n);
                    out.write(buffer, 0, n);
                }
            } finally {
                out.close();
                in.close();
            }
            if (total != size || digest.startsWith("sha256:") && !digest.substring(7).equalsIgnoreCase(hex(sha.digest()))) {
                throw new IOException("le fichier ne correspond pas à la taille ou au SHA-256 de GitHub");
            }
            if (!part.renameTo(to)) throw new IOException("écriture impossible");
        } catch (Exception e) {
            //noinspection ResultOfMethodCallIgnored
            part.delete();
            throw e;
        } finally {
            h.disconnect();
        }
    }

    /**
     * Why the downloaded APK can't update this app, or null if it can: it must be this app, newer (Android refuses a
     * lower versionCode) and signed with the release key. A signature that can't be read here is left to Android's
     * installer, which refuses another key anyway.
     */
    @SuppressWarnings("deprecation")
    private static String misfit(Context c, File apk) throws PackageManager.NameNotFoundException {
        PackageManager pm = c.getPackageManager();
        PackageInfo theirs = pm.getPackageArchiveInfo(apk.getPath(), PackageManager.GET_SIGNATURES);
        PackageInfo ours = pm.getPackageInfo(c.getPackageName(), 0);
        if (theirs == null) return "est illisible";
        if (!c.getPackageName().equals(theirs.packageName)) return "est une autre application";
        String name = theirs.versionName == null ? "" : theirs.versionName;
        if (theirs.versionCode < ours.versionCode || compare(name, ours.versionName == null ? "" : ours.versionName) <= 0) {
            return "n'est pas plus récente";
        }
        String cert = cert(theirs);
        if (cert != null && !RELEASE_CERT.equals(cert)) return "n'est pas signée avec la clé du projet";
        return null;
    }

    /** The SHA-256 of a package's one signing certificate; null when there's none, or more than one. */
    @SuppressWarnings("deprecation")
    private static String cert(PackageInfo p) {
        Signature[] s = p == null ? null : p.signatures;
        if (s == null || s.length != 1) return null;
        try {
            return hex(MessageDigest.getInstance("SHA-256").digest(s[0].toByteArray()));
        } catch (java.security.NoSuchAlgorithmException e) {
            return null;
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder b = new StringBuilder();
        for (byte x : bytes) b.append(String.format("%02x", x));
        return b.toString();
    }

    // MARK: - Install

    /** Hands the downloaded APK to Android's installer, which asks first (and, the first time, to allow it). */
    static void install(final Context ctx) {
        final Context c = ctx.getApplicationContext();
        EXEC.execute(new Runnable() {
            @Override public void run() {
                doInstall(c);
            }
        });
    }

    private static void doInstall(Context c) {
        if (!READY.equals(state)) return;
        File apk = new File(dir(c), Prefs.get("upd_file", ""));
        if (!apk.isFile()) {
            doCheck(c);
            return;
        }
        PackageInstaller installer = c.getPackageManager().getPackageInstaller();
        try {
            // One at a time: a session an earlier OK left waiting goes.
            for (PackageInstaller.SessionInfo s : installer.getMySessions()) installer.abandonSession(s.getSessionId());
            PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            params.setAppPackageName(c.getPackageName());
            params.setSize(apk.length());
            int id = installer.createSession(params);
            PackageInstaller.Session session = installer.openSession(id);
            try {
                InputStream in = new FileInputStream(apk);
                OutputStream out = session.openWrite(ASSET, 0, apk.length());
                try {
                    byte[] buffer = new byte[16384];
                    int n;
                    while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
                    session.fsync(out);
                } finally {
                    out.close();
                    in.close();
                }
                Intent done = new Intent(c, UpdateReceiver.class).setAction(ACTION);
                // Mutable: the installer adds its status.
                int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                session.commit(PendingIntent.getBroadcast(c, id, done, flags).getIntentSender());
            } finally {
                session.close();
            }
        } catch (Exception e) {
            set(FAILED, null, false);
        }
    }

    /** The installer's answer (UpdateReceiver): it asks the person first, or says why it didn't install. */
    @SuppressWarnings("deprecation")
    static void status(Context c, Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            try {
                if (confirm != null) c.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (RuntimeException e) {
                set(FAILED, null, false);
            }
        } else if (status != PackageInstaller.STATUS_SUCCESS && status != PackageInstaller.STATUS_FAILURE_ABORTED) {
            // Cancelled on the installer's screen: still ready, for another try. Anything else failed.
            set(FAILED, null, false);
        }
    }

    // MARK: - HTTP

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(10000);
        h.setReadTimeout(30000);
        h.setRequestProperty("User-Agent", "tvosiptv");
        return h;
    }

    private static String get(String url) throws IOException {
        HttpURLConnection h = open(url);
        h.setRequestProperty("Accept", "application/vnd.github+json");
        try {
            if (h.getResponseCode() != 200) throw new IOException("GitHub a répondu " + h.getResponseCode());
            InputStream in = h.getInputStream();
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
                return out.toString("UTF-8");
            } finally {
                in.close();
            }
        } finally {
            h.disconnect();
        }
    }
}
