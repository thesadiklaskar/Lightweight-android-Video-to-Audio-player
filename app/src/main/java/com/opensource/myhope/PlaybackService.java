package com.opensource.myhope;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.util.BitmapLoader;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.CacheBitmapLoader;
import androidx.media3.session.CommandButton;
import androidx.media3.session.DefaultMediaNotificationProvider;
import androidx.media3.session.MediaNotification;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;
import androidx.media3.session.SessionCommand;
import androidx.media3.session.SessionCommands;
import androidx.media3.session.SessionResult;
import com.google.common.collect.ImmutableList;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.ListeningExecutorService;
import com.google.common.util.concurrent.MoreExecutors;
import java.util.concurrent.Executors;

@OptIn(markerClass = UnstableApi.class)
public class PlaybackService extends MediaSessionService {
    private static final String CUSTOM_CMD_REWIND = "com.opensource.myhope.REWIND_10";
    private static final String CUSTOM_CMD_FORWARD = "com.opensource.myhope.FORWARD_10";

    private MediaSession mediaSession = null;
    private ExoPlayer player = null;
    private ListeningExecutorService bitmapExecutor = null;

    @Override
    public void onCreate() {
        super.onCreate();
        ensureLockscreenChannel();

        bitmapExecutor = MoreExecutors.listeningDecorator(Executors.newSingleThreadExecutor());

        AudioAttributes audioAttributes = new AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build();

        player = new ExoPlayer.Builder(this)
                .setAudioAttributes(audioAttributes, true)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .setSeekBackIncrementMs(10_000)
                .setSeekForwardIncrementMs(10_000)
                .build();

        player.addListener(new Player.Listener() {
            @Override
            public void onPlayerError(@NonNull PlaybackException error) {
                if (player != null && player.hasNextMediaItem()) {
                    player.seekToNextMediaItem();
                    player.prepare();
                    player.play();
                }
            }
        });

        SessionCommand rewindCmd = new SessionCommand(CUSTOM_CMD_REWIND, Bundle.EMPTY);
        SessionCommand forwardCmd = new SessionCommand(CUSTOM_CMD_FORWARD, Bundle.EMPTY);

        CommandButton rewindBtn = new CommandButton.Builder()
                .setSessionCommand(rewindCmd)
                .setIconResId(R.drawable.ic_replay_10)
                .setDisplayName("Rewind 10s")
                .build();

        CommandButton forwardBtn = new CommandButton.Builder()
                .setSessionCommand(forwardCmd)
                .setIconResId(R.drawable.ic_forward_10)
                .setDisplayName("Forward 10s")
                .build();

        ImmutableList<CommandButton> customLayout = ImmutableList.of(rewindBtn, forwardBtn);

        Intent playerIntent = new Intent(this, PlayerActivity.class);
        PendingIntent sessionActivity = PendingIntent.getActivity(
                this,
                0,
                playerIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        MediaSession.Callback sessionCallback = new MediaSession.Callback() {
            @NonNull
            @Override
            public MediaSession.ConnectionResult onConnect(
                    @NonNull MediaSession session,
                    @NonNull MediaSession.ControllerInfo controller) {
                MediaSession.ConnectionResult base = MediaSession.Callback.super.onConnect(session, controller);
                SessionCommands sessionCommands = base.availableSessionCommands.buildUpon()
                        .add(rewindCmd)
                        .add(forwardCmd)
                        .build();
                return new MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(sessionCommands)
                        .setAvailablePlayerCommands(base.availablePlayerCommands)
                        .setCustomLayout(customLayout)
                        .build();
            }

            @NonNull
            @Override
            public ListenableFuture<SessionResult> onCustomCommand(
                    @NonNull MediaSession session,
                    @NonNull MediaSession.ControllerInfo controller,
                    @NonNull SessionCommand customCommand,
                    @NonNull Bundle args) {
                if (CUSTOM_CMD_REWIND.equals(customCommand.customAction)) {
                    session.getPlayer().seekBack();
                    return Futures.immediateFuture(new SessionResult(SessionResult.RESULT_SUCCESS));
                }
                if (CUSTOM_CMD_FORWARD.equals(customCommand.customAction)) {
                    session.getPlayer().seekForward();
                    return Futures.immediateFuture(new SessionResult(SessionResult.RESULT_SUCCESS));
                }
                return MediaSession.Callback.super.onCustomCommand(session, controller, customCommand, args);
            }
        };

        mediaSession = new MediaSession.Builder(this, player)
                .setSessionActivity(sessionActivity)
                .setCallback(sessionCallback)
                .setCustomLayout(customLayout)
                .setPeriodicPositionUpdateEnabled(true)
                .setBitmapLoader(new CacheBitmapLoader(new LocalMediaBitmapLoader(this, bitmapExecutor)))
                .build();

        DefaultMediaNotificationProvider notificationProvider = new DefaultMediaNotificationProvider(this) {
            @NonNull
            @Override
            protected int[] addNotificationActions(
                    @NonNull MediaSession session,
                    @NonNull ImmutableList<CommandButton> mediaButtons,
                    @NonNull NotificationCompat.Builder builder,
                    @NonNull MediaNotification.ActionFactory actionFactory) {
                builder.setVisibility(NotificationCompat.VISIBILITY_PUBLIC);
                builder.setColor(ContextCompat.getColor(PlaybackService.this, R.color.accent));
                return super.addNotificationActions(session, mediaButtons, builder, actionFactory);
            }
        };
        notificationProvider.setSmallIcon(R.drawable.ic_stat_amali);
        setMediaNotificationProvider(notificationProvider);
    }

    private void ensureLockscreenChannel() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm == null) return;
        NotificationChannel channel = new NotificationChannel(
                DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID,
                getString(R.string.app_name) + " Playback",
                NotificationManager.IMPORTANCE_LOW
        );
        channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        channel.setShowBadge(false);
        nm.createNotificationChannel(channel);
    }

    @Override
    public MediaSession onGetSession(@NonNull MediaSession.ControllerInfo controllerInfo) {
        return mediaSession;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        if (player == null || !player.getPlayWhenReady() || player.getMediaItemCount() == 0) {
            releaseSessionAndStop();
            return;
        }
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public void onDestroy() {
        releaseSessionAndStop();
        if (bitmapExecutor != null) {
            bitmapExecutor.shutdownNow();
            bitmapExecutor = null;
        }
        super.onDestroy();
    }

    private void releaseSessionAndStop() {
        if (mediaSession != null) {
            if (player != null) {
                player.stop();
                player.release();
                player = null;
            }
            mediaSession.release();
            mediaSession = null;
        }
        stopSelf();
    }

    /**
     * Loads real video thumbnails / album art or falls back to the Amali emblem so
     * Android's Lock Screen and Dynamic Island always display crisp artwork.
     */
    private static final class LocalMediaBitmapLoader implements BitmapLoader {
        private final Context context;
        private final ListeningExecutorService executor;

        LocalMediaBitmapLoader(Context context, ListeningExecutorService executor) {
            this.context = context.getApplicationContext();
            this.executor = executor;
        }

        @NonNull
        @Override
        public ListenableFuture<Bitmap> decodeBitmap(@NonNull byte[] data) {
            return executor.submit(() -> {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inPreferredConfig = Bitmap.Config.RGB_565;
                Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length, opts);
                return bmp != null ? bmp : MediaUtils.getFallbackArtworkBitmap(context, 256);
            });
        }

        @NonNull
        @Override
        public ListenableFuture<Bitmap> loadBitmap(@NonNull Uri uri, @Nullable BitmapFactory.Options options) {
            return executor.submit(() -> {
                Bitmap bmp = MediaUtils.loadArtworkBitmap(context, uri, null, 256);
                return bmp != null ? bmp : MediaUtils.getFallbackArtworkBitmap(context, 256);
            });
        }

        @Nullable
        @Override
        public ListenableFuture<Bitmap> loadBitmapFromMetadata(@NonNull MediaMetadata metadata) {
            if (metadata.artworkData != null) {
                return decodeBitmap(metadata.artworkData);
            }
            if (metadata.artworkUri != null) {
                return loadBitmap(metadata.artworkUri, null);
            }
            return executor.submit(() -> MediaUtils.getFallbackArtworkBitmap(context, 256));
        }
    }
}
