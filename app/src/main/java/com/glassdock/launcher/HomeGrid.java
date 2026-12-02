package com.glassdock.launcher;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.RippleDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 桌面图标网格：4 列 × 6 行 = 24 个槽位。
 * 用 GridLayout 的行/列权重把 24 个格子均分整个可用区域，不同屏幕高度都能自动适配。
 */
public class HomeGrid extends GridLayout {

    public static final int COLUMNS = 4;
    public static final int ROWS = 6;
    public static final int CAPACITY = COLUMNS * ROWS;

    public interface Listener {
        void onLaunch(AppEntry entry);

        void onLongPress(AppEntry entry);
    }

    private final List<AppEntry> apps = new ArrayList<>();
    private final int iconSize;
    private Listener listener;

    public HomeGrid(Context context) {
        this(context, null);
    }

    public HomeGrid(Context context, AttributeSet attrs) {
        super(context, attrs);
        setColumnCount(COLUMNS);
        setRowCount(ROWS);
        iconSize = Math.round(52 * context.getResources().getDisplayMetrics().density);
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
        removeAllViews();
        for (int i = 0; i < CAPACITY; i++) {
            int row = i / COLUMNS;
            int column = i % COLUMNS;
            AppEntry entry = i < apps.size() ? apps.get(i) : null;
            addView(createCell(entry), cellParams(row, column));
        }
    }

    private GridLayout.LayoutParams cellParams(int row, int column) {
        GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                GridLayout.spec(row, 1f), GridLayout.spec(column, 1f));
        params.width = 0;
        params.height = 0;
        return params;
    }

    private View createCell(AppEntry entry) {
        LinearLayout cell = new LinearLayout(getContext());
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        if (entry == null) {
            return cell;
        }

        ImageView icon = new ImageView(getContext());
        icon.setImageDrawable(entry.icon);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        cell.addView(icon, new LinearLayout.LayoutParams(iconSize, iconSize));

        TextView label = new TextView(getContext());
        label.setText(entry.label);
        label.setTextColor(0xFFFFFFFF);
        label.setTextSize(10f);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(1);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        label.setShadowLayer(3f, 0f, 1f, 0x99000000);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        labelParams.topMargin = Math.round(3 * getResources().getDisplayMetrics().density);
        cell.addView(label, labelParams);

        cell.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, null));
        cell.setOnClickListener(v -> {
            if (listener != null) listener.onLaunch(entry);
        });
        cell.setOnLongClickListener(v -> {
            if (listener != null) listener.onLongPress(entry);
            return true;
        });
        return cell;
    }
}
