package com.glassdock.launcher;

import android.graphics.Bitmap;

/**
 * 背景模糊。
 *
 * 做法：先降采样到 1/6，在小图上跑三次盒式模糊（近似高斯），再双线性放回原尺寸。
 * 这样在 1080p 上单帧只需几十微秒，不需要 RenderEffect（API 31+）也不依赖 RenderScript。
 */
public final class Blur {

    private static final float DOWNSCALE = 6f;
    /** 盒式模糊半径与视觉高斯半径的经验换算系数 */
    private static final float SIGMA_FACTOR = 1.7f;

    private Blur() {
    }

    public static Bitmap blur(Bitmap src, float radiusPx) {
        if (src == null || src.isRecycled()) return null;
        int w = src.getWidth();
        int h = src.getHeight();
        if (w < 2 || h < 2) return src.copy(Bitmap.Config.ARGB_8888, true);

        int sw = Math.max(1, Math.round(w / DOWNSCALE));
        int sh = Math.max(1, Math.round(h / DOWNSCALE));

        Bitmap small = Bitmap.createScaledBitmap(src, sw, sh, true);
        int[] px = new int[sw * sh];
        small.getPixels(px, 0, sw, 0, 0, sw, sh);

        int r = Math.max(1, Math.round(radiusPx / (DOWNSCALE * SIGMA_FACTOR)));
        r = Math.min(r, Math.min(sw, sh) - 1);
        if (r > 0) {
            boxBlur(px, sw, sh, r);
        }

        small.setPixels(px, 0, sw, 0, 0, sw, sh);
        Bitmap out = Bitmap.createScaledBitmap(small, w, h, true);
        if (out != small) {
            small.recycle();
        }
        return out;
    }

    /** 三次盒式模糊，分水平/垂直两趟滑动窗口实现 */
    private static void boxBlur(int[] pixels, int w, int h, int r) {
        int[] tmp = new int[pixels.length];
        for (int pass = 0; pass < 3; pass++) {
            horizontal(pixels, tmp, w, h, r);
            vertical(tmp, pixels, w, h, r);
        }
    }

    private static void horizontal(int[] in, int[] out, int w, int h, int r) {
        int div = 2 * r + 1;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            int sa = 0, sr = 0, sg = 0, sb = 0;
            for (int i = -r; i <= r; i++) {
                int c = in[row + clamp(i, 0, w - 1)];
                sa += (c >>> 24);
                sr += (c >> 16) & 0xff;
                sg += (c >> 8) & 0xff;
                sb += c & 0xff;
            }
            for (int x = 0; x < w; x++) {
                out[row + x] = ((sa / div) << 24) | ((sr / div) << 16)
                        | ((sg / div) << 8) | (sb / div);
                int add = in[row + clamp(x + r + 1, 0, w - 1)];
                int sub = in[row + clamp(x - r, 0, w - 1)];
                sa += (add >>> 24) - (sub >>> 24);
                sr += ((add >> 16) & 0xff) - ((sub >> 16) & 0xff);
                sg += ((add >> 8) & 0xff) - ((sub >> 8) & 0xff);
                sb += (add & 0xff) - (sub & 0xff);
            }
        }
    }

    private static void vertical(int[] in, int[] out, int w, int h, int r) {
        int div = 2 * r + 1;
        for (int x = 0; x < w; x++) {
            int sa = 0, sr = 0, sg = 0, sb = 0;
            for (int i = -r; i <= r; i++) {
                int c = in[clamp(i, 0, h - 1) * w + x];
                sa += (c >>> 24);
                sr += (c >> 16) & 0xff;
                sg += (c >> 8) & 0xff;
                sb += c & 0xff;
            }
            for (int y = 0; y < h; y++) {
                out[y * w + x] = ((sa / div) << 24) | ((sr / div) << 16)
                        | ((sg / div) << 8) | (sb / div);
                int add = in[clamp(y + r + 1, 0, h - 1) * w + x];
                int sub = in[clamp(y - r, 0, h - 1) * w + x];
                sa += (add >>> 24) - (sub >>> 24);
                sr += ((add >> 16) & 0xff) - ((sub >> 16) & 0xff);
                sg += ((add >> 8) & 0xff) - ((sub >> 8) & 0xff);
                sb += (add & 0xff) - (sub & 0xff);
            }
        }
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
