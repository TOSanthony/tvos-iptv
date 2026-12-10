package io.tvosiptv;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The Xtream Codes player API. */
final class Xtream {
    private Xtream() {}

    static String base(String server) {
        String s = server.trim();
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "http://" + s;
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    private static String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String api(String base, String user, String pass, String action) {
        return base + "/player_api.php?username=" + enc(user) + "&password=" + enc(pass)
                + (action == null ? "" : "&action=" + action);
    }

    /** Throws when the server refuses the account. */
    static void check(Source s) throws IOException {
        String base = base(s.server);
        try {
            JSONObject o = new JSONObject(Http.string(api(base, s.user, s.pass, null)));
            JSONObject info = o.optJSONObject("user_info");
            if (info == null || !"1".equals(info.optString("auth"))) throw new IOException("Identifiants refusés");
            String status = info.optString("status");
            if (status.length() > 0 && !status.equalsIgnoreCase("Active")) throw new IOException("Abonnement non actif");
        } catch (JSONException e) {
            throw new IOException("Ce serveur n'est pas un serveur Xtream");
        }
    }

    static List<Channel> live(Source s) throws IOException {
        String base = base(s.server);
        try {
            Map<String, String> names = new HashMap<String, String>();
            JSONArray cats = new JSONArray(Http.string(api(base, s.user, s.pass, "get_live_categories")));
            for (int i = 0; i < cats.length(); i++) {
                JSONObject c = cats.getJSONObject(i);
                names.put(c.optString("category_id"), c.optString("category_name"));
            }
            JSONArray streams = new JSONArray(Http.string(api(base, s.user, s.pass, "get_live_streams")));
            List<Channel> out = new ArrayList<Channel>(streams.length());
            String prefix = base + "/live/" + enc(s.user) + "/" + enc(s.pass) + "/";
            for (int i = 0; i < streams.length(); i++) {
                JSONObject o = streams.getJSONObject(i);
                String id = o.optString("stream_id");
                if (id.isEmpty()) continue;
                String g = names.get(o.optString("category_id"));
                if (g == null || g.isEmpty()) g = "Sans groupe";
                out.add(new Channel(o.optString("name"), g, o.optString("stream_icon"), prefix + id + ".m3u8",
                        o.optString("epg_channel_id"), 0));
            }
            return out;
        } catch (JSONException e) {
            throw new IOException("Réponse inattendue du serveur");
        }
    }
}
