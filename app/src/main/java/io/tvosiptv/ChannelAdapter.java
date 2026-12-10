package io.tvosiptv;

import android.view.ViewGroup;

import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

final class ChannelAdapter extends RecyclerView.Adapter<ChannelAdapter.VH> {
    interface Open {
        void open(List<Channel> list, int pos);
    }

    static final class VH extends RecyclerView.ViewHolder {
        final ChannelCard card;

        VH(ChannelCard c) {
            super(c);
            card = c;
        }
    }

    private List<Channel> items = new ArrayList<Channel>();
    private final Open open;

    ChannelAdapter(Open open) {
        this.open = open;
    }

    void setItems(List<Channel> list) {
        items = list;
        notifyDataSetChanged();
    }

    @Override public VH onCreateViewHolder(ViewGroup parent, int type) {
        ChannelCard c = new ChannelCard(parent.getContext());
        c.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.px(ChannelCard.H + ChannelCard.T)));
        return new VH(c);
    }

    @Override public void onBindViewHolder(final VH h, int pos) {
        h.card.bind(items.get(pos));
        h.card.setOnClickListener(new android.view.View.OnClickListener() {
            @Override public void onClick(android.view.View v) {
                int p = h.getBindingAdapterPosition();
                if (p != RecyclerView.NO_POSITION) open.open(items, p);
            }
        });
    }

    @Override public int getItemCount() {
        return items.size();
    }
}
