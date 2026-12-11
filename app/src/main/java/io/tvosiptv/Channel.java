package io.tvosiptv;

/** One entry of the playlist. kind: 0 live, 1 movie, 2 series. */
final class Channel {
    final String name;
    final String group;
    final String logo;
    final String url;
    final String epgId;
    final int kind;
    /** The summary and the one-line info (year, genre, rating) the list gave, "" when none. */
    final String plot;
    final String info;
    private volatile String lower;

    Channel(String name, String group, String logo, String url, String epgId, int kind) {
        this(name, group, logo, url, epgId, kind, "", "");
    }

    Channel(String name, String group, String logo, String url, String epgId, int kind, String plot, String info) {
        this.plot = plot == null ? "" : plot;
        this.info = info == null ? "" : info;
        this.name = name;
        this.group = group;
        this.logo = logo;
        this.url = url;
        this.epgId = epgId;
        this.kind = kind;
    }

    /** The name in lower case, made once (the search looks at every film and series on each key). */
    String lower() {
        String l = lower;
        if (l == null) {
            l = (name == null ? "" : name).toLowerCase(java.util.Locale.ROOT);
            lower = l;
        }
        return l;
    }
}
