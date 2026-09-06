package com.opensource.myhope;

import android.app.Dialog;
import android.content.ComponentName;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.media3.ui.PlayerView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import java.util.ArrayList;
import java.util.List;

public class PlayerActivity extends AppCompatActivity {
    private MediaController mediaController;
    private TextView tvTitle, tvCurrentTime, tvTotalTime;
    private ImageButton btnPlayPause, btnNext, btnPrev, btnSearchPlayer;
    private PlayerView playerView;
    private SeekBar seekBar;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean isUserSeeking = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);

        tvTitle = findViewById(R.id.tvPlayerTitle);
        tvCurrentTime = findViewById(R.id.tvCurrentTime);
        tvTotalTime = findViewById(R.id.tvTotalTime);
        btnPlayPause = findViewById(R.id.btnPlayPause);
        btnNext = findViewById(R.id.btnNext);
        btnPrev = findViewById(R.id.btnPrev);
        btnSearchPlayer = findViewById(R.id.btnSearchPlayer);
        playerView = findViewById(R.id.playerView);
        seekBar = findViewById(R.id.seekBar);

        btnSearchPlayer.setOnClickListener(v -> showSearchPopup());

        connectToService();
    }

    private void showSearchPopup() {
        if (mediaController == null) return;

        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_player_search);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        EditText etPopupSearch = dialog.findViewById(R.id.etPopupSearch);
        RecyclerView popupRecyclerView = dialog.findViewById(R.id.popupRecyclerView);
        popupRecyclerView.setLayoutManager(new LinearLayoutManager(this));

        List<MediaItem> items = new ArrayList<>();
        for (int i = 0; i < mediaController.getMediaItemCount(); i++) {
            items.add(mediaController.getMediaItemAt(i));
        }

        VideoAdapter popupAdapter = new VideoAdapter(items, clickedItem -> {
            int index = items.indexOf(clickedItem);
            if (index != -1) {
                mediaController.seekTo(index, 0);
                mediaController.play();
                dialog.dismiss();
            }
        });
        popupRecyclerView.setAdapter(popupAdapter);

        etPopupSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                popupAdapter.filter(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        dialog.show();
    }

    private void connectToService() {
        SessionToken sessionToken = new SessionToken(this, new ComponentName(this, PlaybackService.class));
        ListenableFuture<MediaController> controllerFuture = new MediaController.Builder(this, sessionToken).buildAsync();

        controllerFuture.addListener(() -> {
            try {
                mediaController = controllerFuture.get();
                playerView.setPlayer(mediaController);
                setupUI();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }, MoreExecutors.directExecutor());
    }

    private void setupUI() {
        updateTrackInfo();
        updatePlayPauseButton();

        btnPlayPause.setOnClickListener(v -> {
            if (mediaController.isPlaying()) {
                mediaController.pause();
            } else {
                mediaController.play();
            }
        });

        btnNext.setOnClickListener(v -> mediaController.seekToNextMediaItem());
        btnPrev.setOnClickListener(v -> mediaController.seekToPreviousMediaItem());

        mediaController.addListener(new Player.Listener() {
            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                updatePlayPauseButton();
            }
            @Override
            public void onMediaItemTransition(MediaItem mediaItem, int reason) {
                updateTrackInfo();
            }
        });

        setupSeekBar();
    }

    private void setupSeekBar() {
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    tvCurrentTime.setText(formatTime(progress));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { isUserSeeking = true; }
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                isUserSeeking = false;
                if (mediaController != null) {
                    mediaController.seekTo(seekBar.getProgress());
                }
            }
        });

        handler.post(new Runnable() {
            @Override
            public void run() {
                if (mediaController != null && mediaController.isPlaying() && !isUserSeeking) {
                    long current = mediaController.getCurrentPosition();
                    long duration = mediaController.getDuration();

                    if (duration != C.TIME_UNSET && duration > 0) {
                        seekBar.setMax((int) duration);
                        tvTotalTime.setText(formatTime(duration));
                    }

                    seekBar.setProgress((int) current);
                    tvCurrentTime.setText(formatTime(current));
                }
                handler.postDelayed(this, 1000);
            }
        });
    }

    private void updateTrackInfo() {
        if (mediaController == null) return;

        MediaItem currentItem = mediaController.getCurrentMediaItem();
        if (currentItem != null) {
            tvTitle.setText(currentItem.mediaMetadata.title != null ? currentItem.mediaMetadata.title : "Unknown Track");

            long duration = mediaController.getDuration();
            if (duration != C.TIME_UNSET && duration > 0) {
                seekBar.setMax((int) duration);
                tvTotalTime.setText(formatTime(duration));
            } else {
                tvTotalTime.setText("0:00");
            }
        }
    }

    private void updatePlayPauseButton() {
        if (mediaController != null && mediaController.isPlaying()) {
            btnPlayPause.setImageResource(android.R.drawable.ic_media_pause);
        } else {
            btnPlayPause.setImageResource(android.R.drawable.ic_media_play);
        }
    }

    private String formatTime(long ms) {
        if (ms < 0) ms = 0;
        long seconds = (ms / 1000) % 60;
        long minutes = (ms / 1000) / 60 % 60;
        long hours = (ms / 1000) / 3600;

        if (hours > 0) {
            return String.format("%d:%02d:%02d", hours, minutes, seconds);
        } else {
            return String.format("%d:%02d", minutes, seconds);
        }
    }
}