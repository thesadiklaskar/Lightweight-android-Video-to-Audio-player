package com.opensource.myhope;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.util.Size;
import android.view.View;
import android.widget.ImageView;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import java.io.InputStream;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MediaUtils {
    public static final String EXTRA_IS_AUDIO = "is_audio";
    public static final String EXTRA_DURATION_MS = "duration_ms";
    public static final String EXTRA_FILE_SIZE = "file_size";

    private static final int THUMB_CACHE_KB = 4 * 1024; // 4 MB bounded RAM cache

    private static final class LoaderHolder {
        static final LruCache<String, Bitmap> THUMB_CACHE = new LruCache<String, Bitmap>(THUMB_CACHE_KB) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return Math.max(1, value.getByteCount() / 1024);
            }
        };
        static final ExecutorService THUMB_EXECUTOR = Executors.newFixedThreadPool(2);
        static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    }

    private MediaUtils() {}

    public static String formatTime(long ms) {
        if (ms <= 0) return "0:00";
        long totalSeconds = ms / 1000;
        long seconds = totalSeconds % 60;
        long minutes = (totalSeconds / 60) % 60;
        long hours = totalSeconds / 3600;
        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.US, "%d:%02d", minutes, seconds);
    }

    public static String formatSize(long bytes) {
        if (bytes <= 0) return "";
        if (bytes >= 1024L * 1024L * 1024L) {
            return String.format(Locale.US, "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0));
        }
        if (bytes >= 1024L * 1024L) {
            return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
        }
        return String.format(Locale.US, "%d KB", Math.max(1, bytes / 1024L));
    }

    public static boolean isAudioItem(MediaItem item) {
        if (item == null) return false;
        Bundle extras = item.mediaMetadata.extras;
        if (extras != null && extras.containsKey(EXTRA_IS_AUDIO)) {
            return extras.getBoolean(EXTRA_IS_AUDIO, false);
        }
        Integer mediaType = item.mediaMetadata.mediaType;
        if (mediaType != null) {
            if (mediaType == MediaMetadata.MEDIA_TYPE_MUSIC) return true;
            if (mediaType == MediaMetadata.MEDIA_TYPE_VIDEO) return false;
        }
        if (item.localConfiguration != null && item.localConfiguration.mimeType != null) {
            return item.localConfiguration.mimeType.startsWith("audio/");
        }
        return false;
    }

    public static String buildMetaSummary(MediaItem item) {
        if (item == null || item.mediaMetadata.extras == null) return "";
        Bundle extras = item.mediaMetadata.extras;
        long duration = extras.getLong(EXTRA_DURATION_MS, 0L);
        long size = extras.getLong(EXTRA_FILE_SIZE, 0L);
        String durStr = duration > 0 ? formatTime(duration) : "";
        String sizeStr = size > 0 ? formatSize(size) : "";
        if (!durStr.isEmpty() && !sizeStr.isEmpty()) {
            return durStr + " • " + sizeStr;
        }
        return !durStr.isEmpty() ? durStr : sizeStr;
    }

    /**
     * Loads cached or on-demand thumbnail for a video or audio MediaItem asynchronously.
     */
    public static void loadThumbnailAsync(Context context, MediaItem item, ImageView target, int fallbackRes) {
        if (item == null || target == null) return;
        final String key = item.mediaId;
        target.setTag(key);

        Bitmap cached = LoaderHolder.THUMB_CACHE.get(key);
        if (cached != null && !cached.isRecycled()) {
            target.setImageBitmap(cached);
            target.clearColorFilter();
            return;
        }

        target.setImageResource(fallbackRes);
        final Uri artUri = item.mediaMetadata.artworkUri;
        final Uri itemUri = item.localConfiguration != null ? item.localConfiguration.uri : null;
        final Context appCtx = context.getApplicationContext();

        LoaderHolder.THUMB_EXECUTOR.execute(() -> {
            Bitmap bmp = loadArtworkBitmap(appCtx, artUri, itemUri, 160);
            if (bmp != null) {
                LoaderHolder.THUMB_CACHE.put(key, bmp);
                LoaderHolder.MAIN_HANDLER.post(() -> {
                    if (key.equals(target.getTag())) {
                        target.clearColorFilter();
                        target.setImageBitmap(bmp);
                    }
                });
            }
        });
    }

    public static Bitmap loadArtworkBitmap(Context context, Uri primaryUri, Uri fallbackUri, int sizePx) {
        ContentResolver resolver = context.getContentResolver();
        Bitmap bmp = tryLoadUriBitmap(resolver, primaryUri, sizePx);
        if (bmp == null && fallbackUri != null && !fallbackUri.equals(primaryUri)) {
            bmp = tryLoadUriBitmap(resolver, fallbackUri, sizePx);
        }
        return bmp;
    }

    private static Bitmap tryLoadUriBitmap(ContentResolver resolver, Uri uri, int sizePx) {
        if (uri == null) return null;
        try {
            return resolver.loadThumbnail(uri, new Size(sizePx, sizePx), null);
        } catch (Exception ignored) {
        }
        try (InputStream is = resolver.openInputStream(uri)) {
            if (is != null) {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inPreferredConfig = Bitmap.Config.RGB_565;
                Bitmap raw = BitmapFactory.decodeStream(is, null, opts);
                if (raw != null) {
                    if (raw.getWidth() > sizePx * 2 || raw.getHeight() > sizePx * 2) {
                        Bitmap scaled = Bitmap.createScaledBitmap(raw, sizePx, sizePx, true);
                        raw.recycle();
                        return scaled;
                    }
                    return raw;
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public static Bitmap getFallbackArtworkBitmap(Context context, int sizePx) {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inPreferredConfig = Bitmap.Config.RGB_565;
        Bitmap bmp = BitmapFactory.decodeResource(context.getResources(), R.drawable.ic_audio_artwork, opts);
        if (bmp != null && (bmp.getWidth() > sizePx || bmp.getHeight() > sizePx)) {
            Bitmap scaled = Bitmap.createScaledBitmap(bmp, sizePx, sizePx, true);
            bmp.recycle();
            return scaled;
        }
        return bmp;
    }

    /**
     * Extracts a rich dark ambient color from artwork for Apple Music's dynamic gradient backdrop.
     */
    public static int extractAmbientColor(Context context, Bitmap bmp) {
        int fallback = ContextCompat.getColor(context, R.color.player_ambient_default);
        if (bmp == null || bmp.isRecycled()) return fallback;
        try {
            Bitmap tiny = Bitmap.createScaledBitmap(bmp, 8, 8, true);
            long rSum = 0, gSum = 0, bSum = 0;
            int count = 0;
            for (int y = 0; y < 8; y++) {
                for (int x = 0; x < 8; x++) {
                    int c = tiny.getPixel(x, y);
                    int r = Color.red(c);
                    int g = Color.green(c);
                    int b = Color.blue(c);
                    // Skip near-black and near-white pixels to favor true hue
                    int max = Math.max(r, Math.max(g, b));
                    int min = Math.min(r, Math.min(g, b));
                    if (max > 35 && min < 230) {
                        rSum += r;
                        gSum += g;
                        bSum += b;
                        count++;
                    }
                }
            }
            tiny.recycle();
            if (count == 0) return fallback;
            float[] hsv = new float[3];
            Color.RGBToHSV((int) (rSum / count), (int) (gSum / count), (int) (bSum / count), hsv);
            hsv[1] = Math.min(0.85f, Math.max(0.35f, hsv[1]));
            hsv[2] = 0.28f; // Deep dark backdrop preserving high white text contrast
            return Color.HSVToColor(hsv);
        } catch (Exception e) {
            return fallback;
        }
    }

    public static void animateTap(View view) {
        if (view == null) return;
        view.animate().cancel();
        view.animate()
                .scaleX(0.88f)
                .scaleY(0.88f)
                .setDuration(75)
                .withEndAction(() -> view.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(140)
                        .start())
                .start();
    }

    public static void applySystemBarInsets(View topView, View bottomView) {
        if (topView != null) {
            final int origLeft = topView.getPaddingLeft();
            final int origTop = topView.getPaddingTop();
            final int origRight = topView.getPaddingRight();
            final int origBottom = topView.getPaddingBottom();
            ViewCompat.setOnApplyWindowInsetsListener(topView, (v, insets) -> {
                Insets bars = insets.getInsets(
                        WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
                v.setPadding(
                        origLeft + bars.left,
                        origTop + bars.top,
                        origRight + bars.right,
                        origBottom
                );
                return insets;
            });
        }
        if (bottomView != null) {
            final int origLeft = bottomView.getPaddingLeft();
            final int origTop = bottomView.getPaddingTop();
            final int origRight = bottomView.getPaddingRight();
            final int origBottom = bottomView.getPaddingBottom();
            ViewCompat.setOnApplyWindowInsetsListener(bottomView, (v, insets) -> {
                Insets bars = insets.getInsets(
                        WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
                v.setPadding(
                        origLeft + bars.left,
                        origTop,
                        origRight + bars.right,
                        origBottom + bars.bottom
                );
                return insets;
            });
        }
    }
}
