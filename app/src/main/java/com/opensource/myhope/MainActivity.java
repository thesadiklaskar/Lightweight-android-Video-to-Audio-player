package com.opensource.myhope;

import android.Manifest;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.transition.ChangeBounds;
import android.transition.TransitionManager;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.splashscreen.SplashScreen;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private static final int TAB_VIDEOS = 0;
    private static final int TAB_AUDIO = 1;
    private static final Uri ALBUM_ART_URI = Uri.parse("content://media/external/audio/albumart");

    private ListenableFuture<MediaController> controllerFuture;
    private MediaController mediaController;

    private LinearLayout headerContainer;
    private RecyclerView recyclerView;
    private EditText etSearch;
    private ImageButton btnClearSearch;
    private TextView tvMediaCount;
    private LinearLayout emptyStateContainer;
    private TextView tvEmptyState;
    private Button btnGrantPermission;
    private BottomNavigationView bottomNav;

    // Interactive Dynamic Island
    private LinearLayout dynamicIslandCard;
    private LinearLayout islandCompactRow;
    private LinearLayout islandExpandedBox;
    private ImageView ivIslandThumb;
    private TextView tvIslandTitle;
    private EqualizerView islandEqualizer;
    private ImageButton btnIslandCompactPlay;
    private ImageView ivIslandBigArt;
    private TextView tvIslandBigTitle;
    private TextView tvIslandBigSub;
    private TextView btnIslandOpenPlayer;
    private TextView tvIslandPos;
    private TextView tvIslandDur;
    private SeekBar islandSeekBar;
    private ImageButton btnIslandPrev;
    private ImageButton btnIslandRewind;
    private ImageButton btnIslandPlayPause;
    private ImageButton btnIslandForward;
    private ImageButton btnIslandNext;
    private boolean isIslandExpanded = false;
    private boolean isIslandSeeking = false;

    // Floating Mini Player
    private LinearLayout miniPlayerBar;
    private ImageView ivMiniIcon;
    private TextView tvMiniTitle;
    private TextView tvMiniSubtitle;
    private EqualizerView miniEqualizer;
    private ImageButton btnMiniPlayPause;
    private ImageButton btnMiniNext;

    private final List<MediaItem> videoList = new ArrayList<>();
    private final List<MediaItem> audioList = new ArrayList<>();
    private VideoAdapter adapter;
    private int currentTab = TAB_VIDEOS;
    private boolean hasRequestedInitialPermissions = false;

    private final ExecutorService scanExecutor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable islandProgressRunnable = new Runnable() {
        @Override
        public void run() {
            updateIslandProgress();
            if (isIslandExpanded && mediaController != null && mediaController.isPlaying()) {
                handler.postDelayed(this, 500);
            }
        }
    };

    private final ActivityResultLauncher<String[]> requestPermissionsLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> loadMediaInBackground());

    private final Player.Listener miniPlayerListener = new Player.Listener() {
        @Override
        public void onIsPlayingChanged(boolean isPlaying) {
            updatePlaybackChrome();
        }

        @Override
        public void onMediaItemTransition(MediaItem mediaItem, int reason) {
            updatePlaybackChrome();
        }

        @Override
        public void onPlaybackStateChanged(int playbackState) {
            updatePlaybackChrome();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this);
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        WindowInsetsControllerCompat insetsController =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        insetsController.setAppearanceLightStatusBars(false);
        insetsController.setAppearanceLightNavigationBars(false);

        headerContainer = findViewById(R.id.headerContainer);
        bottomNav = findViewById(R.id.bottomNav);
        MediaUtils.applySystemBarInsets(headerContainer, bottomNav);

        recyclerView = findViewById(R.id.recyclerView);
        etSearch = findViewById(R.id.etSearch);
        btnClearSearch = findViewById(R.id.btnClearSearch);
        tvMediaCount = findViewById(R.id.tvMediaCount);
        emptyStateContainer = findViewById(R.id.emptyStateContainer);
        tvEmptyState = findViewById(R.id.tvEmptyState);
        btnGrantPermission = findViewById(R.id.btnGrantPermission);

        bindDynamicIslandViews();
        bindMiniPlayerViews();

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setHasFixedSize(true);

        adapter = new VideoAdapter(new ArrayList<>(), this::onMediaItemClicked);
        recyclerView.setAdapter(adapter);

        setupSearch();
        setupBottomNav();
        setupDynamicIsland();
        setupMiniPlayer();
        setupBackNavigation();

        btnGrantPermission.setOnClickListener(v -> launchPermissionPrompt());
    }

    private void bindDynamicIslandViews() {
        dynamicIslandCard = findViewById(R.id.dynamicIslandCard);
        islandCompactRow = findViewById(R.id.islandCompactRow);
        islandExpandedBox = findViewById(R.id.islandExpandedBox);
        ivIslandThumb = findViewById(R.id.ivIslandThumb);
        tvIslandTitle = findViewById(R.id.tvIslandTitle);
        islandEqualizer = findViewById(R.id.islandEqualizer);
        btnIslandCompactPlay = findViewById(R.id.btnIslandCompactPlay);

        ivIslandBigArt = findViewById(R.id.ivIslandBigArt);
        tvIslandBigTitle = findViewById(R.id.tvIslandBigTitle);
        tvIslandBigSub = findViewById(R.id.tvIslandBigSub);
        btnIslandOpenPlayer = findViewById(R.id.btnIslandOpenPlayer);
        tvIslandPos = findViewById(R.id.tvIslandPos);
        tvIslandDur = findViewById(R.id.tvIslandDur);
        islandSeekBar = findViewById(R.id.islandSeekBar);

        btnIslandPrev = findViewById(R.id.btnIslandPrev);
        btnIslandRewind = findViewById(R.id.btnIslandRewind);
        btnIslandPlayPause = findViewById(R.id.btnIslandPlayPause);
        btnIslandForward = findViewById(R.id.btnIslandForward);
        btnIslandNext = findViewById(R.id.btnIslandNext);

        tvIslandTitle.setSelected(true);
    }

    private void bindMiniPlayerViews() {
        miniPlayerBar = findViewById(R.id.miniPlayerBar);
        ivMiniIcon = findViewById(R.id.ivMiniIcon);
        tvMiniTitle = findViewById(R.id.tvMiniTitle);
        tvMiniSubtitle = findViewById(R.id.tvMiniSubtitle);
        miniEqualizer = findViewById(R.id.miniEqualizer);
        btnMiniPlayPause = findViewById(R.id.btnMiniPlayPause);
        btnMiniNext = findViewById(R.id.btnMiniNext);
    }

    @Override
    protected void onStart() {
        super.onStart();
        connectController();
        checkPermissionsAndLoad();
    }

    @Override
    protected void onStop() {
        handler.removeCallbacks(islandProgressRunnable);
        releaseController();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        scanExecutor.shutdownNow();
        super.onDestroy();
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (isIslandExpanded) {
                    setIslandExpanded(false);
                    return;
                }
                if (etSearch.getText() != null && etSearch.getText().length() > 0) {
                    etSearch.setText("");
                    etSearch.clearFocus();
                    return;
                }
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
            }
        });
    }

    private void setupSearch() {
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String query = s != null ? s.toString() : "";
                btnClearSearch.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
                adapter.filter(query);
                updateEmptyStateVisibility();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        btnClearSearch.setOnClickListener(v -> {
            etSearch.setText("");
            etSearch.clearFocus();
        });
    }

    private void setupBottomNav() {
        bottomNav.setOnItemSelectedListener(item -> {
            int newTab = (item.getItemId() == R.id.nav_audio) ? TAB_AUDIO : TAB_VIDEOS;
            if (newTab != currentTab) {
                currentTab = newTab;
                refreshActiveTabUI(true);
            }
            return true;
        });
    }

    private void setupDynamicIsland() {
        dynamicIslandCard.setOnClickListener(v -> setIslandExpanded(!isIslandExpanded));
        btnIslandOpenPlayer.setOnClickListener(v -> {
            MediaUtils.animateTap(v);
            openPlayerActivity();
        });

        View.OnClickListener playPauseClick = v -> {
            MediaUtils.animateTap(v);
            if (mediaController == null) return;
            if (mediaController.isPlaying()) {
                mediaController.pause();
            } else {
                mediaController.play();
            }
        };
        btnIslandCompactPlay.setOnClickListener(playPauseClick);
        btnIslandPlayPause.setOnClickListener(playPauseClick);

        btnIslandPrev.setOnClickListener(v -> {
            MediaUtils.animateTap(v);
            if (mediaController != null) mediaController.seekToPrevious();
        });
        btnIslandNext.setOnClickListener(v -> {
            MediaUtils.animateTap(v);
            if (mediaController != null) mediaController.seekToNext();
        });
        btnIslandRewind.setOnClickListener(v -> {
            MediaUtils.animateTap(v);
            if (mediaController != null) {
                mediaController.seekTo(Math.max(0L, mediaController.getCurrentPosition() - 10_000L));
                updateIslandProgress();
            }
        });
        btnIslandForward.setOnClickListener(v -> {
            MediaUtils.animateTap(v);
            if (mediaController != null) {
                long dur = mediaController.getDuration();
                long pos = mediaController.getCurrentPosition() + 10_000L;
                mediaController.seekTo((dur != C.TIME_UNSET && dur > 0) ? Math.min(dur, pos) : pos);
                updateIslandProgress();
            }
        });

        islandSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) tvIslandPos.setText(MediaUtils.formatTime(progress));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                isIslandSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                isIslandSeeking = false;
                if (mediaController != null) {
                    mediaController.seekTo(seekBar.getProgress());
                    updateIslandProgress();
                }
            }
        });
    }

    private void setIslandExpanded(boolean expanded) {
        if (this.isIslandExpanded == expanded) return;
        this.isIslandExpanded = expanded;

        ChangeBounds transition = new ChangeBounds();
        transition.setDuration(260);
        transition.setInterpolator(new OvershootInterpolator(0.8f));
        TransitionManager.beginDelayedTransition(headerContainer, transition);

        islandCompactRow.setVisibility(expanded ? View.GONE : View.VISIBLE);
        islandExpandedBox.setVisibility(expanded ? View.VISIBLE : View.GONE);

        handler.removeCallbacks(islandProgressRunnable);
        if (expanded) {
            updateIslandProgress();
            if (mediaController != null && mediaController.isPlaying()) {
                handler.post(islandProgressRunnable);
            }
        }
    }

    private void setupMiniPlayer() {
        miniPlayerBar.setOnClickListener(v -> openPlayerActivity());
        btnMiniPlayPause.setOnClickListener(v -> {
            MediaUtils.animateTap(v);
            if (mediaController == null) return;
            if (mediaController.isPlaying()) {
                mediaController.pause();
            } else {
                mediaController.play();
            }
        });
        btnMiniNext.setOnClickListener(v -> {
            MediaUtils.animateTap(v);
            if (mediaController != null) {
                mediaController.seekToNext();
            }
        });
    }

    private void openPlayerActivity() {
        startActivity(new Intent(MainActivity.this, PlayerActivity.class));
        overridePendingTransition(R.anim.slide_up_in, android.R.anim.fade_out);
    }

    private void connectController() {
        SessionToken sessionToken = new SessionToken(this, new ComponentName(this, PlaybackService.class));
        controllerFuture = new MediaController.Builder(this, sessionToken).buildAsync();
        controllerFuture.addListener(() -> {
            try {
                mediaController = controllerFuture.get();
                mediaController.addListener(miniPlayerListener);
                updatePlaybackChrome();
            } catch (Exception ignored) {
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void releaseController() {
        if (mediaController != null) {
            mediaController.removeListener(miniPlayerListener);
            mediaController = null;
        }
        if (controllerFuture != null) {
            MediaController.releaseFuture(controllerFuture);
            controllerFuture = null;
        }
    }

    private boolean hasVideoPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasAudioPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_AUDIO)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void checkPermissionsAndLoad() {
        boolean needVideo = !hasVideoPermission();
        boolean needAudio = !hasAudioPermission();
        boolean needNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED;

        if (!hasRequestedInitialPermissions && (needVideo || needAudio || needNotif)) {
            hasRequestedInitialPermissions = true;
            launchPermissionPrompt();
        } else {
            loadMediaInBackground();
        }
    }

    private void launchPermissionPrompt() {
        List<String> permissions = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!hasVideoPermission()) permissions.add(Manifest.permission.READ_MEDIA_VIDEO);
            if (!hasAudioPermission()) permissions.add(Manifest.permission.READ_MEDIA_AUDIO);
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.POST_NOTIFICATIONS);
            }
        } else {
            if (!hasVideoPermission()) permissions.add(Manifest.permission.READ_EXTERNAL_STORAGE);
        }

        if (!permissions.isEmpty()) {
            requestPermissionsLauncher.launch(permissions.toArray(new String[0]));
        } else {
            loadMediaInBackground();
        }
    }

    private void loadMediaInBackground() {
        final boolean canReadVideos = hasVideoPermission();
        final boolean canReadAudio = hasAudioPermission();

        scanExecutor.execute(() -> {
            List<MediaItem> scannedVideos = canReadVideos ? queryVideos() : new ArrayList<>();
            List<MediaItem> scannedAudio = canReadAudio ? queryAudio() : new ArrayList<>();

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                videoList.clear();
                videoList.addAll(scannedVideos);
                audioList.clear();
                audioList.addAll(scannedAudio);
                refreshActiveTabUI(false);
            });
        });
    }

    private List<MediaItem> queryVideos() {
        List<MediaItem> items = new ArrayList<>();
        ContentResolver resolver = getContentResolver();
        String[] projection = {
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.MIME_TYPE
        };
        String selection = MediaStore.Video.Media.IS_PENDING + "=0 AND " + MediaStore.Video.Media.SIZE + ">0";

        try (Cursor cursor = resolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                MediaStore.Video.Media.DATE_ADDED + " DESC"
        )) {
            if (cursor == null) return items;
            int idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
            int nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME);
            int durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION);
            int sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE);
            int mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE);

            while (cursor.moveToNext()) {
                long id = cursor.getLong(idCol);
                String name = cursor.getString(nameCol);
                long duration = cursor.getLong(durCol);
                long size = cursor.getLong(sizeCol);
                String mime = cursor.getString(mimeCol);
                Uri uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id);

                if (!isReadableUri(resolver, uri)) continue;

                Bundle extras = new Bundle();
                extras.putBoolean(MediaUtils.EXTRA_IS_AUDIO, false);
                extras.putLong(MediaUtils.EXTRA_DURATION_MS, duration);
                extras.putLong(MediaUtils.EXTRA_FILE_SIZE, size);

                String resolvedTitle = name != null ? name : "Video " + id;
                MediaMetadata metadata = new MediaMetadata.Builder()
                        .setTitle(resolvedTitle)
                        .setDisplayTitle(resolvedTitle)
                        .setArtist("أملي • Video")
                        .setArtworkUri(uri)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_VIDEO)
                        .setExtras(extras)
                        .build();

                MediaItem.Builder builder = new MediaItem.Builder()
                        .setUri(uri)
                        .setMediaId("v_" + id)
                        .setMediaMetadata(metadata);
                if (mime != null) {
                    builder.setMimeType(mime);
                }
                items.add(builder.build());
            }
        } catch (Exception ignored) {
        }
        return items;
    }

    private List<MediaItem> queryAudio() {
        List<MediaItem> items = new ArrayList<>();
        ContentResolver resolver = getContentResolver();
        String[] projection = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.DISPLAY_NAME,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.MIME_TYPE
        };
        String selection = MediaStore.Audio.Media.IS_PENDING + "=0 AND " + MediaStore.Audio.Media.SIZE + ">0";

        try (Cursor cursor = resolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                MediaStore.Audio.Media.DATE_ADDED + " DESC"
        )) {
            if (cursor == null) return items;
            int idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID);
            int nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME);
            int titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE);
            int artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST);
            int albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID);
            int durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION);
            int sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE);
            int mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE);

            while (cursor.moveToNext()) {
                long id = cursor.getLong(idCol);
                String displayName = cursor.getString(nameCol);
                String title = cursor.getString(titleCol);
                String artist = cursor.getString(artistCol);
                long albumId = cursor.getLong(albumIdCol);
                long duration = cursor.getLong(durCol);
                long size = cursor.getLong(sizeCol);
                String mime = cursor.getString(mimeCol);
                Uri uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id);

                if (!isReadableUri(resolver, uri)) continue;

                String resolvedTitle = (title != null && !title.trim().isEmpty())
                        ? title
                        : (displayName != null ? displayName : "Audio " + id);

                String resolvedArtist = (artist != null && !artist.trim().isEmpty()
                        && !"<unknown>".equalsIgnoreCase(artist.trim()))
                        ? artist.trim()
                        : "أملي • Audio";

                Bundle extras = new Bundle();
                extras.putBoolean(MediaUtils.EXTRA_IS_AUDIO, true);
                extras.putLong(MediaUtils.EXTRA_DURATION_MS, duration);
                extras.putLong(MediaUtils.EXTRA_FILE_SIZE, size);

                Uri artUri = (albumId > 0)
                        ? ContentUris.withAppendedId(ALBUM_ART_URI, albumId)
                        : uri;

                MediaMetadata metadata = new MediaMetadata.Builder()
                        .setTitle(resolvedTitle)
                        .setDisplayTitle(resolvedTitle)
                        .setArtist(resolvedArtist)
                        .setArtworkUri(artUri)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                        .setExtras(extras)
                        .build();

                MediaItem.Builder builder = new MediaItem.Builder()
                        .setUri(uri)
                        .setMediaId("a_" + id)
                        .setMediaMetadata(metadata);
                if (mime != null) {
                    builder.setMimeType(mime);
                }
                items.add(builder.build());
            }
        } catch (Exception ignored) {
        }
        return items;
    }

    private boolean isReadableUri(ContentResolver resolver, Uri uri) {
        try (ParcelFileDescriptor pfd = resolver.openFileDescriptor(uri, "r")) {
            return pfd != null;
        } catch (Exception e) {
            return false;
        }
    }

    private void refreshActiveTabUI(boolean scrollToTop) {
        List<MediaItem> activeList = (currentTab == TAB_AUDIO) ? audioList : videoList;
        etSearch.setHint(currentTab == TAB_AUDIO ? R.string.search_audio_hint : R.string.search_videos_hint);

        String query = etSearch.getText() != null ? etSearch.getText().toString() : "";
        adapter.updateItems(activeList, query);
        if (scrollToTop) {
            recyclerView.scrollToPosition(0);
        }

        if (activeList.isEmpty()) {
            tvMediaCount.setVisibility(View.GONE);
        } else {
            tvMediaCount.setVisibility(View.VISIBLE);
            tvMediaCount.setText(activeList.size() + (currentTab == TAB_AUDIO ? " audio" : " videos"));
        }

        updateEmptyStateVisibility();
        updatePlaybackChrome();
    }

    private void updateEmptyStateVisibility() {
        boolean hasPermission = (currentTab == TAB_AUDIO) ? hasAudioPermission() : hasVideoPermission();
        if (!hasPermission) {
            recyclerView.setVisibility(View.GONE);
            emptyStateContainer.setVisibility(View.VISIBLE);
            tvEmptyState.setText(R.string.permission_required);
            btnGrantPermission.setVisibility(View.VISIBLE);
            return;
        }

        btnGrantPermission.setVisibility(View.GONE);
        if (adapter.getItemCount() == 0) {
            recyclerView.setVisibility(View.GONE);
            emptyStateContainer.setVisibility(View.VISIBLE);
            tvEmptyState.setText(currentTab == TAB_AUDIO ? R.string.empty_audio : R.string.empty_videos);
        } else {
            recyclerView.setVisibility(View.VISIBLE);
            emptyStateContainer.setVisibility(View.GONE);
        }
    }

    private void onMediaItemClicked(@NonNull MediaItem clickedItem) {
        if (mediaController == null) return;
        List<MediaItem> activeList = (currentTab == TAB_AUDIO) ? audioList : videoList;
        int index = activeList.indexOf(clickedItem);
        if (index == -1) return;

        mediaController.setMediaItems(activeList, index, 0L);
        mediaController.prepare();
        mediaController.play();
        openPlayerActivity();
    }

    private void updatePlaybackChrome() {
        if (mediaController == null || mediaController.getMediaItemCount() == 0) {
            dynamicIslandCard.setVisibility(View.GONE);
            miniPlayerBar.setVisibility(View.GONE);
            islandEqualizer.setPlaying(false);
            miniEqualizer.setPlaying(false);
            adapter.setCurrentPlaybackState(null, false);
            return;
        }

        MediaItem current = mediaController.getCurrentMediaItem();
        if (current == null) {
            dynamicIslandCard.setVisibility(View.GONE);
            miniPlayerBar.setVisibility(View.GONE);
            adapter.setCurrentPlaybackState(null, false);
            return;
        }

        boolean isPlaying = mediaController.isPlaying();
        boolean isAudio = MediaUtils.isAudioItem(current);
        String title = current.mediaMetadata.title != null
                ? current.mediaMetadata.title.toString() : "Unknown Media";
        String sub = current.mediaMetadata.artist != null
                ? current.mediaMetadata.artist.toString() : (isAudio ? "Audio" : "Video");

        adapter.setCurrentPlaybackState(current.mediaId, isPlaying);

        // Update Dynamic Island
        dynamicIslandCard.setVisibility(View.VISIBLE);
        tvIslandTitle.setText(title);
        tvIslandBigTitle.setText(title);
        tvIslandBigSub.setText((isPlaying ? "Playing • " : "Paused • ") + sub);
        islandEqualizer.setPlaying(isPlaying);
        btnIslandCompactPlay.setImageResource(isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);
        btnIslandPlayPause.setImageResource(isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);

        int fallback = isAudio ? R.drawable.ic_audio_artwork : R.drawable.ic_video_library;
        MediaUtils.loadThumbnailAsync(this, current, ivIslandThumb, fallback);
        MediaUtils.loadThumbnailAsync(this, current, ivIslandBigArt, fallback);

        handler.removeCallbacks(islandProgressRunnable);
        if (isIslandExpanded) {
            updateIslandProgress();
            if (isPlaying) {
                handler.post(islandProgressRunnable);
            }
        }

        // Update Floating Glass Mini-Player
        miniPlayerBar.setVisibility(View.VISIBLE);
        MediaUtils.loadThumbnailAsync(this, current, ivMiniIcon, fallback);
        tvMiniTitle.setText(title);
        tvMiniSubtitle.setText((isPlaying ? "Playing • " : "Paused • ") + sub);
        miniEqualizer.setPlaying(isPlaying);
        btnMiniPlayPause.setImageResource(isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);
    }

    private void updateIslandProgress() {
        if (mediaController == null || isIslandSeeking) return;
        long pos = Math.max(0L, mediaController.getCurrentPosition());
        long dur = mediaController.getDuration();
        if (dur != C.TIME_UNSET && dur > 0) {
            int max = (int) Math.min(Integer.MAX_VALUE, dur);
            islandSeekBar.setMax(max);
            islandSeekBar.setProgress((int) Math.min(max, pos));
            tvIslandDur.setText(MediaUtils.formatTime(dur));
        } else {
            islandSeekBar.setMax(0);
            islandSeekBar.setProgress(0);
            tvIslandDur.setText("0:00");
        }
        tvIslandPos.setText(MediaUtils.formatTime(pos));
    }
}
