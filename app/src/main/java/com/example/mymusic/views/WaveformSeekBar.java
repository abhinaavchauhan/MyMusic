package com.example.mymusic.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.ColorInt;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.mymusic.R;

/**
 * Interactive waveform seek bar supporting real extracted audio amplitude arrays and dynamic accent tinting.
 */
public class WaveformSeekBar extends View {

    private static final int DEFAULT_BAR_COUNT = 96;

    private final RectF barRect = new RectF();
    private Paint wavePaint;
    private Paint progressPaint;
    private float[] waveform;
    private float progress = 0f;
    private OnProgressListener listener;
    private boolean isDragging = false;

    private float waveGap = 5f;
    private float waveWidth = 6f;
    private float waveCornerRadius = 3f;

    public interface OnProgressListener {
        void onProgressChanged(float progress, boolean fromUser);
    }

    public WaveformSeekBar(Context context) {
        super(context);
        init();
    }

    public WaveformSeekBar(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        int waveColor = ContextCompat.getColor(getContext(), R.color.glass_white_20);
        int progressColor = ContextCompat.getColor(getContext(), R.color.neon_purple_light);

        wavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        wavePaint.setColor(waveColor);
        wavePaint.setStyle(Paint.Style.FILL);

        progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        progressPaint.setColor(progressColor);
        progressPaint.setStyle(Paint.Style.FILL);

        resetBaselineWaveform();
    }

    /**
     * Sets a neutral baseline waveform before real audio analysis finishes.
     */
    public void resetBaselineWaveform() {
        waveform = new float[DEFAULT_BAR_COUNT];
        for (int i = 0; i < waveform.length; i++) {
            waveform[i] = 0.28f;
        }
        invalidate();
    }

    /**
     * Updates the rendered bars using real extracted normalized peaks [0.0..1.0].
     */
    public void setWaveform(float[] bars) {
        if (bars == null || bars.length == 0) {
            resetBaselineWaveform();
            return;
        }
        this.waveform = bars;
        invalidate();
    }

    public void setProgressColor(@ColorInt int color) {
        progressPaint.setColor(color);
        invalidate();
    }

    public void setInactiveColor(@ColorInt int color) {
        wavePaint.setColor(color);
        invalidate();
    }

    public void setProgress(float progress) {
        if (!isDragging) {
            this.progress = Math.max(0f, Math.min(1f, progress));
            invalidate();
        }
    }

    public void setOnProgressListener(OnProgressListener listener) {
        this.listener = listener;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (waveform == null || waveform.length == 0) return;

        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) return;

        int barsToDraw = Math.min(Math.max(1, (int) (width / (waveWidth + waveGap))), waveform.length);
        float step = (float) waveform.length / barsToDraw;
        float totalWaveWidth = barsToDraw * (waveWidth + waveGap) - waveGap;
        float startX = (width - totalWaveWidth) / 2f;
        float progressX = startX + totalWaveWidth * progress;

        for (int i = 0; i < barsToDraw; i++) {
            int sampleIdx = Math.min(waveform.length - 1, (int) (i * step));
            float barHeight = Math.max(8f, height * waveform[sampleIdx]);
            float left = startX + i * (waveWidth + waveGap);
            float right = left + waveWidth;
            float top = (height - barHeight) / 2f;
            float bottom = top + barHeight;

            barRect.set(left, top, right, bottom);

            if (right <= progressX) {
                canvas.drawRoundRect(barRect, waveCornerRadius, waveCornerRadius, progressPaint);
            } else if (left >= progressX) {
                canvas.drawRoundRect(barRect, waveCornerRadius, waveCornerRadius, wavePaint);
            } else {
                canvas.drawRoundRect(barRect, waveCornerRadius, waveCornerRadius, wavePaint);
                canvas.save();
                canvas.clipRect(left, top, progressX, bottom);
                canvas.drawRoundRect(barRect, waveCornerRadius, waveCornerRadius, progressPaint);
                canvas.restore();
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled() || waveform == null || waveform.length == 0) return false;

        int width = getWidth();
        if (width <= 0) return false;

        int barsToDraw = Math.min(Math.max(1, (int) (width / (waveWidth + waveGap))), waveform.length);
        float totalWaveWidth = barsToDraw * (waveWidth + waveGap) - waveGap;
        float startX = (width - totalWaveWidth) / 2f;

        float newProgress = (event.getX() - startX) / Math.max(1f, totalWaveWidth);
        newProgress = Math.max(0f, Math.min(1f, newProgress));

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                isDragging = true;
                getParent().requestDisallowInterceptTouchEvent(true);
                progress = newProgress;
                invalidate();
                if (listener != null) listener.onProgressChanged(progress, true);
                return true;
            case MotionEvent.ACTION_MOVE:
                progress = newProgress;
                invalidate();
                if (listener != null) listener.onProgressChanged(progress, true);
                return true;
            case MotionEvent.ACTION_UP:
                isDragging = false;
                getParent().requestDisallowInterceptTouchEvent(false);
                progress = newProgress;
                invalidate();
                if (listener != null) listener.onProgressChanged(progress, true);
                performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                isDragging = false;
                getParent().requestDisallowInterceptTouchEvent(false);
                progress = newProgress;
                invalidate();
                if (listener != null) listener.onProgressChanged(progress, true);
                return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
