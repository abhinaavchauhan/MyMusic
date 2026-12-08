package com.example.mymusic.utils;

import android.graphics.Bitmap;

import androidx.annotation.Nullable;

/**
 * Generates fast, smooth blurred bitmaps on a tiny downscaled canvas for full-screen
 * ambient Now Playing backdrops without RenderScript or API-level restrictions.
 */
public final class ImageBlurUtils {

    private ImageBlurUtils() {
    }

    /**
     * Creates an independent mutable ARGB_8888 downscaled copy of {@code source} whose longest
     * side is at most {@code maxDimen}. Safe to call synchronously on the main thread before
     * handing the returned copy to a background worker, because it decouples from Glide's pool.
     */
    @Nullable
    public static Bitmap downscaleCopy(@Nullable Bitmap source, int maxDimen) {
        if (source == null || source.isRecycled() || source.getWidth() <= 0 || source.getHeight() <= 0) {
            return null;
        }
        int srcW = source.getWidth();
        int srcH = source.getHeight();
        int safeMax = Math.max(24, maxDimen);
        float scale = Math.min(1f, (float) safeMax / Math.max(srcW, srcH));
        int w = Math.max(16, Math.round(srcW * scale));
        int h = Math.max(16, Math.round(srcH * scale));

        Bitmap scaled = Bitmap.createScaledBitmap(source, w, h, true);
        if (scaled.getConfig() == Bitmap.Config.ARGB_8888 && scaled.isMutable()) {
            return scaled;
        }
        return scaled.copy(Bitmap.Config.ARGB_8888, true);
    }

    /**
     * Applies a 3-pass separable box blur directly onto a mutable ARGB_8888 bitmap.
     */
    @Nullable
    public static Bitmap blurInPlace(@Nullable Bitmap working, int radius) {
        if (working == null || working.isRecycled() || working.getWidth() <= 0 || working.getHeight() <= 0) {
            return null;
        }
        int w = working.getWidth();
        int h = working.getHeight();
        int safeRadius = Math.max(2, Math.min(20, radius));
        int[] pixels = new int[w * h];
        int[] temp = new int[w * h];
        working.getPixels(pixels, 0, w, 0, 0, w, h);

        for (int pass = 0; pass < 3; pass++) {
            boxBlurHorizontal(pixels, temp, w, h, safeRadius);
            boxBlurVertical(temp, pixels, w, h, safeRadius);
        }

        Bitmap out = working.isMutable() ? working : Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(pixels, 0, w, 0, 0, w, h);
        return out;
    }

    private static void boxBlurHorizontal(int[] src, int[] dst, int w, int h, int r) {
        int window = r * 2 + 1;
        for (int y = 0; y < h; y++) {
            int rowOffset = y * w;
            int aSum = 0, rSum = 0, gSum = 0, bSum = 0;
            for (int i = -r; i <= r; i++) {
                int c = src[rowOffset + clamp(i, 0, w - 1)];
                aSum += (c >>> 24) & 0xFF;
                rSum += (c >>> 16) & 0xFF;
                gSum += (c >>> 8) & 0xFF;
                bSum += c & 0xFF;
            }
            for (int x = 0; x < w; x++) {
                dst[rowOffset + x] = ((aSum / window) << 24)
                        | ((rSum / window) << 16)
                        | ((gSum / window) << 8)
                        | (bSum / window);
                int removeIdx = rowOffset + clamp(x - r, 0, w - 1);
                int addIdx = rowOffset + clamp(x + r + 1, 0, w - 1);
                int cRem = src[removeIdx];
                int cAdd = src[addIdx];
                aSum += ((cAdd >>> 24) & 0xFF) - ((cRem >>> 24) & 0xFF);
                rSum += ((cAdd >>> 16) & 0xFF) - ((cRem >>> 16) & 0xFF);
                gSum += ((cAdd >>> 8) & 0xFF) - ((cRem >>> 8) & 0xFF);
                bSum += (cAdd & 0xFF) - (cRem & 0xFF);
            }
        }
    }

    private static void boxBlurVertical(int[] src, int[] dst, int w, int h, int r) {
        int window = r * 2 + 1;
        for (int x = 0; x < w; x++) {
            int aSum = 0, rSum = 0, gSum = 0, bSum = 0;
            for (int i = -r; i <= r; i++) {
                int c = src[clamp(i, 0, h - 1) * w + x];
                aSum += (c >>> 24) & 0xFF;
                rSum += (c >>> 16) & 0xFF;
                gSum += (c >>> 8) & 0xFF;
                bSum += c & 0xFF;
            }
            for (int y = 0; y < h; y++) {
                dst[y * w + x] = ((aSum / window) << 24)
                        | ((rSum / window) << 16)
                        | ((gSum / window) << 8)
                        | (bSum / window);
                int removeIdx = clamp(y - r, 0, h - 1) * w + x;
                int addIdx = clamp(y + r + 1, 0, h - 1) * w + x;
                int cRem = src[removeIdx];
                int cAdd = src[addIdx];
                aSum += ((cAdd >>> 24) & 0xFF) - ((cRem >>> 24) & 0xFF);
                rSum += ((cAdd >>> 16) & 0xFF) - ((cRem >>> 16) & 0xFF);
                gSum += ((cAdd >>> 8) & 0xFF) - ((cRem >>> 8) & 0xFF);
                bSum += (cAdd & 0xFF) - (cRem & 0xFF);
            }
        }
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }
}
