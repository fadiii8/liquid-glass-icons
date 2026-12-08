package com.whoisfadi.liquidglass;

import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class IconAdapter extends RecyclerView.Adapter<IconAdapter.Holder> {

    public interface Listener {
        void onIconClick(AppItem item);
    }

    private static final int GRID_PX = 176;
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);

    private final List<AppItem> all = new ArrayList<>();
    private final List<AppItem> shown = new ArrayList<>();
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());

    private final LruCache<String, Bitmap> cache =
            new LruCache<String, Bitmap>(30 * 1024 * 1024) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount();
                }
            };

    private int preset = IconRenderer.PRESET_CLEAR;
    private int shape = IconRenderer.SHAPE_SQUIRCLE;

    public IconAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<AppItem> items) {
        all.clear();
        all.addAll(items);
        shown.clear();
        shown.addAll(items);
        notifyDataSetChanged();
    }

    public void filter(String query) {
        shown.clear();
        if (query == null || query.trim().isEmpty()) {
            shown.addAll(all);
        } else {
            String needle = query.trim().toLowerCase(Locale.US);
            for (AppItem item : all) {
                if (item.label.toLowerCase(Locale.US).contains(needle)
                        || item.pkg.toLowerCase(Locale.US).contains(needle)) {
                    shown.add(item);
                }
            }
        }
        notifyDataSetChanged();
    }

    public void setStyle(int preset, int shape) {
        this.preset = preset;
        this.shape = shape;
        notifyDataSetChanged();
    }

    public int getCount() {
        return shown.size();
    }

    public int getTotal() {
        return all.size();
    }

    public List<AppItem> snapshot() {
        return new ArrayList<>(shown);
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_icon, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        final AppItem item = shown.get(position);
        holder.label.setText(item.label);

        final String key = item.pkg + "|" + preset + "|" + shape;

        Bitmap cached = cache.get(key);
        if (cached != null) {
            holder.icon.setBackground(null);
            holder.icon.setImageBitmap(cached);
        } else {
            holder.icon.setImageDrawable(null);
            holder.icon.setBackgroundResource(R.drawable.bg_placeholder);
        }

        holder.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onIconClick(item);
            }
        });

        if (cached != null) {
            return;
        }

        final int renderPreset = preset;
        final int renderShape = shape;
        POOL.execute(new Runnable() {
            @Override
            public void run() {
                Bitmap source = IconRenderer.drawableToBitmap(item.icon, 192);
                final Bitmap rendered = IconRenderer.render(source, GRID_PX, renderPreset, renderShape);
                source.recycle();
                cache.put(key, rendered);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        notifyItemChangedSafe(key, rendered);
                    }
                });
            }
        });
    }

    private void notifyItemChangedSafe(String key, Bitmap bitmap) {
        for (int i = 0; i < shown.size(); i++) {
            AppItem item = shown.get(i);
            String current = item.pkg + "|" + preset + "|" + shape;
            if (current.equals(key)) {
                notifyItemChanged(i);
                return;
            }
        }
    }

    @Override
    public int getItemCount() {
        return shown.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView label;
        String key;

        Holder(View view) {
            super(view);
            icon = view.findViewById(R.id.icon);
            label = view.findViewById(R.id.label);
        }
    }
}
