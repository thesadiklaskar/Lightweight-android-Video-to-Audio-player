package com.opensource.myhope;

import android.animation.ValueAnimator;
import android.app.Dialog;
import android.content.ComponentName;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.media3.ui.PlayerView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PlayerActivity extends AppCompatActivity {
    private static final float[] PLAYBACK_SPEEDS = {1.0f, 1.25f, 1.5f, 2.0f, 0.75f};

    private ListenableFuture<MediaController> controllerFuture;
    private MediaController mediaController;

    private LinearLayout playerRoot;
    private LinearLayout playerTopBar;
    private LinearLayout controlsPanel;
    private FrameLayout mediaStageContainer;
    private LinearLayout audioArtContainer;
    private ShapeableImageView ivAudioArtwork;
    private PlayerView playerView;

    private TextView tvTitle;
    private TextView tvSubtitle;
    private TextView tvTrackIndex;
    private TextView tvCurrentTime;
    private TextView tvTotalTime;
    private TextView btnSpeed;

    private ImageButton btnBack;
    private ImageButton btnSearchPlayer;
    private ImageButton btnFullscreen;
    private ImageButton btnShuffle;
    private ImageButton btnRepeat;
    private ImageButton btnPrev;
    private ImageButton btnRewind;
    private ImageButton btnPlayPause;
    private ImageButton btnForward;
    private ImageButton btnNext;
    private SeekBar seekBar;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService artExecutor = Executors.newSingleThreadExecutor();
    private boolean isUserSeeking = false;
    private boolean isFullscreen = false;
    private int speedIndex = 0;
    private int currentAmbientColor;
    private String lastArtKey = null;
    private ValueAnimator bgAnimator;

    private final Runnable progressRunnable = new Runnable() {
        @Override
        public void run() {
            updateProgressUI();
            if (mediaController != null && mediaController.isPlaying()) {
                handler.postDelayed(this, 500);
            }
        }
    };

    private final Player.Listener playerListener = new Player.Listener() {
        @Override
        public void onIsPlayingChanged(boolean isPlaying) {
            updatePlayPauseButton();
            animateArtworkForPlayState(isPlaying);
            handler.removeCallbacks(progressRunnable);
            if (isPlaying) {
                handler.post(progressRunnable);
            }
        }

        @Override
        public void onMediaItemTransition(MediaItem mediaItem, int reason) {
            updateTrackInfo();
            updateProgressUI();
        }

        @Override
        public void onPlaybackStateChanged(int playbackState) {
            updateTrackInfo();
            updateProgressUI();
        }

        @Override
        public void onRepeatModeChanged(int repeatMode) {
            updateRepeatButton();
        }

        @Override
        public void onShuffleModeEnabledChanged(boolean shuffleModeEnabled) {
            updateShuffleButton();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);

        WindowInsetsControllerCompat insetsController =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        insetsController.setAppearanceLightStatusBars(false);
        insetsController.setAppearanceLightNavigationBars(false);

        playerRoot = findViewById(R.id.playerRoot);
        playerTopBar = findViewById(R.id.playerTopBar);
        controlsPanel = findViewById(R.id.controlsPanel);
        MediaUtils.applySystemBarInsets(playerTopBar, controlsPanel);

        currentAmbientColor = ContextCompat.getColor(this, R.color.player_ambient_default);
        applyAmbientGradient(currentAmbientColor);

        mediaStageContainer = findViewById(R.id.mediaStageContainer);
        audioArtContainer = findViewById(R.id.audioArtContainer);
        ivAudioArtwork = findViewById(R.id.ivAudioArtwork);
        playerView = findViewById(R.id.playerView);

        tvTitle = findViewById(R.id.tvPlayerTitle);
        tvSubtitle = findViewById(R.id.tvPlayerSubtitle);
        tvTrackIndex = findViewById(R.id.tvTrackIndex);
        tvCurrentTime = findViewById(R.id.tvCurrentTime);
        tvTotalTime = findViewById(R.id.tvTotalTime);
        btnSpeed = findViewById(R.id.btnSpeed);

        btnBack = findViewById(R.id.btnBack);
        btnSearchPlayer = findViewById(R.id.btnSearchPlayer);
        btnFullscreen = findViewById(R.id.btnFullscreen);
        btnShuffle = findViewById(R.id.btnShuffle);
        btnRepeat = findViewById(R.id.btnRepeat);
        btnPrev = findViewById(R.id.btnPrev);
        btnRewind = findViewById(R.id.btnRewind);
        btnPlayPause = findViewById(R.id.btnPlayPause);
        btnForward = findViewById(R.id.btnForward);
        btnNext = findViewById(R.id.btnNext);
        seekBar = findViewById(R.id.seekBar);

        tvTitle.setSelected(true);

        setupStaticListeners();
        setupSeekBar();
        setupBackNavigation();
    }

    @Override
    protected void onStart() {
        super.onStart();
        connectToService();
    }

    @Override
    protected void onStop() {
        handler.removeCallbacks(progressRunnable);
        playerView.setPlayer(null);
        if (mediaController != null) {
            mediaController.removeListener(playerListener);
            mediaController = null;
        }
        if (controllerFuture != null) {
            MediaController.releaseFuture(controllerFuture);
            controllerFuture = null;
        }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (bgAnimator != null) {
            bgAnimator.cancel();
        }
        artExecutor.shutdownNow();
        super.onDestroy();
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(android.R.anim.fade_in, R.anim.slide_down_out);
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (isFullscreen) {
                    setFullscreen(false);
                    return;
                }
                finish();
            }
        });
    }

    private void setupStaticListeners() {
        btnBack.setOnClickListener(v -> {
            MediaUtils.animateTap(v);
            getOnBackPressedDispatcher().onBackPressed();
        });
        btnSearchPlayer.setOnClickListener(v -> {
            MediaUtils.animateTap(v);
            showSearchPopup();
        });
        btnFullscreen.setOnClickListener(v -> {
            MediaUtils.animateTap(v);
            setFullscreen(!isFullscreen);
        });

        btnPlayPause.setOnClickListener(v -> {
            MediaUtils.animateTap(v);
            if (mediaController == null) return;
            if (mediaController.isPlaying()) {
                mediaController.pause();
            } else {
                mediaController.play();
            }
        });

        btnPrev.setOnClickListener(v -> {
            MediaUtils.animateTap(v);
            if (mediaController != null) mediaController.seekToPrevious();
        });
        btnNext.setOnClickListener(v -> {
            MediaUtils.animateTap(v);
            if (mediaController != null) mediaController.seekToNext();
        });
        btnRewind.setOnClickListener(v -> {
            MediaUtils.animateTap(v);
            if (mediaController != null) {
                long target = Math.max(0L, mediaController.getCurrentPosition() - 10_000L);
                mediaController.seekTo(target);
                updateProgressUI();
            }
        });
        btnForward.setOnClickListener(v -> {
            MediaUtils.animateTap(v);
            if (mediaController != null) {
                long duration = mediaController.getDuration();
                long pos = mediaController.getCurrentPosition() + 10_000L;
                long target = (duration != C.TIME_UNSET && duration > 0) ? Math.min(duration, pos) : pos;
                mediaController.seekTo(target);
                updateProgressUI();
            }
        });

        btnRepeat.setOnClickListener(v -> {
            MediaUtils.animateTap(v);
            if (mediaController == null) return;
            int nextMode;
            switch (mediaController.getRepeatMode()) {
                case Player.REPEAT_MODE_OFF:
                    nextMode = Player.REPEAT_MODE_ALL;
                    break;
                case Player.REPEAT_MODE_ALL:
                    nextMode = Player.REPEAT_MODE_ONE;
                    break;
                default:
                    nextMode = Player.REPEAT_MODE_OFF;
                    break;
            }
            mediaController.setRepeatMode(nextMode);
            updateRepeatButton();
        });

        btnShuffle.setOnClickListener(v -> {
            MediaUtils.animateTap(v);
            if (mediaController == null) return;
            mediaController.setShuffleModeEnabled(!mediaController.getShuffleModeEnabled());
            updateShuffleButton();
        });

        btnSpeed.setOnClickListener(v -> {
            MediaUtils.animateTap(v);
            if (mediaController == null) return;
            speedIndex = (speedIndex + 1) % PLAYBACK_SPEEDS.length;
            float speed = PLAYBACK_SPEEDS[speedIndex];
            mediaController.setPlaybackSpeed(speed);
            updateSpeedLabel(speed);
        });
    }

    private void setupSeekBar() {
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    tvCurrentTime.setText(MediaUtils.formatTime(progress));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                isUserSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                isUserSeeking = false;
                if (mediaController != null) {
                    mediaController.seekTo(seekBar.getProgress());
                    updateProgressUI();
                }
            }
        });
    }

    private void connectToService() {
        SessionToken sessionToken = new SessionToken(this, new ComponentName(this, PlaybackService.class));
        controllerFuture = new MediaController.Builder(this, sessionToken).buildAsync();
        controllerFuture.addListener(() -> {
            try {
                mediaController = controllerFuture.get();
                playerView.setPlayer(mediaController);
                mediaController.addListener(playerListener);
                syncAllUI();
            } catch (Exception ignored) {
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void syncAllUI() {
        if (mediaController == null) return;
        updateTrackInfo();
        updatePlayPauseButton();
        animateArtworkForPlayState(mediaController.isPlaying());
        updateRepeatButton();
        updateShuffleButton();
        float currentSpeed = mediaController.getPlaybackParameters().speed;
        for (int i = 0; i < PLAYBACK_SPEEDS.length; i++) {
            if (Math.abs(PLAYBACK_SPEEDS[i] - currentSpeed) < 0.05f) {
                speedIndex = i;
                break;
            }
        }
        updateSpeedLabel(currentSpeed);
        updateProgressUI();
        handler.removeCallbacks(progressRunnable);
        if (mediaController.isPlaying()) {
            handler.post(progressRunnable);
        }
    }

    private void updateTrackInfo() {
        if (mediaController == null) return;
        MediaItem currentItem = mediaController.getCurrentMediaItem();
        if (currentItem == null) return;

        boolean isAudio = MediaUtils.isAudioItem(currentItem);

        if (isAudio) {
            if (isFullscreen) {
                setFullscreen(false);
            }
            playerView.setVisibility(View.GONE);
            audioArtContainer.setVisibility(View.VISIBLE);
            btnFullscreen.setVisibility(View.GONE);
        } else {
            audioArtContainer.setVisibility(View.GONE);
            playerView.setVisibility(View.VISIBLE);
            btnFullscreen.setVisibility(View.VISIBLE);
        }

        loadStageArtworkAndAmbient(currentItem, isAudio);

        CharSequence title = currentItem.mediaMetadata.title != null
                ? currentItem.mediaMetadata.title : "Unknown Media";
        tvTitle.setText(title);

        StringBuilder sub = new StringBuilder();
        if (currentItem.mediaMetadata.artist != null) {
            sub.append(currentItem.mediaMetadata.artist);
        } else {
            sub.append(isAudio ? "Audio" : "Video");
        }
        String meta = MediaUtils.buildMetaSummary(currentItem);
        if (!meta.isEmpty()) {
            sub.append(" • ").append(meta);
        }
        tvSubtitle.setText(sub.toString());

        int count = mediaController.getMediaItemCount();
        int idx = mediaController.getCurrentMediaItemIndex();
        if (count > 0 && idx >= 0) {
            tvTrackIndex.setText((isAudio ? "Audio" : "Video") + " • " + (idx + 1) + " / " + count);
        } else {
            tvTrackIndex.setText(isAudio ? "Audio" : "Video");
        }
    }

    private void loadStageArtworkAndAmbient(@NonNull MediaItem item, boolean isAudio) {
        final String key = item.mediaId;
        if (key.equals(lastArtKey)) return;
        lastArtKey = key;

        final Uri artUri = item.mediaMetadata.artworkUri;
        final Uri itemUri = item.localConfiguration != null ? item.localConfiguration.uri : null;

        artExecutor.execute(() -> {
            Bitmap bmp = MediaUtils.loadArtworkBitmap(this, artUri, itemUri, 384);
            Bitmap fallback = (bmp == null) ? MediaUtils.getFallbackArtworkBitmap(this, 384) : null;
            Bitmap displayBmp = (bmp != null) ? bmp : fallback;
            int targetAmbient = MediaUtils.extractAmbientColor(this, displayBmp);

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || !key.equals(lastArtKey)) return;
                if (isAudio) {
                    if (displayBmp != null) {
                        ivAudioArtwork.setImageBitmap(displayBmp);
                    } else {
                        ivAudioArtwork.setImageResource(R.drawable.ic_audio_artwork);
                    }
                }
                animateAmbientTo(targetAmbient);
            });
        });
    }

    private void animateAmbientTo(int targetColor) {
        if (targetColor == currentAmbientColor) return;
        if (bgAnimator != null) bgAnimator.cancel();
        final int startColor = currentAmbientColor;
        bgAnimator = ValueAnimator.ofArgb(startColor, targetColor);
        bgAnimator.setDuration(450);
        bgAnimator.addUpdateListener(anim -> {
            currentAmbientColor = (int) anim.getAnimatedValue();
            applyAmbientGradient(currentAmbientColor);
        });
        bgAnimator.start();
    }

    private void applyAmbientGradient(int topColor) {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{topColor, Color.rgb(16, 12, 16), Color.BLACK}
        );
        playerRoot.setBackground(gd);
    }

    private void animateArtworkForPlayState(boolean isPlaying) {
        if (audioArtContainer.getVisibility() != View.VISIBLE) return;
        float targetScale = isPlaying ? 1.0f : 0.86f;
        ivAudioArtwork.animate().cancel();
        ivAudioArtwork.animate()
                .scaleX(targetScale)
                .scaleY(targetScale)
                .setDuration(isPlaying ? 320 : 250)
                .setInterpolator(isPlaying ? new OvershootInterpolator(1.1f) : new DecelerateInterpolator())
                .start();
    }

    private void updateProgressUI() {
        if (mediaController == null || isUserSeeking) return;
        long current = Math.max(0L, mediaController.getCurrentPosition());
        long duration = mediaController.getDuration();

        if (duration != C.TIME_UNSET && duration > 0) {
            int max = (int) Math.min(Integer.MAX_VALUE, duration);
            seekBar.setMax(max);
            seekBar.setProgress((int) Math.min(max, current));
            tvTotalTime.setText(MediaUtils.formatTime(duration));
        } else {
            seekBar.setMax(0);
            seekBar.setProgress(0);
            tvTotalTime.setText("0:00");
        }
        tvCurrentTime.setText(MediaUtils.formatTime(current));
    }

    private void updatePlayPauseButton() {
        if (mediaController != null && mediaController.isPlaying()) {
            btnPlayPause.setImageResource(R.drawable.ic_pause);
        } else {
            btnPlayPause.setImageResource(R.drawable.ic_play);
        }
    }

    private void updateRepeatButton() {
        if (mediaController == null) return;
        int mode = mediaController.getRepeatMode();
        if (mode == Player.REPEAT_MODE_ONE) {
            btnRepeat.setImageResource(R.drawable.ic_repeat_one);
            btnRepeat.setBackgroundResource(R.drawable.pill_accent_soft);
            btnRepeat.setColorFilter(ContextCompat.getColor(this, R.color.accent));
        } else if (mode == Player.REPEAT_MODE_ALL) {
            btnRepeat.setImageResource(R.drawable.ic_repeat);
            btnRepeat.setBackgroundResource(R.drawable.pill_accent_soft);
            btnRepeat.setColorFilter(ContextCompat.getColor(this, R.color.accent));
        } else {
            btnRepeat.setImageResource(R.drawable.ic_repeat);
            btnRepeat.setBackgroundResource(R.drawable.pill_bg);
            btnRepeat.setColorFilter(ContextCompat.getColor(this, R.color.text_secondary));
        }
    }

    private void updateShuffleButton() {
        if (mediaController == null) return;
        boolean enabled = mediaController.getShuffleModeEnabled();
        btnShuffle.setBackgroundResource(enabled ? R.drawable.pill_accent_soft : R.drawable.pill_bg);
        btnShuffle.setColorFilter(ContextCompat.getColor(
                this, enabled ? R.color.accent : R.color.text_secondary));
    }

    private void updateSpeedLabel(float speed) {
        if (Math.abs(speed - Math.round(speed)) < 0.01f) {
            btnSpeed.setText(String.format("%dx", Math.round(speed)));
        } else {
            btnSpeed.setText(speed + "x");
        }
    }

    private void setFullscreen(boolean enable) {
        isFullscreen = enable;
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());

        LinearLayout.LayoutParams stageParams =
                (LinearLayout.LayoutParams) mediaStageContainer.getLayoutParams();

        if (enable) {
            playerTopBar.setVisibility(View.GONE);
            controlsPanel.setVisibility(View.GONE);
            stageParams.setMargins(0, 0, 0, 0);
            mediaStageContainer.setLayoutParams(stageParams);
            playerView.setUseController(true);
            btnFullscreen.setImageResource(R.drawable.ic_fullscreen_exit);
            controller.setSystemBarsBehavior(
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            controller.hide(WindowInsetsCompat.Type.systemBars());
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        } else {
            playerTopBar.setVisibility(View.VISIBLE);
            controlsPanel.setVisibility(View.VISIBLE);
            int marginPx = Math.round(20 * getResources().getDisplayMetrics().density);
            int topPx = Math.round(8 * getResources().getDisplayMetrics().density);
            stageParams.setMargins(marginPx, topPx, marginPx, 0);
            mediaStageContainer.setLayoutParams(stageParams);
            playerView.setUseController(false);
            btnFullscreen.setImageResource(R.drawable.ic_fullscreen);
            controller.show(WindowInsetsCompat.Type.systemBars());
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        }
    }

    private void showSearchPopup() {
        if (mediaController == null) return;

        Dialog dialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_player_search);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            dialog.getWindow().setBackgroundDrawableResource(R.color.background);
        }

        View popupRoot = dialog.findViewById(R.id.popupRoot);
        MediaUtils.applySystemBarInsets(popupRoot, popupRoot);

        ImageButton btnClose = dialog.findViewById(R.id.btnClosePopupSearch);
        EditText etPopupSearch = dialog.findViewById(R.id.etPopupSearch);
        RecyclerView popupRecyclerView = dialog.findViewById(R.id.popupRecyclerView);
        popupRecyclerView.setLayoutManager(new LinearLayoutManager(this));

        btnClose.setOnClickListener(v -> dialog.dismiss());

        List<MediaItem> items = new ArrayList<>();
        for (int i = 0; i < mediaController.getMediaItemCount(); i++) {
            items.add(mediaController.getMediaItemAt(i));
        }

        VideoAdapter popupAdapter = new VideoAdapter(items, clickedItem -> {
            int index = items.indexOf(clickedItem);
            if (index != -1 && mediaController != null) {
                mediaController.seekTo(index, 0L);
                mediaController.play();
                dialog.dismiss();
            }
        });
        MediaItem current = mediaController.getCurrentMediaItem();
        if (current != null) {
            popupAdapter.setCurrentPlaybackState(current.mediaId, mediaController.isPlaying());
        }
        popupRecyclerView.setAdapter(popupAdapter);

        etPopupSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                popupAdapter.filter(s != null ? s.toString() : "");
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        dialog.show();
    }
}
