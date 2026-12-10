package io.tvosiptv;

import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.KeyEvent;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The Films and Séries tabs: one row of posters per category. OK on a poster opens its page. */
final class VodPane extends Pane {
    private static final int ROW_H = 60 + PosterCard.H + PosterCard.T + 50;

    private final MainActivity act;
    private final int kind;
    private final RecyclerView rows;
    private final TextView empty;
    private Map<String, List<Channel>> data;
    private List<String> names = new ArrayList<String>();
    private Set<String> hiddenSeen = new java.util.HashSet<String>();
    /** The first poster showing and where it sits: every row follows it, so the posters stay in columns. */
    private int leadPos = 0;
    private int leadOff = 0;
    private boolean syncing;
    private boolean moving;
    private final List<RecyclerView> inner = new ArrayList<RecyclerView>();

    VodPane(MainActivity a, int kind) {
        super(a);
        act = a;
        this.kind = kind;

        rows = new RecyclerView(a);
        rows.setLayoutManager(new LinearLayoutManager(a) {
            /** The row with the focus always goes to the top: going down or up, the rows stay lined up the same way. */
            @Override public boolean requestChildRectangleOnScreen(RecyclerView parent, View child, Rect rect,
                    boolean immediate) {
                int dy = child.getTop() - parent.getPaddingTop();
                if (dy == 0) return false;
                if (immediate) parent.scrollBy(0, dy);
                else parent.smoothScrollBy(0, dy);
                return true;
            }
        });
        rows.setClipToPadding(false);
        rows.setClipChildren(true);
        // Rows scrolled out of sight stay as they were (their place, their focus) instead of being filled again.
        rows.setItemViewCacheSize(8);
        rows.setItemAnimator(null);
        rows.setFocusable(false);
        rows.setPadding(0, Ui.px(10), 0, Ui.px(60));
        rows.setAdapter(new RowsAdapter());
        addView(rows, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        empty = new TextView(a);
        empty.setText(kind == 1 ? "Aucun film dans cette liste.\nOuvrez Réglages, puis « Mettre à jour la liste »."
                : "Aucune série dans cette liste.\nOuvrez Réglages, puis « Mettre à jour la liste ».");
        empty.setGravity(Gravity.CENTER);
        empty.setTextColor(Look.sub());
        empty.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.pf(32));
        addView(empty, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        reload();
    }

    @Override void onShow() {
        reload();
    }

    /** Reads the categories again, only when the list was read again or the shown groups changed: keeps the place otherwise. */
    private void reload() {
        Map<String, List<Channel>> now = kind == 1 ? Library.movies : Library.shows;
        Set<String> hid = Prefs.hidden(kind);
        if (now == data && hid.equals(hiddenSeen)) return;
        if (now != data) {
            leadPos = 0;
            leadOff = 0;
        }
        data = now;
        hiddenSeen = hid;
        names = new ArrayList<String>();
        for (String n : now.keySet()) if (!hid.contains(n)) names.add(n);
        rows.getAdapter().notifyDataSetChanged();
        empty.setVisibility(names.isEmpty() ? View.VISIBLE : View.GONE);
    }

    /** A row was scrolled by the person: the others take the same place. */
    private void follow(RecyclerView rv) {
        LinearLayoutManager lm = (LinearLayoutManager) rv.getLayoutManager();
        int f = lm.findFirstVisibleItemPosition();
        if (f < 0) return;
        View v = lm.findViewByPosition(f);
        if (v == null) return;
        leadPos = f;
        leadOff = lm.getDecoratedLeft(v) - rv.getPaddingLeft();
        syncing = true;
        for (RecyclerView other : inner) if (other != rv) align(other);
        syncing = false;
    }

    private void align(RecyclerView rv) {
        boolean was = syncing;
        syncing = true;
        ((LinearLayoutManager) rv.getLayoutManager()).scrollToPositionWithOffset(leadPos, leadOff);
        syncing = was;
    }

    /**
     * Up and Down go to the poster of the same column in the next row. Android's own search picks the nearest poster of
     * a row that was just drawn again, and that one is not always in the same column: the rows seemed to shift.
     */
    private void focusAt(final int row, final int col) {
        moving = true;
        rows.postDelayed(new Runnable() {
            @Override public void run() {
                moving = false;
            }
        }, 600);
        ((LinearLayoutManager) rows.getLayoutManager()).scrollToPositionWithOffset(row, 0);
        afterLayout(rows, new Runnable() {
            @Override public void run() {
                RecyclerView.ViewHolder vh = rows.findViewHolderForAdapterPosition(row);
                if (!(vh instanceof RowsAdapter.VH)) {
                    moving = false;
                    return;
                }
                final RecyclerView r = ((RowsAdapter.VH) vh).row;
                align(r);
                afterLayout(r, new Runnable() {
                    @Override public void run() {
                        RecyclerView.ViewHolder pv = r.findViewHolderForAdapterPosition(col);
                        if (pv != null) pv.itemView.requestFocus();
                        else r.requestFocus();
                        moving = false;
                    }
                });
            }
        });
    }

    private void afterLayout(final View v, final Runnable r) {
        v.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override public void onGlobalLayout() {
                v.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                r.run();
            }
        });
        v.requestLayout();
    }

    private void open(Channel ch) {
        Library.detail = ch;
        act.startActivity(new Intent(act, DetailActivity.class));
    }

    private final class RowsAdapter extends RecyclerView.Adapter<RowsAdapter.VH> {
        final class VH extends RecyclerView.ViewHolder {
            final TextView head;
            final PostersAdapter posters;
            final RecyclerView row;

            VH(LinearLayout v, TextView head, PostersAdapter posters, RecyclerView row) {
                super(v);
                this.head = head;
                this.posters = posters;
                this.row = row;
            }
        }

        @Override public VH onCreateViewHolder(ViewGroup parent, int type) {
            Context c = parent.getContext();
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setClipChildren(false);
            col.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.px(ROW_H)));

            TextView head = new TextView(c);
            head.setTextColor(Look.text());
            head.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.pf(34));
            head.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            head.setSingleLine(true);
            head.setPadding(Ui.px(90), 0, Ui.px(90), 0);
            col.addView(head, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.px(60)));

            RecyclerView row = new RecyclerView(c);
            row.setLayoutManager(new LinearLayoutManager(c, LinearLayoutManager.HORIZONTAL, false));
            row.setClipToPadding(false);
            row.setClipChildren(false);
            row.setItemAnimator(null);
            row.setFocusable(false);
            row.setPadding(Ui.px(90 - 12), Ui.px(20), Ui.px(90), Ui.px(10));
            row.addItemDecoration(new RecyclerView.ItemDecoration() {
                @Override public void getItemOffsets(Rect out, View v, RecyclerView p, RecyclerView.State s) {
                    out.set(Ui.px(12), 0, Ui.px(12), 0);
                }
            });
            PostersAdapter pa = new PostersAdapter();
            row.setAdapter(pa);
            col.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            row.addOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override public void onScrolled(RecyclerView rv, int dx, int dy) {
                    if (dx != 0 && !syncing) follow(rv);
                }
            });
            inner.add(row);
            return new VH(col, head, pa, row);
        }

        @Override public void onViewAttachedToWindow(VH h) {
            align(h.row);
        }

        @Override public void onBindViewHolder(VH h, int pos) {
            String name = names.get(pos);
            List<Channel> list = data.get(name);
            if (list == null) list = new ArrayList<Channel>();
            h.head.setText(name);
            h.posters.rowPos = pos;
            h.posters.setItems(list);
            align(h.row);
        }

        @Override public int getItemCount() {
            return names.size();
        }
    }

    private final class PostersAdapter extends RecyclerView.Adapter<PostersAdapter.VH> {
        final class VH extends RecyclerView.ViewHolder {
            final PosterCard card;

            VH(PosterCard c) {
                super(c);
                card = c;
            }
        }

        private List<Channel> items = new ArrayList<Channel>();
        int rowPos;

        void setItems(List<Channel> list) {
            if (items == list) return;
            items = list;
            notifyDataSetChanged();
        }

        @Override public VH onCreateViewHolder(ViewGroup parent, int type) {
            PosterCard c = new PosterCard(parent.getContext(), PosterCard.W, PosterCard.H, true);
            c.setLayoutParams(new RecyclerView.LayoutParams(Ui.px(PosterCard.W), Ui.px(PosterCard.H + PosterCard.T)));
            return new VH(c);
        }

        @Override public void onBindViewHolder(final VH h, int pos) {
            h.card.bind(items.get(pos));
            h.card.setOnKeyListener(new View.OnKeyListener() {
                @Override public boolean onKey(View v, int code, KeyEvent e) {
                    if (code != KeyEvent.KEYCODE_DPAD_UP && code != KeyEvent.KEYCODE_DPAD_DOWN) return false;
                    int col = h.getBindingAdapterPosition();
                    int to = rowPos + (code == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : -1);
                    if (col == RecyclerView.NO_POSITION || to < 0 || to >= names.size()) return false;
                    if (e.getAction() == KeyEvent.ACTION_DOWN && !moving) focusAt(to, col);
                    return true;
                }
            });
            h.card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    int p = h.getBindingAdapterPosition();
                    if (p != RecyclerView.NO_POSITION) open(items.get(p));
                }
            });
        }

        @Override public int getItemCount() {
            return items.size();
        }
    }
}
