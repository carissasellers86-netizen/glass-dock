package com.glassdock.launcher;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.RippleDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * 玻璃 Dock：玻璃面板 + 4 个槽位的图标行。
 * 不足 4 个时用透明占位，保证图标位置固定、不会因为少一个就整体重排。
 */
public class DockView extends GlassPanelLayout {

    public static final int CAPACITY = 4;

    public interface Listener {
        void onLaunch(AppEntry entry);

        void onLongPress(AppEntry entry);
    }

    private final LinearLayout row;
    private final int iconSize;
    private final List<AppEntry> apps = new ArrayList<>();
    private Listener listener;

    public DockView(Context context) {
        this(context, null);
    }

    public DockView(Context context, AttributeSet attrs) {
        super(context, attrs);
        float density = context.getResources().getDisplayMetrics().density;
        iconSize = Math.round(GlassTokens.ICON_SIZE * density);

        row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setApps(List<AppEntry> entries) {
        apps.clear();
        if (entries != null) apps.addAll(entries);
        rebuild();
    }

    private void rebuild() {
        row.removeAllViews();
        for (int i = 0; i < CAPACITY; i++) {
            if (i < apps.size()) {
                row.addView(createIcon(apps.get(i)));
            } else {
                row.addView(createPlaceholder());
            }
        }
    }

    private View createIcon(final AppEntry entry) {
        ImageView icon = new ImageView(getContext());
        icon.setImageDrawable(entry.icon);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setLayoutParams(cellParams());
        icon.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), null, null));
        icon.setOnClickListener(v -> {
            if (listener != null) listener.onLaunch(entry);
        });
        icon.setOnLongClickListener(v -> {
            if (listener != null) listener.onLongPress(entry);
            return true;
        });
        return icon;
    }

    private View createPlaceholder() {
        View spacer = new View(getContext());
        spacer.setLayoutParams(cellParams());
        return spacer;
    }

    private LinearLayout.LayoutParams cellParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, iconSize, 1f);
        params.gravity = Gravity.CENTER_VERTICAL;
        return params;
    }
}
