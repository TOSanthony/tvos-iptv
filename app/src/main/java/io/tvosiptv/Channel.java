package io.tvosiptv;

/** One entry of the playlist. kind: 0 live, 1 movie, 2 series. */
final class Channel {
    final String name;
    final String group;
    final String logo;
    final String url;
    final String epgId;
    final int kind;

    Channel(String name, String group, String logo, String url, String epgId, int kind) {
        this.name = name;
        this.group = group;
        this.logo = logo;
        this.url = url;
        this.epgId = epgId;
        this.kind = kind;
    }
}
