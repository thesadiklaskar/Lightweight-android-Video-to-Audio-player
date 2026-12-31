package com.opensource.myhope;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

/**
 * Lightweight animated 3-bar waveform equalizer (Apple Music / Dynamic Island style).
 * Automatically pauses its ValueAnimator when detached or not playing to save battery.
 */
public class EqualizerView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF barRect = new RectF();
    private ValueAnimator animator;
    private float phase = 0f;
    private boolean playing = false;

    public EqualizerView(Context context) {
        this(context, null);
    }

    public EqualizerView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public EqualizerView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        paint.setColor(ContextCompat.getColor(context, R.color.accent));
    }

    public void setPlaying(boolean isPlaying) {
        if (this.playing == isPlaying) return;
        this.playing = isPlaying;
        if (isPlaying && isAttachedToWindow() && getVisibility() == VISIBLE) {
            startAnim();
        } else {
            stopAnim();
            invalidate();
        }
    }

    private void startAnim() {
        if (animator == null) {
            animator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
            animator.setDuration(900);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(a -> {
                phase = (float) a.getAnimatedValue();
                invalidate();
            });
        }
        if (!animator.isStarted()) {
            animator.start();
        }
    }

    private void stopAnim() {
        if (animator != null && animator.isStarted()) {
            animator.cancel();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (playing && getVisibility() == VISIBLE) {
            startAnim();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnim();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE && playing && isAttachedToWindow()) {
            startAnim();
        } else {
            stopAnim();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float barW = w / 5f;
        float gap = barW;
        float radius = barW / 2f;

        for (int i = 0; i < 3; i++) {
            float fraction = playing
                    ? 0.28f + 0.68f * (0.5f + 0.5f * (float) Math.sin(phase + i * 1.4f))
                    : (i == 1 ? 0.45f : 0.26f);
            float barH = Math.max(barW, h * fraction);
            float left = i * (barW + gap);
            float top = h - barH;
            barRect.set(left, top, left + barW, h);
            canvas.drawRoundRect(barRect, radius, radius, paint);
        }
    }
}
