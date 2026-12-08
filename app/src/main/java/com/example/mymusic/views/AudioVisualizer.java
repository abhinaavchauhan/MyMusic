package com.example.mymusic.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.ColorInt;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.mymusic.R;

/**
 * Renders 32 smooth animated frequency/energy bars driven by live PCM audio amplitudes.
 */
public class AudioVisualizer extends View {

    private Paint paint;
    private float[] amplitudes;
    private final int barCount = 32;
    private float barGap = 6f;
    @ColorInt
    private int startColor;
    @ColorInt
    private int endColor;

    public AudioVisualizer(Context context) {
        super(context);
        init();
    }

    public AudioVisualizer(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        startColor = ContextCompat.getColor(getContext(), R.color.neon_purple_light);
        endColor = ContextCompat.getColor(getContext(), R.color.neon_blue);

        paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(startColor);
        paint.setStyle(Paint.Style.FILL);
        amplitudes = new float[barCount];
    }

    public void setAccentColors(@ColorInt int startColor, @ColorInt int endColor) {
        this.startColor = startColor;
        this.endColor = endColor;
        updateShader(getWidth());
        invalidate();
    }

    public void updateAmplitudes(float[] newAmplitudes) {
        if (newAmplitudes != null && newAmplitudes.length > 0) {
            int len = Math.min(newAmplitudes.length, barCount);
            for (int i = 0; i < len; i++) {
                amplitudes[i] = Math.max(0f, Math.min(1f, newAmplitudes[i]));
            }
            postInvalidateOnAnimation();
        }
    }

    public void clear() {
        for (int i = 0; i < barCount; i++) {
            amplitudes[i] = 0f;
        }
        postInvalidateOnAnimation();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        updateShader(w);
    }

    private void updateShader(int width) {
        if (width > 0) {
            paint.setShader(new LinearGradient(
                    0f, 0f, width, 0f,
                    startColor, endColor,
                    Shader.TileMode.CLAMP
            ));
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) return;

        float barWidth = Math.max(4f, (width - (barCount - 1) * barGap) / barCount);
        float totalUsed = barCount * barWidth + (barCount - 1) * barGap;
        float startX = (width - totalUsed) / 2f;

        for (int i = 0; i < barCount; i++) {
            float amplitude = amplitudes[i];
            float barHeight = Math.max(6f, height * amplitude);

            float left = startX + i * (barWidth + barGap);
            float right = left + barWidth;
            float top = (height - barHeight) / 2f;
            float bottom = top + barHeight;

            canvas.drawRoundRect(left, top, right, bottom, barWidth / 2f, barWidth / 2f, paint);
        }
    }
}
