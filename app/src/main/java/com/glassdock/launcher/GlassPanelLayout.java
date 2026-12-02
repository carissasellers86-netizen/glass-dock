package com.glassdock.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;

import java.util.Random;

/**
 * ColorOS 风格毛玻璃面板。
 *
 * 绘制顺序（缺一不可）：
 *   1. 背景模糊  —— 把面板背后那块壁纸裁下来、模糊、铺进面板
 *   2. 玻璃染色  —— 顶部白 20% 到底部 7% 的线性渐变（深色模式）
 *   3. 颗粒噪点  —— 1dp 的细噪点，模拟真实玻璃的磨砂感
 *   4. 轮廓光    —— 顶部最亮、向下淡出的 1dp 描边
 *
 * 用法：
 *   GlassPanelLayout dock = findViewById(R.id.dock);
 *   dock.setBackdrop(wallpaperBitmap, wallpaperView);
 *   dock.setGlassStyle(GlassStyle.dark());
 */
public class GlassPanelLayout extends FrameLayout {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF glassRect = new RectF();
    private final Path clipPath = new Path();
    private final int[] dockLocation = new int[2];
    private final int[] anchorLocation = new int[2];
    private final float density;

    /** 与屏幕等大的壁纸位图 */
    private Bitmap backdrop;
    /** 与面板等大的模糊结果 */
    private Bitmap blurredCrop;
    private View backdropAnchor;

    private Bitmap grain;
    private BitmapShader grainShader;
    private GlassStyle style = GlassStyle.dark();
    private boolean blurDirty = true;

    public GlassPanelLayout(Context context) {
        this(context, null);
    }

    public GlassPanelLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = context.getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
        rebuildGrain();
    }

    // ------------------------------------------------------------------ API

    /**
     * @param screenBitmap 与屏幕（或 anchor 视图）等大、content 已 centerCrop 的壁纸
     * @param anchor       bitmap 左上角所对应的视图；传 null 表示屏幕左上角
     */
    public void setBackdrop(Bitmap screenBitmap, View anchor) {
        backdrop = screenBitmap;
        backdropAnchor = anchor;
        blurDirty = true;
        invalidate();
    }

    public void setGlassStyle(GlassStyle newStyle) {
        if (newStyle == null || newStyle == style) return;
        style = newStyle;
        rebuildGrain();
        invalidate();
    }

    public GlassStyle getGlassStyle() {
        return style;
    }

    public RectF getGlassRect() {
        return glassRect;
    }

    // ------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float radius = dp(GlassTokens.DOCK_CORNER);
        glassRect.set(0, 0, w, h);
        ensureBlurredCrop();

        // 1 + 2 + 3：裁出面板形状后依次叠加
        canvas.save();
        clipPath.reset();
        clipPath.addRoundRect(glassRect, radius, radius, Path.Direction.CW);
        canvas.clipPath(clipPath);

        if (blurredCrop != null) {
            canvas.drawBitmap(blurredCrop, 0, 0, paint);
        } else {
            paint.setShader(null);
            paint.setColor(0x33000000);
            canvas.drawRect(glassRect, paint);
        }

        paint.setShader(new LinearGradient(0, 0, 0, h,
                style.tintTop, style.tintBottom, Shader.TileMode.CLAMP));
        canvas.drawRect(glassRect, paint);

        paint.setShader(grainShader);
        canvas.drawRect(glassRect, paint);
        paint.setShader(null);

        canvas.restore();

        // 4：轮廓光
        float rimWidth = dp(GlassTokens.RIM_WIDTH);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(rimWidth);
        paint.setShader(new LinearGradient(0, 0, 0, h * 0.55f,
                style.rim, style.rim & 0x00FFFFFF, Shader.TileMode.CLAMP));
        float inset = rimWidth / 2f;
        RectF rimRect = new RectF(glassRect);
        rimRect.inset(inset, inset);
        canvas.drawRoundRect(rimRect, radius - inset, radius - inset, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
    }

    private void ensureBlurredCrop() {
        if (backdrop == null || backdrop.isRecycled()) return;
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (!blurDirty && blurredCrop != null
                && blurredCrop.getWidth() == w && blurredCrop.getHeight() == h) {
            return;
        }

        getLocationOnScreen(dockLocation);
        int offsetX = 0;
        int offsetY = 0;
        if (backdropAnchor != null) {
            backdropAnchor.getLocationOnScreen(anchorLocation);
            offsetX = dockLocation[0] - anchorLocation[0];
            offsetY = dockLocation[1] - anchorLocation[1];
        }

        int bw = backdrop.getWidth();
        int bh = backdrop.getHeight();
        int x = Math.max(0, Math.min(offsetX, Math.max(0, bw - w)));
        int y = Math.max(0, Math.min(offsetY, Math.max(0, bh - h)));
        int cw = Math.min(w, bw - x);
        int ch = Math.min(h, bh - y);
        if (cw <= 0 || ch <= 0) return;

        Bitmap crop = Bitmap.createBitmap(backdrop, x, y, cw, ch);
        if (blurredCrop != null) {
            blurredCrop.recycle();
        }
        blurredCrop = Blur.blur(crop, dp(GlassTokens.BLUR_RADIUS));
        // createBitmap 在「整块区域」时可能直接返回原对象，别把壁纸本体回收了
        if (crop != blurredCrop && crop != backdrop) {
            crop.recycle();
        }
        blurDirty = false;
    }

    private void rebuildGrain() {
        int size = 64;
        if (grain != null) {
            grain.recycle();
        }
        grain = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        int[] pixels = new int[size * size];
        Random random = new Random(42);
        for (int i = 0; i < pixels.length; i++) {
            int alpha = (int) (random.nextFloat() * style.grain);
            pixels[i] = (alpha << 24) | 0x00FFFFFF;
        }
        grain.setPixels(pixels, 0, size, 0, 0, size, size);
        grainShader = new BitmapShader(grain, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        Matrix matrix = new Matrix();
        matrix.setScale(density, density);
        grainShader.setLocalMatrix(matrix);
    }

    // ------------------------------------------------------------ lifecycle

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (changed) blurDirty = true;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        blurDirty = true;
    }

    private float dp(float value) {
        return value * density;
    }
}
