package io.tvosiptv;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * The page of a movie (poster, summary, Lecture / Reprendre) or of a series (poster, summary, seasons, episodes).
 * What it shows is read from the server when it opens, off the UI thread.
 */
public class DetailActivity extends Activity {
    private Channel ch;
    private Source src;
    private boolean series;
    private TextView plotView;
    private ScrollText moviePlot;
    private TextView metaView;
    private PanelButton play;
    private PanelButton again;
    private PanelButton trailerBtn;
    private String trailer = "";
    private PanelButton trailerBtn;
    private String trailer = "";
    private RecyclerView seasonsRv;
    private RecyclerView epsRv;
    private final List<Episode> all = new ArrayList<Episode>();
    private final List<Integer> seasonNums = new ArrayList<Integer>();
    private List<Episode> cur = new ArrayList<Episode>();
    private int season = -1;
    private android.widget.ImageView backdropView;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Prefs.init(this);
        Ui.init(this);
        Look.apply(this);
        ch = Library.detail;
        if (ch == null) {
            finish();
            return;
        }
        src = Source.fromPrefs();
        series = ch.kind == 2;

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Look.bg());
        root.setClipChildren(false);
        if (!series) {
            buildMovieScreen(root);
            setContentView(root);
            getWindow().getDecorView().setSoundEffectsEnabled(false);   // no Android navigation sounds
            metaView.setText(ch.info);
            setPlot(ch.plot);
            load();
            return;
        }

        PosterCard poster = new PosterCard(this, 330, 495, false);
        poster.bind(ch);
        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(Ui.px(330), Ui.px(495));
        pp.leftMargin = Ui.px(90);
        pp.topMargin = Ui.px(90);
        root.addView(poster, pp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setClipChildren(false);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        cp.leftMargin = Ui.px(480);
        cp.topMargin = Ui.px(80);
        cp.rightMargin = Ui.px(90);
        cp.bottomMargin = Ui.px(30);
        root.addView(col, cp);

        TextView title = new TextView(this);
        title.setText(ch.name);
        title.setTextColor(Look.text());
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.pf(58));
        title.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(title, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        metaView = new TextView(this);
        metaView.setTextColor(Look.sub());
        metaView.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.pf(30));
        metaView.setSingleLine(true);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mp.topMargin = Ui.px(10);
        col.addView(metaView, mp);

        plotView = new TextView(this);
        plotView.setTextColor(Look.text());
        plotView.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.pf(30));
        plotView.setMaxLines(series ? 3 : 7);
        plotView.setEllipsize(TextUtils.TruncateAt.END);
        plotView.setLineSpacing(Ui.pf(6), 1f);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pl.topMargin = Ui.px(20);
        col.addView(plotView, pl);

        buildSeries(col);

        setContentView(root);
        getWindow().getDecorView().setSoundEffectsEnabled(false);   // no Android navigation sounds
        // The list already gave a summary and a line of info: shown at once, the server completes them.
        metaView.setText(ch.info);
        setPlot(ch.plot);
        load();
    }

    /** A film's page, as tvOS's info panel: its backdrop full screen, a panel at the bottom (poster, summary, buttons). */
    private void buildMovieScreen(FrameLayout root) {
        root.setBackgroundColor(0xFF000000);
        backdropView = new android.widget.ImageView(this);
        backdropView.setScaleType(android.widget.ImageView.ScaleType.FIT_XY);   // edge to edge, never zoomed or cropped
        root.addView(backdropView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View panel = new View(this);
        android.graphics.drawable.GradientDrawable pd = new android.graphics.drawable.GradientDrawable();
        pd.setColor(0xCC101010);
        pd.setCornerRadius(Ui.pf(36));
        panel.setBackground(pd);
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.px(245), Gravity.BOTTOM);
        pl.leftMargin = Ui.px(80);
        pl.rightMargin = Ui.px(80);
        pl.bottomMargin = Ui.px(60);
        root.addView(panel, pl);

        // The poster, whole, in the 367 x 206 box.
        android.widget.ImageView pic = new android.widget.ImageView(this);
        pic.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams ppic = new FrameLayout.LayoutParams(Ui.px(175), Ui.px(206), Gravity.BOTTOM | Gravity.LEFT);
        ppic.leftMargin = Ui.px(111);   // centred between the panel's edge (80) and the text (317)
        ppic.bottomMargin = Ui.px(80);
        root.addView(pic, ppic);
        if (ch.logo != null && ch.logo.startsWith("http")) {
            android.graphics.Bitmap have = Images.peek(ch.logo);
            if (have != null) {
                pic.setImageBitmap(have);
            } else {
                final android.widget.ImageView target = pic;
                Images.load(ch.logo, 400, 600, new Images.Got() {
                    @Override public void got(String u, android.graphics.Bitmap b) {
                        if (!isDestroyed()) target.setImageBitmap(b);
                    }
                });
            }
        }

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setClipChildren(false);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(Ui.px(1050), Ui.px(205), Gravity.BOTTOM | Gravity.LEFT);
        cp.leftMargin = Ui.px(317);
        cp.bottomMargin = Ui.px(80);
        root.addView(col, cp);

        TextView title = new TextView(this);
        title.setText(ch.name);
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.pf(32));
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(title, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        moviePlot = new ScrollText(this, 25, 0xFFB8B8BC, 5);
        LinearLayout.LayoutParams pv = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.px(100));
        pv.topMargin = Ui.px(6);
        col.addView(moviePlot, pv);

        metaView = new TextView(this);
        metaView.setTextColor(0xFFFFFFFF);
        metaView.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.pf(24));
        metaView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        metaView.setMaxLines(2);
        metaView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams mv = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mv.topMargin = Ui.px(12);
        col.addView(metaView, mv);

        // The buttons, on the right of the panel: Lecture, and under it Reprendre where the person stopped.
        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.VERTICAL);
        buttons.setGravity(Gravity.CENTER);
        buttons.setClipChildren(false);
        play = new PanelButton(this, "Lecture");
        again = new PanelButton(this, "Reprendre");
        play.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Resume.set(ch.url, 0L);
                playMovie();
            }
        });
        again.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                playMovie();
            }
        });
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        b1.bottomMargin = Ui.px(34);
        // Reprendre (where the person stopped) on top when there is one, Lecture under it.
        buttons.addView(again, b1);
        buttons.addView(play, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        trailerBtn = new PanelButton(this, "Bande-annonce");
        trailerBtn.setVisibility(View.GONE);
        trailerBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                openTrailer();
            }
        });
        LinearLayout.LayoutParams b3 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        b3.topMargin = Ui.px(34);
        buttons.addView(trailerBtn, b3);
        // The trailer (YouTube's app opens it), under Lecture, for a film never watched.
        trailerBtn = new PanelButton(this, "Bande-annonce");
        trailerBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(trailer)));
                } catch (Exception e) {
                    android.widget.Toast.makeText(DetailActivity.this, "Aucune application YouTube sur cette TV", android.widget.Toast.LENGTH_LONG).show();
                }
            }
        });
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tl.topMargin = Ui.px(34);
        buttons.addView(trailerBtn, tl);
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(Ui.px(400), Ui.px(245), Gravity.BOTTOM | Gravity.RIGHT);
        bl.rightMargin = Ui.px(105);
        bl.bottomMargin = Ui.px(60);
        root.addView(buttons, bl);
        labels();
        play.post(new Runnable() {
            @Override public void run() {
                (again.getVisibility() == View.VISIBLE ? again : play).requestFocus();
            }
        });
    }

    private void buildSeries(LinearLayout col) {
        seasonsRv = new RecyclerView(this);
        seasonsRv.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        seasonsRv.setClipToPadding(false);
        seasonsRv.setClipChildren(false);
        seasonsRv.setItemAnimator(null);
        seasonsRv.setFocusable(false);
        seasonsRv.setPadding(Ui.px(6), Ui.px(8), Ui.px(6), Ui.px(8));
        seasonsRv.addItemDecoration(new RecyclerView.ItemDecoration() {
            @Override public void getItemOffsets(Rect out, View v, RecyclerView p, RecyclerView.State s) {
                out.set(0, 0, Ui.px(16), 0);
            }
        });
        seasonsRv.setAdapter(new SeasonAdapter());
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.px(84));
        sp.topMargin = Ui.px(20);
        col.addView(seasonsRv, sp);

        epsRv = new RecyclerView(this);
        epsRv.setLayoutManager(new LinearLayoutManager(this));
        epsRv.setClipToPadding(false);
        // Clipped to its own bounds (by the box around it too): scrolled up, the rows must not slide over the seasons.
        epsRv.setClipChildren(true);
        epsRv.setItemAnimator(null);
        epsRv.setFocusable(false);
        epsRv.setPadding(0, Ui.px(10), 0, Ui.px(40));
        epsRv.addItemDecoration(new RecyclerView.ItemDecoration() {
            @Override public void getItemOffsets(Rect out, View v, RecyclerView p, RecyclerView.State s) {
                out.set(0, 0, 0, Ui.px(14));
            }
        });
        epsRv.setAdapter(new EpisodeAdapter());
        FrameLayout epsBox = new FrameLayout(this);
        epsBox.setClipChildren(true);
        epsBox.addView(epsRv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        col.addView(epsBox, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    /** Reads the summary (and the episodes) from the server, or from the M3U list already read. */
    private void load() {
        if (series) {
            if (ch.url.startsWith("mseries:")) {
                Library.background(new Runnable() {
                    @Override public void run() {
                        final Detail d = new Detail();
                        d.episodes.addAll(Library.episodesOf(ch.url));
                        Library.ui(new Runnable() {
                            @Override public void run() {
                                if (!isDestroyed()) loaded(d, null);
                            }
                        });
                    }
                });
                return;
            }
            final String id = ch.url.startsWith("series:") ? ch.url.substring(7) : "";
            Library.background(new Runnable() {
                @Override public void run() {
                    Detail d = null;
                    String err = null;
                    try {
                        d = Xtream.seriesInfo(src, id);
                    } catch (Exception e) {
                        err = Library.why(e);
                    }
                    final Detail dd = d;
                    final String ee = err;
                    Library.ui(new Runnable() {
                        @Override public void run() {
                            if (!isDestroyed()) loaded(dd, ee);
                        }
                    });
                }
            });
        } else if (Source.XTREAM.equals(src.type)) {
            Library.background(new Runnable() {
                @Override public void run() {
                    Detail d = null;
                    try {
                        d = Xtream.movieInfo(src, Xtream.idOf(ch.url));
                    } catch (Exception e) {
                        // A movie plays without its summary.
                    }
                    final Detail dd = d;
                    Library.ui(new Runnable() {
                        @Override public void run() {
                            if (!isDestroyed() && dd != null) loaded(dd, null);
                        }
                    });
                }
            });
        }
    }

    /** A page with no summary from the provider takes TMDB's, when the person gave a key. */
    /** Opens the trailer in the YouTube app of the TV (the app plays no YouTube video itself). */
    private void openTrailer() {
        String t = trailer.trim();
        String web = t.startsWith("http") ? t : "https://www.youtube.com/watch?v=" + t;
        String id = t;
        int at = t.indexOf("v=");
        if (at >= 0) id = t.substring(at + 2).split("[&#]")[0];
        else if (t.contains("youtu.be/")) id = t.substring(t.indexOf("youtu.be/") + 9).split("[?&#]")[0];
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("vnd.youtube:" + id)));
        } catch (Exception e) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(web)));
            } catch (Exception e2) {
                android.widget.Toast.makeText(this, "YouTube n'est pas installé sur cette TV", android.widget.Toast.LENGTH_LONG).show();
            }
        }
    }

    private void setPlot(CharSequence t) {
        if (moviePlot != null) moviePlot.setText(t.toString());
        else plotView.setText(t);
    }

    private CharSequence plotText() {
        return moviePlot != null ? moviePlot.getText() : plotView.getText();
    }

    private void tmdbPlot() {
        if (!Tmdb.on()) return;
        Tmdb.find(ch, new Tmdb.Cb() {
            @Override public void got(String poster, String overview) {
                if (!isDestroyed() && !overview.isEmpty() && plotText().length() == 0) setPlot(overview);
            }
        });
    }

    private void loaded(Detail d, String err) {
        if (d == null) {
            setPlot("Impossible de lire les épisodes (" + err + ").");
            return;
        }
        // What the server says now, else what the list already gave.
        String plot = d.plot.isEmpty() ? ch.plot : d.plot;
        metaView.setText(d.meta.isEmpty() ? ch.info : d.meta);
        setPlot(plot);
        if (backdropView != null) {
            trailer = d.trailer;
            labels();
        }
        if (backdropView != null) {
            trailer = d.trailer;
            labels();
        }
        if (backdropView != null && !d.backdrop.isEmpty()) {
            Images.wide(d.backdrop, new Images.Got() {
                @Override public void got(String u, android.graphics.Bitmap b) {
                    if (!isDestroyed()) backdropView.setImageBitmap(b);
                }
            });
        }
        if (plot.isEmpty()) tmdbPlot();
        if (!series) return;
        all.clear();
        all.addAll(d.episodes);
        if (all.isEmpty()) {
            if (d.plot.isEmpty()) setPlot("Aucun épisode trouvé.");
            return;
        }
        seasonNums.clear();
        for (Episode e : all) if (!seasonNums.contains(e.season)) seasonNums.add(e.season);
        Episode start = startEpisode();
        season = start.season;
        seasonsRv.getAdapter().notifyDataSetChanged();
        showSeason(season);
        final int at = cur.indexOf(start);
        epsRv.scrollToPosition(Math.max(0, at));
        epsRv.postDelayed(new Runnable() {
            @Override public void run() {
                RecyclerView.ViewHolder h = epsRv.findViewHolderForAdapterPosition(Math.max(0, at));
                if (h != null) h.itemView.requestFocus();
                else epsRv.requestFocus();
            }
        }, 200);
    }

    /** The one begun and not finished, else the first not seen, else the first. */
    private Episode startEpisode() {
        for (Episode e : all) if (Resume.get(e.url) > 0) return e;
        for (Episode e : all) if (Resume.get(e.url) >= 0) return e;
        return all.get(0);
    }

    private void showSeason(int s) {
        season = s;
        cur = new ArrayList<Episode>();
        for (Episode e : all) if (e.season == s) cur.add(e);
        epsRv.getAdapter().notifyDataSetChanged();
        for (int i = 0; i < seasonsRv.getChildCount(); i++) {
            View v = seasonsRv.getChildAt(i);
            int p = seasonsRv.getChildAdapterPosition(v);
            if (p >= 0 && p < seasonNums.size()) ((PillView) v).setOn(seasonNums.get(p) == s);
        }
    }

    @Override protected void onStart() {
        super.onStart();
        if (ch == null) return;
        // Back from the player: where the person stopped has moved.
        if (series) {
            if (!cur.isEmpty()) epsRv.getAdapter().notifyItemRangeChanged(0, cur.size());
        } else {
            labels();
        }
    }

    private void labels() {
        long r = Resume.get(ch.url);
        if (backdropView != null) {
            // The page of a film: Lecture from the start, and under it Reprendre where the person stopped.
            play.setLabel(r < 0 ? "Revoir" : "Lecture");
            again.setLabel("Reprendre à " + Resume.time(Math.max(0L, r)));
            again.setVisibility(r > 0 ? View.VISIBLE : View.GONE);
            // A film not started yet offers its trailer under Lecture.
            trailerBtn.setVisibility(r == 0 && !trailer.isEmpty() ? View.VISIBLE : View.GONE);
            return;
        }
        play.setLabel(r > 0 ? "Reprendre à " + Resume.time(r) : r < 0 ? "Revoir" : "Lecture");
        again.setVisibility(r > 0 ? View.VISIBLE : View.GONE);
    }

    private void playMovie() {
        List<Channel> one = new ArrayList<Channel>();
        one.add(ch);
        Library.zapList = one;
        Library.zapPos = 0;
        startActivity(new Intent(this, PlayerActivity.class));
    }

    /** The player goes on to the next episode by itself, so it gets the whole series in order. */
    private void playEpisode(Episode e) {
        List<Channel> z = new ArrayList<Channel>();
        int idx = 0;
        for (int i = 0; i < all.size(); i++) {
            Episode x = all.get(i);
            if (x == e) idx = i;
            z.add(new Channel(x.label(), ch.name, ch.logo, x.url, "", 2));
        }
        Library.zapList = z;
        Library.zapPos = idx;
        startActivity(new Intent(this, PlayerActivity.class));
    }

    private final class SeasonAdapter extends RecyclerView.Adapter<SeasonAdapter.VH> {
        final class VH extends RecyclerView.ViewHolder {
            final PillView pill;

            VH(PillView p) {
                super(p);
                pill = p;
            }
        }

        @Override public VH onCreateViewHolder(ViewGroup parent, int type) {
            Context c = parent.getContext();
            PillView p = new PillView(c, "", 28);
            p.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.px(64)));
            return new VH(p);
        }

        @Override public void onBindViewHolder(final VH h, int pos) {
            final int num = seasonNums.get(pos);
            h.pill.setLabel("Saison " + num);
            h.pill.setOn(num == season);
            h.pill.focusListener = new PillView.FocusListener() {
                @Override public void focused(PillView v) {
                    if (num != season) showSeason(num);
                }
            };
        }

        @Override public int getItemCount() {
            return seasonNums.size();
        }
    }

    private final class EpisodeAdapter extends RecyclerView.Adapter<EpisodeAdapter.VH> {
        final class VH extends RecyclerView.ViewHolder {
            final RowView row;

            VH(RowView r) {
                super(r);
                row = r;
            }
        }

        @Override public VH onCreateViewHolder(ViewGroup parent, int type) {
            RowView r = new RowView(parent.getContext());
            r.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.px(84)));
            final VH h = new VH(r);
            // Up from the first episode goes to the button of the season being read, not to the nearest one.
            r.setOnKeyListener(new View.OnKeyListener() {
                @Override public boolean onKey(View v, int code, android.view.KeyEvent e) {
                    if (code != android.view.KeyEvent.KEYCODE_DPAD_UP || h.getBindingAdapterPosition() != 0) return false;
                    if (e.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                        RecyclerView.ViewHolder sv = seasonsRv.findViewHolderForAdapterPosition(seasonNums.indexOf(season));
                        if (sv != null) sv.itemView.requestFocus();
                        else return false;
                    }
                    return true;
                }
            });
            return h;
        }

        @Override public void onBindViewHolder(final VH h, int pos) {
            final Episode e = cur.get(pos);
            long r = Resume.get(e.url);
            h.row.set("E" + e.number + (e.title == null || e.title.trim().isEmpty() ? "" : " · " + e.title.trim()),
                    r < 0 ? "Vu" : r > 0 ? "Reprendre à " + Resume.time(r) : "");
            h.row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    int p = h.getBindingAdapterPosition();
                    if (p != RecyclerView.NO_POSITION && p < cur.size()) playEpisode(cur.get(p));
                }
            });
        }

        @Override public int getItemCount() {
            return cur.size();
        }
    }

    @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) {
        return super.dispatchKeyEvent(e) || Quiet.nav(this, e);
    }
}
