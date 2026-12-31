package com.opensource.myhope;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.media3.common.MediaItem;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class VideoAdapter extends RecyclerView.Adapter<VideoAdapter.ViewHolder> {
    private final List<MediaItem> fullList = new ArrayList<>();
    private final List<MediaItem> filteredList = new ArrayList<>();
    private final OnItemClickListener listener;
    private String currentQuery = "";
    private String currentMediaId = null;
    private boolean isPlayingState = false;

    public interface OnItemClickListener {
        void onItemClick(MediaItem item);
    }

    public VideoAdapter(List<MediaItem> items, OnItemClickListener listener) {
        this.listener = listener;
        if (items != null) {
            this.fullList.addAll(items);
            this.filteredList.addAll(items);
        }
    }

    public void updateItems(List<MediaItem> items, String query) {
        fullList.clear();
        if (items != null) {
            fullList.addAll(items);
        }
        filter(query);
    }

    public void setCurrentPlaybackState(String mediaId, boolean isPlaying) {
        boolean idSame = (currentMediaId == null && mediaId == null)
                || (currentMediaId != null && currentMediaId.equals(mediaId));
        if (idSame && this.isPlayingState == isPlaying) {
            return;
        }
        this.currentMediaId = mediaId;
        this.isPlayingState = isPlaying;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_video, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        MediaItem item = filteredList.get(position);
        Context ctx = holder.itemView.getContext();

        CharSequence titleSeq = (item.mediaMetadata.title != null) ? item.mediaMetadata.title : "Unknown Media";
        holder.tvTitle.setText(titleSeq);

        boolean isAudio = MediaUtils.isAudioItem(item);
        MediaUtils.loadThumbnailAsync(
                ctx,
                item,
                holder.ivMediaType,
                isAudio ? R.drawable.ic_audio_artwork : R.drawable.ic_video_library
        );

        String meta = MediaUtils.buildMetaSummary(item);
        if (isAudio && item.mediaMetadata.artist != null) {
            String artist = item.mediaMetadata.artist.toString();
            if (!artist.isEmpty() && !artist.startsWith("أملي")) {
                meta = meta.isEmpty() ? artist : artist + " • " + meta;
            }
        }
        if (meta.isEmpty()) {
            holder.tvMeta.setVisibility(View.GONE);
        } else {
            holder.tvMeta.setVisibility(View.VISIBLE);
            holder.tvMeta.setText(meta);
        }

        boolean isActive = currentMediaId != null && currentMediaId.equals(item.mediaId);
        holder.tvTitle.setTextColor(ContextCompat.getColor(
                ctx, isActive ? R.color.accent : R.color.text_primary));
        if (isActive) {
            holder.itemEqualizer.setVisibility(View.VISIBLE);
            holder.itemEqualizer.setPlaying(isPlayingState);
        } else {
            holder.itemEqualizer.setPlaying(false);
            holder.itemEqualizer.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> listener.onItemClick(item));
    }

    @Override
    public int getItemCount() {
        return filteredList.size();
    }

    public void filter(String query) {
        currentQuery = (query == null) ? "" : query.trim();
        filteredList.clear();
        if (currentQuery.isEmpty()) {
            filteredList.addAll(fullList);
        } else {
            String lower = currentQuery.toLowerCase(Locale.ROOT);
            for (MediaItem item : fullList) {
                String title = (item.mediaMetadata.title != null)
                        ? item.mediaMetadata.title.toString().toLowerCase(Locale.ROOT)
                        : "";
                String artist = (item.mediaMetadata.artist != null)
                        ? item.mediaMetadata.artist.toString().toLowerCase(Locale.ROOT)
                        : "";
                if (title.contains(lower) || artist.contains(lower)) {
                    filteredList.add(item);
                }
            }
        }
        notifyDataSetChanged();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivMediaType;
        final TextView tvTitle;
        final TextView tvMeta;
        final EqualizerView itemEqualizer;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivMediaType = itemView.findViewById(R.id.ivMediaType);
            tvTitle = itemView.findViewById(R.id.tvVideoTitle);
            tvMeta = itemView.findViewById(R.id.tvMediaMeta);
            itemEqualizer = itemView.findViewById(R.id.itemEqualizer);
        }
    }
}
