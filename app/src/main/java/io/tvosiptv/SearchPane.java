package io.tvosiptv;

import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** The Rechercher tab: a field at the top, the channels, films and series whose name matches below. */
final class SearchPane extends Pane {
    private static final int COLUMNS = 6;
    private static final int MAX_LIVE = 30;
    private static final int MAX_VOD = 60;

    private final MainActivity act;
    private final EditText field;
    private final RecyclerView grid;
    private final ResultAdapter results = new ResultAdapter();
    private final TextView note;
    private final GradientDrawable fieldBg = new GradientDrawable();
    private int generation = 0;
    private final Runnable run = new Runnable() {
        @Override public void run() {
            search(field.getText().toString());
        }
    };

    SearchPane(MainActivity a) {
        super(a);
        act = a;

        field = new EditText(a);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT);
        field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        field.setHint("Une chaîne, un film, une série");
        field.setHintTextColor(Look.sub());
        field.setTextColor(Look.text());
        field.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.pf(34));
        field.setPadding(Ui.px(36), 0, Ui.px(36), 0);
        field.setGravity(Gravity.CENTER_VERTICAL);
        fieldBg.setCornerRadius(Ui.pf(30));
        fieldBg.setColor(Look.field());
        field.setBackground(fieldBg);
        field.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean has) {
                // As everything focused here: a white field with dark text.
                fieldBg.setColor(has ? Look.focusFill() : Look.field());
                field.setTextColor(has ? Look.focusText() : Look.text());
                field.setHintTextColor(has ? 0xFF6C6C70 : Look.sub());
            }
        });
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) {}

            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}

            @Override public void afterTextChanged(Editable s) {
                field.removeCallbacks(run);
                field.postDelayed(run, 350);
            }
        });
        field.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int action, KeyEvent e) {
                if (action != EditorInfo.IME_ACTION_SEARCH && action != EditorInfo.IME_ACTION_DONE) return false;
                InputMethodManager m = (InputMethodManager) act.getSystemService(Context.INPUT_METHOD_SERVICE);
                if (m != null) m.hideSoftInputFromWindow(field.getWindowToken(), 0);
                field.removeCallbacks(run);
                search(field.getText().toString());
                return true;
            }
        });
        LayoutParams fp = new LayoutParams(Ui.px(1000), Ui.px(84), Gravity.TOP | Gravity.START);
        fp.leftMargin = Ui.px(90);
        fp.topMargin = Ui.px(6);
        addView(field, fp);

        grid = new RecyclerView(a);
        grid.setLayoutManager(new GridLayoutManager(a, COLUMNS));
        grid.setClipToPadding(false);
        grid.setClipChildren(true);
        grid.setItemAnimator(null);
        grid.setFocusable(false);
        grid.setPadding(Ui.px(90 - 20), Ui.px(30), Ui.px(90 - 20), Ui.px(60));
        grid.addItemDecoration(new RecyclerView.ItemDecoration() {
            @Override public void getItemOffsets(Rect out, View v, RecyclerView p, RecyclerView.State s) {
                out.set(Ui.px(20), 0, Ui.px(20), Ui.px(24));
            }
        });
        grid.setAdapter(results);
        LayoutParams gp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        gp.topMargin = Ui.px(110);
        addView(grid, gp);

        note = new TextView(a);
        note.setGravity(Gravity.CENTER);
        note.setTextColor(Look.sub());
        note.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.pf(32));
        note.setText("Appuyez sur OK dans le champ pour écrire.");
        addView(note, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
    }

    @Override void enter() {
        field.requestFocus();
    }

    @Override boolean onBack() {
        View f = findFocus();
        if (f != null && f.getParent() == grid) {
            field.requestFocus();
            return true;
        }
        return false;
    }

    /** Looks through the lists off the UI thread; only the newest search shows its answer. */
    private void search(final String text) {
        final int mine = ++generation;
        final String q = text.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            results.setItems(new ArrayList<Channel>(), 0);
            note.setText("Appuyez sur OK dans le champ pour écrire.");
            note.setVisibility(View.VISIBLE);
            return;
        }
        final String[] words = q.split("\\s+");
        Library.background(new Runnable() {
            @Override public void run() {
                Set<String> hidden = Prefs.hidden(0);
                List<Channel> out = new ArrayList<Channel>();
                int live = 0;
                for (Map.Entry<String, List<Channel>> e : Library.live.entrySet()) {
                    if (hidden.contains(e.getKey())) continue;
                    for (Channel c : e.getValue()) {
                        if (live >= MAX_LIVE) break;
                        if (matches(c, words)) {
                            out.add(c);
                            live++;
                        }
                    }
                }
                collect(Library.movies, words, out);
                collect(Library.shows, words, out);
                final List<Channel> found = out;
                final int liveCount = live;
                Library.ui(new Runnable() {
                    @Override public void run() {
                        if (mine != generation) return;
                        results.setItems(found, liveCount);
                        grid.scrollToPosition(0);
                        note.setText("Aucun résultat.");
                        note.setVisibility(found.isEmpty() ? View.VISIBLE : View.GONE);
                    }
                });
            }
        });
    }

    private static void collect(Map<String, List<Channel>> map, String[] words, List<Channel> out) {
        int n = 0;
        for (List<Channel> l : map.values()) {
            for (Channel c : l) {
                if (n >= MAX_VOD) return;
                if (matches(c, words)) {
                    out.add(c);
                    n++;
                }
            }
        }
    }

    private static boolean matches(Channel c, String[] words) {
        if (c.name == null) return false;
        String n = c.name.toLowerCase(Locale.ROOT);
        for (String w : words) if (!n.contains(w)) return false;
        return true;
    }

    private void open(List<Channel> items, int liveCount, int pos) {
        Channel c = items.get(pos);
        if (c.kind == 0) {
            Library.zapList = new ArrayList<Channel>(items.subList(0, liveCount));
            Library.zapPos = pos;
            act.startActivity(new Intent(act, PlayerActivity.class));
        } else {
            Library.detail = c;
            act.startActivity(new Intent(act, DetailActivity.class));
        }
    }

    private final class ResultAdapter extends RecyclerView.Adapter<ResultAdapter.VH> {
        final class VH extends RecyclerView.ViewHolder {
            final PosterCard card;

            VH(PosterCard c) {
                super(c);
                card = c;
            }
        }

        private List<Channel> items = new ArrayList<Channel>();
        private int liveCount;

        void setItems(List<Channel> l, int live) {
            items = l;
            liveCount = live;
            notifyDataSetChanged();
        }

        @Override public VH onCreateViewHolder(ViewGroup parent, int type) {
            PosterCard c = new PosterCard(parent.getContext(), PosterCard.W, PosterCard.H, true);
            c.setLayoutParams(new RecyclerView.LayoutParams(Ui.px(PosterCard.W), Ui.px(PosterCard.H + PosterCard.T)));
            return new VH(c);
        }

        @Override public void onBindViewHolder(final VH h, int pos) {
            h.card.bind(items.get(pos));
            h.card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    int p = h.getBindingAdapterPosition();
                    if (p != RecyclerView.NO_POSITION) open(items, liveCount, p);
                }
            });
        }

        @Override public int getItemCount() {
            return items.size();
        }
    }
}
