package com.glassdock.launcher;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

/**
 * 取一张“和屏幕等大”的壁纸位图，作为玻璃面板的背景来源。
 * 必须是屏幕尺寸且已经 centerCrop，玻璃面板才能精确对齐背后的像素。
 */
public final class Wallpaper {

    private Wallpaper() {
    }

    /** 系统壁纸的版本号，用来判断桌面回到前台时壁纸有没有被换掉 */
    public static int id(Context context) {
        try {
            return WallpaperManager.getInstance(context).getWallpaperId(WallpaperManager.FLAG_SYSTEM);
        } catch (Throwable t) {
            return -1;
        }
    }

    public static Bitmap loadScreenBitmap(Context context, int width, int height) {
        if (width <= 0 || height <= 0) {
            width = 1080;
            height = 2400;
        }
        try {
            WallpaperManager manager = WallpaperManager.getInstance(context);
            Drawable drawable = manager.getDrawable();
            Bitmap source = toBitmap(drawable);
            if (source != null) {
                return centerCrop(source, width, height);
            }
        } catch (Throwable ignored) {
            // 动态壁纸 / 无权限 / 部分 ROM 会直接抛异常，走兜底渐变
        }
        return fallback(width, height);
    }

    private static Bitmap toBitmap(Drawable drawable) {
        if (drawable == null) return null;
        if (drawable instanceof BitmapDrawable) {
            Bitmap bitmap = ((BitmapDrawable) drawable).getBitmap();
            if (bitmap != null && !bitmap.isRecycled()) return bitmap;
        }
        int w = Math.max(1, drawable.getIntrinsicWidth());
        int h = Math.max(1, drawable.getIntrinsicHeight());
        try {
            Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(out);
            drawable.setBounds(0, 0, w, h);
            drawable.draw(canvas);
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    private static Bitmap centerCrop(Bitmap source, int width, int height) {
        // 先复制一份，避免拿到 WallpaperManager 内部缓存的位图后误回收
        try {
            Bitmap copy = source.copy(Bitmap.Config.ARGB_8888, false);
            if (copy != null) source = copy;
        } catch (Throwable ignored) {
            // 复制失败就直接用原图，后面只读不写
        }
        int sw = source.getWidth();
        int sh = source.getHeight();
        float scale = Math.max((float) width / sw, (float) height / sh);
        int dw = Math.max(width, Math.round(sw * scale));
        int dh = Math.max(height, Math.round(sh * scale));

        Bitmap scaled = Bitmap.createScaledBitmap(source, dw, dh, true);
        int x = Math.max(0, (dw - width) / 2);
        int y = Math.max(0, (dh - height) / 2);
        Bitmap cropped = Bitmap.createBitmap(scaled, x, y,
                Math.min(width, dw - x), Math.min(height, dh - y));
        if (cropped != scaled) scaled.recycle();
        return cropped;
    }

    /** 取不到壁纸时的兜底：深蓝紫渐变，保证玻璃仍然有东西可以折射 */
    private static Bitmap fallback(int width, int height) {
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new LinearGradient(0, 0, width, height,
                new int[]{Color.rgb(18, 24, 48), Color.rgb(12, 40, 70), Color.rgb(40, 18, 60)},
                null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, width, height, paint);
        return bitmap;
    }
}
