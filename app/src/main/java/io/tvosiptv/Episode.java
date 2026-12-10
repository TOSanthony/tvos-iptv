package io.tvosiptv;

/** One episode of a series. */
final class Episode {
    final int season;
    final int number;
    final String title;
    final String url;
    final String plot;

    Episode(int season, int number, String title, String url, String plot) {
        this.season = season;
        this.number = number;
        this.title = title;
        this.url = url;
        this.plot = plot;
    }

    /** "S1 E3 · Title". */
    String label() {
        String t = title == null ? "" : title.trim();
        return "S" + season + " E" + number + (t.isEmpty() ? "" : " · " + t);
    }
}
