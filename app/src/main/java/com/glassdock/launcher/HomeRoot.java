package com.glassdock.launcher;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

/**
 * 桌面根布局，专门处理两种"整页"手势：
 *   - 上滑  → 打开应用抽屉（从任何位置起手都行，包括图标上）
 *   - 长按  → 也打开抽屉（给不知道要上滑的人）
 *
 * 关键点：用 onInterceptTouchEvent 拦，而不是给每个图标加 OnTouchListener。
 * 系统会把子 View 的点击以 ACTION_CANCEL 取消，所以上滑不会误触发启动应用。
 * 抽屉打开时把 gestureEnabled 关掉，交给 GridView 自己滚动。
 */
public class HomeRoot extends FrameLayout {

    public interface Callback {
        void onSwipeUp();

        void onLongPress();
    }

    private Callback callback;
    private boolean gestureEnabled = true;

    private final int touchSlop;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private float downX;
    private float downY;
    private boolean dragging;

    private final Runnable longPressRunnable = () -> {
        if (callback != null) callback.onLongPress();
    };

    public HomeRoot(Context context) {
        this(context, null);
    }

    public HomeRoot(Context context, AttributeSet attrs) {
        super(context, attrs);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    public void setCallback(Callback callback) {
        this.callback = callback;
    }

    public void setGestureEnabled(boolean enabled) {
        gestureEnabled = enabled;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        if (!gestureEnabled) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                dragging = false;
                break;
            case MotionEvent.ACTION_MOVE:
                float dy = downY - event.getY();
                float dx = Math.abs(downX - event.getX());
                if (!dragging && dy > touchSlop * 2 && dy > dx) {
                    dragging = true;
                    cancelPendingLongPress();
                    return true;
                }
                break;
            default:
                dragging = false;
                break;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!gestureEnabled) {
            return super.onTouchEvent(event);
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                handler.postDelayed(longPressRunnable, ViewConfiguration.getLongPressTimeout());
                return true;
            case MotionEvent.ACTION_MOVE:
                if (Math.abs(event.getY() - downY) > touchSlop
                        || Math.abs(event.getX() - downX) > touchSlop) {
                    cancelPendingLongPress();
                }
                return true;
            case MotionEvent.ACTION_UP:
                cancelPendingLongPress();
                if (downY - event.getY() > touchSlop * 3 && callback != null) {
                    callback.onSwipeUp();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                cancelPendingLongPress();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void cancelPendingLongPress() {
        handler.removeCallbacks(longPressRunnable);
    }
}
