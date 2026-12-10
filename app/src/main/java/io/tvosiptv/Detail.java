package io.tvosiptv;

import java.util.ArrayList;
import java.util.List;

/** What a movie or a series says about itself, read when its page opens. */
final class Detail {
    String plot = "";
    /** Year, genre, length, rating: one line. */
    String meta = "";
    final List<Episode> episodes = new ArrayList<Episode>();
}
